package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntFunction;

/**
 * Compares frozen predictions without modifying the original formulas. Only the
 * outer slope and offset are re-estimated on each calibration fold. The scores
 * are selection diagnostics, not independent estimates of prediction error.
 */
public final class ForecastSelection {
    private ForecastSelection() {}

    public record Assessment(int index, double validation, double known, double crossValidation,
                             double instability, int operations, int refits) {}

    /** Nonnegative weights on errors in deployment units. */
    public record Policy(double known, double crossValidation, double instability, double complexity) {
        public Policy {
            if (!(known >= 0 && crossValidation >= 0 && instability >= 0 && complexity >= 0)
                    || !Double.isFinite(known + crossValidation + instability + complexity))
                throw new IllegalArgumentException("Invalid weights");
        }

        public double score(Assessment a) {
            if (a.validation == 0) return 0;
            return a.validation * (1 + complexity * Math.log1p(a.operations)) + known * a.known
                    + crossValidation * a.crossValidation + instability * a.instability;
        }

        public Optional<Assessment> choose(List<Assessment> candidates) {
            return candidates.stream().min(Comparator.comparingDouble(this::score));
        }
    }

    /** One independent task. Losses are indexed by the original candidate index. */
    public record Task(List<Assessment> candidates, List<Double> errors) {
        public Task {
            candidates = List.copyOf(candidates);
            errors = List.copyOf(errors);
            if (candidates.isEmpty() || errors.stream().anyMatch(x -> x < 0 || !Double.isFinite(x)))
                throw new IllegalArgumentException("Invalid calibration task");
            for (var c : candidates) if (c.index < 0 || c.index >= errors.size())
                throw new IllegalArgumentException("Missing calibration error");
        }
    }

    /** Minimize average log error relative to validation-only selection on separate tasks. */
    public static Policy learn(List<Task> tasks) {
        if (tasks.isEmpty()) throw new IllegalArgumentException("No calibration tasks");
        double best = Double.POSITIVE_INFINITY;
        Policy winner = null;
        for (double known : new double[]{0.1, 0.5, 1, 2}) {
            for (double cv : new double[]{0.1, 0.5, 1}) {
                for (double stability : new double[]{0.05, 0.25, 1}) {
                    for (double complexity : new double[]{0, 0.02, 0.1}) {
                        var policy = new Policy(known, cv, stability, complexity);
                        double sum = 0;
                        for (var t : tasks) {
                            double reference = t.errors.get(t.candidates.getFirst().index);
                            double value = t.errors.get(policy.choose(t.candidates).orElseThrow().index);
                            sum += Math.log(Math.max(value, 1e-12)) - Math.log(Math.max(reference, 1e-12));
                        }
                        if (sum < best) {
                            best = sum;
                            winner = policy;
                        }
                    }
                }
            }
        }
        return winner;
    }

    /** Frozen on 29 calibration splits from seven separate data sets. */
    public static final Policy STANDARD = new Policy(1, 0.5, 1, 0);

    record Scores(double validation, double known, int operations, ScientificFormula formula) {
        Scores(double validation, double known, int operations) { this(validation, known, operations, null); }
    }

    static List<Assessment> assess(List<FormulaLeaders.Entry> entries, double[][] x, double[] y,
                                   DoubleUnaryOperator units, EquationSearchDeadline deadline) {
        var metrics = entries.stream().map(e -> new Scores(e.validationRmse(), e.knownRmse(),
                e.formula().boundedOperationCount(), e.formula())).toList();
        return assess(metrics, y, i -> {
            var f = entries.get(i).formula();
            var z = new double[y.length];
            for (int j = 0; j < y.length; j++) z[j] = units.applyAsDouble(f.applyAsDouble(x[j]));
            return z;
        }, deadline);
    }

