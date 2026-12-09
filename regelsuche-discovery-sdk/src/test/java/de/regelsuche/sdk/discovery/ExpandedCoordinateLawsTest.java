package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ExpandedCoordinateLawsTest {
    @Test
    void pairsTwoLateTermsWithoutLosingAnEarlierValidatedFormula() {
        var random = new SplittableRandom(811);
        var x = new double[128][3];
        for (var row : x) {
            Arrays.setAll(row, i -> random.nextDouble(.4, 2));
        }
        var y = Arrays.stream(x).mapToDouble(ExpandedCoordinateLawsTest::mixed).toArray();
        var baseline = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses();
        var previous = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, baseline);
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, baseline.withExpandedCoordinateLaws());
        assertEquals(previous.ranked().stream().map(ExpandedCoordinateLawsTest::signature).toList(),
                result.ranked().stream().filter(r -> !r.model().family().endsWith("expanded_coordinate"))
                        .map(ExpandedCoordinateLawsTest::signature).toList());
        var chosen = result.parsimonious().orElseThrow().model();
        assertTrue(chosen.family().endsWith("expanded_coordinate"), chosen::expression);
        assertTrue(chosen.formula().isPresent());
        for (int i = 0; i < 32; i++) {
            double[] probe = {random.nextDouble(2, 4), random.nextDouble(.1, .4), random.nextDouble(2, 4)};
            assertEquals(mixed(probe), chosen.predict(probe), 1e-10);
        }
    }

    @Test
    void earlierRoundedModelCannotMaskANewRelativeWinner() {
        var random = new SplittableRandom(471627);
        var x = new double[120][2];
        for (var row : x) {
            row[0] = random.nextDouble(.15, 4);
            row[1] = random.nextDouble(.15, 2.5);
        }
        var y = Arrays.stream(x).mapToDouble(row ->
                Math.sqrt(row[0]) * (row[1] + 1e-5 * Math.log(row[0]))).toArray();
        var options = EquationSearchOptions.standard().withSimpleConstants().withExpandedCoordinateLaws();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        assertTrue(result.ranked().stream().anyMatch(r -> r.model().family().startsWith("simple_constants_")));
        var relative = result.relativeErrorSelection().orElseThrow();
        assertTrue(Math.max(relative.interiorRelativeTailError(), relative.edgeRelativeTailError()) < 1e-12);
    }

    private static double mixed(double[] row) {
        return .39 + 1.71 * Math.log(row[0]) / row[1] - .83 * row[2] * Math.sin(row[1]);
    }

    private static String signature(RankedEquation ranked) {
        return ranked.model().family() + ":" + ranked.model().expression() + ":" + ranked.selectionScore();
    }

    @Test
    void recoversALogResponseWithATransformedMultiplierAndAnOffset() {
        var random = new SplittableRandom(97);
        var x = new double[128][3];
        for (var row : x) Arrays.setAll(row, i -> random.nextDouble(.5, 2.5));
        var y = Arrays.stream(x).mapToDouble(row ->
                Math.sqrt(row[2]) * Math.log(2.4 + .67 * Math.cos(row[0]) + 1.7 / row[1])).toArray();
        var options = EquationSearchOptions.standard().withExpandedCoordinateLaws();
        var fit = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        assertEquals(2 * Math.log(2.4 + .67 * Math.cos(3) + 1.7 / .3),
                fit.best().orElseThrow().model().predict(new double[]{3, .3, 4}), 1e-10);
    }
}
