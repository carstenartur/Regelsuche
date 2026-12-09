package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RobustCandidatesTest {
    @Test
    void optionalRefitsKeepOriginalScoresAndUseNeitherHoldoutForFitting() {
        var x = new double[128][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = x[i][0] = (i - 64) / 40.0;
            y[i] = 2 + .7 * t - .3 * t * t;
        }
        var folds = ValidationDesign.split(x);
        for (int i : new int[]{3, 37, 64}) y[folds[0][i]] += 12;
        var options = EquationSearchOptions.standard().withRobustFitting();
        var ordinary = ScientificEquationSearch.discover(x, y);
        var robust = ScientificEquationSearch.discoverWithOptions(x, y, options);
        assertTrue(refits(ordinary).isEmpty());
        assertEquals(ordinary.ranked().stream().map(RobustCandidatesTest::score).toList(),
                robust.ranked().stream().filter(r -> !isRefit(r)).map(RobustCandidatesTest::score).toList());
        assertEquals(3, refits(robust).size());
        var quadratic = find(robust, "robust_polynomial_2");
        assertEquals(7, quadratic.model().complexity());
        assertEquals(3, quadratic.model().fittedParameterCount());
        assertTrue(quadratic.selectionScore() < 1e-8 * find(robust, "least-squares-degree-2").selectionScore());

        y[folds[1][0]] += 20;
        y[folds[2][0]] -= 20;
        var changed = ScientificEquationSearch.discoverWithOptions(x, y, options);
        assertEquals(refits(robust), refits(changed));
        assertTrue(find(changed, "robust_polynomial_2").interiorNmse() > .1);
        assertTrue(find(changed, "robust_polynomial_2").edgeNmse() > .1);
    }

    @Test
    void interactionRecoversJointLawWithSpikesAndAConstantColumn() {
        var x = new double[100][3];
        var y = new double[x.length];
        var random = new Random(173);
        for (int i = 0; i < x.length; i++) {
            double a = x[i][0] = random.nextDouble(-1, 1);
            double b = x[i][2] = random.nextDouble(-1, 1);
            y[i] = .25 + 2 * a - b + 3 * a * b + (i % 19 == 0 ? 8 : 0);
        }
        var candidates = RobustCandidates.fit(x, y, List.of());
        assertTrue(candidates.stream().anyMatch(m -> m.family().equals("robust_linear")));
        var model = candidates.stream().filter(m -> m.family().equals("robust_interaction")).findFirst().orElseThrow();
        assertEquals(4, model.fittedParameterCount());
        assertEquals(.25 + 2 * .7 - .3 + 3 * .7 * .3, model.predict(new double[]{.7, 0, .3}), 1e-7);
    }

    @Test
    void refitsDiscoveredFrequenciesWithoutReusingOldAmplitudesOrPhases() {
        var x = new double[160][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = x[i][0] = i / 20.0;
            y[i] = .2 * t + 2 * Math.cos(4 * t + .3) + (i % 31 == 0 ? 5 : 0);
        }
        var period = new SignalComponent.Periodic(0, 0, 7.95, List.of(4.0));
        var tone = new SignalComponent.Tone(4, 1, 0, 1.5);
        var seed = new EquationModel("spectral_trend", "seed", 22, 6, row -> tone.valueAt(row[0]), period, List.of(tone));
        var result = RobustCandidates.fit(x, y, List.of(seed)).stream()
                .filter(m -> m.family().equals("robust_spectral_trend")).findFirst().orElseThrow();
        assertEquals(seed.complexity(), result.complexity());
        assertEquals(6, result.fittedParameterCount());
        assertEquals(period, result.signalComponent().orElseThrow());
        assertEquals(.2 + 2 * Math.cos(4.3), result.predict(new double[]{1}), 1e-7);
    }

    private static RankedEquation find(EquationSearchResult result, String family) {
        return result.ranked().stream().filter(r -> r.model().family().equals(family)).findFirst().orElseThrow();
    }

    private static boolean isRefit(RankedEquation r) {
        return r.model().family().startsWith("robust_");
    }

    private static List<String> refits(EquationSearchResult result) {
        return result.ranked().stream().filter(RobustCandidatesTest::isRefit)
                .map(r -> r.model().expression()).sorted().toList();
    }

    private static List<Object> score(RankedEquation r) {
        return List.of(r.model().family(), r.model().expression(), r.interiorNmse(), r.edgeNmse(), r.selectionScore());
    }
}
