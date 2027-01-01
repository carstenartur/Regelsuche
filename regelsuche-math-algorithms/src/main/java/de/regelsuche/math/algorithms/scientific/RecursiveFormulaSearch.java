package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Bounded recursive evolution over the portable expression grammar. Every generation can
 * replace, wrap, prune or recombine any subtree, including a subtree created by an earlier
 * generation. A diverse bounded archive preserves both low-error and structurally different
 * survivors. Only fitting error is consulted; the ordinary discovery holdouts are downstream.
 */
public final class RecursiveFormulaSearch implements EquationCandidateProvider {
    private static final ScientificFormula.Op[] UNARY = {ScientificFormula.Op.SIN, ScientificFormula.Op.COS,
        ScientificFormula.Op.TANH, ScientificFormula.Op.EXP, ScientificFormula.Op.LOG,
        ScientificFormula.Op.SQRT, ScientificFormula.Op.ABS};
    private static final ScientificFormula.Op[] BINARY = {ScientificFormula.Op.MULTIPLY,
        ScientificFormula.Op.ADD, ScientificFormula.Op.SUBTRACT, ScientificFormula.Op.DIVIDE};
    private static final Comparator<Entry> ORDER = Comparator
            .comparingDouble((Entry entry) -> Math.max(1e-24, entry.score))
            .thenComparingInt(entry -> entry.model.complexity())
            .thenComparing(entry -> entry.model.expression());

    public RecursiveFormulaSearch() {}

    @Override public String id() { return "recursive_formula"; }

