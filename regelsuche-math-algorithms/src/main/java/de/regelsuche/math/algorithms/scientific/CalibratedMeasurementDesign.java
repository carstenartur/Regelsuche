package de.regelsuche.math.algorithms.scientific;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Candidate-specific residual radii prepared once for one fitted result. No parameters are refitted.
 * The eligible predictor identities, validation filters, rank and limit match ordinary measurement
 * design. Caller-supplied evaluators must remain unchanged while designing; completed forecasts store
 * their numeric predictions and radii and never reevaluate a model when assessing a reading.
 */
public final class CalibratedMeasurementDesign {
    public enum Status { AVAILABLE, UNDEFINED_PREDICTION, RESIDUAL_OVERFLOW }

    /** Unavailable residuals retain their candidate and use positive infinity, never a zero radius. */
    public record Residual(RankedEquation equation, double absoluteResidual, Status status) {}

    private final int featureCount;
    private final List<Residual> residuals;

    CalibratedMeasurementDesign(EquationSearchResult result, ResidualCalibration calibration,
                               double maxValidationNmse, int maxCandidates) {
        Objects.requireNonNull(calibration, "calibration");
        featureCount = result.featureCount();
        if (calibration.featureCount() != featureCount) {
            throw new IllegalArgumentException("calibration dimension differs from fitted data");
        }
        var eligible = DiscriminatingMeasurement.eligiblePredictors(result, maxValidationNmse, maxCandidates);
        double[][] inputs = calibration.inputs();
        double[] targets = calibration.targets();
        var prepared = new ArrayList<Residual>(eligible.size());
        for (var equation : eligible) prepared.add(residual(equation, inputs, targets));
        residuals = List.copyOf(prepared);
    }

    /** Maximum absolute calibration residuals, in original eligible training rank order. */
    public List<Residual> residuals() { return residuals; }

    /**
     * Adds each stored residual to the supplied future measurement uncertainty, rounding upward.
     * This conservative sum can count calibration noise twice. An undefined or overflowing residual
     * in any eligible rival prevents a separating design; an overflowing sum prevents that offer.
     */
    public Optional<DiscriminatingMeasurement> designMeasurement(double[][] feasibleInputs, double absoluteError) {
        CoefficientMeasurement.checkError(absoluteError);
        return DiscriminatingMeasurement.chooseCalibrated(featureCount, residuals, feasibleInputs, ignored -> absoluteError);
    }

    /** The future measurement uncertainty may differ at each offered setting. */
    public Optional<DiscriminatingMeasurement> designMeasurement(double[][] feasibleInputs, double[] absoluteErrors) {
        Objects.requireNonNull(feasibleInputs, "feasibleInputs");
        Objects.requireNonNull(absoluteErrors, "absoluteErrors");
        if (feasibleInputs.length != absoluteErrors.length) {
            throw new IllegalArgumentException("one absolute error bound is required per feasible point");
        }
        return DiscriminatingMeasurement.chooseCalibrated(featureCount, residuals, feasibleInputs, i -> absoluteErrors[i]);
    }

    private static Residual residual(RankedEquation equation, double[][] inputs, double[] targets) {
        var maximum = BigDecimal.ZERO;
        for (int i = 0; i < inputs.length; i++) {
            double prediction;
            try {
                prediction = equation.model().predict(inputs[i].clone());
            } catch (RuntimeException exception) {
                return new Residual(equation, Double.POSITIVE_INFINITY, Status.UNDEFINED_PREDICTION);
            }
            if (!Double.isFinite(prediction)) {
                return new Residual(equation, Double.POSITIVE_INFINITY, Status.UNDEFINED_PREDICTION);
            }
            var difference = new BigDecimal(prediction).subtract(new BigDecimal(targets[i])).abs();
            maximum = maximum.max(difference);
        }
        double radius = roundUp(maximum);
        return new Residual(equation, radius, Double.isFinite(radius) ? Status.AVAILABLE : Status.RESIDUAL_OVERFLOW);
    }

    static double addRadii(double first, double second) {
        return roundUp(new BigDecimal(first).add(new BigDecimal(second)));
    }

    private static double roundUp(BigDecimal nonnegative) {
        double rounded = nonnegative.doubleValue();
        return Double.isFinite(rounded) && new BigDecimal(rounded).compareTo(nonnegative) < 0
                ? Math.nextUp(rounded) : rounded;
    }
}
