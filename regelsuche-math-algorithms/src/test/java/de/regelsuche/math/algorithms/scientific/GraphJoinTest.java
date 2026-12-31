package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class GraphJoinTest {
    private static GraphJoin join(double... target) {
        return new GraphJoin(16, target, FormulaLanguage.unrestricted());
    }

    @Test void bothOrdersOfEveryArithmeticOperation() {
        double[] a = {1, 21, -2, 0.9};
        double[] b = {-3, 0.8, 77, 12};
        for (var op : new ScientificFormula.Op[]{ADD, SUBTRACT, MULTIPLY, DIVIDE}) {
            double[] y = new double[a.length];
            for (int i = 0; i < a.length; i++) y[i] = op.evaluate(a[i], b[i]);
            var j = join(y);
            j.add(0, b);
            j.add(1, a);
            assertEquals(0, j.mate(1, op));
            assertEquals(1, j.reverseMate(0, op));
            if (op == SUBTRACT || op == DIVIDE) assertEquals(-1, j.mate(0, op));
        }
    }

    @Test void cancellationAndQuantizationBoundaries() {
        var j = join(1e17, -1000, 3);
        j.add(0, new double[]{1e17, -1001, 2});
        j.add(1, new double[]{1, 1, 1});
        assertEquals(1, j.mate(0, ADD));
        var k = join(1e17, -2e17);
        k.add(0, new double[]{1e17, -2e17});
        k.add(1, new double[]{1, -2});
        assertEquals(1, k.mate(0, ADD));
        var m = join(2, 3);
        m.add(0, new double[]{Math.nextDown(1.0), 1.5});
        m.add(1, new double[]{2, 2});
        assertEquals(0, m.mate(1, MULTIPLY));
    }

    @Test void cannotMistakeHashCollisionsOrSingularTermsForMatches() {
        var j = join(1, 0, 2);
        j.add(0, new double[]{1, 0, 2});
        j.add(1, new double[]{1, 1, 1});
        j.add(2, new double[]{1, 0, 1});
        j.add(3, new double[]{1, Double.NaN, 1});
        assertEquals(1, j.mate(0, DIVIDE));
        assertEquals(-1, j.reverseMate(2, DIVIDE));
        assertEquals(-1, j.mate(3, ADD));
        assertEquals(-1, j.mate(3, DIVIDE));
        var z = join(0, 0);
        z.add(0, new double[]{0, -0.0});
        assertEquals(-1, z.mate(0, DIVIDE));
        z.add(1, new double[]{3, 2});
        assertEquals(1, z.mate(0, DIVIDE));
        assertEquals(0, z.mate(1, MULTIPLY));
        assertEquals(-1, z.reverseMate(0, DIVIDE));
    }

    @Test void respectsLanguageAndAllowsSharedNode() {
        var j = new GraphJoin(2, new double[]{4, 4},
                new FormulaLanguage(Set.of(FormulaOperator.MULTIPLY), Set.of(), Set.of()));
        j.add(0, new double[]{2, 2});
        assertEquals(0, j.mate(0, MULTIPLY));
        assertEquals(-1, j.mate(0, ADD));
        assertEquals(-1, j.reverseMate(0, POWER));
        j.add(1, new double[]{6, 6});
        assertEquals(-1, j.reverseMate(0, SUBTRACT));
    }

    @Test void validatesDimensionsAndInsertionOrder() {
        assertThrows(IllegalArgumentException.class, () -> join(Double.POSITIVE_INFINITY));
        var j = join(1, 2);
        assertThrows(IllegalArgumentException.class, () -> j.add(1, new double[]{2, 3}));
        assertThrows(IllegalArgumentException.class, () -> j.add(0, new double[]{2}));
        j.add(0, new double[]{2, 3});
        assertThrows(IllegalArgumentException.class, () -> j.add(0, new double[]{1, 2}));
    }

    @Test void collisionChainsStopWhenGenerationWorkOrTimeRunsOut() {
        var time = new java.util.concurrent.atomic.AtomicLong();
        var deadline = new EquationSearchDeadline(10, time::get, null);
        var index = new GraphJoin(200, new double[]{2, 5}, FormulaLanguage.unrestricted(), deadline);
        index.add(0, new double[]{1, 4});
        for (int i = 1; i < 180; i++) index.add(i, new double[]{1, 1});
        assertEquals(-1, index.boundedMate(1, ADD, false, 10));
        assertEquals(10, index.checkedWork());
        assertEquals(0, index.boundedMate(1, ADD, false, 1000));
        time.set(11L);
        assertEquals(-1, index.boundedMate(1, ADD, false, 1000));
        assertTrue(index.checkedWork() < 360);
    }
}
