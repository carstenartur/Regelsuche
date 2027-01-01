package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;

/** Frozen winners from independent experiments. The archive retains models and column metadata, not training rows. */
public record ScientificLawArchive(List<Entry> entries) {
    private static final Pattern COLUMN = Pattern.compile("\\bx(\\d+)\\b");
    private static final int MAX_AXES = 8;

    public ScientificLawArchive {
        entries = List.copyOf(entries);
        if (entries.size() > 64) throw new IllegalArgumentException("at most 64 archived experiments");
        var identifiers = new LinkedHashSet<String>();
        for (var entry : entries) {
            if (!identifiers.add(entry.id())) throw new IllegalArgumentException("duplicate experiment id");
        }
    }

    /** Canonical coordinate = measured value * scale + offset. An empty dimension denotes anonymous raw inputs. */
    public record Unit(String dimension, double scale, double offset) {
        public static final Unit ANONYMOUS = new Unit("", 1, 0);

        public Unit {
            Objects.requireNonNull(dimension, "dimension");
            if (!Double.isFinite(scale) || scale <= 0 || !Double.isFinite(offset)
                    || (dimension.isEmpty() && (scale != 1 || offset != 0))) {
                throw new IllegalArgumentException("invalid coordinate units");
            }
        }

        boolean isCanonical() { return scale == 1 && offset == 0; }

        double canonical(double value) { return isCanonical() ? value : value * scale + offset; }

        ScientificFormula canonicalInput(int column) {
            var input = ScientificFormula.input(column);
            return isCanonical() ? input : input.multiply(ScientificFormula.literal(scale)).add(ScientificFormula.literal(offset));
        }
    }

    public record Entry(String id, List<Unit> units, EquationModel model) {
        public Entry {
            if (id.isBlank()) throw new IllegalArgumentException("an experiment identifier is required");
            units = axes(units);
            Objects.requireNonNull(model, "model");
        }

        /** Remembers the actual training-selected winner. An abstaining source adds no law. */
        public static Optional<Entry> from(String id, List<Unit> units, EquationSearchResult result) {
            if (units.size() != result.featureCount()) throw new IllegalArgumentException("source schema width mismatch");
            return result.best().map(ranked -> new Entry(id, units, ranked.model()));
        }
    }

    private static List<Unit> axes(List<Unit> units) {
        if (units.isEmpty() || units.size() > MAX_AXES) throw new IllegalArgumentException("one to eight axes required");
        return List.copyOf(units);
    }

    /** maxMappingsPerEntry bounds complete injective assignments per source; maxRetained bounds full refits globally. */
    public record Query(ScientificLawArchive archive, List<Unit> targetUnits, int maxMappingsPerEntry, int maxRetained) {
        public Query {
            Objects.requireNonNull(archive, "archive");
            targetUnits = axes(targetUnits);
            if (maxMappingsPerEntry < 1 || maxMappingsPerEntry > 256 || maxRetained < 1 || maxRetained > 16) {
                throw new IllegalArgumentException("use 1–256 mappings per source and 1–16 finalists");
            }
        }

        List<EquationModel> fit(double[][] x, double[] y) {
            if (x[0].length != targetUnits.size()) throw new IllegalArgumentException("target schema width mismatch");
            var shortlist = new ArrayList<Mapping>();
            for (var entry : archive.entries()) {
                if (entry.units().size() <= targetUnits.size()) {
                    enumerate(entry, new int[entry.units().size()], 0, 0, maxMappingsPerEntry, x, y, shortlist);
                }
            }
            var candidates = new ArrayList<EquationModel>();
            var expressions = new LinkedHashSet<String>();
            for (var match : shortlist) {
                var mapped = match.model();
                var fitted = SourceLawPortfolio.fitModel(mapped, x, y);
                for (int col = 0; col < targetUnits.size(); col++) {
                    var unit = targetUnits.get(col);
                    if (!unit.isCanonical()) SourceLawPortfolio.addProduct(fitted, mapped, unit.canonicalInput(col), x);
                }
                for (var candidate : fitted) {
                    if (expressions.add(candidate.expression())) {
                        candidates.add(new EquationModel("archive/" + match.entry().id() + "/" + Arrays.toString(match.axes())
                                + "/" + candidate.family(), candidate.expression(), candidate.complexity(),
                                candidate.fittedParameterCount(), candidate.evaluator()));
                    }
                }
            }
            return candidates;
        }

