package de.regelsuche.formellabor;

import de.regelsuche.math.algorithms.design.PowerSearch;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.FormulaConstant;
import de.regelsuche.math.algorithms.scientific.FormulaLanguage;
import de.regelsuche.math.algorithms.scientific.FormulaOperator;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificFormulaFit;
import java.util.EnumSet;
import java.util.Set;
import org.teavm.jso.JSExport;
import org.teavm.jso.typedarrays.Float64Array;
import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;

/** Stateless bridge for a small, explicit set of models. The SDK catalogue is generated on the JVM. */
public final class BrowserFit {
    private static final int VALIDATION_STRIDE = 5;
    private static final int LEGACY_MODELS = (1 << 6) - 1;

    private BrowserFit() {}

    /** The runner owns the curve. Search instances see only their own ten responses. */
    @JSExport
    public static String solarReplay(Float64Array volts, Float64Array amps) {
        double[] v = volts.copyToJavaArray();
        double[] i = amps.copyToJavaArray();
        if (v.length != i.length || v.length < 10) throw new IllegalArgumentException();
        StringBuilder rows = new StringBuilder();
        for (PowerSearch.Method method : PowerSearch.Method.values()) {
            PowerSearch search = new PowerSearch(v, 10, method);
            rows.append(method.name());
            for (int j = 0; j < 10; j++) {
                int k = search.next();
                search.observe(i[k]);
                rows.append(' ').append(k);
            }
            rows.append('\n');
        }
        return rows.toString();
    }

    @JSExport
    public static String compareFits(Float64Array xy) {
        return compare(xy.copyToJavaArray());
    }

    @JSExport
    public static String compareMeasurements(Float64Array data, int inputs, int models, int operators, int testRows) {
        return compare(data.copyToJavaArray(), inputs, models, operators, testRows);
    }

    /** Reuse the same deterministic fit, without adding the query to any partition. */
    @JSExport
    public static double estimate(Float64Array data, int inputs, int id, int operators, int testRows,
                                  Float64Array query) {
        var training = prepare(data.copyToJavaArray(), inputs, testRows);
        var formula = fit(id, training, language(operators));
        double[] point = query.copyToJavaArray();
        return formula == null || point.length != inputs ? Double.NaN : formula.applyAsDouble(point);
    }

    static String compare(double[] xy) {
        return compare(xy, LEGACY_MODELS);
    }

    static String compare(double[] xy, int models) {
        return compare(xy, 1, models, -1, 0);
    }

    private static FormulaLanguage language(int operators) {
        var allowed = EnumSet.noneOf(FormulaOperator.class);
        for (var op : FormulaOperator.values()) if ((operators & (1 << op.ordinal())) != 0) allowed.add(op);
        return new FormulaLanguage(allowed, Set.of(), EnumSet.allOf(FormulaConstant.class));
    }

    /** Mask 0 = fit, 1 = selection, 2 = final test. Test errors are never used to order models. */
    static String compare(double[] data, int inputs, int models, int operators, int testRows) {
        var training = prepare(data, inputs, testRows);
        var rules = language(operators);
        var report = new StringBuilder(training.mask()).append('\n');
        for (int id = 0; id < (inputs == 1 ? 9 : 13); id++) {
            if ((models & (1 << id)) == 0) continue;
            var formula = fit(id, training, rules);
            if (formula != null) append(report, id, formula, data, training);
        }
        return report.toString();
    }

    private record Training(double[][] x, double[] y, String mask, int selectionCount) {}

    private static Training prepare(double[] data, int inputs, int testRows) {
        if (inputs != 1 && inputs != 2) throw new IllegalArgumentException("Expected one or two inputs");
        int width = inputs + 1;
        int count = data.length / width;
        if (data.length % width != 0 || count > 1024 || testRows < 0 || count - testRows < 10)
            throw new IllegalArgumentException("Expected 10 to 1024 rows, including 10 before the final test");
        int development = count - testRows;
        int selection = development / VALIDATION_STRIDE;
        var mask = new StringBuilder(count);
        double[][] fitX = new double[development - selection][inputs];
        double[] fitY = new double[fitX.length];
        int j = 0;
        for (int i = 0; i < count; i++) {
            for (int k = 0; k < width; k++) {
                if (!Double.isFinite(data[i * width + k])) throw new IllegalArgumentException("Nonfinite input");
            }
            if (i >= development) mask.append('2');
            else if ((i + 1) % VALIDATION_STRIDE == 0) mask.append('1');
            else {
                mask.append('0');
                System.arraycopy(data, i * width, fitX[j], 0, inputs);
                fitY[j++] = data[i * width + inputs];
            }
        }
        return new Training(fitX, fitY, mask.toString(), selection);
    }