    /** Standalone provider use has its own budget. Discovery recognizes this provider and shares its ledger. */
    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        return search(context).models().stream().map(model -> model.formula().orElseThrow()).toList();
    }

    public record Result(List<EquationModel> models, int proposed, int generations, long evaluations,
                         EquationSearchDiagnostics.Termination termination) {
        public Result {
            models = List.copyOf(models);
            Objects.requireNonNull(termination, "termination");
            if (proposed < 0 || generations < 0 || evaluations < 0) throw new IllegalArgumentException("negative search counters");
        }
    }

    public static Result search(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        return search(context, new FormulaSearchWork(context.budget()), new SearchDiagnostics(false));
    }

    static Result search(EquationCandidateContext context, FormulaSearchWork work, SearchDiagnostics diagnostics) {
        return new Evolution(context, work, diagnostics).run();
    }

    private record Entry(ScientificFormula structure, EquationModel model, double score) {}

    private static final class Evolution {
        private final double[][] x;
        private final double[] y;
        private final List<ScientificFormula> seeds;
        private final EquationCandidateBudget budget;
        private final FormulaSearchWork work;
        private final SearchDiagnostics diagnostics;
        private final Random random;
        private final ScientificFormula.Op[] unary = SearchGrammar.ordered(UNARY, true);
        private final ScientificFormula.Op[] binary = SearchGrammar.ordered(BINARY, false);
        private final Set<Expr> seen = new HashSet<>();
        private final List<ScientificFormula> terminals = new ArrayList<>();
        private List<Entry> archive = new ArrayList<>();

        private Evolution(EquationCandidateContext context, FormulaSearchWork work, SearchDiagnostics diagnostics) {
            x = context.measurements();
            y = context.targets();
            seeds = context.seeds();
            budget = context.budget();
            this.work = work;
            this.diagnostics = diagnostics;
            random = new Random(budget.seed());
            for (int j = 0; j < context.featureCount(); j++) terminals.add(ScientificFormula.input(j));
        }

        private Result run() {
            int beforeCandidates = work.candidates();
            long beforeEvaluations = work.evaluations();
            var initial = diagnostics.stage("recursive_formula", 0);
            for (var seed : seeds) { if (work.stopped()) break; consider(seed, initial); }
            for (var terminal : terminals) { if (work.stopped()) break; consider(terminal, initial); }
            initial.finish();
            archive = survivors(archive, budget.maxPopulation());
            int generations = 0;
            for (int generation = 1; generation <= budget.maxGenerations() && !work.stopped() && !archive.isEmpty(); generation++) {
                var parents = List.copyOf(archive);
                var stage = diagnostics.stage("recursive_formula", generation);
                int remaining = budget.maxCandidates() - (work.candidates() - beforeCandidates);
                int quota = Math.max(1, (remaining + budget.maxGenerations() - generation) / (budget.maxGenerations() - generation + 1));
                // Interleave parents so an early complicated tree cannot consume the whole generation.
                for (int attempt = 0; attempt < quota && !work.stopped(); attempt++) {
                    int parent = attempt % parents.size();
                    int local = attempt / parents.size() + (generation - 1) * 11;
                    var proposal = mutate(parents.get(parent).structure, local, parents);
                    SearchTrace.record("recursive", "MUTATION", proposal, Double.NaN, parents.get(parent).structure);
                    consider(proposal, stage);
                }
                archive = survivors(archive, budget.maxPopulation());
                stage.finish();
                generations++;
            }
            var termination = work.termination();
            if (termination == EquationSearchDiagnostics.Termination.COMPLETED
                    && generations == budget.maxGenerations() && !archive.isEmpty()) {
                termination = EquationSearchDiagnostics.Termination.GENERATION_LIMIT;
            }
            archive.sort(ORDER);
            return new Result(archive.stream().map(Entry::model).toList(), work.candidates() - beforeCandidates,
                    generations, work.evaluations() - beforeEvaluations, termination);
        }

        private void consider(ScientificFormula proposal, SearchDiagnostics.Recorder stage) {
            if (!work.candidate()) return;
            var admission = EquationCandidatePipeline.admit("recursive", proposal, x[0].length, budget, seen, stage);
            if (admission != EquationCandidatePipeline.Admission.ACCEPTED) return;
            var fitted = ScientificFormulaFit.fit("recursive_formula", proposal, x, y, budget, work);
            if (!EquationCandidatePipeline.accepted("recursive", proposal, fitted, stage)) return;
            archive.add(new Entry(proposal, fitted.model().orElseThrow(), fitted.fittingNmse()));
            // The survivor archive never grows with the total candidate budget.
            if (archive.size() > 2 * budget.maxPopulation()) archive = survivors(archive, budget.maxPopulation());
        }

        private ScientificFormula mutate(ScientificFormula parent, int ordinal, List<Entry> parents) {
            var subtrees = FormulaTreeOps.subtrees(parent.tree());
            int position = ordinal % subtrees.size();
            int choice = ordinal / subtrees.size();
            if (ordinal % 8 == 7) {
                position = random.nextInt(subtrees.size());
                choice = binary.length * terminals.size() + unary.length + 4 + random.nextInt(4);
            }
            var subtree = ScientificFormula.fromPortableTree(subtrees.get(position), x[0].length);
            ScientificFormula replacement;
            int arithmetic = binary.length * terminals.size();
            if (choice < arithmetic) {
                var op = binary[choice / terminals.size()];
                var other = terminals.get(choice % terminals.size());
                replacement = subtree.binary(op, other);
            } else if ((choice -= arithmetic) < unary.length) {
                replacement = subtree.unary(unary[choice]);
            } else if ((choice -= unary.length) < 4) {
                replacement = switch (choice) {
                    case 0 -> ScientificFormula.literal(1).multiply(subtree);
                    case 1 -> subtree.add(ScientificFormula.literal(0));
                    case 2 -> subtree.pow(ScientificFormula.literal(2));
                    default -> subtree.pow(ScientificFormula.literal(3));
                };
            } else {
                int kind = Math.floorMod(choice - 4, 4);
                var node = subtrees.get(position);
                if (kind == 0 && node instanceof FunctionExpr function && !function.arguments().isEmpty()) {
                    replacement = ScientificFormula.fromPortableTree(function.arguments().get(random.nextInt(function.arguments().size())), x[0].length);
                } else if (kind == 1 && node instanceof FunctionExpr function && !ScientificFormula.isLiteral(function)) {
                    var left = ScientificFormula.fromPortableTree(function.argument(), x[0].length);
                    if (function.arguments().size() == 1 ? unary.length == 0 : binary.length == 0) return parent;
                    replacement = function.arguments().size() == 1 ? left.unary(unary[random.nextInt(unary.length)])
                            : left.binary(binary[random.nextInt(binary.length)],
                                    ScientificFormula.fromPortableTree(function.arguments().get(1), x[0].length));
                } else {
                    // Typed crossover can transplant an arbitrary fitted subtree from another survivor.
                    var donor = parents.get(random.nextInt(parents.size())).model.formula().orElseThrow();
                    var fragments = FormulaTreeOps.subtrees(donor.tree());
                    replacement = ScientificFormula.fromPortableTree(fragments.get(random.nextInt(fragments.size())), x[0].length);
                    if (kind == 3 && binary.length > 0) replacement = subtree.binary(binary[random.nextInt(binary.length)], replacement);
                }
            }
            var tree = FormulaTreeOps.replace(parent.tree(), position, replacement.tree());
            // Construction is bounded by the current tree and one bounded donor. Oversized offspring
            // are rejected before fitting, and still consume a candidate attempt.
            if (!FormulaTreeOps.withinBounds(tree, x[0].length, budget)) return null;
            return ScientificFormula.fromPortableTree(tree, x[0].length);
        }
    }

    private static List<Entry> survivors(List<Entry> candidates, int limit) {
        var sorted = new ArrayList<>(candidates);
        sorted.sort(ORDER);
        var distinct = new LinkedHashMap<String, Entry>();
        for (var entry : sorted) {
            if (distinct.putIfAbsent(FormulaTreeOps.shape(entry.structure.tree()), entry) != null)
                SearchTrace.record("recursive", "DUPLICATE_SHAPE", entry.model.formula().orElseThrow(), entry.score);
        }
        sorted = new ArrayList<>(distinct.values());
        var kept = new ArrayList<Entry>();
        var niches = new HashSet<String>();
        int elite = Math.max(1, limit / 2);
        for (int i = 0; i < Math.min(elite, sorted.size()); i++) {
            kept.add(sorted.get(i));
            niches.add(niche(sorted.get(i).structure));
        }
        for (var entry : sorted) {
            if (kept.size() >= limit) break;
            if (!kept.contains(entry) && niches.add(niche(entry.structure))) kept.add(entry);
        }
        for (var entry : sorted) {
            if (kept.size() >= limit) break;
            if (!kept.contains(entry)) kept.add(entry);
        }
        if (SearchTrace.active()) for (var entry : sorted) {
            if (!kept.contains(entry)) SearchTrace.record("recursive", "POPULATION_LIMIT",
                    entry.model.formula().orElseThrow(), entry.score);
        }
        kept.sort(ORDER);
        return kept;
    }

    private static String niche(ScientificFormula formula) {
        Expr root = formula.tree();
        String operator = root instanceof FunctionExpr function ? function.name() : "input";
        int axes = 0;
        for (var node : FormulaTreeOps.subtrees(root)) {
            if (node instanceof VariableExpr variable) axes |= 1 << (Integer.parseInt(variable.name().substring(1)));
        }
        return operator + ":" + axes + ":" + FormulaTreeOps.nodes(root) / 4;
    }
}