        private int enumerate(Entry entry, int[] assignment, int depth, int used, int remaining,
                              double[][] x, double[] y, ArrayList<Mapping> shortlist) {
            if (depth == assignment.length) {
                var match = new Mapping(entry, assignment.clone(), targetUnits, 0);
                double score = screen(match, x, y);
                if (Double.isFinite(score)) {
                    shortlist.add(new Mapping(entry, match.axes(), targetUnits, score));
                    shortlist.sort(Comparator.comparingDouble(Mapping::score));
                    if (shortlist.size() > maxRetained) shortlist.removeLast();
                }
                return remaining - 1;
            }
            for (int col = 0; col < targetUnits.size() && remaining > 0; col++) {
                int bit = 1 << col;
                if ((used & bit) == 0 && entry.units().get(depth).dimension().equals(targetUnits.get(col).dimension())) {
                    assignment[depth] = col;
                    remaining = enumerate(entry, assignment, depth + 1, used | bit, remaining, x, y, shortlist);
                }
            }
            return remaining;
        }
    }

    /** Deterministic target-fit-only screening of shapes supported by the existing portfolio. */
    private static double screen(Mapping match, double[][] x, double[] y) {
        int count = Math.min(32, x.length);
        double[] losses = new double[3 + 2 * x[0].length];
        double[] sourceRow = new double[match.axes().length];
        for (int row = 0; row < count; row++) {
            int i = row * x.length / count;
            double v = match.predict(x[i], sourceRow);
            if (!Double.isFinite(v)) return Double.POSITIVE_INFINITY;
            double target = y[i], scale = Math.max(1, Math.abs(target));
            accumulate(losses, 0, v, target, scale);
            accumulate(losses, 1, Math.sin(v), target, scale);
            accumulate(losses, 2, Math.tanh(v), target, scale);
            for (int col = 0; col < x[i].length; col++) {
                accumulate(losses, 3 + col, v * x[i][col], target, scale);
                double canonical = match.targetUnits().get(col).canonical(x[i][col]);
                accumulate(losses, 3 + x[i].length + col, v * canonical, target, scale);
            }
        }
        return Arrays.stream(losses).min().orElseThrow();
    }

    private static void accumulate(double[] losses, int index, double value, double target, double scale) {
        double residual = value / scale - target / scale;
        losses[index] += Double.isFinite(residual) ? residual * residual : Double.POSITIVE_INFINITY;
    }

    private record Mapping(Entry entry, int[] axes, List<Unit> targetUnits, double score) {
        double predict(double[] targetRow, double[] sourceRow) {
            for (int i = 0; i < axes.length; i++) {
                var from = targetUnits.get(axes[i]);
                var to = entry.units().get(i);
                double raw = targetRow[axes[i]];
                sourceRow[i] = from.equals(to) ? raw : (raw * from.scale() + from.offset() - to.offset()) / to.scale();
                if (!Double.isFinite(sourceRow[i])) return Double.NaN;
            }
            return entry.model().predict(sourceRow);
        }

        EquationModel model() {
            var substitutions = new ScientificFormula[axes.length];
            for (int i = 0; i < axes.length; i++) {
                var from = targetUnits.get(axes[i]);
                var to = entry.units().get(i);
                var input = ScientificFormula.input(axes[i]);
                if (!from.equals(to)) {
                    input = input.multiply(ScientificFormula.literal(from.scale())).add(ScientificFormula.literal(from.offset()))
                            .subtract(ScientificFormula.literal(to.offset())).divide(ScientificFormula.literal(to.scale()));
                }
                substitutions[i] = input;
            }
            var source = entry.model();
            var formula = source.archiveFormula().map(f -> f.withInputs(substitutions));
            String expression = formula.map(ScientificFormula::expression).orElseGet(() ->
                    COLUMN.matcher(source.expression()).replaceAll(m -> substitutions[Integer.parseInt(m.group(1))].expression()));
            ToDoubleFunction<double[]> evaluator = formula.<ToDoubleFunction<double[]>>map(f -> f)
                    .orElseGet(() -> row -> predict(row, new double[axes.length]));
            int extraWork = Arrays.stream(substitutions).mapToInt(ScientificFormula::boundedOperationCount).sum();
            int complexity = (int) Math.min(Integer.MAX_VALUE, (long) source.complexity() + extraWork);
            return new EquationModel(source.family(), expression, complexity, source.fittedParameterCount(), evaluator);
        }
    }
}
