package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class EquationCandidatePipelineTest {
    @Test void changingOnlyHoldoutLabelsCannotChangeProviderInputsOrFitWork() {
        var x = ScientificFormulaFitTest.rows(80, 2, 173, 1);
        var y = ScientificFormulaFitTest.values(input(0).sin().add(input(1).cos()), x);
        var changed = y.clone();
        int[][] folds = ValidationDesign.split(x);
        for (int fold = 1; fold < 3; fold++) for (int row : folds[fold]) changed[row] += 100 + row;
        var snapshots = new ArrayList<EquationCandidateContext>();
        var feedback = new ArrayList<EquationCandidateFeedback>();
        EquationCandidateProvider provider = new EquationCandidateProvider() {
            @Override public String id() { return "observation_boundary"; }
            @Override public void observe(EquationCandidateFeedback observation) { feedback.add(observation); }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                snapshots.add(context);
                context.measurements()[0][0] = 9999;
                context.targets()[0] = 9999;
                return List.of(input(0).sin().add(input(1).cos()));
            }
        };
        var budget = new EquationCandidateBudget(8, 63, 12, 12, 8, 500_000, 8, 2, 11);
        var first = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), List.of(provider), budget);
        var second = ScientificEquationSearch.discoverWithOptions(x, changed, EquationSearchOptions.standard(), List.of(provider), budget);
        assertEquals(2, snapshots.size());
        assertEquals(2, feedback.size());
        assertEquals(feedback.get(0).fit().fittingNmse(), feedback.get(1).fit().fittingNmse());
        assertEquals(feedback.get(0).fit().evaluations(), feedback.get(1).fit().evaluations());
        assertEquals(feedback.get(0).fit().model().orElseThrow().expression(),
                feedback.get(1).fit().model().orElseThrow().expression());
        assertArrayEquals(snapshots.get(0).targets(), snapshots.get(1).targets());
        assertTrue(Arrays.deepEquals(snapshots.get(0).measurements(), snapshots.get(1).measurements()));
        assertEquals(snapshots.get(0).seeds().stream().map(ScientificFormula::expression).toList(),
                snapshots.get(1).seeds().stream().map(ScientificFormula::expression).toList());
        assertEquals(folds[0].length, snapshots.getFirst().observationCount());
        for (int i = 0; i < folds[0].length; i++) {
            assertArrayEquals(x[folds[0][i]], snapshots.getFirst().measurements()[i]);
            assertEquals(y[folds[0][i]], snapshots.getFirst().targets()[i]);
        }
        assertEquals(stage(first, "provider_observation_boundary").evaluations(), stage(second, "provider_observation_boundary").evaluations());
    }

    @Test void undefinedHoldoutIsRejectedByTheExistingValidator() {
        var x = new double[64][1];
        var y = new double[64];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i == 0 ? -1 : 0.1 + i * 0.1;
            y[i] = i == 0 ? 9 : Math.log(x[i][0]);
        }
        var provider = provider("domain", List.of(input(0).log()), new AtomicInteger());
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateBudget.standard());
        assertEquals(1, stage(result, "provider_domain").accepted());
        assertTrue(result.ranked().stream().noneMatch(r -> r.model().family().equals("provider_domain")));
        assertTrue(stage(result, "additional_validation").rejections()
                .getOrDefault(EquationSearchDiagnostics.Rejection.VALIDATION, 0L) >= 1);
    }

    @Test void allProvidersShareOneEvaluationAllowance() {
        var x = ScientificFormulaFitTest.rows(64, 1, 257, 1);
        var y = ScientificFormulaFitTest.values(input(0).sin(), x);
        var calls = new AtomicInteger();
        var proposals = List.of(input(0), input(0).sin(), input(0).cos());
        var providers = List.of(provider("a", proposals, calls), provider("b", proposals, calls), provider("c", proposals, calls));
        var budget = new EquationCandidateBudget(20, 31, 8, 8, 8, 600, 8, 3, 83);
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), providers, budget);
        assertEquals(1, calls.get());
        assertEquals(EquationSearchDiagnostics.Termination.EVALUATION_LIMIT, result.diagnostics().termination());
        assertTrue(result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum() <= 600);
    }

    @Test void zeroCandidateBudgetPreservesDefaultPortfolioAndDoesNotInvokeProviders() {
        var x = ScientificFormulaFitTest.rows(48, 1, 83, 1);
        var y = ScientificFormulaFitTest.values(input(0).sin(), x);
        var plain = ScientificEquationSearch.discover(x, y);
        var calls = new AtomicInteger();
        var budget = new EquationCandidateBudget(0, 31, 8, 8, 8, 1_000, 8, 2, 7);
        var bounded = ScientificEquationSearch.discoverWithOptions(x, y,
                EquationSearchOptions.standard().withRecursiveFormulaSearch(budget),
                List.of(provider("unused", List.of(input(0).exp()), calls)), budget);
        assertEquals(0, calls.get());
        assertEquals(plain.ranked().stream().map(r -> r.model().expression()).toList(),
                bounded.ranked().stream().map(r -> r.model().expression()).toList());
        assertEquals(EquationSearchDiagnostics.Termination.CANDIDATE_LIMIT, bounded.diagnostics().termination());
        assertTrue(EquationSearchOptions.standard().recursiveSearch().isEmpty());
    }

    @Test void recursiveBudgetSurvivesExistingOptionCopiesAndOldConstructorRemainsAvailable() {
        var budget = EquationCandidateBudget.standard();
        var options = EquationSearchOptions.standard().withRecursiveFormulaSearch(budget).withOutputPowers()
                .withOuterFunctions().withSignalDiagnostics().withDynamicSignalDiagnostics().withForwardSearch()
                .withSharedSubexpressions().withSeparableConstraints().withTransferSources(List.of())
                .withRoundedRationalLaws(1e-8).withStableFormulaCandidates()
                .withAdaptiveSearch(new EquationSearchBudget(0, 0, 32, 1));
        assertEquals(budget, options.recursiveSearch().orElseThrow());
        var old = new EquationSearchOptions(false, false, Optional.empty(), Optional.empty(), false, false, false,
                Set.of(), List.of(), OptionalDouble.empty(), Optional.empty(), Optional.empty());
        assertTrue(old.recursiveSearch().isEmpty());
    }

    @Test void providerFailureAndMalformedProposalAreDiagnosedWithoutExposingExceptionContent() {
        var x = ScientificFormulaFitTest.rows(32, 1, 53, 1);
        var y = ScientificFormulaFitTest.values(input(0), x);
        EquationCandidateProvider broken = new EquationCandidateProvider() {
            @Override public String id() { return "broken"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                throw new IllegalStateException("private credential value");
            }
        };
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(broken, provider("invalid", List.of(input(7)), new AtomicInteger())), EquationCandidateBudget.standard());
        assertEquals(1, stage(result, "provider_broken").rejections().get(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE));
        assertEquals(1, stage(result, "provider_invalid").rejections().get(EquationSearchDiagnostics.Rejection.INVALID_FORMULA));
        assertFalse(result.diagnostics().toString().contains("private credential value"));
    }

    private static EquationSearchDiagnostics.Stage stage(EquationSearchResult result, String generator) {
        return result.diagnostics().stages().stream().filter(s -> s.generator().equals(generator)).findFirst().orElseThrow();
    }

    private static EquationCandidateProvider provider(String id, List<ScientificFormula> proposals, AtomicInteger calls) {
        return new EquationCandidateProvider() {
            @Override public String id() { return id; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                calls.incrementAndGet();
                return proposals;
            }
        };
    }
}
