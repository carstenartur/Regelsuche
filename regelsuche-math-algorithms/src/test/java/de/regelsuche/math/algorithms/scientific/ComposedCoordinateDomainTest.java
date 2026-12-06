package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ComposedCoordinateDomainTest {
    @Test
    void checksBranchesAfterDividingByTheMeasuredFactor() {
        double[] targets = {-2, 4, 0};
        double[] factor = {-1, 1, 1};
        var root = CoordinateResponse.ROOT.transform(targets, factor);
        assertEquals(1, root.sign());
        assertArrayEquals(new double[]{4, 16, 0}, root.values());
        assertNull(CoordinateResponse.INVERSE_ROOT.transform(targets, factor));
        assertNull(CoordinateResponse.EXPONENTIAL.transform(targets, factor));
        assertNull(CoordinateResponse.ROOT.transform(targets, new double[]{1, 1, 1}));
        assertNull(CoordinateResponse.LINEAR.transform(targets, new double[]{-1, 1, 0}));
        assertNull(CoordinateResponse.ROOT.transform(new double[]{Double.MAX_VALUE}, new double[]{1}));
    }

    @Test
    void rejectsIncompatibleZeroMeasurementsUndefinedFactorsAndInsufficientIdentifyingRows() {
        double[] y = new double[40];
        double[] m = new double[y.length];
        Arrays.fill(m, 0, 24, 1);
        Arrays.fill(y, 0, 24, 2);
        assertNotNull(CoordinateFactorRows.from(y, m));
        y[32] = 1;
        assertNull(CoordinateFactorRows.from(y, m));
        y[32] = 0;
        m[0] = Double.NaN;
        assertNull(CoordinateFactorRows.from(y, m));
        m[0] = 0;
        y[0] = 0;
        assertNull(CoordinateFactorRows.from(y, m));
    }

    @Test
    void handlesConstantColumnsAndSkipsRequestsExceedingTheFeatureBudget() {
        var random = new java.util.Random(71113);
        double[] y = random.doubles(96, -4, 4).toArray();
        assertTrue(ComposedCoordinateSearch.fit(new double[y.length][2], y).isEmpty());
        double[][] wide = new double[y.length][];
        Arrays.setAll(wide, unused -> random.doubles(9, -1, 1).toArray());
        assertTrue(ComposedCoordinateSearch.fit(wide, y).isEmpty());
    }
}
