package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ProjectedCoordinateLawsTest {
    @Test
    void separatesTwoInteractionsFromAMultiTermBackgroundWithoutReplacingEarlierModels() {
        var random = new SplittableRandom(377);
        var x = new double[160][3];
        for (var row : x) Arrays.setAll(row, i -> random.nextDouble(.25, 2.8));
        double[] y = Arrays.stream(x).mapToDouble(ProjectedCoordinateLawsTest::law).toArray();
        var options = EquationSearchOptions.standard().withExpandedCoordinateLaws();
        var original = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var extended = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options.withProjectedCoordinateLaws());
        assertEquals(original.ranked().stream().map(r -> r.model().expression()).toList(),
                extended.ranked().stream().filter(r -> !r.model().family().equals("projected_coordinate"))
                        .map(r -> r.model().expression()).toList());
        var choice = extended.parsimonious().orElseThrow().model();
        assertEquals("projected_coordinate", choice.family());
        var formula = choice.formula().orElseThrow();
        for (int i = 0; i < 32; i++) {
            double[] probe = {random.nextDouble(3, 6), random.nextDouble(.05, .2), random.nextDouble(3, 6)};
            assertEquals(law(probe), formula.applyAsDouble(probe), 1e-9);
        }
    }

    private static double law(double[] row) {
        return .6 * row[0] * Math.sin(row[1]) + Math.log(row[2]) / row[0]
                - .75 * Math.sqrt(row[1]) + 1.12 * row[2] + .41;
    }
}