    /** Interleave the rankings so a dense cluster cannot occupy every shortlist slot. */
    static List<Assessment> assess(List<Scores> metrics, double[] y, IntFunction<double[]> predictions,
                                   EquationSearchDeadline deadline) {
        var seen = new boolean[metrics.size()];
        if (y.length == 0) return finish(List.of(), metrics, seen, "NO_VALIDATION");
        if (metrics.isEmpty() || deadline.stopRequested()) return finish(List.of(), metrics, seen, "DEADLINE");
        var indices = java.util.stream.IntStream.range(0, metrics.size()).boxed()
                .filter(i -> Double.isFinite(metrics.get(i).validation)).toList();
        var validation = indices.stream().sorted(Comparator.comparingDouble(i -> metrics.get(i).validation)).toList();
        var known = indices.stream().sorted(Comparator.comparingDouble(i -> metrics.get(i).known)).toList();
        var retained = new ArrayList<double[]>();
        var results = new ArrayList<Assessment>();
        double mean = Arrays.stream(y).average().orElseThrow();
        double scale = 0;
        for (double v : y) scale = Math.max(scale, Math.abs(v - mean));
        double tolerance = 0.001 * scale;
        for (int k = 0; k < Math.min(indices.size(), 96); k++) {
            for (int index : new int[]{validation.get(k), known.get(k)}) {
                if (seen[index]) continue;
                if (results.size() == 32) return finish(results, metrics, seen, "SHORTLIST_LIMIT");
                if (deadline.stopRequested()) return finish(results, metrics, seen, "DEADLINE");
                seen[index] = true;
                var z = predictions.apply(index);
                var m = metrics.get(index);
                if (retained.stream().anyMatch(p -> near(p, z, tolerance))) {
                    SearchTrace.record("forecast", "NEAR_PREDICTIONS", m.formula, m.validation);
                    continue;
                }
                var a = refit(index, m, z, y);
                if (!Double.isFinite(a.crossValidation + a.instability)) {
                    SearchTrace.record("forecast", "NONFINITE_REFIT", m.formula, a.crossValidation + a.instability);
                    continue;
                }
                retained.add(z);
                results.add(a);
                if (SearchTrace.active()) SearchTrace.record("forecast", "ASSESSED", m.formula, STANDARD.score(a));
            }
        }
        return finish(results, metrics, seen, "RANK_LIMIT");
    }

    private static List<Assessment> finish(List<Assessment> results, List<Scores> metrics,
            boolean[] seen, String limit) {
        if (SearchTrace.active()) {
            for (int i = 0; i < seen.length; i++) {
                if (seen[i]) continue;
                var m = metrics.get(i);
                SearchTrace.record("forecast", Double.isFinite(m.validation) ? limit : "NONFINITE_VALIDATION",
                        m.formula, m.validation);
            }
        }
        return List.copyOf(results);
    }

    private static boolean near(double[] a, double[] b, double tolerance) {
        for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - b[i]) > tolerance) return false;
        return true;
    }

    /** Contiguous, interleaved and shuffled holdouts. No fit uses its own held rows. */
    static Assessment refit(int index, Scores m, double[] z, double[] y) {
        int n = y.length;
        if (n < 4) return new Assessment(index, m.validation, m.known, m.validation, 0, m.operations, 0);
        int[] group = new int[n];
        double squared = 0, change = 0;
        for (int repeat = 0; repeat < 3; repeat++) {
            for (int i = 0; i < n; i++) group[i] = repeat == 0 ? (int) (3L * i / n) : i % 3;
            if (repeat == 2) {
                var random = new java.util.Random(317L);
                for (int i = n - 1; i > 0; i--) {
                    int j = random.nextInt(i + 1);
                    int swap = group[i];
                    group[i] = group[j];
                    group[j] = swap;
                }
            }
            for (int fold = 0; fold < 3; fold++) {
                double mz = 0, my = 0, zz = 0, zy = 0;
                int count = 0;
                for (int i = 0; i < n; i++) if (group[i] != fold) {
                    double dz = z[i] - mz;
                    mz += dz / ++count;
                    my += (y[i] - my) / count;
                    zz += dz * (z[i] - mz);
                    zy += dz * (y[i] - my);
                }
                double slope = zz > 0 ? zy / zz : 0;
                for (int i = 0; i < n; i++) if (group[i] == fold) {
                    double fit = my + slope * (z[i] - mz);
                    squared += (fit - y[i]) * (fit - y[i]);
                    change += (fit - z[i]) * (fit - z[i]);
                }
            }
        }
        return new Assessment(index, m.validation, m.known, Math.sqrt(squared / (3.0 * n)),
                Math.sqrt(change / (3.0 * n)), m.operations, 9);
    }
}
