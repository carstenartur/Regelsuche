package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class UnivariateEquationSearchTest {
    @Test
    void keepsTwoObservationallyEquivalentCubicsThatDisagreeOffTheSampleCurve() {
        double[][] x = new double[41][2];
        double[] y = new double[41];
        for (int i = 0; i < x.length; i++) {
            double z = (i - 20) / 10.0;
            x[i][0] = z;
            x[i][1] = 1024 + 8 * z;
            y[i] = z * z * z - 2 * z + 5 + Math.sin(i) * 1e-5;
        }
        var cubics = UnivariateEquationSearch.fit(x, y).stream()
                .filter(m -> m.family().equals("least-squares-degree-3")).toList();
        assertEquals(2, cubics.size());
        for (EquationModel candidate : cubics) {
            assertEquals(9, candidate.predict(new double[] {2, 1040}), 1e-4);
        }
        assertTrue(Math.abs(cubics.get(0).predict(new double[] {2, 1024})
                - cubics.get(1).predict(new double[] {2, 1024})) > 3.9);
    }

    @Test
    void evaluatesThePrintedPolynomialInItsPublishedOrderNearCancellation() {
        var points = java.util.stream.IntStream.rangeClosed(-1, 2)
                .mapToObj(i -> new ScalarTemplateRegression.Sample(i + 1, i, Math.pow(i - 1000.0, 3)))
                .toList();
        var fit = ScalarTemplateRegression.fit(points, 4).stream()
                .filter(f -> f.templateName().equals("polynomial-degree-3")).findFirst().orElseThrow();
        assertEquals("x^3 - 3000 * x^2 + 3000000 * x - 1000000000", fit.expression());
        double x = 1000.00001;
        double published = Math.pow(x, 3) - 3000 * Math.pow(x, 2) + 3000000 * x - 1000000000;
        assertEquals(published, fit.evaluator().applyAsDouble(x));
    }

    @Test
    void allPointFitRetainsSmallPhysicalScalesIndependentlyOfLegacyFormatting() {
        double[][] x = {{-4}, {-2}, {-1}, {0}, {1}, {2}, {4}};
        double[] y = {-6.4e-19, -3.2e-19, -1.6e-19, 0, 1.6e-19, 3.2e-19, 6.4e-19};
        var fitted = UnivariateEquationSearch.fit(x, y).stream()
                .filter(model -> model.family().equals("least-squares-degree-1")).findFirst().orElseThrow();
        assertEquals(1.6e-18, fitted.predict(new double[] {10}), 1e-32);
    }

    @Test
    void largeIntegralDoublesSurviveThePrintedTemplate() {
        double scale = 1e30;
        var points = List.of(new ScalarTemplateRegression.Sample(2, 1, scale),
                new ScalarTemplateRegression.Sample(4, 2, 2 * scale));
        var fit = ScalarTemplateRegression.fit(points, 2).stream()
                .filter(f -> f.templateName().equals("scale")).findFirst().orElseThrow();
        assertEquals(points, fit.supportingSamples());
        assertEquals("1.0E30 * x", fit.expression());
        assertEquals(3 * scale, fit.evaluator().applyAsDouble(3));
        assertEquals("-1.0E30", ScalarTemplateRegression.format(-scale));
    }

    @Test
    void returnsFiniteAlternativesForRepeatedCoordinatesAndAConstantTarget() {
        double[][] x = {{3, 1}, {3, 1}, {3, 1}, {3, 1}, {3, 1}};
        double[] y = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        var models = UnivariateEquationSearch.fit(x, y);
        assertTrue(models.stream().anyMatch(model -> model.predict(x[0]) == Double.MAX_VALUE));
        assertTrue(models.stream().noneMatch(model -> model.family().startsWith("least-squares")));
    }
}
