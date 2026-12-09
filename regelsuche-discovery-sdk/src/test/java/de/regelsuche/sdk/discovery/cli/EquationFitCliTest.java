package de.regelsuche.sdk.discovery.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.sdk.discovery.cli.EquationFitCli.Profile;
import de.regelsuche.sdk.discovery.cli.EquationFitCli.Selection;
import de.regelsuche.sdk.discovery.cli.EquationFitCli.Settings;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EquationFitCliTest {
    @Test
    void defaultsPreserveTheOriginalSearchAndEachStageAddsOneGenerator() {
        assertEquals(new Settings(Profile.JOINT, Selection.PARSIMONIOUS), Settings.parse());
        assertEquals(EquationSearchOptions.broadSearch().withJointCoordinatePairs(), Profile.JOINT.options);
        assertEquals(new Settings(Profile.INNER, Selection.BEST),
                Settings.parse("--selection", "best", "--profile", "inner"));
        var stages = Profile.values();
        for (int i = 1; i < stages.length; i++) {
            var before = stages[i - 1].options.structures();
            var after = stages[i].options.structures();
            assertTrue(after.containsAll(before));
            assertEquals(before.size() + 1, after.size());
        }
        assertEquals(Profile.JOINT.options.withRecombinedResponses().withExpandedCoordinateLaws()
                .withProjectedCoordinateLaws().withShortDecimalCoefficients().withNestedCoordinateLaws()
                .withInnerCoordinateCoefficients().withSharedSubexpressions().withRobustFitting(),
                Profile.ROBUST.options);
    }

    @Test
    void rejectsAmbiguousOrUnknownParameters() {
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--profile"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--profile", "hybrid"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--selection", "oracle"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--seed", "42"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--profile", "joint", "--profile", "shared"));
    }

    @Test
    void strictGuardRejectsAnUnobservedNearbyPoleAndAbstainsWithoutSafeAlternatives() {
        var variable = ScientificFormula.input(0);
        var pole = candidate(ScientificFormula.literal(1).divide(variable.subtract(ScientificFormula.literal(2.25))));
        var safe = candidate(variable);
        double[][] x = {{2}, {1}, {1.5}};
        double[] y = {2, 1, 1.5};
        var ranking = new EquationSearchResult(1, 8, 2, 2, List.of(pole, safe), Optional.empty(), Optional.of(pole));
        assertEquals(pole, Selection.PARSIMONIOUS.choose(ranking, x, y).orElseThrow());
        assertEquals(safe, Selection.GUARDED.choose(ranking, x, y).orElseThrow());
        var unsafe = new EquationSearchResult(1, 8, 2, 2, List.of(pole), Optional.empty(), Optional.empty());
        assertTrue(Selection.GUARDED.choose(unsafe, x, y).isEmpty());
        assertEquals(pole, Selection.PARSIMONIOUS.choose(unsafe, x, y).orElseThrow());
        assertEquals(2, x[0][0]);
    }

    @Test
    void boundedReplaysObservedPredictionsButDoesNotClaimIntervalSafety() {
        var variable = ScientificFormula.input(0);
        var pole = candidate(ScientificFormula.literal(1).divide(variable.subtract(ScientificFormula.literal(2.01))));
        var safe = candidate(variable);
        var ranking = new EquationSearchResult(1, 8, 2, 2, List.of(pole, safe), Optional.empty(), Optional.of(pole));
        double[][] x = {{0}, {1}, {2}};
        double[] y = {0, 1, 2};
        assertEquals(safe, Selection.BOUNDED.choose(ranking, x, y).orElseThrow());
        x[2][0] = 3;
        assertEquals(pole, Selection.BOUNDED.choose(ranking, x, y).orElseThrow());
        assertEquals(safe, Selection.GUARDED.choose(ranking, x, y).orElseThrow());
    }

    private static RankedEquation candidate(ScientificFormula formula) {
        return new RankedEquation(new EquationModel("control", formula.expression(), 1, formula), 1, 1, 1);
    }
}
