package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;

/** Immutable, invocation-local history. No test responses enter these scores.
 * Validation denotes the search holdouts or the recipe's grouped cross-validation.
 * Stress measures sensitivity, not prediction accuracy outside the observations. */
public record FormulaLeaders(List<Entry> entries, List<ForecastSelection.Assessment> assessments) {
    public FormulaLeaders(List<Entry> entries) { this(entries, List.of()); }

    /** Predictive selection, kept separate from the minimum on all supplied labels. */
    public Optional<Entry> forecast() {
        return ForecastSelection.STANDARD.choose(assessments).map(a -> entries.get(a.index()))
                .or(this::bestValidation);
    }

    FormulaLeaders assess(double[][] x, double[] y, DoubleUnaryOperator units, EquationSearchDeadline deadline) {
        return new FormulaLeaders(entries, ForecastSelection.assess(entries, x, y, units, deadline));
    }

    public record Entry(String stage, ScientificFormula formula, double knownRmse,
                        double validationRmse, double stress, double runningMinimum) {}

    public FormulaLeaders {
        entries = List.copyOf(entries);
        assessments = List.copyOf(assessments);
        for (var a : assessments) java.util.Objects.checkIndex(a.index(), entries.size());
    }

    /** A descriptive fit on a caller-supplied, fully labelled series. */
    public record Fit(Entry candidate, double rmse, int rows) {}

    /** Compare every archived formula on exactly these rows. Once used here,
     * these labels cannot serve as an independent test of the chosen model.
     * Inputs must respect the original domain, targets are in deployment units. */
    public Optional<Fit> bestOn(double[][] x, double[] targets, DoubleUnaryOperator units) {
        if (x.length == 0 || x.length != targets.length)
            throw new IllegalArgumentException("Expected paired observations");
        for (double target : targets) if (!Double.isFinite(target))
            throw new IllegalArgumentException("Nonfinite target");
        Fit best = null;
        for (var entry : entries) {
            double sum = 0;
            for (int i = 0; i < targets.length; i++) {
                double d = units.applyAsDouble(entry.formula.applyAsDouble(x[i])) - targets[i];
                sum += d * d;
            }
            double rmse = Math.sqrt(sum / targets.length);
            if (Double.isFinite(rmse) && (best == null || rmse < best.rmse))
                best = new Fit(entry, rmse, targets.length);
        }
        return Optional.ofNullable(best);
    }

    public Optional<Entry> bestKnown() {
        return entries.stream().min(Comparator.comparingDouble(Entry::knownRmse));
    }

    public Optional<Entry> bestValidation() {
        return entries.stream().filter(e -> Double.isFinite(e.validationRmse))
                .min(Comparator.comparingDouble(Entry::validationRmse));
    }

    public Optional<Entry> simplest() { return simplestWithin(0.05); }

    public Optional<Entry> simplestWithin(double tolerance) {
        if (!Double.isFinite(tolerance) || tolerance < 0) throw new IllegalArgumentException("Invalid tolerance");
        return bestKnown().flatMap(best -> entries.stream()
                .filter(e -> e.knownRmse <= best.knownRmse * (1 + tolerance))
                .min(Comparator.<Entry>comparingInt(e -> e.formula.operationCount())
                        .thenComparingDouble(Entry::knownRmse)));
    }

    /** Least endpoint movement among models within 10% of the best validation RMSE. */
    public Optional<Entry> robust() {
        return bestValidation().flatMap(best -> entries.stream()
                .filter(e -> Double.isFinite(e.stress) && Double.isFinite(e.validationRmse)
                        && e.validationRmse <= best.validationRmse * 1.10)
                .min(Comparator.comparingDouble(Entry::stress).thenComparingDouble(Entry::validationRmse)));
    }

    static final class Book {
        private record Probe(double[] anchor, double[] outside) {}
        private final List<Probe> probes = new ArrayList<>();
        private final List<Entry> history = new ArrayList<>();
        private final double[][] x;
        private final double[] y;
        private final DoubleUnaryOperator units;
        private double minimum = Double.POSITIVE_INFINITY;

        Book(double[][] x, double[] y, GroupedFormulaSearch.Domain domain, DoubleUnaryOperator units) {
            this.x = x;
            this.y = y;
            this.units = units;
            for (int j = 0; j < x[0].length; j++) {
                double[] lo = x[0], hi = x[0];
                for (var row : x) {
                    if (row[j] < lo[j]) lo = row;
                    if (row[j] > hi[j]) hi = row;
                }
                double step = (hi[j] - lo[j]) * 0.1;
                if (step > 0) {
                    probe(lo, j, -step, domain);
                    probe(hi, j, step, domain);
                }
            }
        }

        private void probe(double[] anchor, int j, double step, GroupedFormulaSearch.Domain domain) {
            var outside = anchor.clone();
            outside[j] += step;
            if (!Double.isFinite(outside[j]) || outside[j] == anchor[j]) return;
            if (domain == null || domain.contains(outside)) probes.add(new Probe(anchor, outside));
        }

        private double stress(ScientificFormula f) {
            double worst = probes.isEmpty() ? Double.NaN : 0;
            for (var p : probes) {
                double change = units.applyAsDouble(f.applyAsDouble(p.outside))
                        - units.applyAsDouble(f.applyAsDouble(p.anchor));
                worst = Math.max(worst, Math.abs(change));
            }
            return worst;
        }

        void offer(String stage, ScientificFormula f, double validation) {
            offer(stage, f, validation, 0);
        }

        void offer(String stage, ScientificFormula f, double validation, int additionalRows) {
            double sum = additionalRows == 0 ? 0 : validation * validation * additionalRows;
            for (int i = 0; i < x.length; i++) {
                double delta = units.applyAsDouble(f.applyAsDouble(x[i])) - units.applyAsDouble(y[i]);
                sum += delta * delta;
            }
            double loss = Math.sqrt(sum / (x.length + additionalRows));
            if (!Double.isFinite(loss)) return;
            minimum = Math.min(minimum, loss);
            history.add(new Entry(stage, f, loss, validation, stress(f), minimum));
        }

        FormulaLeaders snapshot() { return new FormulaLeaders(history); }
    }
}
