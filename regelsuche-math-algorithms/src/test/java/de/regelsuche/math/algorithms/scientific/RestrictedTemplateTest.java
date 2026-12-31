package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RestrictedTemplateTest {
    @Test void positiveBaseKeepsItsLogarithmAndBindsTheCorrectColumn() {
        var x = IntStream.rangeClosed(-4, 12).mapToObj(i -> new double[]{1, i}).toArray(double[][]::new);
        var y = Arrays.stream(x).mapToDouble(row -> 3 * Math.pow(2, row[1])).toArray();
        var search = ScientificSearch.builder().capabilities(Set.of(SearchCapability.UNIVARIATE))
                .allowedOperators(EXP, LOG, MULTIPLY).build();
        var result = search.discover(x, y);
        var model = result.run().result().best().orElseThrow().model();
        assertEquals("geometric-sequence", model.family());
        var formula = model.archiveFormula().orElseThrow();
        assertTrue(search.language().allows(formula));
        assertEquals(formula.expression(), model.expression());
        assertTrue(model.expression().contains("exp("));
        assertTrue(model.expression().contains("log("));
        assertTrue(model.expression().contains("x1"));
        assertEquals(3 * Math.pow(2, 1.5), model.predict(new double[]{-5, 1.5}), 1e-12);
    }

    @Test void geometricFallbackRequiresAllThreeOperatorsAndLeavesPowerIntact() {
        var points = IntStream.rangeClosed(0, 5)
                .mapToObj(i -> new ScalarTemplateRegression.Sample(i, i, Math.pow(2, i))).toList();
        for (var allowed : List.of(Set.of(EXP, MULTIPLY), Set.of(LOG, MULTIPLY), Set.of(EXP, LOG))) {
            var language = ScientificSearch.builder().allowedOperators(allowed).build().language();
            var fits = SearchGrammar.within(language, () -> ScalarTemplateRegression.fit(points, 2));
            assertTrue(fits.stream().noneMatch(fit -> fit.templateName().equals("geometric-sequence")));
        }
        var language = ScientificSearch.builder().allowedOperators(POWER, EXP, LOG, MULTIPLY).build().language();
        var fits = SearchGrammar.within(language, () -> ScalarTemplateRegression.fit(points, 2));
        assertTrue(fits.stream().anyMatch(fit -> fit.expression().equals("1 * 2^x")));
    }

    @Test void positiveRootFactorFitsASeparableProductWithOrWithoutDivision() {
        var x = rows();
        for (var allowed : List.of(Set.of(ADD, MULTIPLY, COS, EXP, LOG, DIVIDE),
                                   Set.of(ADD, MULTIPLY, COS, EXP, LOG))) {
            var search = ScientificSearch.builder().capabilities(Set.of(SearchCapability.SEPARABLE_FUNCTIONS))
                    .allowedOperators(allowed).build();
            var result = search.discover(x, targets(x));
            var model = result.run().result().best().orElseThrow().model();
            assertEquals("separable_product", model.family());
            assertTrue(search.language().allows(model.archiveFormula().orElseThrow()));
            assertTrue(model.expression().contains("log(x0)"));
            assertEquals(7 + 4 * Math.cos(0.7), model.predict(new double[]{4, 0.7}), 1e-12);
        }
    }

    @Test void zeroOutsideScreenRejectsLogRootButStillSupportsOrdinarySquareRoot() {
        var x = rows();
        x[1][0] = 0; // 48 screening rows out of 96 omit this odd index.
        var y = targets(x);
        var language = ScientificSearch.builder().allowedOperators(ADD, MULTIPLY, COS, EXP, LOG, DIVIDE)
                .build().language();
        var fits = SearchGrammar.within(language, () -> SeparableEquationSearch.fit(x, y));
        assertTrue(fits.stream().noneMatch(fit -> fit.expression().contains("log(x0)")));
        assertTrue(SeparableEquationSearch.fit(x, y).stream().anyMatch(fit ->
                fit.family().equals("separable_product") && fit.expression().contains("sqrt(x0)")
                        && fit.predict(x[1]) == y[1]));
    }

    @Test void productsWithFractionalAndNegativePowersSurviveTheFamilyGate() {
        var x = IntStream.range(0, 96).mapToObj(i ->
                new double[]{0.4 + (i % 7) * 0.3, 0.2 + (i % 13) * 0.25}).toArray(double[][]::new);
        var y = Arrays.stream(x).mapToDouble(r -> 2.5 * Math.pow(r[0], 1.5) / (r[1] * r[1])).toArray();
        var search = ScientificSearch.builder().capabilities(Set.of(SearchCapability.POWER_PRODUCTS))
                .allowedOperators(EXP, LOG, MULTIPLY, DIVIDE).build();
        var result = search.discover(x, y).run().result();
        var model = result.best().orElseThrow().model();
        assertTrue(search.language().allows(model.archiveFormula().orElseThrow()));
        assertEquals(5, model.predict(new double[]{4, 2}), 1e-10);
        assertEquals(0.625, model.predict(new double[]{1, -2}), 1e-10);
    }

    @Test void composedRootIsProposedOnlyForStrictlyPositiveFittingArguments() {
        var x = IntStream.range(0, 48).mapToObj(i ->
                new double[]{-1 - i % 7, -2 - i % 11}).toArray(double[][]::new);
        var y = Arrays.stream(x).mapToDouble(r -> Math.sqrt(-r[0] - r[1])).toArray();
        var language = ScientificSearch.builder().allowedOperators(ADD, SUBTRACT, EXP, LOG, DIVIDE)
                .build().language();
        var candidates = SearchGrammar.within(language,
                () -> LanguageCandidates.generate(x, y, EquationSearchDeadline.unlimited()));
        assertTrue(candidates.stream().anyMatch(m -> m.expression().contains("log(")
                && Math.abs(m.predict(new double[]{-7, -9}) - 4) < 1e-12
                && Math.abs(m.predict(new double[]{-7, -2}) - 3) < 1e-12));
        x[0] = new double[]{1, -1};
        y[0] = 0;
        var withZero = SearchGrammar.within(language,
                () -> LanguageCandidates.generate(x, y, EquationSearchDeadline.unlimited()));
        assertTrue(withZero.stream().noneMatch(m -> m.expression().contains("exp(")
                && m.expression().contains("log(")
                && Math.abs(m.predict(new double[]{-7, -9}) - 4) < 1e-12
                && Math.abs(m.predict(new double[]{-7, -2}) - 3) < 1e-12));
    }

    private static double[][] rows() {
        return IntStream.range(0, 96).mapToObj(i -> new double[]{0.2 + i % 11 / 3.0, i % 17 / 3.0 - 2})
                .toArray(double[][]::new);
    }

    private static double[] targets(double[][] rows) {
        return Arrays.stream(rows).mapToDouble(r -> 7 + 2 * Math.sqrt(r[0]) * Math.cos(r[1])).toArray();
    }
}