    private static ScientificFormula fit(int id, Training training, FormulaLanguage rules) {
        var x = ScientificFormula.input(0);
        var z = training.x()[0].length == 2 ? ScientificFormula.input(1) : null;
        if (id >= 9 && z == null) return null;
        boolean affine = rules.allows(ADD) && rules.allows(MULTIPLY);
        var candidate = switch (id) {
            case 0 -> x;
            case 1 -> affine ? x.multiply(x).add(x) : rules.allows(MULTIPLY) ? x.multiply(x) : null;
            case 2 -> {
                if (!rules.allows(MULTIPLY)) yield null;
                var square = x.multiply(x);
                yield affine ? square.multiply(x).add(square).add(x) : square.multiply(x);
            }
            case 3, 4, 5, 6, 7, 8 -> unaryCandidate(id, x, rules);
            default -> pairedCandidate(id, x, z, rules, affine);
        };
        if (candidate == null || !rules.allows(candidate)) return null;
        if (!affine) return candidate;
        var fit = ScientificFormulaFit.fit(candidate, training.x(), training.y(), EquationCandidateBudget.standard());
        return fit.model().flatMap(model -> model.formula()).filter(rules::allows).orElse(null);
    }

    private static ScientificFormula unaryCandidate(int id, ScientificFormula x, FormulaLanguage rules) {
        return switch (id) {
            case 3 -> rules.allows(SIN) ? x.sin() : null;
            case 4 -> rules.allows(SQRT) ? x.sqrt() : null;
            case 5 -> rules.allows(LOG) ? x.log() : null;
            case 6 -> rules.allows(COS) ? x.cos() : null;
            case 7 -> rules.allows(EXP) ? x.exp() : null;
            case 8 -> rules.allows(TAN) ? x.tan() : null;
            default -> null;
        };
    }

    private static ScientificFormula pairedCandidate(int id, ScientificFormula x, ScientificFormula z,
                                                    FormulaLanguage rules, boolean affine) {
        return switch (id) {
            case 9 -> rules.allows(ADD) ? x.add(z) : null;
            // Keep the difference as one basis function. The fitter splits top-level sums.
            case 10 -> !rules.allows(SUBTRACT) ? null
                    : affine ? ScientificFormula.literal(1).multiply(x.subtract(z)) : x.subtract(z);
            case 11 -> rules.allows(MULTIPLY) ? x.multiply(z) : null;
            case 12 -> rules.allows(DIVIDE) ? x.divide(z) : null;
            default -> null;
        };
    }

    private static void append(StringBuilder report, int id, ScientificFormula formula, double[] data, Training training) {
        int inputs = training.x()[0].length;
        double[] point = new double[inputs];
        double[] predictions = new double[training.mask().length()];
        double fitError = 0;
        double holdError = 0;
        for (int row = 0; row < predictions.length; row++) {
            int offset = row * (inputs + 1);
            System.arraycopy(data, offset, point, 0, inputs);
            predictions[row] = formula.applyAsDouble(point);
            char group = training.mask().charAt(row);
            if (group == '2') continue;
            double delta = predictions[row] - data[offset + inputs];
            if (group == '1') holdError += delta * delta;
            else fitError += delta * delta;
        }
        if (!Double.isFinite(fitError) || !Double.isFinite(holdError)) return;
        report.append(id).append('\t').append(formula.expression())
                .append('\t').append(Math.sqrt(fitError / training.y().length))
                .append('\t').append(Math.sqrt(holdError / training.selectionCount()));
        for (double prediction : predictions) report.append('\t').append(prediction);
        report.append('\n');
    }

    public static void main(String[] args) {}
}
