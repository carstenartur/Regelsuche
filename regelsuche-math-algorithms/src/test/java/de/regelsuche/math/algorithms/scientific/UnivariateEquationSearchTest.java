package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class UnivariateEquationSearchTest {
    @Test
    void selectsTheSimplerAffineFormulaFromTheConstructedPreflight() {
        double[][] x = IntStream.range(-16, 16).mapToObj(i -> new double[] {i / 8.0}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
        int[][] folds = ValidationDesign.split(x);
        double[][] fitX = Arrays.stream(folds[0]).mapToObj(i -> x[i]).toArray(double[][]::new);
        double[] fitY = Arrays.stream(folds[0]).mapToDouble(i -> y[i]).toArray();
        var candidates = UnivariateEquationSearch.fit(fitX, fitY);
        var affine = candidates.stream().filter(model -> model.family().equals("affine")).findFirst().orElseThrow();
        var normalized = candidates.stream().filter(model -> model.family().equals("least-squares-degree-1"))
                .findFirst().orElseThrow();
        assertEquals(affine.fittedParameterCount(), normalized.fittedParameterCount());

        var ranked = ModelValidation.rank(candidates, x, y, folds[1], folds[2]);
        assertEquals("affine", ranked.getFirst().model().family());
        var chosen = ModelValidation.parsimonious(ranked, x, y, folds[1], folds[2]).orElseThrow().model();
        assertEquals(affine, chosen);
        for (double value : new double[] {-5, -3.25, -2.125, -.125, .125, 1.375, 3.125, 4.875}) {
            assertEquals(2 * value + 3, chosen.predict(new double[] {value}));
        }
    }

    @Test
    void retainsTheNormalizedFitWhenItResolvesNoiseBetterOnBothHoldouts() {
        double[][] fitX = {{7}, {8}, {9}, {10}, {11}, {12}, {13}};
        // The fixed residuals sum to zero and are orthogonal to the input column.
        // The all-point fit recovers 2*x-17; the first two points instead suggest x-9.5.
        double[] fitY = {-2.5, -1.5, 1, 3, 5, 6.5, 9.5};
        double[][] holdoutX = {{7.5}, {8.5}, {10.5}, {12.5}, {5}, {6}, {14}, {15}};
        double[] holdoutY = {-2, 0, 4, 8, -7, -5, 11, 13};
        int[] interior = {0, 1, 2, 3};
        int[] edge = {4, 5, 6, 7};
        var candidates = UnivariateEquationSearch.fit(fitX, fitY);
        var ranked = ModelValidation.rank(candidates, holdoutX, holdoutY, interior, edge);
        var winner = ranked.getFirst();
        var simpler = ranked.stream().filter(result -> result.model().family().equals("shift"))
                .findFirst().orElseThrow();
        assertEquals("least-squares-degree-1", winner.model().family());
        assertTrue(winner.model().complexity() > simpler.model().complexity());
        assertTrue(winner.interiorNmse() < 1e-20 && winner.edgeNmse() < 1e-20);
        assertTrue(simpler.interiorNmse() > 1e-3 && simpler.edgeNmse() > 1e-3);
        var chosen = ModelValidation.parsimonious(ranked, holdoutX, holdoutY, interior, edge).orElseThrow().model();
        assertEquals(winner.model(), chosen);
        for (int i = 0; i < holdoutX.length; i++) {
            assertEquals(holdoutY[i], chosen.predict(holdoutX[i]), 1e-12);
        }
    }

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
