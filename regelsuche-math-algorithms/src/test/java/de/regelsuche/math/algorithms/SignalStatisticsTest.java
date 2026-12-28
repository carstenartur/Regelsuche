package de.regelsuche.math.algorithms;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.SparseEquationSearch;
import de.regelsuche.math.algorithms.signals.JointPower;
import de.regelsuche.math.algorithms.signals.PeriodicStatistics;
import org.junit.jupiter.api.Test;

class SignalStatisticsTest {
    @Test void sparseCandidatesFitQuadraticAndRejectMissingData() {
        double[][] x = new double[60][1];
        double[] y = new double[60];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = i / 60.0;
            y[i] = x[i][0] * x[i][0];
        }
        var result = SparseEquationSearch.fit(x, y);
        assertThrows(UnsupportedOperationException.class, result::clear);
        x[7][0] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> SparseEquationSearch.fit(x, y));
        assertTrue(result.stream().anyMatch(m -> Math.abs(m.predict(new double[]{.5}) - .25) < 1e-6));
    }

    @Test void foldingWrapsNegativeOffsetsAndMarksMissingBins() {
        var bins = PeriodicStatistics.fold(new double[]{1, 2, 3, 4, 3, 4, 5, 6}, .25, -.25, 8);
        assertEquals(new PeriodicStatistics.Bin(2, 2, 1), bins[6]);
        assertEquals(0, bins[7].count());
    }

    @Test void normalizedCorrelationResistsOverflowAndUnderflow() {
        for (double a : new double[]{1e-250, 1, 1e250}) {
            double[] x = {a, a, 0, 0};
            double[] y = {0, 0, a, a};
            assertEquals(1, PeriodicStatistics.coherence(x, y, 0, 2, 2));
            y[3] = -a;
            assertEquals(0, PeriodicStatistics.coherence(x, y, 0, 2, 2));
            assertThrows(IllegalArgumentException.class,
                    () -> PeriodicStatistics.coherence(x, y, 0, 2, Integer.MAX_VALUE));
        }
    }

    @Test void separatesKnownMixtureAndRejectsCollinearChannels() {
        double[] xx = new double[128], yy = new double[128], xy = new double[128];
        double[] u = new double[128], v = new double[128];
        for (int i = 0; i < u.length; i++) {
            u[i] = 1 + .7*Math.cos(2*Math.PI*i/u.length);
            v[i] = 1 + .4*Math.sin(6*Math.PI*i/v.length);
            xx[i] = u[i] + .04*v[i];
            yy[i] = .09*u[i] + v[i];
            xy[i] = .3*u[i] + .2*v[i];
        }
        var p = JointPower.separate(xx, yy, xy);
        assertArrayEquals(u, p[0], 1e-10);
        assertArrayEquals(v, p[1], 1e-10);
        assertThrows(IllegalArgumentException.class, () -> JointPower.separate(xx, xx, xx));
    }
}
