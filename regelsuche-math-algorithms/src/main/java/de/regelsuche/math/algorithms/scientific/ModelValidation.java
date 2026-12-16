package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Scores fitted laws on unseen training folds and designs follow-up measurements by disagreement. */
final class ModelValidation {
    private static final double ERROR_FLOOR = 1e-15;
    private static final double MAX_PROBE_NMSE = 0.05;
    private static final int ANCHOR_COUNT = 8;
    private static final int[] PROBE_PERCENTILES = {10, 30, 50, 70, 90};

    static final Comparator<RankedEquation> ORDER = Comparator.comparingDouble(RankedEquation::selectionScore)
            .thenComparingInt(r -> r.model().complexity())
            .thenComparingDouble(r -> Math.max(r.interiorNmse(), r.edgeNmse()))
            .thenComparing(r -> r.model().expression());

    private ModelValidation() {}

    static List<RankedEquation> rank(List<EquationModel> candidates, double[][] x, double[] y,
                                      int[] interior, int[] edge) {
        return rank(candidates, x, y, interior, edge, () -> {});
    }

    static List<RankedEquation> rank(List<EquationModel> candidates, double[][] x, double[] y,
                                      int[] interior, int[] edge, Runnable prediction) {
        Target target = Target.of(y);
        Fold ordinary = new Fold(interior, y, target);
        Fold tail = new Fold(edge, y, target);
        var ranked = new ArrayList<RankedEquation>();
        for (EquationModel model : candidates) {
            FoldErrors interiorErrors = ordinary.score(model, x, y, prediction);
            FoldErrors edgeErrors = tail.score(model, x, y, prediction);
            double worst = Math.max(interiorErrors.nmse(), edgeErrors.nmse());
            double score = Math.max(ERROR_FLOOR, worst) * (1 + 0.01 * model.complexity());
            if (Double.isFinite(score)) {
                ranked.add(new RankedEquation(model, interiorErrors.nmse(), edgeErrors.nmse(), score,
                        interiorErrors.relativeTail(), edgeErrors.relativeTail()));
            }
        }
        ranked.sort(ORDER);
        return List.copyOf(ranked);
    }

    /**
     * Paired one-standard-error simplicity heuristic applied separately on the two validation folds.
     * The increase must also stay within the original winner's mean loss on each fold.
     * The estimate is across rows. Rows in a shared trajectory need not be statistically independent.
     */
    static Optional<RankedEquation> parsimonious(List<RankedEquation> ranked, double[][] x, double[] y,
                                                  int[] interior, int[] edge) {
        return parsimonious(ranked, x, y, interior, edge, EquationSearchDeadline.unlimited());
    }

    static Optional<RankedEquation> parsimonious(List<RankedEquation> ranked, double[][] x, double[] y,
            int[] interior, int[] edge, EquationSearchDeadline deadline) {
        if (ranked.isEmpty()) return Optional.empty();
        var winner = ranked.getFirst();
        Comparator<RankedEquation> simplicity = Comparator
                .comparingInt((RankedEquation r) -> r.model().complexity())
                .thenComparingInt(r -> {
                    int count = r.model().fittedParameterCount();
                    return count == -1 ? Integer.MAX_VALUE : count;
                });
        var best = winner;
        for (RankedEquation alternative : ranked) {
            if (deadline.stopRequested()) break;
            if (simplicity.compare(alternative, best) >= 0) continue;
            if (compare(alternative.model(), winner.model(), x, y, interior, deadline).allowsSimplification()
                    && compare(alternative.model(), winner.model(), x, y, edge, deadline).allowsSimplification()
                    && !deadline.stopRequested()) best = alternative;
        }
        return Optional.of(best);
    }

    static List<CoefficientComparison> compareCoefficients(List<RankedEquation> ranked,
            Map<EquationModel, EquationModel> unrestricted, double[][] x, double[] y, int[] interior, int[] edge) {
        return compareCoefficients(ranked, unrestricted, x, y, interior, edge, EquationSearchDeadline.unlimited());
    }

