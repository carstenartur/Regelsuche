package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ScientificEquationDiscoveryTest {
    @Test
    void publicFacadeRecoversNovelProductAndKeepsHoldoutEvidence() {
        Random random = new Random(791);
        double[][] x = new double[160][3];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < x[i].length; j++) {
                x[i][j] = 0.2 + 4 * random.nextDouble();
            }
            y[i] = -7.25 * x[i][2] * Math.sqrt(x[i][0]) / x[i][1];
        }
        var result = RegelsucheDiscovery.discoverEquations(x, y);
        var best = result.best().orElseThrow();
        assertEquals(3, result.featureCount());
        assertEquals(x.length, result.fitRows() + result.interiorValidationRows() + result.edgeValidationRows());
        assertTrue(best.interiorNmse() < 1e-20);
        assertTrue(best.edgeNmse() < 1e-20);
        // Both the established power fitter and the selected representation must recover the law.
        var power = result.ranked().stream()
                .filter(candidate -> candidate.model().family().equals("power_product")).findFirst().orElseThrow();
        assertTrue(power.interiorNmse() < 1e-20 && power.edgeNmse() < 1e-20);
        for (double[] point : new double[][] {{9, 4, 2.5}, {0.04, 5.5, 1.2}, {2.3, 0.1, 12}}) {
            double expected = -7.25 * point[2] * Math.sqrt(point[0]) / point[1];
            assertEquals(expected, power.model().predict(point), 1e-10);
            assertEquals(expected, best.model().predict(point), 1e-10);
        }
    }

    @Test
    void coordinatesOfAProposedExperimentSeparateCompetingExplanations() {
        double[][] x = new double[120][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double u = 0.5 + i / 32.0;
            x[i][0] = u;
            x[i][1] = 0.75 + 2 * u;
            y[i] = 3 * u * u - 2 * u + 0.4;
        }
        var result = RegelsucheDiscovery.discoverEquations(x, y);
        var proposal = result.measurement().orElseThrow();
        assertNotEquals(0.75 + 2 * proposal.inputs().get(0), proposal.inputs().get(1), 1e-9);
        assertNotEquals(proposal.firstExpression(), proposal.secondExpression());
        assertTrue(Math.abs(proposal.firstPrediction() - proposal.secondPrediction()) > 0.1);
        assertEquals(proposal.firstPrediction(), result.best().orElseThrow().model().predict(
                proposal.inputs().stream().mapToDouble(Double::doubleValue).toArray()));
    }

    @Test
    void boundedSamplingValidatesEvenRowsOutsideTheFitAndIsRepeatable() {
        int n = 3 * ScientificEquationSearch.MAX_SAMPLED_ROWS;
        double[][] x = new double[n][1];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i][0] = i;
            y[i] = 2 * i + 1;
        }
        var one = RegelsucheDiscovery.discoverEquations(x, y);
        var two = RegelsucheDiscovery.discoverEquations(x, y);
        assertEquals(ScientificEquationSearch.MAX_SAMPLED_ROWS,
                one.fitRows() + one.interiorValidationRows() + one.edgeValidationRows());
        assertEquals(one.best().orElseThrow().model().expression(), two.best().orElseThrow().model().expression());
        x[n - 1][0] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquations(x, y));
    }

    @Test
    void retainsRareValidationSeriesWhenTheNumericalBudgetSubsamples() {
        double[][] x = new double[9_000][1];
        double[] y = new double[x.length];
        long[] groups = new long[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i;
            y[i] = i;
        }
        groups[x.length - 2] = -7;
        groups[x.length - 1] = Long.MAX_VALUE;
        var result = RegelsucheDiscovery.discoverEquations(x, y, groups);
        assertTrue(result.best().isPresent());
        assertEquals(1, result.interiorValidationRows());
        assertEquals(1, result.edgeValidationRows());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquations(x, y, new long[0]));
    }

    @Test
    void rejectsRaggedOrInsufficientMeasurements() {
        assertThrows(IllegalArgumentException.class,
                () -> RegelsucheDiscovery.discoverEquations(new double[3][1], new double[3]));
        double[][] ragged = new double[15][1];
        ragged[12] = new double[2];
        assertThrows(IllegalArgumentException.class,
                () -> RegelsucheDiscovery.discoverEquations(ragged, new double[15]));
    }
}
