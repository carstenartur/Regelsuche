package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SymbolicCoefficientSelectionTest {
    @Test
    void optionalRecoveryRetainsTheOriginalSearchAndQualifiesNewCandidateVariants() {
        double[][] x = new double[128][2];
        double[] y = new double[x.length];
        var random = new Random(721);
        for (int i = 0; i < x.length; i++) {
            x[i][0] = 2 * random.nextDouble() - 1;
            x[i][1] = 2 * random.nextDouble() - 1;
            y[i] = 3 * x[i][0] + (2.0 / 3) * x[i][1] - 0.8;
        }
        var standard = EquationSearchOptions.standard().withJointCoordinatePairs().withSharedSubexpressions();
        var baseline = ScientificEquationSearch.discoverWithOptions(x, y, standard);
        var extended = ScientificEquationSearch.discoverWithOptions(x, y, standard.withSymbolicCoefficientRecovery());
        assertFalse(standard.structures().contains(EquationSearchOptions.Structure.SYMBOLIC_COEFFICIENT_RECOVERY));
        var expressions = extended.ranked().stream().map(r -> r.model().expression()).toList();
        assertTrue(expressions.containsAll(baseline.ranked().stream().map(r -> r.model().expression()).toList()));
        assertTrue(extended.ranked().stream().anyMatch(r -> r.model().family().startsWith("symbolic_coefficients_")));
        var choice = extended.parsimonious().orElseThrow().model();
        for (int i = 0; i < 80; i++) {
            double[] row = {4 * random.nextDouble() - 2, 4 * random.nextDouble() - 2};
            double expected = 3 * row[0] + (2.0 / 3) * row[1] - 0.8;
            assertTrue(Math.abs(choice.predict(row) - expected) < 1e-10);
        }
    }
}
