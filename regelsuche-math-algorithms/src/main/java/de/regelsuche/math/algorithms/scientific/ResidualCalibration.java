package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable observations withheld from fitting, used to estimate model discrepancy in target units.
 * The caller must keep these observations out of initial training and subsequent paid observations;
 * numerical arrays cannot establish their provenance. Repeated adaptive use is empirical calibration,
 * not a confidence or conformal-coverage guarantee. Calibration noise can also enter the residual.
 */
public record ResidualCalibration(double[][] inputs, double[] targets) {
    public ResidualCalibration {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(targets, "targets");
        if (inputs.length == 0 || inputs.length != targets.length || inputs[0] == null || inputs[0].length == 0) {
            throw new IllegalArgumentException("nonempty calibration rows and matching targets are required");
        }
        int features = inputs[0].length;
        for (int i = 0; i < inputs.length; i++) {
            if (inputs[i] == null || inputs[i].length != features || !Double.isFinite(targets[i])
                    || !Arrays.stream(inputs[i]).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("calibration rows must be finite and rectangular");
            }
        }
        inputs = copy(inputs);
        targets = targets.clone();
    }

    @Override public double[][] inputs() { return copy(inputs); }
    @Override public double[] targets() { return targets.clone(); }
    public int featureCount() { return inputs[0].length; }
    public int rowCount() { return targets.length; }

    private static double[][] copy(double[][] values) {
        return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new);
    }
}
