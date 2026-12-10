package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reuses fragments learned from prior experiments, ordered by fitting-only historical utility.
 * One instance belongs to one sequential experiment stream; use frozen snapshots for parallel runs.
 * Unit alignment applies to reused inputs; arithmetic composition is not a dimensional proof.
 */
public final class ScientificFragmentSearch implements EquationCandidateProvider {
    private final ScientificFragmentArchive archive;
    private final List<ScientificLawArchive.Unit> units;
    private final boolean learning;
    private ScientificSearchMemory memory;
    private final Map<Expr, ScientificSearchMemory.Action> pending = new LinkedHashMap<>();

    public ScientificFragmentSearch(ScientificFragmentArchive archive, List<ScientificLawArchive.Unit> units,
            ScientificSearchMemory memory, boolean learning) {
        this.archive = Objects.requireNonNull(archive, "archive");
        this.units = List.copyOf(units);
        if (units.isEmpty() || units.size() > 8) throw new IllegalArgumentException("one to eight input units required");
        this.memory = Objects.requireNonNull(memory, "memory");
        this.learning = learning;
    }

    @Override public String id() { return "learned_fragments"; }
    public ScientificSearchMemory memory() { return memory; }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        pending.clear();
        if (context.featureCount() != units.size()) throw new IllegalArgumentException("fragment units do not match inputs");
        int maximum = Math.min(4096, context.budget().maxCandidates());
        if (maximum == 0 || context.budget().maxEvaluations() == 0) return List.of();
        var fragments = archive.propose(units, Math.min(128, maximum), 4096);
        var seeds = seeds(context);
        var groups = proposals(fragments, seeds, context, maximum);
        var result = new ArrayList<ScientificFormula>();
        // Interleave action groups so a large fragment archive cannot monopolize a modest allowance.
        int rounds = groups.values().stream().mapToInt(List::size).max().orElse(0);
        var actions = memory.priorities();
        for (int position = 0; position < rounds && result.size() < maximum; position++) {
            addRound(groups, actions, position, maximum, result);
        }
        return List.copyOf(result);
    }

    private void addRound(Map<ScientificSearchMemory.Action, List<ScientificFormula>> groups,
            List<ScientificSearchMemory.Action> actions, int position, int maximum, List<ScientificFormula> result) {
        for (var action : actions) {
            var group = groups.get(action);
            if (position >= group.size() || result.size() == maximum) continue;
            var formula = group.get(position);
            if (pending.putIfAbsent(formula.tree(), action) == null) { result.add(formula); }
        }
    }

    private static List<ScientificFormula> seeds(EquationCandidateContext context) {
        var result = new ArrayList<ScientificFormula>();
        for (int column = 0; column < context.featureCount(); column++) result.add(ScientificFormula.input(column));
        context.seeds().stream().limit(8).forEach(result::add);
        return result;
    }

    private static Map<ScientificSearchMemory.Action, List<ScientificFormula>> proposals(
            List<ScientificFragmentArchive.Proposal> fragments, List<ScientificFormula> seeds,
            EquationCandidateContext context, int maximum) {
        var groups = new EnumMap<ScientificSearchMemory.Action, List<ScientificFormula>>(ScientificSearchMemory.Action.class);
        for (var action : ScientificSearchMemory.Action.values()) groups.put(action, new ArrayList<>());
        for (var fragment : fragments) {
            admit(groups.get(ScientificSearchMemory.Action.REUSE), fragment.formula(), context, maximum);
        }
        // Cover distinct fragments before spending further combinations on any one fragment.
        for (var seed : seeds) for (var fragment : fragments) {
            addCombinations(groups, fragment.formula(), seed, context, maximum);
        }
        return groups;
    }

    private static void addCombinations(Map<ScientificSearchMemory.Action, List<ScientificFormula>> groups,
            ScientificFormula fragment, ScientificFormula seed, EquationCandidateContext context, int maximum) {
        admit(groups.get(ScientificSearchMemory.Action.ADD), fragment.add(seed), context, maximum);
        admit(groups.get(ScientificSearchMemory.Action.MULTIPLY), fragment.multiply(seed), context, maximum);
        // Replace each measured coordinate in turn; the common fitter refines all free constants jointly.
        for (int axis = 0; axis < context.featureCount(); axis++) {
            var inputs = new ScientificFormula[context.featureCount()];
            for (int column = 0; column < inputs.length; column++) inputs[column] = ScientificFormula.input(column);
            inputs[axis] = seed;
            admit(groups.get(ScientificSearchMemory.Action.COMPOSE), fragment.withInputs(inputs), context, maximum);
        }
    }

    private static void admit(List<ScientificFormula> group, ScientificFormula formula,
            EquationCandidateContext context, int maximum) {
        if (group.size() < maximum && FormulaTreeOps.withinBounds(formula, context.featureCount(), context.budget())) {
            group.add(formula);
        }
    }

    @Override public void observe(EquationCandidateFeedback feedback) {
        Objects.requireNonNull(feedback, "feedback");
        var action = pending.remove(feedback.proposal().tree());
        if (learning && action != null) memory = memory.observe(action, feedback.fit());
    }
}
