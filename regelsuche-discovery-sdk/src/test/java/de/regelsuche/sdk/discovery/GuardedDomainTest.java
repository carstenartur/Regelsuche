package de.regelsuche.sdk.discovery;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GuardedDomainTest {
    private static RankedEquation candidate(ScientificFormula f) {
        return new RankedEquation(new EquationModel("test", f.expression(), 1, f), .02, .02, .02);
    }

    private static EquationSearchResult result(RankedEquation... ranked) {
        return new EquationSearchResult(1, 20, 10, 10, List.of(ranked), Optional.empty(), Optional.of(ranked[0]));
    }

    @Test void refusesInteriorPoleBetweenValidProbesWithoutChangingTheRanking() {
        var pole = candidate(literal(1).divide(input(0).subtract(literal(.12345678))));
        var safe = candidate(input(0));
        var result = result(pole, safe);
        assertEquals(pole, result.selectForDomain(new double[][] {{0}, {1}}, -10, 10).orElseThrow());
        assertEquals(safe, result.selectForBox(new double[] {0}, new double[] {1}, -10, 10).orElseThrow());
        assertEquals(pole, result.best().orElseThrow());
        assertEquals(pole, result.parsimonious().orElseThrow());
    }

    @Test void usesSubdivisionWhenRepeatedVariablesOverestimateTheOutputRange() {
        var arc = candidate(input(0).multiply(literal(1).subtract(input(0))));
        assertEquals(arc, result(arc).selectForBox(new double[] {0}, new double[] {1}, 0, .3).orElseThrow());
        assertTrue(result(arc).selectForBox(new double[] {0}, new double[] {1}, 0, .24).isEmpty());
    }

    @Test void outerHorizonGuardsAgainstNewlyUndefinedValuesAndPreservesObservedSign() {
        var limited = candidate(literal(1).divide(literal(1.7).subtract(input(0)).sqrt()));
        var safe = candidate(input(0));
        var result = result(limited, safe);
        assertEquals(limited, result.selectForBox(new double[] {0}, new double[] {1.5}, 0, 3).orElseThrow());
        assertEquals(safe, result.selectForExtrapolation(new double[][] {{0}, {1}}, new double[] {1, 2}).orElseThrow());
        var log = candidate(input(0).log());
        assertEquals(log, result(log).selectForExtrapolation(new double[][] {{.1}, {2}}, new double[] {-2, 1}).orElseThrow());
        assertTrue(result(log).selectForBox(new double[] {0}, new double[] {2}, -100, 100).isEmpty());
    }

    @Test void adaptiveWitnessFindsAHoleBetweenAllFixedProbes() {
        var offset = input(0).subtract(literal(.123456789));
        var hole = candidate(offset.multiply(offset).subtract(literal(1e-20)).sqrt());
        var safe = candidate(offset.multiply(offset).add(literal(1e-20)).sqrt());
        var result = result(hole, safe);
        var random = new java.util.Random(41871);
        var probes = new double[1024][1];
        for (int i = 0; i < probes.length; i++) {
            probes[i][0] = i == 0 ? 0 : i == 1 ? 2 : 2 * random.nextDouble();
        }
        assertEquals(hole, result.selectForDomain(probes, -Double.MAX_VALUE, Double.MAX_VALUE).orElseThrow());
        assertEquals(safe, result.selectForExtrapolation(new double[][] {{0}, {1}}, new double[] {0, 1}).orElseThrow());
        assertEquals(hole, result.best().orElseThrow());
    }

    @Test void inferredOuterBoundsCannotDisplaceAnExactLawOrDemandAnArbitrarilyBadFit() {
        var limited = candidate(literal(1.7).subtract(input(0)).sqrt());
        var exact = new RankedEquation(limited.model(), 1e-28, 1e-29, 1e-28);
        var safe = candidate(input(0));
        var weak = new RankedEquation(safe.model(), .01, .5, .5);
        double[][] x = {{0}, {1}};
        double[] y = {Math.sqrt(1.7), Math.sqrt(.7)};
        assertEquals(exact, result(exact, safe).selectForExtrapolation(x, y).orElseThrow());
        assertEquals(limited, result(limited, weak).selectForExtrapolation(x, y).orElseThrow());
        assertEquals(safe, result(exact, safe).selectForBox(new double[] {0}, new double[] {2}, 0, 2).orElseThrow());
    }

    @Test void unknownEvaluatorsCannotPassTheIntervalCheckAndMalformedBoundsAreRejected() {
        var unknown = new RankedEquation(new EquationModel("custom", "opaque", 1, x -> x[0]), 0, 0, 0);
        var result = result(unknown);
        double[] a = {1};
        double[] b = {2};
        assertTrue(result.selectForBox(a, b, 0, 2).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> result.selectForBox(b, a, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> result.selectForBox(a, b, 0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> result.selectForBox(a, new double[2], 0, 2));
        assertThrows(IllegalArgumentException.class, () -> result.selectForExtrapolation(new double[][] {a}, new double[0]));
        assertThrows(IllegalArgumentException.class, () -> result.selectForExtrapolation(new double[][] {b}, new double[] {Double.NaN}));
    }
}
