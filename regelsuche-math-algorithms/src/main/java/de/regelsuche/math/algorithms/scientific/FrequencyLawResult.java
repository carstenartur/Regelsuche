package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/**
 * Selected angular frequency in radians per time-column unit, with errors against the median
 * of independently resolved run frequencies at each held-out control setting. The baseline
 * always predicts the mean fitted-condition frequency. Neither holdout contributes parameters.
 */
public record FrequencyLawResult(EquationModel model, int timeColumn, int fittedConditions,
        int interiorConditions, int edgeConditions, double interiorRmse, double edgeRmse,
        double interiorBaselineRmse, double edgeBaselineRmse) {
    public FrequencyLawResult {
        Objects.requireNonNull(model, "model");
        if (timeColumn < 0 || fittedConditions < 1 || interiorConditions < 1 || edgeConditions < 1) {
            throw new IllegalArgumentException("missing coordinate or conditions");
        }
        for (double error : new double[]{interiorRmse, edgeRmse, interiorBaselineRmse, edgeBaselineRmse}) {
            if (!(error >= 0) || !Double.isFinite(error)) throw new IllegalArgumentException("invalid RMSE");
        }
    }
}
