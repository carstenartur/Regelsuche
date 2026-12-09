package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ProjectedCoordinateSearchTest {
    @Test
    void fullRankSolverKeepsALargeOffsetOutOfNearlyParallelDirections() {
        double[][] columns = new double[3][100];
        double[] target = new double[100];
        for (int i = 0; i < target.length; i++) {
            double value = 1 + .01 * i;
            columns[0][i] = 1;
            columns[1][i] = value;
            columns[2][i] = value + 1e-7 * Math.sin(i);
            target[i] = 75 + 3 * columns[1][i] - 4 * columns[2][i];
        }
        assertArrayEquals(new double[]{75, 3, -4},
                CenteredLeastSquares.solveUncenteredFullRank(columns, target), 1e-6);
    }

    @Test
    void recoversAQuotientWithNoConstantInItsDenominator() {
        var random = new SplittableRandom(883);
        var x = new double[180][3];
        for (var row : x) Arrays.setAll(row, i -> random.nextDouble(.3, 2.7));
        var y = Arrays.stream(x).mapToDouble(ProjectedCoordinateSearchTest::quotient).toArray();
        var fits = ProjectedCoordinateSearch.fit(x, y);
        assertFalse(fits.isEmpty());
        var probe = new double[]{3.5, .15, 5};
        assertTrue(fits.stream().anyMatch(f -> Math.abs(f.predict(probe) - quotient(probe)) < 1e-9));
    }

    private static double quotient(double[] row) {
        return (.43 * Math.log(row[0]) + Math.sin(row[1]) - 1.27)
                / (row[2] + .89 * Math.sqrt(row[1]) + .75 / row[0]);
    }

    @Test
    void rejectsUnidentifiableNoiseAndSkipsUnsupportedDimensions() {
        var random = new SplittableRandom(311);
        var x = new double[128][3];
        for (var row : x) {
            row[0] = random.nextDouble(-2, 2);
            row[1] = row[0];
        }
        double[] noise = random.doubles(x.length).toArray();
        assertTrue(ProjectedCoordinateSearch.fit(x, noise).isEmpty());
        assertTrue(ProjectedCoordinateSearch.fit(x, new double[x.length]).isEmpty());
        assertTrue(ProjectedCoordinateSearch.fit(new double[35][1], new double[35]).isEmpty());
        assertTrue(ProjectedCoordinateSearch.fit(new double[128][9], noise).isEmpty());
    }
}