    static List<CoefficientComparison> compareCoefficients(List<RankedEquation> ranked,
            Map<EquationModel, EquationModel> unrestricted, double[][] x, double[] y, int[] interior, int[] edge,
            EquationSearchDeadline deadline) {
        if (unrestricted.isEmpty()) return List.of();
        var byIdentity = new IdentityHashMap<EquationModel, RankedEquation>();
        for (RankedEquation fit : ranked) byIdentity.put(fit.model(), fit);
        var comparisons = new ArrayList<CoefficientComparison>();
        for (RankedEquation fit : ranked) {
            if (deadline.stopRequested()) break;
            RankedEquation free = byIdentity.get(unrestricted.get(fit.model()));
            if (free != null) {
                var ordinary = compare(fit.model(), free.model(), x, y, interior, deadline);
                var tail = compare(fit.model(), free.model(), x, y, edge, deadline);
                if (deadline.stopRequested()) break;
                comparisons.add(new CoefficientComparison(free, fit, ordinary.withinOneError(), tail.withinOneError()));
            }
        }
        return List.copyOf(comparisons);
    }

    private record PairedLoss(boolean withinOneError, boolean allowsSimplification) {
        static final PairedLoss TIE = new PairedLoss(true, true);
        static final PairedLoss UNDEFINED = new PairedLoss(false, false);
    }

    private static PairedLoss compare(EquationModel candidate, EquationModel winner,
                                      double[][] x, double[] y, int[] rows, EquationSearchDeadline deadline) {
        if (rows.length == 0) throw new IllegalArgumentException("Empty validation fold");
        double[] a = new double[rows.length];
        double[] b = new double[rows.length];
        double magnitude = 0;
        for (int i = 0; i < rows.length; i++) {
            if (deadline.stopRequested()) return PairedLoss.UNDEFINED;
            int row = rows[i];
            a[i] = candidate.predict(x[row]);
            if (deadline.stopRequested()) return PairedLoss.UNDEFINED;
            b[i] = winner.predict(x[row]);
            if (!Double.isFinite(a[i]) || !Double.isFinite(b[i])) return PairedLoss.UNDEFINED;
            magnitude = Math.max(magnitude, Math.max(Math.abs(y[row]), Math.max(Math.abs(a[i]), Math.abs(b[i]))));
            // Suppress differences at representation precision before subtracting the measured value.
            if (Math.abs(a[i] - b[i]) <= 4 * Math.max(Math.ulp(a[i]), Math.ulp(b[i]))) a[i] = b[i];
        }
        if (magnitude == 0) return PairedLoss.TIE;
        double largestResidual = 0;
        for (int i = 0; i < rows.length; i++) {
            double target = y[rows[i]] / magnitude;
            a[i] = a[i] / magnitude - target;
            b[i] = b[i] / magnitude - target;
            largestResidual = Math.max(largestResidual, Math.max(Math.abs(a[i]), Math.abs(b[i])));
        }
        if (largestResidual == 0) return PairedLoss.TIE;
        // A common rescaling within the fold preserves mean difference / standard error.
        double meanDifference = 0;
        double sumSquares = 0;
        double lossScale = 0;
        double referenceLoss = 0;
        for (int i = 0; i < rows.length; i++) {
            double r = a[i] / largestResidual;
            double s = b[i] / largestResidual;
            double difference = (r - s) * (r + s);
            double delta = difference - meanDifference;
            meanDifference += delta / (i + 1);
            sumSquares += delta * (difference - meanDifference);
            lossScale += Math.max(r * r, s * s);
            referenceLoss += s * s;
        }
        double standardError = rows.length == 1 ? 0
                : Math.sqrt(Math.max(0, sumSquares) / rows.length / (rows.length - 1));
        double rounding = 8 * Math.ulp(lossScale / rows.length);
        boolean within = meanDifference <= standardError + rounding;
        // A single excess loss D gives both mean and paired standard error D/n,
        // however large D is. Bound the allowance by the winner's own mean loss,
        // an upper bound on the standard error of its nonnegative squared losses.
        boolean bounded = meanDifference <= referenceLoss / rows.length + rounding;
        return new PairedLoss(within, within && bounded);
    }

    /** Magnitudes, mean and variance on a common numerical scale before squaring residuals. */
    private record Target(double scale, double mean, double variance) {
        static Target of(double[] y) {
            double magnitude = 0;
            for (double value : y) magnitude = Math.max(magnitude, Math.abs(value));
            double scale = magnitude == 0 ? 1 : magnitude;
            double reference = y[0] / scale;
            double sum = 0;
            for (double value : y) sum += value / scale - reference;
            double mean = reference + sum / y.length;
            double variance = 0;
            for (double value : y) {
                double delta = value / scale - mean;
                variance += delta * delta;
            }
            return new Target(scale, mean, variance / y.length);
        }
    }

