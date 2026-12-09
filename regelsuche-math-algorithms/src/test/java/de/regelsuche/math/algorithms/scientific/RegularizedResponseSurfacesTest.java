package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class RegularizedResponseSurfacesTest {
    @Test
    void matchesIndependentNormalEquationsOnCorrelatedInputsWithoutMutatingRows() {
        double[][] x = {{-2, 5}, {1, 1}, {0, -3}, {2, 4}, {5, 4}, {7, 1}, {8, 3}};
        double[] y = {4, 1, -2, 7, 5, -2, 3};
        double[][] savedX = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        double[] savedY = y.clone();
        var fits = RegularizedResponseSurfaces.fit(x, y);
        assertEquals(List.of("ridge", "interaction", "quadratic"), List.copyOf(fits.keySet()));
        for (int i = 0; i < x.length; i++) assertArrayEquals(savedX[i], x[i]);
        assertArrayEquals(savedY, y);

        // Independent NumPy reference with ddof=0 at both stages. For each standardized
        // design D solve (D.T @ D + diag(1,1,p,...,p)) b = D.T @ (y - y.mean()).
        double[][] probes = {{-1, -1}, {0, 2}, {4, 2}};
        assertArrayEquals(new double[]{-0.22746680686804233, 2.4858251527696815, 2.0396561096857435},
                predictions(fits.get("ridge"), probes), 1e-12);
        assertArrayEquals(new double[]{0.33791287552260196, 2.5504520207976378, 1.9037683648716184},
                predictions(fits.get("interaction"), probes), 1e-12);
        assertArrayEquals(new double[]{-0.3340784689233467, 2.578323615061079, 2.5490235969458257},
                predictions(fits.get("quadratic"), probes), 1e-12);
    }

    @Test
    void dropsConstantAxesAndOnlyAddsFamiliesWithVariableTerms() {
        double[][] binary = {{-1, 7, -1}, {-1, 7, 1}, {1, 7, -1}, {1, 7, 1}};
        double[] y = Arrays.stream(binary).mapToDouble(a -> 3 + 2 * a[0] + 4 * a[2] + 5 * a[0] * a[2]).toArray();
        var fits = RegularizedResponseSurfaces.fit(binary, y);
        assertEquals(List.of("ridge", "interaction"), List.copyOf(fits.keySet()));
        assertEquals(3, fits.get("ridge").fittedParameterCount());
        assertEquals(4, fits.get("interaction").fittedParameterCount());
        // Orthogonal columns of squared length four make the shrinkage factors explicit.
        assertEquals(3 + 6 * 4.0 / 5 + 5 * 4.0 / 7, fits.get("interaction").predict(new double[]{1, 90, 1}), 1e-12);

        var single = RegularizedResponseSurfaces.fit(new double[][]{{-1}, {0}, {1}}, new double[]{3, 2, 9});
        assertEquals(List.of("ridge", "quadratic"), List.copyOf(single.keySet()));
        assertEquals(14.0 / 3 + 3 * 3.0 / 4 + 4.0 / 5, single.get("quadratic").predict(new double[]{1}), 1e-12);
        assertTrue(RegularizedResponseSurfaces.fit(new double[][]{{7}, {7}}, new double[]{1, 2}).isEmpty());
    }

    @Test
    void treatsSquaresOfBalancedBinaryInputsAsConstantEvenWhenTheMidpointRounds() {
        for (double[] pair : new double[][]{{0.1, 0.2}, {1e16, 1e16 + 2}, {-Double.MAX_VALUE, Double.MAX_VALUE}}) {
            double[][] x = {{pair[0]}, {pair[1]}, {pair[0]}, {pair[1]}};
            var fits = RegularizedResponseSurfaces.fit(x, new double[]{1, 2, 1, 2});
            assertEquals(List.of("ridge"), List.copyOf(fits.keySet()));
            assertArrayEquals(new double[]{1.1, 1.9, 1.1, 1.9}, predictions(fits.get("ridge"), x), 1e-12);
        }
    }

    @Test
    void preservesPredictionsAfterChangesOfOriginAndUnits() {
        double[][] x = {{-3, 2}, {-2, 1}, {-1, -3}, {2, 4}, {3, 2}};
        double[] y = {3, 4, 1, -2, 5};
        double[][] transformed = Arrays.stream(x).map(a -> new double[]{(a[0] + 5) * 1e250, -a[1] * 1e-250})
                .toArray(double[][]::new);
        double[] targets = Arrays.stream(y).map(value -> (value + 1) * 1e250).toArray();
        var original = RegularizedResponseSurfaces.fit(x, y);
        var shifted = RegularizedResponseSurfaces.fit(transformed, targets);
        assertEquals(original.keySet(), shifted.keySet());
        original.forEach((family, model) -> {
            for (int i = 0; i < x.length; i++) {
                assertEquals(model.predict(x[i]), shifted.get(family).predict(transformed[i]) / 1e250 - 1, 1e-12);
            }
        });
    }

    @Test
    void exportsAllTermsAsPortableFormulasEvenWithMorePredictorsThanObservations() {
        var random = new SplittableRandom(2026);
        double[][] x = new double[12][8];
        for (var row : x) Arrays.setAll(row, j -> random.nextDouble(-5, 4) * 1e250);
        double[] y = random.doubles(x.length).toArray();
        var fits = RegularizedResponseSurfaces.fit(x, y);
        assertEquals(45, fits.get("quadratic").fittedParameterCount());
        fits.forEach((family, model) -> {
            assertEquals(family, model.family());
            var formula = model.formula().orElseThrow();
            var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 8);
            for (double[] row : x) {
                assertTrue(Double.isFinite(model.predict(row)));
                assertEquals(model.predict(row), restored.applyAsDouble(row));
            }
        });
        assertTrue(RegularizedResponseSurfaces.fit(new double[12][9], y).isEmpty());
    }

    @Test
    void rejectsMalformedRowsAndNonfiniteMeasurements() {
        double[] y = {1, 2};
        assertThrows(IllegalArgumentException.class, () -> RegularizedResponseSurfaces.fit(new double[0][], y));
        assertThrows(IllegalArgumentException.class, () -> RegularizedResponseSurfaces.fit(new double[][]{{1}, null}, y));
        assertThrows(IllegalArgumentException.class, () -> RegularizedResponseSurfaces.fit(new double[][]{{1}, {2, 3}}, y));
        assertThrows(IllegalArgumentException.class, () -> RegularizedResponseSurfaces.fit(new double[][]{{1}, {Double.NaN}}, y));
        assertThrows(IllegalArgumentException.class, () -> RegularizedResponseSurfaces.fit(new double[][]{{1}, {2}},
                new double[]{1, Double.POSITIVE_INFINITY}));
    }

    private static double[] predictions(EquationModel model, double[][] rows) {
        return Arrays.stream(rows).mapToDouble(model::predict).toArray();
    }
}
