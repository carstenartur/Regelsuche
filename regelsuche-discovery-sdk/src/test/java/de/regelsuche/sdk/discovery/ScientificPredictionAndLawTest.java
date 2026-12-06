package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScientificPredictionAndLawTest {
    @Test void recommendsASettingForTheTwoNamedHypothesesOnly() {
        var prediction = new RankedEquation(new EquationModel("fit", "x0*x0", 3, p -> p[0] * p[0]), 0, 0, 0);
        var third = new RankedEquation(new EquationModel("outlier", "100", 1, p -> 100), 1, 1, 1);
        var simple = new RankedEquation(new EquationModel("line", "x0", 1, p -> p[0]), 0, 0, 0);
        var result = new EquationSearchResult(1, 48, 8, 8, List.of(prediction, third, simple),
                Optional.empty(), Optional.of(simple));
        double[][] feasible = {{1}, {3}};
        var pair = result.comparePredictionAndLaw(feasible, 0.1);
        assertEquals(prediction, pair.prediction().orElseThrow());
        assertEquals(simple, pair.law().orElseThrow());
        var experiment = pair.measurement().orElseThrow();
        assertEquals(1, experiment.candidateIndex());
        assertEquals(List.of(simple), experiment.compatibleWith(3));
        assertTrue(result.comparePredictionAndLaw(feasible, 3).measurement().isEmpty());
    }

    @Test void keepsTheSdkChoiceVisibleWhenNoMeasurementSeparatesTheModels() {
        double[][] inputs = new double[64][1];
        double[] targets = new double[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i][0] = i;
            targets[i] = 1 + i;
        }
        var result = RegelsucheDiscovery.discoverEquations(inputs, targets);
        var pair = result.comparePredictionAndLaw(new double[0][], 0);
        assertEquals(result.best(), pair.prediction());
        assertEquals(result.parsimonious(), pair.law());
        assertTrue(pair.measurement().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> result.comparePredictionAndLaw(new double[][] {{1, 2}}, 0));
        assertThrows(IllegalArgumentException.class, () -> result.comparePredictionAndLaw(inputs, Double.NaN));
    }
}
