package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class AdaptiveEquationDiscoveryTest {
    @Test
    void sdkExposesCoupledLawsAndTheirSearchEvidence() {
        var inputs = observations(72139, 224, 1.1);
        var targets = Arrays.stream(inputs).mapToDouble(AdaptiveEquationDiscoveryTest::law).toArray();
        var options = EquationSearchOptions.standard()
                .withAdaptiveSearch(new EquationSearchBudget(20_000, 256, 192, 3))
                .withStableFormulaCandidates();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, targets, options);
        var external = observations(19173, 96, 1.5);
        assertTrue(result.ranked().stream()
                .filter(r -> r.model().family().equals("multi_coordinate"))
                .anyMatch(r -> Arrays.stream(external).allMatch(row ->
                        Double.isFinite(r.model().predict(row))
                                && Math.abs(r.model().predict(row) - law(row)) < 1e-8)),
                "A caller receives executable coupled laws through the existing SDK entry point");
        assertTrue(result.diagnostics().stages().stream()
                .anyMatch(stage -> stage.generator().equals("multi_coordinate") && stage.accepted() > 0));
    }

    private static double law(double[] row) {
        double a = Math.sin(row[0] + row[1]);
        double b = Math.cos(row[1] / row[2]);
        return .31 + 1.27 * a - .61 * b + .83 * a * b + .37 * a * a - .23 * b * b;
    }

    private static double[][] observations(long seed, int count, double radius) {
        var random = new SplittableRandom(seed);
        var result = new double[count][3];
        for (var row : result) {
            row[0] = random.nextDouble(-radius, radius);
            row[1] = random.nextDouble(-radius, radius);
            row[2] = random.nextDouble(.7, 1.9);
        }
        return result;
    }
}
