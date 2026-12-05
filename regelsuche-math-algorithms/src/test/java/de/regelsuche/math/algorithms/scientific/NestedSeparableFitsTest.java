package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class NestedSeparableFitsTest {
    @Test
    void removingTheInterceptRefitsTheScaleThroughTheOrigin() {
        int n = 96;
        double[] x = new double[n];
        double[] y = new double[n];
        double xy = 0;
        double xx = 0;
        // Centered noise is orthogonal to x: the unrestricted slope and offset are known.
        double[] noise = {0.2, -0.2, -0.2, 0.2};
        for (int i = 0; i < n; i++) {
            x[i] = 1.0 + i / (double) n;
            y[i] = 2.1 * x[i] + 0.01 + noise[i % noise.length];
            xy += x[i] * y[i];
            xx += x[i] * x[i];
        }
        var fits = NestedSeparableFits.fit(new double[][] {x}, y, 5, 0.01, new double[] {2.1});
        var zeroOffset = fits.stream().filter(fit -> fit.parameters() == 1 && fit.offset() == 0)
                .findFirst().orElseThrow();
        assertEquals(xy / xx, zeroOffset.slopes()[0], 1e-13);
        assertTrue(Math.abs(zeroOffset.slopes()[0] - 2.1) > 0.001);
    }

    @Test
    void fixingOneSlopeRefitsTheOtherSlopeAndIntercept() {
        int n = 96;
        double[][] x = new double[2][n];
        double[] y = new double[n];
        var random = new SplittableRandom(16276);
        double meanX = 0;
        double meanResidual = 0;
        for (int i = 0; i < n; i++) {
            x[1][i] = random.nextDouble(-2, 2);
            x[0][i] = 0.7 * x[1][i] + random.nextDouble(-1, 1);
            y[i] = -0.4 + x[0][i] + 2.35 * x[1][i] + random.nextDouble(-0.2, 0.2);
            meanX += x[1][i] / n;
            meanResidual += (y[i] - x[0][i]) / n;
        }
        double[] free = CenteredLeastSquares.solve(new double[][] {x[0].clone(), x[1].clone()}, y.clone());
        double freeOffset = 0;
        double xy = 0;
        double xx = 0;
        for (int i = 0; i < n; i++) {
            freeOffset += (y[i] - free[0] * x[0][i] - free[1] * x[1][i]) / n;
            double centered = x[1][i] - meanX;
            xy += centered * (y[i] - x[0][i] - meanResidual);
            xx += centered * centered;
        }
        var fit = NestedSeparableFits.fit(x, y, 8, freeOffset, free).stream()
                .filter(candidate -> candidate.parameters() == 2 && candidate.slopes()[0] == 1)
                .findFirst().orElseThrow();
        assertEquals(xy / xx, fit.slopes()[1], 1e-13);
        assertEquals(meanResidual - meanX * xy / xx, fit.offset(), 1e-13);
    }

    @Test
    void accuratelyMeasuredNonunitCoefficientAndSmallInterceptRemainDistinguishable() {
        double[] x = {-2, -1.5, -1, -0.5, 0.5, 1, 1.5, 2};
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) y[i] = 0.01 + 1.002 * x[i];
        assertTrue(NestedSeparableFits.fit(new double[][] {x}, y, 3, 0.01, new double[] {1.002}).isEmpty());
    }

    @Test
    void fitOnlyRestrictionsProduceAnInspectablePairedCandidate() {
        var rng = new SplittableRandom(379021);
        double[][] x = new double[400][4];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < x[i].length; j++) x[i][j] = rng.nextDouble(-1, 1);
            y[i] = response(x[i]) + rng.nextDouble(-1e-9, 1e-9);
        }
        EquationSearchResult ordinary = ScientificEquationSearch.discover(x, y);
        assertTrue(ordinary.ranked().stream().noneMatch(r -> r.model().family().startsWith("constrained_separable_")));
        var options = EquationSearchOptions.standard().withSeparableConstraints();
        EquationSearchResult result = ScientificEquationSearch.discoverWithOptions(x, y, options);
        double[][] newPoints = {{-0.7, -1.3, 1.4, 0.9}, {2.3, -0.4, 1.1, -0.1}};
        boolean found = result.coefficientComparisons().stream().anyMatch(pair -> {
            EquationModel restricted = pair.restricted().model();
            if (!restricted.family().equals("constrained_separable_product")
                    || restricted.fittedParameterCount() != 0) return false;
            if (!pair.unrestricted().model().family().equals("separable_product")) return false;
            for (double[] point : newPoints) {
                if (Math.abs(restricted.predict(point) - response(point)) > 1e-14) return false;
            }
            return result.ranked().contains(pair.unrestricted());
        });
        assertTrue(found);
    }

    private static double response(double[] x) {
        return -Math.sin(x[0] + x[1]) * Math.cos(x[2] - x[3]);
    }
}