    private record FoldErrors(double nmse, double relativeTail) {
        static final FoldErrors UNDEFINED = new FoldErrors(Double.POSITIVE_INFINITY, Double.NaN);
    }

    private static final class Fold {
        private final int[] rows;
        private final double scale;
        private final double denominator;
        private final double[] relativeErrors;

        Fold(int[] rows, double[] y, Target target) {
            if (rows.length == 0) throw new IllegalArgumentException("Empty validation fold");
            this.rows = rows;
            this.relativeErrors = new double[rows.length];
            this.scale = target.scale();
            double reference = y[rows[0]] / scale;
            double sum = 0;
            for (int row : rows) sum += y[row] / scale - reference;
            double mean = reference + sum / rows.length;
            double total = 0;
            for (int row : rows) {
                double delta = y[row] / scale - mean;
                total += delta * delta;
            }
            // Fall back to the training variance on a constant fold and to the squared
            // output scale if the whole response is constant.
            double fallback = target.variance() == 0 ? 1 : target.variance();
            denominator = total == 0 ? rows.length * fallback : total;
        }

        FoldErrors score(EquationModel model, double[][] x, double[] y, Runnable counter) {
            double error = 0;
            for (int i = 0; i < rows.length; i++) {
                int row = rows[i];
                counter.run();
                double prediction = model.predict(x[row]);
                if (!Double.isFinite(prediction)) return FoldErrors.UNDEFINED;
                double residual = prediction / scale - y[row] / scale;
                error += residual * residual;
                relativeErrors[i] = relativeDiscrepancy(prediction, y[row]);
            }
            return new FoldErrors(error / denominator, relativeTail(relativeErrors));
        }
    }

    static double relativeDiscrepancy(double prediction, double target) {
        // Scale before subtraction to handle opposite signs near Double.MAX_VALUE.
        double magnitude = Math.max(Math.abs(prediction), Math.abs(target));
        return magnitude == 0 ? 0 : Math.abs(prediction / magnitude - target / magnitude);
    }

    static double relativeTail(double[] errors) {
        Arrays.sort(errors);
        int count = (int) Math.ceil(Math.sqrt(errors.length));
        double sum = 0;
        for (int i = errors.length - count; i < errors.length; i++) sum += errors[i];
        return sum / count;
    }

    static Optional<MeasurementProposal> propose(List<RankedEquation> ranked, double[][] x, double[] y) {
        return propose(ranked, x, y, x);
    }

    static Optional<MeasurementProposal> propose(List<RankedEquation> ranked, double[][] x, double[] y,
                                                double[][] allObservedInputs) {
        return propose(ranked, x, y, allObservedInputs, EquationSearchDeadline.unlimited());
    }

    static Optional<MeasurementProposal> propose(List<RankedEquation> ranked, double[][] x, double[] y,
                                                 double[][] allObservedInputs, EquationSearchDeadline deadline) {
        if (deadline.stopRequested()) return Optional.empty();
        if (ranked.size() < 2) return Optional.empty();
        RankedEquation first = ranked.getFirst();
        double bestError = Math.max(first.interiorNmse(), first.edgeNmse());
        double cutoff = Math.min(MAX_PROBE_NMSE, Math.max(1e-8, 4 * bestError));
        if (bestError > cutoff) return Optional.empty();
        List<RankedEquation> alternatives = ranked.stream().skip(1)
                .filter(r -> Math.max(r.interiorNmse(), r.edgeNmse()) <= cutoff)
                .filter(r -> !r.model().expression().equals(first.model().expression())).toList();
        if (alternatives.isEmpty()) return Optional.empty();

        var search = new ProbeSearch(first, alternatives, Target.of(y), deadline);
        for (int column = 0; column < x[0].length; column++) {
            if (deadline.stopRequested()) return Optional.empty();
            int feature = column;
            double[] marginal = Arrays.stream(x).mapToDouble(p -> p[feature]).sorted().toArray();
            if (marginal[0] == marginal[marginal.length - 1]) continue;
            for (int anchor = 0; anchor < Math.min(x.length, ANCHOR_COUNT); anchor++) {
                double[] observed = x[anchor * x.length / Math.min(x.length, ANCHOR_COUNT)];
                for (int percent : PROBE_PERCENTILES) {
                    if (deadline.stopRequested()) return Optional.empty();
                    double[] proposal = observed.clone();
                    int index = (marginal.length - 1) * percent / 100;
                    proposal[column] = marginal[index];
                    if (x[0].length == 1) {
                        // Interpolate for continuous scalar inputs. Reusing a
                        // marginal value here would repeat an existing measurement.
                        proposal[column] = marginal[index] * 0.5 + marginal[index + 1] * 0.5;
                    }
                    search.consider(proposal);
                }
            }
        }
        return search.bestUnobserved(allObservedInputs);
    }

