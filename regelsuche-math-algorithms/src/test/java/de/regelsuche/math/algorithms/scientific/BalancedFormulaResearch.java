package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;

/** Research-only alternative schedule; never loaded by a production search profile. */
final class BalancedFormulaResearch {
    enum Mode { BALANCED, WARM }
    private static final ScientificFormula.Op[] UNARY = {ScientificFormula.Op.SIN, ScientificFormula.Op.COS,
        ScientificFormula.Op.TANH, ScientificFormula.Op.EXP, ScientificFormula.Op.LOG,
        ScientificFormula.Op.SQRT, ScientificFormula.Op.ABS};
    private static final ScientificFormula.Op[] BINARY = {ScientificFormula.Op.MULTIPLY,
        ScientificFormula.Op.ADD, ScientificFormula.Op.SUBTRACT, ScientificFormula.Op.DIVIDE};
    private record Entry(ScientificFormula structure, EquationModel model, double error) {}
    private static final Comparator<Entry> ORDER = Comparator.comparingDouble((Entry e) -> Math.max(1e-24, e.error))
            .thenComparingInt(e -> e.model.complexity()).thenComparing(e -> e.model.expression());

    private BalancedFormulaResearch() {}

    static RecursiveFormulaSearch.Result search(EquationCandidateContext context, Mode mode) {
        return new Run(context, mode).search();
    }

    static int action(int attempt, int generation, int actions) {
        return Math.floorMod(attempt + 3 * (generation - 1), actions);
    }

    private static final class Run {
        private final double[][] x;
        private final double[] y;
        private final EquationCandidateContext context;
        private final EquationCandidateBudget budget;
        private final FormulaSearchWork work;
        private final Mode mode;
        private final Random random;
        private final HashSet<Expr> seen = new HashSet<>();
        private List<Entry> archive = new ArrayList<>();

        private Run(EquationCandidateContext context, Mode mode) {
            this.context = context;
            x = context.measurements();
            y = context.targets();
            budget = context.budget();
            work = new FormulaSearchWork(budget);
            this.mode = mode;
            random = new Random(budget.seed());
        }

        private RecursiveFormulaSearch.Result search() {
            for (var seed : context.seeds()) { if (work.stopped()) break; consider(seed); }
            for (int j = 0; j < context.featureCount() && !work.stopped(); j++) consider(ScientificFormula.input(j));
            archive = survivors(archive, budget.maxPopulation());
            int generations = 0;
            for (int generation = 1; generation <= budget.maxGenerations() && !work.stopped() && !archive.isEmpty(); generation++) {
                var parents = List.copyOf(archive);
                int remaining = budget.maxCandidates() - work.candidates();
                int quota = Math.max(1, (remaining + budget.maxGenerations() - generation) / (budget.maxGenerations() - generation + 1));
                int actions = UNARY.length + BINARY.length + 5;
                for (int attempt = 0; attempt < quota && !work.stopped(); attempt++) {
                    int operation = action(attempt, generation, actions);
                    int parentIndex = Math.floorMod(attempt / actions + 7 * operation + generation, parents.size());
                    Entry parent = parents.get(parentIndex);
                    var structure = mode == Mode.WARM ? parent.model.formula().orElseThrow() : parent.structure;
                    int position = Math.floorMod(generation - 1 + attempt / actions, FormulaTreeOps.nodes(structure.tree()));
                    consider(mutate(structure, position, operation, attempt, parents));
                }
                archive = survivors(archive, budget.maxPopulation());
                generations++;
            }
            var termination = work.termination();
            if (termination == EquationSearchDiagnostics.Termination.COMPLETED
                    && generations == budget.maxGenerations() && !archive.isEmpty()) termination = EquationSearchDiagnostics.Termination.GENERATION_LIMIT;
            archive.sort(ORDER);
            return new RecursiveFormulaSearch.Result(archive.stream().map(Entry::model).toList(), work.candidates(),
                    generations, work.evaluations(), termination);
        }

