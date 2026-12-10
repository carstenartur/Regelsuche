package de.regelsuche.sdk.discovery;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RecursiveFormulaDiscoveryTest {
    @Test void publicProvidersUseSharedFittingAndOrdinaryHoldouts() {
        var random = new Random(733);
        var x = new double[96][3];
        var y = new double[96];
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < 3; j++) x[i][j] = 2 * random.nextDouble() - 1;
            y[i] = 2.3 + 1.4 * Math.sin(1.7 * x[i][0] + 0.8 * x[i][1] * x[i][2]);
        }
        EquationCandidateProvider provider = new EquationCandidateProvider() {
            @Override public String id() { return "joint_constants"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                assertTrue(context.observationCount() < x.length);
                return List.of(literal(1).multiply(input(0)).add(literal(1).multiply(input(1)).multiply(input(2))).sin());
            }
        };
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateBudget.standard());
        var model = result.ranked().stream().filter(r -> r.model().family().equals("provider_joint_constants"))
                .findFirst().orElseThrow();
        assertTrue(model.interiorNmse() < 1e-18);
        assertTrue(model.edgeNmse() < 1e-18);
        double[] point = {1.6, -1.7, 0.9};
        assertEquals(2.3 + 1.4 * Math.sin(1.7 * point[0] + 0.8 * point[1] * point[2]), model.model().predict(point), 1e-8);
    }

    @Test void recursiveOptionIsAvailableThroughTheExistingPublicEntryPoint() {
        var x = new double[48][1];
        var y = new double[48];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = -1 + i / 24.0;
            y[i] = Math.exp(Math.sin(x[i][0]));
        }
        var budget = new EquationCandidateBudget(96, 45, 10, 10, 8, 500_000, 8, 3, 883);
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y,
                EquationSearchOptions.standard().withRecursiveFormulaSearch(budget));
        assertTrue(result.diagnostics().stages().stream().anyMatch(stage -> stage.generator().equals("recursive_formula")));
        assertTrue(result.ranked().stream().anyMatch(r -> r.model().family().equals("recursive_formula")));
        assertTrue(result.diagnostics().stages().stream().mapToLong(stage -> stage.evaluations()).sum() <= budget.maxEvaluations());
    }
}
