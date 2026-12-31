package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.CompositionBeam.Entry;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompositionBeamTest {
    @Test void bestSurvivesAndCalibrationVariantsShareASlot() {
        var x = input(0);
        var best = new Entry(literal(3).add(x.sin().multiply(literal(2))), 0.1);
        var second = new Entry(literal(7).subtract(x.sin().divide(literal(4))), 0.2);
        var otherAxis = new Entry(input(1).sin(), 0.3);
        var reciprocal = new Entry(literal(1).divide(x.sin()), 0.4);
        var candidates = List.of(second, reciprocal, otherAxis, best);
        assertEquals(List.of(best, second, otherAxis), CompositionBeam.select(candidates, 3, false));
        assertEquals(List.of(best, otherAxis, reciprocal), CompositionBeam.select(candidates, 3, true));
        assertEquals(3.0, best.formula().applyAsDouble(new double[]{0}));
    }

    @Test void ignoresFittedNumbersButPreservesOperatorOrderAndVariableBinding() {
        var x = input(0);
        var y = input(1);
        var a = new Entry(x.multiply(literal(2)).add(y).cos(), 0);
        var b = new Entry(x.multiply(literal(3)).add(y).cos(), 1);
        var c = new Entry(y.multiply(literal(2)).add(x).cos(), 2);
        var d = new Entry(x.multiply(literal(2)).subtract(y).cos(), 3);
        assertEquals(List.of(a, c, d), CompositionBeam.select(List.of(c, b, d, a), 3, true));
    }

    @Test void powersAndNestedProductsHaveDifferentKeys() {
        var x = input(0);
        var y = input(1);
        var a = new Entry(x.pow(y).multiply(y), 0);
        var b = new Entry(x.multiply(y).pow(y), 1);
        var c = new Entry(x, 2);
        assertEquals(List.of(a, b), CompositionBeam.select(List.of(c, b, a), 2, true));
    }

    @Test void backfillsWithBestRemainingLossAndPreservesStableTies() {
        var x = input(0);
        var first = new Entry(x, 1);
        var tied = new Entry(x.add(literal(2)), 1);
        var worse = new Entry(x.multiply(literal(3)), 2);
        var unique = new Entry(x.log(), 3);
        var pool = List.of(worse, unique, first, tied);
        assertEquals(List.of(first, tied, unique), CompositionBeam.select(pool, 3, true));
        assertEquals(List.of(first), CompositionBeam.select(pool, 1, true));
        assertEquals(List.of(first, tied, worse, unique), CompositionBeam.select(pool, 5, true));
        assertEquals(List.of(worse, unique, first, tied), pool);
    }

    @Test void handlesLimitsAndAvoidsExpandingLargeSharedTrees() {
        var formula = input(0);
        for (int i = 0; i < 28; i++) formula = formula.add(formula);
        var huge = new Entry(formula, 0);
        var a = new Entry(input(0), 1);
        var b = new Entry(input(0).add(literal(1)), 2);
        var pool = List.of(a, b, huge);
        assertEquals(List.of(huge, a), CompositionBeam.select(pool, 2, true));
        assertTrue(CompositionBeam.select(pool, 0, true).isEmpty());
        assertTrue(CompositionBeam.select(List.of(), 3, true).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> CompositionBeam.select(pool, -1, true));
    }
}
