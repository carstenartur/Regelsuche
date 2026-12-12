package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class OuterFunctionUnderflowTest {
    @Test
    void positiveExponentialPredictionRetainsRoundedZeroAndSubnormalValues() {
        EquationModel model = exponentialModel(false);
        assertEquals(0.0, model.predict(new double[]{-1000.0}));
        double subnormal = model.predict(new double[]{-720.0});
        assertTrue(subnormal > 0.0 && subnormal < Double.MIN_NORMAL);
        assertTrue(Double.isNaN(model.predict(new double[]{1000.0})), "overflow remains invalid");
        assertTrue(Double.isNaN(model.predict(new double[]{Double.NEGATIVE_INFINITY})),
                "an invalid inner prediction must not become a finite outer prediction");
    }

    @Test
    void negativeExponentialPredictionRetainsTheSignOfRoundedZero() {
        EquationModel model = exponentialModel(true);
        assertEquals(Double.doubleToRawLongBits(-0.0),
                Double.doubleToRawLongBits(model.predict(new double[]{-1000.0})));
        double subnormal = model.predict(new double[]{-720.0});
        assertTrue(subnormal < 0.0 && subnormal > -Double.MIN_NORMAL);
        assertTrue(Double.isNaN(model.predict(new double[]{1000.0})), "overflow remains invalid");
    }

    @Test
    void logarithmInverseStillRejectsAnUnderflowedTrainingResponse() {
        double[][] x = trainingInputs();
        double[] y = Arrays.stream(x).mapToDouble(row -> -1000.0 + row[0]).toArray();
        var candidates = OuterFunctionSearch.fit(x, y, new EquationSearchOptions.ForwardSearch(1, 1e-12));
        assertTrue(candidates.stream().noneMatch(model -> model.family().equals("log_forward")));
    }

    private static EquationModel exponentialModel(boolean negative) {
        double[][] x = trainingInputs();
        double[] y = Arrays.stream(x).mapToDouble(row -> (negative ? -1.0 : 1.0) * Math.exp(row[0])).toArray();
        String family = negative ? "negative_exp_forward" : "exp_forward";
        EquationModel model = OuterFunctionSearch.fit(x, y, new EquationSearchOptions.ForwardSearch(1, 1e-12))
                .stream().filter(candidate -> candidate.family().equals(family)).findFirst().orElseThrow();
        for (int i = 0; i < x.length; i++) assertEquals(y[i], model.predict(x[i]), 1e-12);
        return model;
    }

    private static double[][] trainingInputs() {
        double[][] x = new double[25][1];
        for (int i = 0; i < x.length; i++) x[i][0] = -2.0 + i / 6.0;
        return x;
    }
}
