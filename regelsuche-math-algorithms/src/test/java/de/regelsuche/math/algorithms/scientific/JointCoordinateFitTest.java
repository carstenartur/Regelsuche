package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class JointCoordinateFitTest {
    @Test
    void jointPairSurvivesCorrelatedColumnsAndTransfers() {
        Random random = new Random(927);
        double[][] x = new double[128][3];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double v = random.nextDouble() * 5 - 2.5;
            double delta = random.nextGaussian() / 30;
            x[i] = new double[]{Math.sin(v) + delta, v, delta + random.nextGaussian() / 60};
            y[i] = 1.25 + .5 * delta;
        }
        var frozen = new ArrayList<EquationModel>();
        var free = ComposedCoordinateSearch.fit(x, y, CoordinateDictionary.Mode.JOINT, (a,b) -> frozen.add(b));
        double[][] independent = {{-1, .2, -2}, {.4, -1.7, 4}, {.2, 2.8, 10}, {0, 0, -5}};
        assertTrue(free.stream().anyMatch(m -> transfers(m, independent)));
        assertTrue(frozen.stream().anyMatch(m -> m.fittedParameterCount() == 0 && transfers(m, independent)));
        assertTrue(EquationSearchOptions.standard().withJointCoordinatePairs().structures()
                .contains(EquationSearchOptions.Structure.COMPOSED_COORDINATE_LAWS));
    }

    private static boolean transfers(EquationModel m, double[][] x) {
        for (var row : x) {
            double error = m.predict(row) - (1.25 + .5 * row[0] - .5 * Math.sin(row[1]));
            if (!Double.isFinite(error) || Math.abs(error) > 1e-9) return false;
        }
        return true;
    }

    @Test
    void reusesInnerCoordinateAndRejectsAnInvalidOrResolvedRationalVariant() {
        double[][] x = new double[80][1];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = (i-37)/13.;
            y[i] = Math.log1p(x[i][0]*x[i][0]);
        }
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard().withJointCoordinatePairs());
        assertTrue(result.ranked().stream().anyMatch(r -> r.model().family().contains("joint_coordinate") &&
                Math.abs(r.model().predict(new double[]{-4}) - Math.log(17)) < 1e-10));
        var a = new EquationModel("free", "a", 1, row -> .4999998 * row[0]);
        var b = new EquationModel("fixed", "b", 1, row -> .5 * row[0]);
        assertFalse(RationalCoordinateFit.compatible(a, b, new double[][]{{0}, {2}}, new double[]{0, .9999996}, new int[]{0,1}));
        var singular = new EquationModel("fixed", "s", 1, row -> 0 / row[0]);
        assertFalse(RationalCoordinateFit.compatible(a, singular, new double[][]{{0}}, new double[]{0}, new int[]{0}));
    }

    @Test
    void bindingOneCoefficientRefitsTheOtherFromTheFitRows() {
        double[][] values = {{1, 3, 5, 7}, {1, 2, 3, 3}};
        double[] y = {2, 4, 8, 7};
        var free = new ResidualSpectrumSearch.Fit(new double[0], new double[]{.4999998, 1.314271}, .371921, new double[0], 0);
        var variants = new ArrayList<EquationModel>();
        RationalCoordinateFit.variants(List.of(ScientificFormula.input(0), ScientificFormula.input(1)),
                values, y, free, "joint_coordinate", f -> f, variants::add);
        assertEquals(1, variants.size());
        var fitted = variants.getFirst();
        // Conditional least squares leaves zero mean residual when the intercept is free.
        double residual = 0;
        for (int i = 0; i < y.length; i++) residual += y[i] - fitted.predict(new double[]{values[0][i], values[1][i]});
        assertEquals(0., residual, 1e-12);
        assertEquals(2, fitted.fittedParameterCount());
    }
}
