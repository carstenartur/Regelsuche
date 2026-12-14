package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;
import java.util.function.ToDoubleFunction;

/**
 * An experiment chosen from attainable settings. Forecasts are frozen before observing the response.
 * The design minimizes the largest number of hypotheses compatible with a single bounded-error
 * reading; ties prefer more distinguishable pairs, then the largest separation margin, then input order.
 * The guarantee is conditional on the absolute bound and the candidate list, not a probability.
 */
public final class DiscriminatingMeasurement {
    /** An equation and its predicted response at the chosen setting. */
    public record Prediction(RankedEquation equation, double value) {}

    private final int candidateIndex;
    private final List<Double> inputs;
    private final double absoluteError;
    private final List<Prediction> predictions;
    private final int worstCaseRemaining;

    private DiscriminatingMeasurement(int index, double[] point, double error, List<Prediction> predictions,
                                      int worstCaseRemaining) {
        candidateIndex = index;
        inputs = Arrays.stream(point).boxed().toList();
        absoluteError = error;
        this.predictions = List.copyOf(predictions);
        this.worstCaseRemaining = worstCaseRemaining;
    }

    public int candidateIndex() { return candidateIndex; }
    public List<Double> inputs() { return inputs; }
    public double absoluteError() { return absoluteError; }
    public List<Prediction> predictions() { return predictions; }
    public int worstCaseRemaining() { return worstCaseRemaining; }

    /** Returns the compatible hypotheses in their original training order; an empty list is possible. */
    public List<RankedEquation> compatibleWith(double observed) {
        return compatibleWith(observed, absoluteError);
    }

    public List<RankedEquation> compatibleWith(double observed, double actualAbsoluteError) {
        CoefficientMeasurement.checkError(actualAbsoluteError);
        if (!Double.isFinite(observed)) throw new IllegalArgumentException("the observed response must be finite");
        return predictions.stream().filter(p -> CoefficientMeasurement.compatible(p.value(), observed, actualAbsoluteError))
                .map(Prediction::equation).toList();
    }

    static Optional<DiscriminatingMeasurement> choose(EquationSearchResult result, double[][] points,
            IntToDoubleFunction bound, double maxNmse, int maxCandidates) {
        Objects.requireNonNull(points, "feasibleInputs");
        if (!Double.isFinite(maxNmse) || maxNmse < 0 || maxCandidates < 2) {
            throw new IllegalArgumentException("a finite nonnegative NMSE limit and at least two candidates are required");
        }
        return choose(result.featureCount(), eligiblePredictors(result, maxNmse, maxCandidates), points, bound);
    }

    /** Display labels do not establish predictor identity; native trees retain guards, ordering and literal bits. */
    private static List<RankedEquation> eligiblePredictors(EquationSearchResult result, double maxNmse, int maxCandidates) {
        var nativeTrees = new HashSet<Expr>();
        var opaquePredictors = Collections.newSetFromMap(new IdentityHashMap<ToDoubleFunction<double[]>, Boolean>());
        var eligible = new ArrayList<RankedEquation>();
        for (var candidate : result.ranked()) {
            if (!(candidate.interiorNmse() <= maxNmse && candidate.edgeNmse() <= maxNmse)) continue;
            var model = candidate.model();
            var nativeProgram = model.nativeProgram();
            boolean distinct = nativeProgram.isPresent()
                    ? nativeTrees.add(nativeProgram.orElseThrow().tree()) : opaquePredictors.add(model.evaluator());
            if (!distinct) continue;
            eligible.add(candidate);
            if (eligible.size() == maxCandidates) break;
        }
        return eligible;
    }

    static Optional<DiscriminatingMeasurement> choose(int featureCount, List<RankedEquation> eligible,
            double[][] points, IntToDoubleFunction bound) {
        Objects.requireNonNull(points, "feasibleInputs");
        DiscriminatingMeasurement best = null;
        Score bestScore = null;
        for (int i = 0; i < points.length; i++) {
            double[] point = points[i];
            if (point == null || point.length != featureCount || !Arrays.stream(point).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("invalid feasible coordinates at index " + i);
            }
            double error = bound.applyAsDouble(i);
            CoefficientMeasurement.checkError(error);
            if (eligible.size() < 2) continue;
            var predictions = new ArrayList<Prediction>(eligible.size());
            for (var equation : eligible) {
                double value = equation.model().predict(point);
                if (!Double.isFinite(value)) break;
                predictions.add(new Prediction(equation, value));
            }
            // A domain error cannot count as ruling out a competing explanation.
            if (predictions.size() != eligible.size()) continue;
            Score score = Score.of(predictions, error);
            if (score != null && score.betterThan(bestScore)) {
                best = new DiscriminatingMeasurement(i, point, error, predictions, score.remaining());
                bestScore = score;
            }
        }
        return Optional.ofNullable(best);
    }

    private record Score(int remaining, long distinguishablePairs, CoefficientMeasurement.Separation separation) {
        static Score of(List<Prediction> predictions, double error) {
            double[] values = predictions.stream().mapToDouble(Prediction::value).sorted().toArray();
            var widest = CoefficientMeasurement.Separation.at(values[0], values[values.length - 1], error);
            if (widest == null) return null;
            int worst = 0, left = 0;
            long pairs = 0;
            // The largest mutually overlapping group consists of consecutive sorted predictions.
            for (int right = 0; right < values.length; right++) {
                while (CoefficientMeasurement.Separation.at(values[left], values[right], error) != null) left++;
                pairs += left;
                worst = Math.max(worst, right - left + 1);
            }
            return new Score(worst, pairs, widest);
        }

        boolean betterThan(Score old) {
            if (old == null || remaining != old.remaining) return old == null || remaining < old.remaining;
            if (distinguishablePairs != old.distinguishablePairs) return distinguishablePairs > old.distinguishablePairs;
            return separation.exceeds(old.separation);
        }
    }
}