    private static final class ProbeSearch {
        private final RankedEquation first;
        private final List<RankedEquation> alternatives;
        private final Target target;
        private final EquationSearchDeadline deadline;
        private final Map<Coordinates, Disagreement> candidates = new LinkedHashMap<>();

        ProbeSearch(RankedEquation first, List<RankedEquation> alternatives, Target target, EquationSearchDeadline deadline) {
            this.first = first;
            this.alternatives = alternatives;
            this.target = target;
            this.deadline = deadline;
        }

        Optional<MeasurementProposal> bestUnobserved(double[][] observed) {
            if (deadline.stopRequested()) return Optional.empty();
            if (candidates.isEmpty()) return Optional.empty();
            // One lookup per supplied row, including those outside the fit/validation sample.
            // Only the bounded set of prospective measurements is stored.
            for (double[] row : observed) {
                if (deadline.stopRequested()) return Optional.empty();
                candidates.remove(new Coordinates(row));
                if (candidates.isEmpty()) return Optional.empty();
            }
            return candidates.values().stream().max(Comparator.comparingDouble(Disagreement::merit))
                    .map(Disagreement::proposal);
        }

        void consider(double[] point) {
            if (deadline.stopRequested()) return;
            double firstPrediction = first.model().predict(point);
            if (!Double.isFinite(firstPrediction)) return;
            Coordinates key = new Coordinates(point);
            Disagreement previous = candidates.get(key);
            for (RankedEquation alternative : alternatives) {
                if (deadline.stopRequested()) return;
                double secondPrediction = alternative.model().predict(point);
                if (!Double.isFinite(secondPrediction)) continue;
                // Compare disagreement with both validation noise and target spread.
                // Scaling before subtraction also handles large opposing predictions.
                double magnitude = Math.max(target.scale(), Math.max(Math.abs(firstPrediction), Math.abs(secondPrediction)));
                double a = firstPrediction / magnitude;
                double b = secondPrediction / magnitude;
                double factor = target.scale() / magnitude;
                double deviation = Math.sqrt(target.variance()) * factor;
                double center = target.mean() * factor;
                double gap = Math.abs(a - b);
                double worstError = Math.max(Math.max(first.interiorNmse(), first.edgeNmse()),
                        Math.max(alternative.interiorNmse(), alternative.edgeNmse()));
                double noise = 3 * Math.sqrt(worstError) * deviation;
                if (gap <= Math.max(32 * Math.max(Math.ulp(a), Math.ulp(b)), noise)) continue;
                double spread = Math.max(deviation, Math.max(Math.abs(a - center), Math.abs(b - center)));
                double merit = gap / spread;
                if (merit <= 1e-8 || (previous != null && merit <= previous.merit())) continue;
                var proposal = new MeasurementProposal(Arrays.stream(point).boxed().toList(),
                        first.model().expression(), alternative.model().expression(), firstPrediction, secondPrediction);
                previous = new Disagreement(merit, proposal);
                candidates.put(key, previous);
            }
        }

    }

    private record Disagreement(double merit, MeasurementProposal proposal) {}

    private record Coordinates(double[] point) {
        @Override public boolean equals(Object object) {
            if (!(object instanceof Coordinates other) || point.length != other.point.length) return false;
            for (int i = 0; i < point.length; i++) {
                if (point[i] != other.point[i]) return false;
            }
            return true;
        }

        @Override public int hashCode() {
            int hash = 1;
            // Signed zeros designate the same physical coordinate.
            for (double value : point) hash = 31 * hash + Double.hashCode(value == 0 ? 0 : value);
            return hash;
        }
    }
}
