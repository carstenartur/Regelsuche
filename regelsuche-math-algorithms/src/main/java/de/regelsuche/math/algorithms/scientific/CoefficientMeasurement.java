package de.regelsuche.math.algorithms.scientific;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;

/**
 * A proposed measurement with two frozen predictions and a bounded-error comparison on the response scale.
 * Inputs, predictions and the bound are in the caller's units. Compatibility concerns these predictions
 * at this point; the choice does not assign probabilities to equations or update any model coefficients.
 */
public record CoefficientMeasurement(CoefficientComparison comparison, int candidateIndex, List<Double> inputs,
                                     double unrestrictedPrediction, double restrictedPrediction, double absoluteError) {
    public CoefficientMeasurement {
        Objects.requireNonNull(comparison, "comparison");
        inputs = List.copyOf(inputs);
        if (candidateIndex < 0 || inputs.isEmpty() || inputs.stream().anyMatch(v -> !Double.isFinite(v))) {
            throw new IllegalArgumentException("a nonnegative candidate index and finite coordinates are required");
        }
        checkError(absoluteError);
        if (Separation.at(unrestrictedPrediction, restrictedPrediction, absoluteError) == null) {
            throw new IllegalArgumentException("the model predictions must resolve two disjoint error intervals");
        }
    }

    /** Compatibility of a reading with the closed error intervals around both predictions. */
    public enum Agreement {
        RESTRICTED_ONLY, UNRESTRICTED_ONLY, BOTH, NEITHER
    }

    /** Classifies the reading using the same absolute bound as the design. */
    public Agreement assess(double observed) {
        return assess(observed, absoluteError);
    }

    /** Classifies the reading using its actual error bound, which may differ from the planned bound. */
    public Agreement assess(double observed, double actualAbsoluteError) {
        return assess(unrestrictedPrediction, restrictedPrediction, observed, actualAbsoluteError);
    }

    /** Compares a reading with any two finite predictions, including at a less discriminating control point. */
    public static Agreement assess(double unrestricted, double restricted, double observed, double absoluteError) {
        checkError(absoluteError);
        if (!Double.isFinite(unrestricted) || !Double.isFinite(restricted) || !Double.isFinite(observed)) {
            throw new IllegalArgumentException("both predictions and the reading must be finite");
        }
        boolean free = compatible(unrestricted, observed, absoluteError);
        boolean linked = compatible(restricted, observed, absoluteError);
        if (free) return linked ? Agreement.BOTH : Agreement.UNRESTRICTED_ONLY;
        return linked ? Agreement.RESTRICTED_ONLY : Agreement.NEITHER;
    }

    private static boolean compatible(double prediction, double observed, double bound) {
        double difference = Math.abs(prediction - observed);
        if (difference != bound) return difference < bound;
        // A rounded subtraction can land exactly on the boundary from either side.
        return exactGap(prediction, observed).compareTo(new BigDecimal(bound)) <= 0;
    }

    static Optional<CoefficientMeasurement> choose(CoefficientComparison pair, double[][] points,
                                                   IntToDoubleFunction errorAt) {
        Objects.requireNonNull(points, "feasibleInputs");
        if (points.length == 0) return Optional.empty();
        if (points[0] == null || points[0].length == 0) {
            throw new IllegalArgumentException("feasible points must have at least one feature");
        }
        int features = points[0].length;
        int bestIndex = -1;
        Separation best = null;
        for (int i = 0; i < points.length; i++) {
            double[] point = points[i];
            if (point == null || point.length != features || !Arrays.stream(point).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("inconsistent or nonfinite feasible point at row " + i);
            }
            double error = errorAt.applyAsDouble(i);
            checkError(error);
            double free = pair.unrestricted().model().predict(point);
            double linked = pair.restricted().model().predict(point);
            Separation separation = Separation.at(free, linked, error);
            if (separation != null && (best == null || separation.exceeds(best))) {
                bestIndex = i;
                best = separation;
            }
        }
        if (best == null) return Optional.empty();
        return Optional.of(new CoefficientMeasurement(pair, bestIndex, Arrays.stream(points[bestIndex]).boxed().toList(),
                best.free, best.linked, best.error));
    }

    static void checkError(double error) {
        if (!Double.isFinite(error) || error < 0) {
            throw new IllegalArgumentException("absolute error must be finite and nonnegative");
        }
    }

    /** Outward-rounded bounds on |free-linked| - 2*error; exact arithmetic settles ambiguous comparisons. */
    private record Separation(double free, double linked, double error, double lower, double upper) {
        static Separation at(double free, double linked, double error) {
            if (!Double.isFinite(free) || !Double.isFinite(linked)) return null;
            double gap = Math.abs(free - linked);
            if (gap <= 32 * Math.max(Math.ulp(free), Math.ulp(linked))) return null;
            double twiceError = 2 * error;
            if (gap < twiceError) return null;
            // Doubling a finite bound is exact unless it overflows. With opposing large
            // predictions both gap and twiceError can overflow, requiring exact arithmetic.
            double lower = Math.nextDown(Math.nextDown(gap) - twiceError);
            double upper = Math.nextUp(Math.nextUp(gap) - twiceError);
            var separation = new Separation(free, linked, error, lower, upper);
            if (lower > 0 || separation.exact().signum() > 0) return separation;
            return null;
        }

        boolean exceeds(Separation previous) {
            if (lower > previous.upper) return true;
            if (upper <= previous.lower) return false;
            return exact().compareTo(previous.exact()) > 0;
        }

        BigDecimal exact() {
            return exactGap(free, linked).subtract(new BigDecimal(error).multiply(BigDecimal.TWO));
        }
    }

    private static BigDecimal exactGap(double first, double second) {
        return new BigDecimal(first).subtract(new BigDecimal(second)).abs();
    }
}
