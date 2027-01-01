package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScientificFragmentSearchTest {
    @Test void learnedFragmentIsRefittedOnANewOuterFormulaAndUpdatesOnlyConsumedActions() {
        var archive = archive();
        var provider = new ScientificFragmentSearch(archive, List.of(ScientificLawArchive.Unit.ANONYMOUS),
                ScientificSearchMemory.empty(), true);
        var x = ScientificFormulaFitTest.rows(64, 1, 823, 0.8);
        var y = ScientificFormulaFitTest.values(literal(1.3).add(input(0).multiply(literal(1.2)).exp().sin()
                .multiply(literal(2.1))), x);
        var budget = new EquationCandidateBudget(64, 63, 12, 12, 24, 3_000_000, 16, 0, 832);
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), List.of(provider), budget);
        assertTrue(result.ranked().stream().anyMatch(r -> r.model().family().equals("provider_learned_fragments")
                && Math.max(r.interiorNmse(), r.edgeNmse()) < 1e-8));
        long fits = result.diagnostics().stages().stream().filter(s -> s.generator().equals("provider_learned_fragments"))
                .mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
        assertEquals(fits, provider.memory().statistics().stream().mapToLong(ScientificSearchMemory.Statistic::attempts).sum());
        assertFalse(provider.memory().statistics().isEmpty());
    }

    @Test void holdoutPerturbationsCannotChangeLearnedMemory() {
        var x = ScientificFormulaFitTest.rows(60, 1, 539, 0.6);
        var y = ScientificFormulaFitTest.values(input(0).exp().sin(), x);
        var altered = y.clone();
        var folds = ValidationDesign.split(x);
        for (int fold = 1; fold < 3; fold++) for (int row : folds[fold]) altered[row] += 100 + row;
        var first = new ScientificFragmentSearch(archive(), List.of(ScientificLawArchive.Unit.ANONYMOUS),
                ScientificSearchMemory.empty(), true);
        var second = new ScientificFragmentSearch(archive(), List.of(ScientificLawArchive.Unit.ANONYMOUS),
                ScientificSearchMemory.empty(), true);
        var budget = new EquationCandidateBudget(24, 63, 12, 12, 10, 800_000, 12, 0, 23);
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), List.of(first), budget);
        ScientificEquationSearch.discoverWithOptions(x, altered, EquationSearchOptions.standard(), List.of(second), budget);
        assertFalse(first.memory().statistics().isEmpty());
        assertEquals(first.memory(), second.memory());
    }

    @Test void historicalUtilityChangesTheFirstActionAndFrozenRunsDoNotLearn() {
        var statistics = List.of(
                new ScientificSearchMemory.Statistic(ScientificSearchMemory.Action.REUSE, 20, 1, 20_000),
                new ScientificSearchMemory.Statistic(ScientificSearchMemory.Action.ADD, 20, 1, 20_000),
                new ScientificSearchMemory.Statistic(ScientificSearchMemory.Action.MULTIPLY, 20, 20, 20_000),
                new ScientificSearchMemory.Statistic(ScientificSearchMemory.Action.COMPOSE, 20, 1, 20_000));
        var memory = new ScientificSearchMemory(statistics);
        assertEquals(ScientificSearchMemory.Action.MULTIPLY, memory.priorities().getFirst());
        var provider = new ScientificFragmentSearch(archive(), List.of(ScientificLawArchive.Unit.ANONYMOUS), memory, false);
        var budget = new EquationCandidateBudget(1, 63, 12, 12, 10, 200_000, 4, 0, 92);
        var x = ScientificFormulaFitTest.rows(40, 1, 739, 0.5);
        var y = ScientificFormulaFitTest.values(input(0).exp().sin().multiply(input(0)), x);
        var proposals = provider.propose(new EquationCandidateContext(x, y, List.of(), budget));
        assertEquals(1, proposals.size());
        assertEquals(0, proposals.getFirst().applyAsDouble(new double[] {0}), 0);
        var fit = ScientificFormulaFit.fit(proposals.getFirst(), x, y, budget);
        provider.observe(new EquationCandidateFeedback(proposals.getFirst(), fit));
        assertEquals(memory, provider.memory());
    }

    @Test void onlyIssuedProposalsCanUpdateMemoryAndUntriedActionsRemainExplorable() {
        var provider = new ScientificFragmentSearch(archive(), List.of(ScientificLawArchive.Unit.ANONYMOUS),
                ScientificSearchMemory.empty(), true);
        var failed = new ScientificFormulaFit.Result(Optional.empty(), ScientificFormulaFit.Status.NONFINITE_DOMAIN,
                2, 0, 13, Double.POSITIVE_INFINITY);
        provider.observe(new EquationCandidateFeedback(input(0), failed));
        assertEquals(ScientificSearchMemory.empty(), provider.memory());
        var memory = ScientificSearchMemory.empty().observe(ScientificSearchMemory.Action.REUSE, failed);
        assertEquals(ScientificSearchMemory.Action.ADD, memory.priorities().getFirst());
        assertEquals(13, memory.statistics().getFirst().evaluations());
    }

    @Test void eachFragmentGetsAFirstCombinationBeforeAdditionalSeedsConsumeTheAllowance() {
        var x = input(0);
        var laws = new java.util.ArrayList<ScientificLawArchive.Entry>();
        var motifs = List.of(x.multiply(literal(.7)).exp().sin(), x.multiply(literal(.8)).sin().exp(), x.tanh().exp());
        for (int i = 0; i < motifs.size(); i++) {
            laws.add(entry("left-" + i, motifs.get(i).add(x)));
            laws.add(entry("right-" + i, motifs.get(i).multiply(x)));
        }
        var learned = ScientificFragmentArchive.learn(new ScientificLawArchive(laws), ScientificFragmentArchive.Limits.standard()).archive();
        var units = List.of(ScientificLawArchive.Unit.ANONYMOUS);
        var mapped = learned.propose(units, 128, 4096);
        var provider = new ScientificFragmentSearch(learned, units, ScientificSearchMemory.empty(), false);
        var rows = ScientificFormulaFitTest.rows(32, 1, 892, .7);
        var targets = ScientificFormulaFitTest.values(x, rows);
        var budget = new EquationCandidateBudget(Math.min(4096, 4 * mapped.size()), 127, 20, 12, 8, 1_000_000, 16, 0, 29);
        var proposals = provider.propose(new EquationCandidateContext(rows, targets,
                List.of(x.sin(), x.cos(), x.exp(), x.tanh()), budget));
        var trees = proposals.stream().map(ScientificFormula::portableTree).toList();
        for (var fragment : mapped) {
            assertTrue(trees.contains(fragment.formula().multiply(x).portableTree()), fragment.key());
        }
    }

    private static ScientificFragmentArchive archive() {
        var shape = input(0).multiply(literal(0.9)).exp().sin();
        var shifted = input(0).multiply(literal(1.1)).exp().sin();
        return ScientificFragmentArchive.learn(new ScientificLawArchive(List.of(
                entry("prior-addition", shape.add(literal(4))), entry("prior-product", shifted.multiply(input(0))))),
                ScientificFragmentArchive.Limits.standard()).archive();
    }

    private static ScientificLawArchive.Entry entry(String id, ScientificFormula formula) {
        return new ScientificLawArchive.Entry(id, List.of(ScientificLawArchive.Unit.ANONYMOUS),
                new EquationModel("prior", formula.expression(), formula.boundedOperationCount(), 0, formula));
    }
}