        private void consider(ScientificFormula proposal) {
            if (!work.candidate() || !FormulaTreeOps.withinBounds(proposal, x[0].length, budget) || !seen.add(proposal.tree())) return;
            var fitted = ScientificFormulaFit.fit("balanced_research", proposal, x, y, budget, work);
            if (fitted.model().isPresent() && Double.isFinite(fitted.fittingNmse())) {
                archive.add(new Entry(proposal, fitted.model().orElseThrow(), fitted.fittingNmse()));
                if (archive.size() > 2 * budget.maxPopulation()) archive = survivors(archive, budget.maxPopulation());
            }
        }

        private ScientificFormula mutate(ScientificFormula parent, int position, int operation, int attempt, List<Entry> parents) {
            var fragments = FormulaTreeOps.subtrees(parent.tree());
            var subtree = ScientificFormula.fromPortableTree(fragments.get(position), x[0].length);
            ScientificFormula replacement;
            if (operation < UNARY.length) replacement = wrap(subtree, UNARY[operation]);
            else if (operation < UNARY.length + BINARY.length) {
                replacement = subtree.binary(BINARY[operation - UNARY.length], ScientificFormula.input(attempt % x[0].length));
            } else replacement = switch (operation - UNARY.length - BINARY.length) {
                case 0 -> ScientificFormula.literal(1).multiply(subtree);
                case 1 -> subtree.add(ScientificFormula.literal(0));
                case 2 -> subtree.pow(ScientificFormula.literal(2));
                case 3 -> subtree.pow(ScientificFormula.literal(3));
                default -> {
                    var donor = parents.get(random.nextInt(parents.size())).model.formula().orElseThrow();
                    var pieces = FormulaTreeOps.subtrees(donor.tree());
                    yield ScientificFormula.fromPortableTree(pieces.get(random.nextInt(pieces.size())), x[0].length);
                }
            };
            if (replacement == null) return null;
            var tree = FormulaTreeOps.replace(parent.tree(), position, replacement.tree());
            return FormulaTreeOps.withinBounds(tree, x[0].length, budget) ? ScientificFormula.fromPortableTree(tree, x[0].length) : null;
        }

        private ScientificFormula wrap(ScientificFormula subtree, ScientificFormula.Op op) {
            if (op != ScientificFormula.Op.LOG && op != ScientificFormula.Op.SQRT) return subtree.unary(op);
            double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
            for (double[] row : x) {
                if (!work.evaluate(FormulaTreeOps.nodes(subtree.tree()))) return null;
                double value = subtree.applyAsDouble(row);
                if (!Double.isFinite(value)) return null;
                low = Math.min(low, value);
                high = Math.max(high, value);
            }
            double shift = Math.max(1, .25 * (high - low)) - low;
            return Double.isFinite(shift) ? subtree.add(ScientificFormula.literal(shift)).unary(op) : null;
        }
    }

    private static List<Entry> survivors(List<Entry> candidates, int limit) {
        var sorted = new ArrayList<>(candidates);
        sorted.sort(ORDER);
        var shapes = new LinkedHashMap<String, Entry>();
        for (var entry : sorted) shapes.putIfAbsent(FormulaTreeOps.shape(entry.structure.tree()), entry);
        sorted = new ArrayList<>(shapes.values());
        var result = new ArrayList<Entry>();
        var niches = new HashSet<String>();
        for (int i = 0; i < Math.min(sorted.size(), Math.max(1, limit / 2)); i++) {
            result.add(sorted.get(i));
            niches.add(niche(sorted.get(i).structure));
        }
        for (var entry : sorted) {
            if (result.size() >= limit) break;
            if (!result.contains(entry) && niches.add(niche(entry.structure))) result.add(entry);
        }
        for (var entry : sorted) {
            if (result.size() >= limit) break;
            if (!result.contains(entry)) result.add(entry);
        }
        result.sort(ORDER);
        return result;
    }

    private static String niche(ScientificFormula formula) {
        return FormulaTreeOps.shape(formula.tree()).split("\\(", 2)[0] + ":" + FormulaTreeOps.nodes(formula.tree()) / 4;
    }
}
