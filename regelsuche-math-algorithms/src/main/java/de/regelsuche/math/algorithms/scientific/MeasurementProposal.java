package de.regelsuche.math.algorithms.scientific;

import java.util.List;

/** Two model predictions at an unobserved combination of measured feature values. */
public record MeasurementProposal(List<Double> inputs, String firstExpression, String secondExpression,
                                  double firstPrediction, double secondPrediction) {
    public MeasurementProposal {
        inputs = List.copyOf(inputs);
    }
}
