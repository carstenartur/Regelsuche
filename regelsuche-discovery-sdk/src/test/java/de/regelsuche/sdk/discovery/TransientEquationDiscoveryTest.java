package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TransientEquationDiscoveryTest {
    private static final EquationSearchOptions EVENTS = EquationSearchOptions.standard().withTransientFitting();
    private static final EquationSearchOptions ROBUST = EquationSearchOptions.standard().withRobustFitting();

    @Test
    void suppliedAxisCanRecoverAPulseWhileAutomaticSearchDoesNotGuessAnAxis() {
        var x = new double[256][2];
        var y = observations(x);
        var fit = RegelsucheDiscovery.fitTransientEquation(x, y, 1, List.of(ScientificFormula.input(1))).orElseThrow();
        assertFalse(fit.events().isEmpty());
        assertEquals("robust_transient", fit.fit().model().family());
        assertEquals(1.75, fit.fit().model().predict(new double[] {0, -.25}), .1);

        var automatic = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EVENTS);
        assertTrue(events(automatic).isEmpty());
        assertTrue(automatic.ranked().stream().anyMatch(r -> r.model().family().equals("robust_polynomial_1")));
    }

    @Test
    void extraCandidatesKeepTheRobustPortfolioAndCannotLearnFromEitherValidationFold() {
        var x = new double[256][1];
        var y = observations(x);
        var robust = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, ROBUST);
        var extended = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EVENTS);
        assertTrue(events(robust).isEmpty());
        assertFalse(events(extended).isEmpty());
        assertEquals(robust.ranked().stream().map(TransientEquationDiscoveryTest::score).toList(),
                extended.ranked().stream().filter(r -> !isEvent(r)).map(TransientEquationDiscoveryTest::score).toList());

        // The deterministic 256-row split reserves 101 near the pulse and 0 on the left edge.
        y[101] += 10;
        y[0] -= 10;
        var changed = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EVENTS);
        assertEquals(events(extended), events(changed));
        assertTrue(changed.ranked().stream().filter(TransientEquationDiscoveryTest::isEvent)
                .allMatch(r -> r.interiorNmse() > .1 && r.edgeNmse() > .1));
    }

    @Test
    void automaticSearchDoesNotMergeSeparateTrajectoriesIntoOneEvent() {
        var x = new double[256][1];
        var y = observations(x);
        var groups = new long[y.length];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 8;
        var grouped = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, groups, EVENTS);
        assertTrue(events(grouped).isEmpty());
        assertTrue(grouped.ranked().stream().anyMatch(r -> r.model().family().equals("robust_polynomial_1")));
    }

    @Test
    void referenceConfirmsOnlyTheCoincidentEventAndNeverSuppliesItsAmplitude() {
        var x = new double[256][1];
        var y = observations(x);
        var terms = List.of(ScientificFormula.input(0));
        var reference = new double[x.length];
        var quiet = new double[x.length];
        var noise = new Random(8283);
        for (int i = 0; i < x.length; i++) {
            double t = x[i][0];
            double spike = (t - .47) / .037;
            y[i] -= 1.1 * Math.exp(-.5 * spike * spike);
            double opposite = (t + .24) / .05;
            quiet[i] = 4 - .54 * t + .003 * noise.nextGaussian();
            reference[i] = quiet[i] - 3.2 * Math.exp(-.5 * opposite * opposite);
        }
        var both = RegelsucheDiscovery.fitTransientEquation(x, y, 0, terms).orElseThrow();
        assertEquals(2, both.events().size());
        var other = RegelsucheDiscovery.fitTransientEquation(x, reference, 0, terms).orElseThrow();
        var result = RegelsucheDiscovery.fitConfirmedTransientEquation(x, y, 0, terms, other).orElseThrow();
        assertEquals(1, result.events().size());
        assertEquals(-.25, result.events().getFirst().center(), .005);
        assertEquals(1.75, result.fit().model().predict(new double[] {-.25}), .035);
        assertEquals(1.094, result.fit().model().predict(new double[] {.47}), .035);
        assertEquals(5, result.fit().model().fittedParameterCount());

        var noMatch = RegelsucheDiscovery.fitTransientEquation(x, quiet, 0, terms).orElseThrow();
        var rejected = RegelsucheDiscovery.fitConfirmedTransientEquation(x, y, 0, terms, noMatch).orElseThrow();
        assertTrue(rejected.events().isEmpty());
        assertEquals(RegelsucheDiscovery.fitRobustEquation(x, y, 0, terms).orElseThrow().model().expression(),
                rejected.fit().model().expression());
    }

    private static double[] observations(double[][] x) {
        var random = new Random(13679);
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = x[i][x[i].length - 1] = (i - 128) / 128.0;
            double offset = (t + .25) / .04;
            y[i] = 1 + .2 * t + .8 * Math.exp(-.5 * offset * offset) + .002 * random.nextGaussian();
        }
        return y;
    }

    private static boolean isEvent(RankedEquation r) {
        return r.model().family().equals("robust_transient");
    }

    private static List<String> events(EquationSearchResult result) {
        return result.ranked().stream().filter(TransientEquationDiscoveryTest::isEvent)
                .map(r -> r.model().expression()).sorted().toList();
    }

    private static List<Object> score(RankedEquation r) {
        return List.of(r.model().family(), r.model().expression(), r.interiorNmse(), r.edgeNmse(), r.selectionScore());
    }
}
