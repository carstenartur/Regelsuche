package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ScientificDiscriminationTest {
    @Test
    void feasibleInterventionSeparatesTwoLawsWithIdenticalTrainingSeries() {
        var fit = coincidentSensors();
        double[][] feasible = {{1, 1}, {1, 2}, {2, 1}};
        var point = fit.designMeasurement(feasible, 0.02, 1e-10, 2).orElseThrow();
        assertEquals(1, point.candidateIndex());
        assertEquals(1, point.worstCaseRemaining());
        assertEquals(2, point.predictions().size());
        // Both causal worlds yield the same training data. One reading distinguishes them.
        for (int sensor = 0; sensor < 2; sensor++) {
            var survivors = point.compatibleWith(feasible[point.candidateIndex()][sensor]);
            assertEquals(1, survivors.size());
            assertEquals(new double[]{4, 9}[sensor], survivors.getFirst().model().predict(new double[]{4, 9}), 1e-10);
        }
        assertEquals(2, point.compatibleWith(1.5, 0.51).size());
        assertTrue(point.compatibleWith(12).isEmpty());
        assertTrue(fit.designMeasurement(new double[][]{{1, 1}}, .02, 1e-10, 2).isEmpty());
        assertTrue(fit.designMeasurement(feasible, 2.0, 1e-10, 2).isEmpty());
        assertEquals(2, fit.designMeasurement(feasible, new double[]{.02, 1.0, .02}, 1e-10, 2)
                .orElseThrow().candidateIndex());
    }

    @Test
    void freshConditionsSelectTheCorrectLawBeforeAnIndependentConfirmation() {
        var fit = coincidentSensors();
        double[][] later = {{1, 2}, {2, 1}, {3, 2}, {2, 3}};
        long[] conditions = {43, 43, -12, -12};
        for (int sensor = 0; sensor < 2; sensor++) {
            int coordinate = sensor;
            double[] observed = Arrays.stream(later).mapToDouble(v -> v[coordinate]).toArray();
            var choice = fit.validateOnBlocks(later, observed, conditions).getFirst();
            assertEquals(2, choice.blocks().size());
            assertEquals(43, choice.blocks().getFirst().blockId());
            assertTrue(choice.worstRelativeTailError() < 1e-12);
            assertEquals(new double[]{4, 9}[sensor], choice.equation().model().predict(new double[]{4, 9}), 1e-10);
        }
    }

    private static EquationSearchResult coincidentSensors() {
        int n = 120;
        double[][] points = new double[n][2];
        double[] targets = new double[n];
        long[] ids = IntStream.range(0, n).mapToLong(i -> i / 40).toArray();
        for (int i = 0; i < n; i++) {
            double position = (i % 40 + 1) / 16.0;
            points[i] = new double[]{position, position};
            targets[i] = position;
        }
        return RegelsucheDiscovery.discoverEquations(points, targets, ids);
    }
}
