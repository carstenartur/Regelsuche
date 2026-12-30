package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FormulaLanguageTest {
    private static double[][] samples() {
        return IntStream.rangeClosed(1, 60).mapToObj(i -> new double[]{i / 80.0}).toArray(double[][]::new);
    }

    private static double[] targets(double[][] x, ScientificFormula f) {
        return Arrays.stream(x).mapToDouble(f).toArray();
    }

    @Test void operatorChoicesAreImmutableAndPreferencesCannotContradictThem() {
        var ops = EnumSet.of(ADD, MULTIPLY);
        var builder = ScientificSearch.builder().allowedOperators(ops).preferredOperators(MULTIPLY);
        ops.clear();
        var language = builder.build().language();
        assertEquals(Set.of(ADD, MULTIPLY), language.allowedOperators());
        assertTrue(language.prefers(MULTIPLY));
        assertThrows(UnsupportedOperationException.class, () -> language.allowedOperators().clear());
        assertThrows(IllegalArgumentException.class, () -> builder.preferredOperators(SIN).build());
        var soft = ScientificSearch.builder().preferredOperators(SIN).build().language();
        assertFalse(soft.restricted());
        assertTrue(soft.allows(input(0).sqrt()));
        assertEquals(FormulaLanguage.unrestricted(), ScientificSearch.builder().build().language());
    }

    @Test void directTangentSurvivesNativeExportAndIsAnExecutableCandidate() {
        var x = samples();
        var target = input(0).tan();
        var search = ScientificSearch.builder().capabilities(Set.of(SearchCapability.ELEMENTARY_FUNCTIONS))
                .allowedOperators(TAN).build();
        var result = search.discover(x, targets(x, target));
        var nativeTan = ScientificNativeProgram.input(0).tan();
        assertEquals(target.tree(), nativeTan.expressionExport().orderedFormula().orElseThrow().tree());
        assertEquals(target.tree(), result.bestFormula().orElseThrow().tree());
        for (var row : x) assertEquals(Math.tan(row[0]), nativeTan.trace(row, 10).prediction());
        assertFalse(search.language().allows(input(0).tanh()));
    }

    @Test void hardLimitsApplyToEveryRankAndRefinementEvenWithExactForbiddenTarget() {
        var x = samples();
        var y = targets(x, input(0).sin());
        for (var allowed : List.of(Set.of(ADD, MULTIPLY), Set.<FormulaOperator>of(), Set.of(COS))) {
            var search = ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION)
                    .allowedOperators(allowed).build();
            var language = search.language();
            var result = search.discover(x, y);
            assertTrue(language.allows(result.bestFormula().orElseThrow()));
            assertFalse(result.run().result().ranked().isEmpty());
            for (var ranked : result.run().result().ranked())
                assertTrue(language.allows(ranked.model().archiveFormula().orElseThrow()));
            for (var entry : result.archive()) {
                assertTrue(language.allows(entry.original()));
                assertTrue(language.allows(entry.selected()));
            }
            assertThrows(IllegalArgumentException.class, () -> search.refine(input(0).sin(), x, y));
            assertTrue(language.allows(search.refine(input(0), x, y).selected()));
        }
    }

    @Test void namedConstantsAreDistinctFromFittedNumericLiterals() {
        var language = ScientificSearch.builder().allowedConstants(FormulaConstant.PI).build().language();
        var pi = literal(4).multiply(literal(1).atan());
        assertTrue(language.allows(pi));
        assertFalse(language.allows(input(0).add(literal(1).exp())));
        assertFalse(language.allows(literal(2).sqrt()));
        assertTrue(language.allows(input(0).multiply(literal(Math.E))));
        assertFalse(ScientificSearch.builder().allowedConstants().build().language().allows(pi));
        assertFalse(ScientificSearch.builder().allowedOperators(MULTIPLY).build().language().allows(pi));
    }

    @Test void providerCanObserveTheLanguageAndForbiddenProposalsNeverReachRefitting() {
        var calls = new AtomicInteger();
        var fits = new AtomicInteger();
        var provider = new EquationCandidateProvider() {
            @Override public String id() { return "operator_test"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                calls.incrementAndGet();
                assertEquals(Set.of(SIN), context.language().allowedOperators());
                assertTrue(SearchGrammar.within(FormulaLanguage.unrestricted(), () ->
                        SearchGrammar.current().allows(input(0).sqrt())));
                assertFalse(SearchGrammar.current().allows(input(0).sqrt()));
                return List.of(input(0).sqrt());
            }
            @Override public void observe(EquationCandidateFeedback feedback) { fits.incrementAndGet(); }
        };
        var x = samples();
        ScientificSearch.builder().capabilities(Set.of()).allowedOperators(SIN).provider(provider)
                .build().discover(x, targets(x, input(0).sqrt()));
        assertEquals(1, calls.get());
        assertEquals(0, fits.get());
        assertEquals(FormulaLanguage.unrestricted(), SearchGrammar.current());
    }

    @Test void strictSelectionDoesNotTrustAnOpaqueModelsDisplayText() {
        var hidden = new EquationModel("custom", "x0", 1, row -> Math.sin(row[0]));
        var language = ScientificSearch.builder().allowedOperators().build().language();
        assertFalse(SearchGrammar.within(language, () -> SearchGrammar.accepts(hidden)));
        assertTrue(SearchGrammar.accepts(hidden));
    }

    @Test void preferenceUsesFittingRowsOnly() {
        var x = samples();
        var y = targets(x, input(0).tan());
        var engine = ScientificSearch.builder().capabilities(Set.of(SearchCapability.ELEMENTARY_FUNCTIONS))
                .preferredOperators(TAN).build();
        var original = engine.discover(x, y);
        assertTrue(original.bestFormula().orElseThrow().expression().contains("tan("));
        var folds = ValidationDesign.split(x);
        for (int i = 1; i < folds.length; i++) for (int j : folds[i]) y[j] += 100 * j;
        var changed = engine.discover(x, y);
        assertEquals(trees(original), trees(changed));
    }

    @Test void aSingleOperatorCanFitAFreeScaleOrAnOffset() {
        var x = samples();
        for (var op : List.of(ADD, SUBTRACT, MULTIPLY)) {
            var f = input(0).binary(ScientificFormula.Op.valueOf(op.name()), literal(3));
            var engine = ScientificSearch.builder().capabilities(Set.of(SearchCapability.ELEMENTARY_FUNCTIONS))
                    .allowedOperators(op).build();
            var model = engine.discover(x, targets(x, f)).bestFormula().orElseThrow();
            assertTrue(engine.language().allows(model));
            for (var row : x) assertEquals(f.applyAsDouble(row), model.applyAsDouble(row), 1e-12);
        }
    }

    @Test void sparsePowersUseFreshMultiplicationColumnsWhenPowerIsExcluded() {
        var x = samples();
        var language = ScientificSearch.builder().allowedOperators(MULTIPLY).build().language();
        var columns = SearchGrammar.within(language, () -> SparseAdditiveSearch.fixedDictionary(x));
        var input = input(0);
        var square = input.multiply(input);
        var fourth = square.multiply(square);
        var powers = columns.stream().map(c -> (ScientificFormula) c.evaluate()).toList();
        assertTrue(powers.stream().allMatch(language::allows));
        assertTrue(powers.stream().anyMatch(f -> f.tree().equals(fourth.tree())));
        assertTrue(powers.stream().anyMatch(f -> f.tree().equals(fourth.multiply(input).tree())));
    }

    @Test void separableLogarithmsAreCheckableEvenWithPowerExcluded() {
        var x = IntStream.range(1, 96).mapToObj(i -> new double[]{0.2 + i % 11 / 15.0,
                1.0 + i % 17 / 19.0}).toArray(double[][]::new);
        var target = input(0).multiply(input(1).log()).exp();
        var engine = ScientificSearch.builder().capabilities(Set.of(SearchCapability.SEPARABLE_FUNCTIONS,
                SearchCapability.SEPARABLE_CONSTRAINTS)).allowedOperators(ADD, MULTIPLY, EXP, LOG).build();
        var result = engine.discover(x, targets(x, target));
        var model = result.bestFormula().orElseThrow();
        assertTrue(engine.language().allows(model));
        for (var row : x) assertEquals(target.applyAsDouble(row), model.applyAsDouble(row), 1e-11);
    }

    @Test void preferenceRequiresPredictiveValueWithoutRefittingScaleAndOffset() {
        var x = samples();
        var preference = ScientificSearch.builder().preferredOperators(SIN).build().language();
        var unsuitable = targets(x, input(0).sin().add(literal(100)));
        assertTrue(SearchGrammar.within(preference, () ->
                LanguageCandidates.generate(x, unsuitable, EquationSearchDeadline.unlimited())).isEmpty());
        var suitable = targets(x, input(0).sin());
        var models = SearchGrammar.within(preference, () ->
                LanguageCandidates.generate(x, suitable, EquationSearchDeadline.unlimited()));
        assertEquals(1, models.size());
        assertEquals(0, models.getFirst().fittedParameterCount());
        assertEquals(input(0).sin().tree(), models.getFirst().archiveFormula().orElseThrow().tree());
    }

    @Test void denseHornerFillsMissingDegreesWhenPowerIsExcluded() {
        var language = ScientificSearch.builder().allowedOperators(ADD, MULTIPLY).build().language();
        long[] numerators = {1, 0, -4, 0, 4};
        long[] denominators = {1, 1, 1, 1, 1};
        var standard = ExactObservedPolynomial.formula(numerators, denominators, 0);
        var dense = SearchGrammar.within(language, () ->
                ExactObservedPolynomial.formula(numerators, denominators, 0));
        assertFalse(language.allows(standard));
        assertTrue(language.allows(dense));
        for (int i = -10; i <= 10; i++) {
            double[] row = {i / 4.0};
            assertEquals(standard.applyAsDouble(row), dense.applyAsDouble(row));
        }
    }

    private static Set<String> trees(ScientificSearch.Result result) {
        return result.run().result().ranked().stream().map(r -> r.model().expression())
                .collect(java.util.stream.Collectors.toSet());
    }
}
