package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ExactReplayTest {
    @Test void keepsTheTwoRelativeTolerancesAndChecksCancellation() {
        var x = new double[][]{{1}};
        var y = new double[]{1 + 5e-12};
        var deadline = EquationSearchDeadline.unlimited();
        var loose = new ExactReplay(x, y, deadline, 1e-11) {};
        assertTrue(loose.valid(input(0)));
        assertFalse(new ExactReplay(x, y, deadline, 1e-12) {}.valid(input(0)));
        deadline.cancel();
        assertFalse(loose.valid(input(0)));
    }

    @Test void pointwiseExactReciprocalStillFailsAcrossZero() {
        var x = new double[][]{{1, 0}, {-1, 2}};
        var box = ExactReplay.bounds(x);
        assertArrayEquals(new double[]{-1, 0}, box.lo());
        assertArrayEquals(new double[]{1, 2}, box.hi());
        var replay = new ExactReplay(x, new double[]{1, -1}, EquationSearchDeadline.unlimited(), 1e-12) {};
        assertTrue(replay.valid(input(0)));
        assertFalse(replay.valid(ScientificFormula.literal(1).divide(input(0))));
    }
}
