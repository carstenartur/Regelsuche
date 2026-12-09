package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class SeparableCoordinateFitTest {
    @Test
    void jointlyRefinesTheArgumentsOfARationalModel() {
        var random = new SplittableRandom(82631);
        var x = new double[160][3];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(-1.1, 1.1);
            x[i][1] = random.nextDouble(-1.1, 1.1);
            x[i][2] = random.nextDouble(.85, 1.7);
            double a = Math.sin(.91 * (x[i][0] + x[i][1]) + .14);
            double b = Math.cos(1.09 * (x[i][1] / x[i][2]) - .11);
            y[i] = (.27 + 1.1 * a - .43 * b + .67 * a * b + .12 * a * a) / (1 + .18 * a - .16 * b);
        }
        SeparableCoordinateFit.Design design = p -> {
            var columns = new double[5][x.length];
            for (int i = 0; i < x.length; i++) {
                double a = Math.sin(p[0] * (x[i][0] + x[i][1]) + p[1]);
                double b = Math.cos(p[2] * (x[i][1] / x[i][2]) + p[3]);
                columns[0][i] = a;
                columns[1][i] = b;
                columns[2][i] = a * a;
                columns[3][i] = a * b;
                columns[4][i] = b * b;
            }
            return columns;
        };
        var control = new SearchControl(new EquationSearchBudget(20_000, 128, 192, 3));
        var fit = SeparableCoordinateFit.refine(design, new double[]{1, 0, 1, 0}, y, 40, control, true);
        assertNotNull(fit);
        assertTrue(fit.linear().sse() < 1e-16, () -> "Direct quotient SSE: " + fit.linear().sse());
    }

    @Test
    void aCrossMultipliedIdentityAtZeroDoesNotDefineAQuotient() {
        double[][] columns = {{0, 1, 2}, {2, 3, 4}, {0, 1, 4}, {0, 3, 8}, {4, 9, 16}};
        // N=1-x and D=1-x. N=yD gives no information at x=1; exporting 0/0 is invalid.
        var fit = new ResidualSpectrumSearch.Fit(new double[0], new double[]{-1, 0, 0, 0, 0, -1, 0},
                1, new double[3], 0);
        assertNull(SeparableCoordinateFit.predictions(columns, fit, true));
    }

    @Test
    void anImplicitFitMustAlsoMatchTheUnmultipliedObservations() {
        var random = new SplittableRandom(31721);
        var columns = new double[5][96];
        var y = new double[96];
        for (int i = 0; i < y.length; i++) {
            double a = i == 7 ? 1 : random.nextDouble(-2, .8);
            double b = random.nextDouble(-1, 2);
            columns[0][i] = a;
            columns[1][i] = b;
            columns[2][i] = a * a;
            columns[3][i] = a * b;
            columns[4][i] = b * b;
            y[i] = i == 7 ? 19 : 1;
        }
        var fit = SeparableCoordinateFit.profileColumns(columns, y, true);
        assertTrue(fit == null || fit.sse() > 1e-3,
                "A small N-yD residual must not be reported as a successful direct quotient fit");
        var control = new SearchControl(new EquationSearchBudget(20_000, 128, 192, 3));
        var refined = SeparableCoordinateFit.refine(ignored -> columns, new double[0], y, 24, control, true);
        // The helper may return a useful approximate fit. Admission is pointwise in response units,
        // so neither the implicit SSE nor an arbitrary total-SSE cutoff is the success criterion.
        boolean matches = refined != null;
        if (refined != null) {
            for (int i = 0; i < y.length; i++) {
                matches &= Math.abs(refined.linear().residual()[i]) <= 64 * Math.ulp(19.0) + 1e-9 * Math.abs(y[i]);
            }
        }
        assertFalse(matches, "The implicit cancellation must not pass the direct, pointwise admission rule");
    }
}
