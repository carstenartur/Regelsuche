package de.regelsuche.formellabor;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificFormulaFit;
import org.teavm.jso.JSExport;
import org.teavm.jso.typedarrays.Float64Array;

/** Small, single-variable family comparison using the real Regelsuche fitter.
 * This intentionally has no dependency on the service or the JVM CPU clock. */
public final class BrowserFit {
    private static final int VALIDATION_STRIDE = 5;

    private BrowserFit() {}

    @JSExport
    public static String compareFits(Float64Array xy) {
        return compare(xy.copyToJavaArray());
    }

    /** First line marks validation rows. Remaining TSV rows contain family, expression, two RMSEs and predictions. */
    static String compare(double[] xy) {
        var training = prepare(xy);
        var candidates = families(training.minimum());
        var report = new StringBuilder(training.mask()).append('\n');
        for (int i = 0; i < candidates.length; i++) {
            if (candidates[i] == null) continue;
            var fit = ScientificFormulaFit.fit(candidates[i], training.x(), training.y(), EquationCandidateBudget.standard());
            if (fit.model().isPresent()) append(report, i, fit.model().orElseThrow(), xy, training);
        }
        return report.toString();
    }

    private record Training(double[][] x, double[] y, double minimum, String mask) {}

    private static Training prepare(double[] xy) {
        if (xy.length < 20 || xy.length > 256 || xy.length % 2 != 0) {
            throw new IllegalArgumentException("Expected 10 to 128 pairs");
        }
        int count = xy.length / 2;
        int size = count - count / VALIDATION_STRIDE;
        var mask = new StringBuilder(count);
        double[][] fitX = new double[size][1];
        double[] fitY = new double[size];
        int j = 0;
        double minimum = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; ++i) {
            double t = xy[2 * i], y = xy[2 * i + 1];
            if (!(Math.abs(t) <= 10000 && Math.abs(y) <= 10000)) {
                throw new IllegalArgumentException("Only finite bounded inputs are supported");
            }
            minimum = Math.min(minimum, t);
            boolean reserved = (i + 1) % VALIDATION_STRIDE == 0;
            mask.append(reserved ? '1' : '0');
            if (reserved) continue;
            fitX[j][0] = t;
            fitY[j++] = y;
        }
        return new Training(fitX, fitY, minimum, mask.toString());
    }

    private static ScientificFormula[] families(double minimum) {
        var x = ScientificFormula.input(0);
        var square = x.multiply(x);
        return new ScientificFormula[] {x, square.add(x), square.multiply(x).add(square).add(x),
                x.sin(), minimum >= 0 ? x.sqrt() : null, minimum > 0 ? x.log() : null};
    }

    private static void append(StringBuilder report, int i, EquationModel model, double[] xy, Training training) {
        int count = xy.length / 2;
        int size = training.y().length;
        int holdout = count - size;
        double[] predictions = new double[count];
        double fitError = 0;
        double holdError = 0;
        for (int row = 0; row < count; row++) {
            predictions[row] = model.predict(new double[] {xy[2 * row]});
            double delta = predictions[row] - xy[2 * row + 1];
            if (training.mask().charAt(row) == '1') holdError += delta * delta;
            else fitError += delta * delta;
        }
        if (!Double.isFinite(fitError + holdError)) return;
        report.append(i).append('\t').append(model.expression())
                .append('\t').append(Math.sqrt(fitError / size))
                .append('\t').append(Math.sqrt(holdError / holdout));
        for (double prediction : predictions) report.append('\t').append(prediction);
        report.append('\n');
    }

    /** TeaVM exports compareFits. The worker sends data explicitly after it starts. */
    public static void main(String[] args) {}
}
