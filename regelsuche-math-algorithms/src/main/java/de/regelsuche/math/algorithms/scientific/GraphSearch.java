package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Bounded graph enumeration. Build short terms breadth first. At each subsequent
 * level promote diverse intermediate features and extend them as fresh inputs.
 * A residual index tests possible roots between arbitrary branches of the DAG.
 * Only fitting rows are available to the generator and its learned ordering.
 */
final class GraphSearch {
    private static final Op[] FUNCTIONS = {SIN, COS, EXP, LOG, SQRT, TAN};
    private static final Op[] PAIRS = {ADD, MULTIPLY, SUBTRACT, DIVIDE};
    private static final FormulaOperator[] OPERATORS = Arrays.stream(Op.values())
            .map(op -> FormulaOperator.valueOf(op.name())).toArray(FormulaOperator[]::new);
    private static final int SCREEN = 12;
    private static final double TOLERANCE = 1e-11;

    private final double[][] x;
    private final double[] y;
    private final double[] target;
    private final int[] rows;
    private final int capacity;
    private final int width;
    private final ExpressionGraph graph;
    private final GraphJoin join;
    private final EquationSearchDeadline deadline;
    private final FormulaLanguage language;
    private final GraphPrior.Ranking ranking;
    private final Op[] unary;
    private final Op[] binary;
    private final long limit;
    private final int dimensions;
    private final double[] relevance;
    private int selected = -1;
    private int promoted;
    private int joins;
    private int attempts;
    private long work;
    private boolean stopped;

    static FormulaOperator operator(Op op) { return op == null ? null : OPERATORS[op.ordinal()]; }

    static GraphProposal propose(ScientificSearch config, double[][] x, double[] y, EquationSearchDeadline time) {
        return propose(config, x, y, time, null);
    }

    static GraphProposal propose(ScientificSearch config, double[][] x, double[] y, EquationSearchDeadline time,
                                 StructureTrace trace) {
        EquationCandidateContext.checkObservations(x, y);
        if (x.length < 10 || config.graph().capacity() == 0 || time.stopRequested()) {
            return GraphProposal.empty(time.stopRequested());
        }
        int[] fit = ValidationDesign.split(x)[0];
        double[][] inputs = new double[fit.length][];
        double[] outputs = new double[fit.length];
        for (int j = 0; j < fit.length; j++) {
            inputs[j] = x[fit[j]];
            outputs[j] = y[fit[j]];
        }
        return fit(config, inputs, outputs, x, y, time, config.budget().work().maxGenerationEvaluations(), trace);
    }

    static List<EquationModel> discover(ScientificSearch config, double[][] x, double[] y,
                                        EquationSearchDeadline time) {
        // The earlier composition phase may already have spent its full trial
        // allowance. Reserve it conservatively when both phases are enabled.
        long remaining = Math.max(0, config.budget().work().maxGenerationEvaluations()
                - CompositionSearch.generationCeiling(config, x.length));
        var result = fit(config, x, y, x, y, time, remaining, null);
        if (result.formula().isEmpty()) return List.of();
        var f = result.formula().orElseThrow();
        return List.of(new EquationModel("graph", f.expression(), f.boundedOperationCount() + 1, 0, f));
    }

    private static GraphProposal fit(ScientificSearch config, double[][] fitX, double[] fitY,
                                      double[][] confirmX, double[] confirmY, EquationSearchDeadline time, long available,
                                      StructureTrace trace) {
        return fit(config, fitX, fitY, confirmX, confirmY, time, available, trace, null);
    }

    static GraphProposal fit(ScientificSearch config, double[][] fitX, double[] fitY,
                             double[][] confirmX, double[] confirmY, EquationSearchDeadline time, long available,
                             StructureTrace trace, ScientificFormula[] axes) {
        var work = config.budget().work();
        var b = work.fitting();
        if (fitY.length < 4) return GraphProposal.empty(time.stopRequested());
        int cap = (int) Math.min(config.graph().capacity(), available / Math.min(SCREEN, fitY.length));
        if (!canStart(fitX[0].length, cap, b) || time.stopRequested()) {
            return GraphProposal.empty(time.stopRequested());
        }
        var plan = config.graph();
        int percent = plan.structure().percent();
        boolean both = plan.neutralStart() && plan.prior().trained() > 0;
        int nodes = 0, duplicates = 0, promoted = 0, joins = 0, passes = 0, shared = 0;
        long spent = 0;
        ScientificFormula winner = null;
        // Only a failed fitting pass can trigger another. Never use confirmation
        // folds to choose the next strategy or to restart after a poor proposal.
        for (int pass = percent > 0 ? 0 : 1; pass <= (both ? 2 : 1); pass++) {
            if (time.stopRequested() || (percent == 100 && pass > 0)) break;
            var engine = startPass(config, fitX, fitY, time, available - spent, cap, pass, both);
            if (engine == null) continue;
            if (pass == 0) {
                engine.runStructure(plan.structure(), time, trace);
            } else {
                engine.enumerate();
            }
            passes++;
            nodes += engine.graph.size();
            duplicates += engine.graph.duplicates();
            promoted += engine.promoted;
            joins += engine.joins;
            spent += engine.work;
            if (engine.selected < 0) continue;
            if (!time.stopRequested()) {
                var f = engine.graph.formula(engine.selected);
                if (axes != null) f = f.withInputs(axes);
                long cost = (long) engine.graph.get(engine.selected).size * confirmY.length;
                if (cost <= b.maxEvaluations() && CompositionSearch.matches(f, confirmX, confirmY, TOLERANCE)) {
                    winner = f;
                    shared = engine.graph.shared(engine.selected);
                }
            }
            break;
        }
        boolean expired = time.stopRequested();
        return new GraphProposal(Optional.ofNullable(expired ? null : winner), nodes, duplicates, promoted, joins,
                shared, spent, expired, passes);
    }

    private static GraphSearch startPass(ScientificSearch config, double[][] fitX, double[] fitY,
                                         EquationSearchDeadline time, long allowance, int cap, int pass,
                                         boolean both) {
        var plan = config.graph();
        int percent = plan.structure().percent();
        var phase = time;
        if (pass == 0 && percent < 100) {
            allowance = share(allowance, percent);
            if (time.limited()) {
                long tranche = share(time.remainingNanos(), percent);
                phase = new EquationSearchDeadline(tranche, () -> -time.remainingNanos(), time);
            }
        }
        int size = (int) Math.min(cap, allowance / Math.min(SCREEN, fitY.length));
        if (size < fitX[0].length + 4) return null;
        var order = pass == 0 || (pass == 1 && both) ? GraphPrior.empty() : plan.prior();
        return new GraphSearch(config, fitX, fitY, phase, size, allowance, order);
    }

    private void runStructure(StructurePlan plan, EquationSearchDeadline time, StructureTrace trace) {
        long start = time.remainingNanos();
        if (trace != null) trace.start(graph, capacity);
        this.trace = trace;
        if (plan.depth().isPresent()) {
            new DepthSearch(plan).run();
        } else {
            structural(plan.prior());
        }
        if (trace != null) {
            trace.cutoff = deadline.stopRequested();
            trace.selected = selected;
            trace.mark(selected);
            trace.spent = start - time.remainingNanos();
            trace.work = work;
        }
    }

    private static boolean canStart(int columns, int cap, EquationCandidateBudget b) {
        return columns <= ScientificFormula.MAX_INPUTS && cap >= columns + 4
                && b.maxNodes() != 0 && b.maxDepth() != 0 && b.maxCandidates() != 0
                && b.maxEvaluations() != 0 && b.maxPopulation() != 0;
    }

    private static long share(long value, int percent) {
        return (value / 100) * percent + (value % 100) * percent / 100;
    }

    private StructureTrace trace;

    private GraphSearch(ScientificSearch config, double[][] fitX, double[] fitY,
                        EquationSearchDeadline deadline, int cap, long available, GraphPrior order) {
        this.deadline = deadline;
        language = config.language();
        x = fitX;
        y = fitY;
        dimensions = x[0].length;
        capacity = cap;
        var budget = config.budget().work();
        limit = available;
        width = Math.min(config.graph().featureWidth(), budget.fitting().maxPopulation());
        ranking = order.rank(x, y);
        unary = ordered(FUNCTIONS);
        binary = ordered(PAIRS);
        graph = new ExpressionGraph(cap, budget.fitting(), language);
        int n = Math.min(y.length, SCREEN);
        rows = new int[n];
        target = new double[n];
        for (int i = 0; i < n; i++) {
            rows[i] = i * (y.length - 1) / (n - 1);
            target[i] = y[rows[i]];
        }
        join = new GraphJoin(cap, target, language, deadline);
        relevance = new double[cap];
    }

    private Op[] ordered(Op[] source) {
        return Arrays.stream(source).filter(o -> language.allows(operator(o)))
                .sorted(Comparator.comparingDouble((Op o) -> (language.prefers(operator(o)) ? 1 : 0)
                        + ranking.score(operator(o), null, null)).reversed()).toArray(Op[]::new);
    }

    private boolean done() {
        return selected >= 0 || stopped || graph.size() >= capacity;
    }

    private boolean charge(long count) {
        if (selected >= 0 || stopped || work + count > limit || ((attempts++ & 15) == 0 && deadline.stopRequested())) {
            stopped = true;
            return false;
        }
        work += count;
        return true;
    }

    /**
     * First try actual reduced input spaces, then let pairs of useful coordinates
     * occur on both sides of a candidate root. A branch generated for one pair
     * also remains available to the global residual index for every other pair.
     */
    private void structural(SubtermPrior prior) {
        structuralPass = true;
        initializeLeaves();
        if (done() || width == 0) return;
        int leaves = graph.size();
        if (trace != null) trace.phase = 1;
        double[][] screenX = new double[target.length][];
        for (int i = 0; i < rows.length; i++) screenX[i] = x[rows[i]];
        // Start from arithmetic on inputs and transforms of individual columns.
        for (int i = 0; i < dimensions && !done(); i++) {
            functions(i);
            extend(MULTIPLY, i, i);
            for (int j = i + 1; j < dimensions && !done(); j++) combine(i, j);
        }
        if (done()) return;
        int simple = graph.size();
        // Keep the statistical preference soft. Every original input remains
        // available in the later phases, even if a reduction was misleading.
        int[] reduced = new int[8];
        int count = reduceCoordinates(leaves, reduced);
        int cut = graph.size();
        for (int id = leaves; id < cut && !done(); id++) {
            rescore(id, prior, screenX);
            for (int j = 0; j < count; j++) if (id == reduced[j]) relevance[id] += 0.18 / (j + 1);
        }
        if (done()) return;
        int[] seeds = promote(leaves, cut);
        expandCoordinates(reduced, count);
        if (done()) return;
        int[][] branches = materializeBranches(seeds);
        if (done()) return;
        int deeper = graph.size();
        pairBranches(seeds, branches);
        if (done()) return;
        if (trace != null) trace.phase = 4;
        // Direct exploration of small subgraphs regardless of root correlation.
        for (int a = leaves; a < simple && !done(); a++) {
            for (int b = leaves; b < a && !done(); b++) combine(a, b);
        }
        expandFrontier(cut, deeper, seeds, prior, screenX);
    }

    private int reduceCoordinates(int leaves, int[] reduced) {
        int count = 0;
        if (dimensions >= 2 && dimensions <= 6 && y.length >= 5
                && charge(8L * dimensions * dimensions * dimensions * Math.min(y.length, 48))) {
            for (var f : StructuralCoordinates.propose(x, y, language, deadline)) {
                if (done() || count == reduced.length) break;
                int id = importTerm(f.tree());
                if (id >= leaves && !done()) reduced[count++] = id;
            }
        }
        if (trace != null) trace.reduced = count;
        return count;
    }

    private void expandCoordinates(int[] reduced, int count) {
        if (trace != null) trace.phase = 2;
        for (int k = 0; k < Math.min(count, 3) && !done(); k++) {
            int u = reduced[k];
            choose(u);
            int mask = graph.get(u).variables;
            int first = graph.size();
            functions(u);
            extend(MULTIPLY, u, u);
            for (int i = 0; i < dimensions && !done(); i++) if ((mask & (1 << i)) == 0) combine(i, u);
            int end = graph.size();
            for (int id = first; id < end && !done(); id++) {
                functions(id);
                combine(id, u);
                for (int i = 0; i < dimensions && !done(); i++) {
                    if ((mask & (1 << i)) == 0) combine(id, i);
                }
            }
        }
    }

    private int[][] materializeBranches(int[] seeds) {
        // Materialize the short descendants once. Each row is a pool of
        // branches reachable from the same internal variable v.
        int[][] branches = new int[seeds.length][];
        if (trace != null) trace.phase = 3;
        for (int j = 0; j < seeds.length && !done(); j++) {
            int v = seeds[j];
            choose(v);
            int[] pool = new int[unary.length + dimensions * 6 + 2];
            int n = 0;
            pool[n++] = v;
            for (Op op : unary) {
                int id = extend(op, v, -1);
                if (id >= 0) pool[n++] = id;
            }
            int square = extend(MULTIPLY, v, v);
            if (square >= 0) pool[n++] = square;
            for (int i = 0; i < dimensions && !done(); i++) {
                for (Op op : binary) {
                    int id = extend(op, v, i);
                    if (id >= 0) pool[n++] = id;
                    if (op == SUBTRACT || op == DIVIDE) {
                        id = extend(op, i, v);
                        if (id >= 0) pool[n++] = id;
                    }
                }
            }
            branches[j] = Arrays.copyOf(pool, n);
        }
        return branches;
    }

    private void pairBranches(int[] seeds, int[][] branches) {
        // A diagonal traversal tries both orientations without concentrating
        // the entire budget on the highest-ranked coordinate. Shift effort to
        // recursive extension when pair generation mostly repeats known nodes.
        int maxPairs = Math.min(capacity * 2 / 3, graph.size() + 12000);
        for (int sum = 0; sum < 2 * seeds.length - 1 && !done() && graph.size() < maxPairs; sum++) {
            int before = graph.size();
            for (int i = Math.max(0, sum - seeds.length + 1); i <= sum && i < seeds.length && !done(); i++) {
                int j = sum - i;
                if (trace != null) trace.pairs++;
                for (int b : branches[j]) {
                    if (done()) break;
                    combine(seeds[i], b);
                }
            }
            if (sum >= 4 && graph.size() - before < 8) break;
        }
    }

    private void expandFrontier(int cut, int deeper, int[] seeds, SubtermPrior prior, double[][] screenX) {
        for (int round = 0, start = cut; round < 4 && !done(); round++) {
            int end = graph.size();
            if (start >= end) break;
            for (int i = start; i < end && !done(); i++) {
                if (i < deeper || relevance[i] > 0.5) rescore(i, prior, screenX);
            }
            int[] next = promote(start, end);
            for (int a : next) {
                if (done()) break;
                choose(a);
                functions(a);
                for (int b = 0; b < dimensions && !done(); b++) combine(a, b);
                for (int b : seeds) {
                    if (done()) break;
                    combine(a, b);
                }
            }
            start = end;
        }
    }

    /**
     * Depth is counted in operations, so an input has depth zero here.
     * Reserve both CPU and generation work before allowing a broad sweep.
     * Each round starts with its predecessor's own frontier, never a global
     * top-k that a single shallow family could monopolise.
     */
    private final class DepthSearch implements BackwardChain.Builder {
        private final SubtermPrior model;
        private final PairPrior pairs;
        private final boolean linked;
        private final boolean scalarIndex;
        private final double[][] sample = new double[target.length][];
        private final int[] fits = new int[6];
        private int count;
        private int best = -1;
        private int until;
        private int ticks;
        private long floor;
        private long maxWork;
        private int maxSize;
        private long initial;
        private int first;
        private int simple;
        private int[] seeds;

        DepthSearch(StructurePlan plan) {
            linked = plan.linked();
            scalarIndex = plan.scalarIndex();
            model = plan.prior();
            pairs = plan.depth().orElseThrow();
            for (int i = 0; i < rows.length; i++) sample[i] = x[rows[i]];
        }

        void retain(int id) {
            for (int i = 0; i < count; i++) if (fits[i] == id) return;
            if (count == fits.length) return;
            if (count == 0) {
                until = graph.size() + 256;
                if (trace != null) trace.firstFit = id;
            }
            fits[count++] = id;
            if (trace != null) trace.finalists = count;
            var node = graph.get(id);
            if (best < 0 || node.size < graph.get(best).size
                    || (node.size == graph.get(best).size && node.depth < graph.get(best).depth)) best = id;
            if (count == fits.length) selected = best;
        }

        private void window(int percent) {
            floor = share(initial, 100 - percent);
            maxWork = share(limit, percent);
            maxSize = (int) share(capacity, percent);
            ticks = 0;
        }

        private boolean open() {
            if (done() || work >= maxWork || graph.size() >= maxSize) return false;
            if (count > 0) {
                if (graph.size() >= until || (deadline.limited()
                        && deadline.remainingNanos() < Math.min(300_000, initial / 5))) {
                    selected = best;
                    return false;
                }
            }
            if (deadline.limited() && (ticks++ & 7) == 0 && deadline.remainingNanos() <= floor) {
                ticks = 0;
                return false;
            }
            return true;
        }

        @Override public boolean spend(int cost) {
            return count == 0 && open() && (!scalarIndex || cost <= maxWork - work) && charge(cost);
        }

        @Override public int extend(Op op, int a, int b) {
            return GraphSearch.this.extend(op, a, b);
        }

        void run() {
            initial = deadline.remainingNanos();
            structuralPass = true;
            initializeLeaves();
            if (done() || width == 0) return;
            depthSearch = this;
            search();
            if (best >= 0) selected = best;
        }

        private void search() {
            first = graph.size();
            if (trace != null) trace.phase = 1;
            window(12);
            for (int i = 0; i < dimensions && open(); i++) {
                functions(i);
                extend(MULTIPLY, i, i);
                extend(SUBTRACT, dimensions + 1, i);
                for (int j = i + 1; j < dimensions && open(); j++) combine(i, j);
            }
            simple = graph.size();
            if (simple <= first || done()) return;
            if (scalarIndex && count == 0) {
                window(83);
                ScalarJoin.search(graph, target, binary, unary, dimensions, this, trace);
                if (trace != null) trace.scalarFits = count;
                if (count > 0 || done()) return;
            }
            window(scalarIndex ? 85 : 16);
            seeds = shortlist(first, simple, 1);
            // The representative of each family can give rise to a new
            // branch, even if its marginal correlation is weak.
            int start = simple;
            growLevels();
            if (done()) return;
            if (trace != null) trace.phase = 6;
            window(linked || scalarIndex ? 94 : 79);
            if (open() && count == 0) backward();
            if (done()) return;
            window(99);
            if (trace != null) trace.phase = 7;
            sweep(start);
        }

        private void growLevels() {
            int[] beam = seeds;
            for (int level = 2; level <= 5 && !done(); level++) {
                levelWindow(level);
                if (trace != null) trace.phase = level;
                int before = graph.size();
                if (beam.length == 0) break;
                if (trace != null) trace.rounds |= 1 << level;
                grow(beam, level);
                int end = graph.size();
                if (end == before) break;
                if (trace != null) trace.reached |= 1 << level;
                if (level != 5) beam = shortlist(before, end, level);
                if (linked && level == 2 && !done() && count == 0) connect(end);
            }
        }

        private void levelWindow(int level) {
            if (scalarIndex) {
                window(switch (level) { case 2 -> 87; case 3 -> 89; case 4 -> 91; default -> 93; });
            } else if (linked) {
                window(switch (level) { case 2 -> 32; case 3 -> 76; case 4 -> 82; default -> 88; });
            } else {
                window(switch (level) { case 2 -> 34; case 3 -> 47; case 4 -> 57; default -> 67; });
            }
        }

        private int[] shortlist(int begin, int end, int level) {
            // Cheap scores already exist on every node. Refine a bounded
            // diverse shortlist with the trained prior when time permits.
            int[] pool = promote(begin, end);
            for (int id : pool) {
                if (!open()) break;
                rescore(id, model, sample);
            }
            int[] ranked = promote(begin, end);
            int[] result = new int[Math.min(width, end - begin)];
            int used = 0;
            for (int id : ranked) {
                if (graph.get(id).depth == level + 1) result[used++] = id;
                if (used >= Math.max(1, result.length * 3 / 4)) break;
            }
            // Reserve room for under-represented families, including features
            // with zero correlation on the screening rows.
            int step = Math.max(1, (end - begin) / Math.max(1, result.length - used));
            int columns = (end - begin + step - 1) / step;
            for (int i = 0; i < columns * step && used < result.length; i++) {
                int id = begin + (i % columns) * step + i / columns;
                if (id >= end || graph.get(id).depth != level + 1) continue;
                boolean fresh = true;
                for (int j = 0; j < used; j++) if (result[j] == id) fresh = false;
                if (fresh) result[used++] = id;
            }
            return Arrays.copyOf(result, used);
        }

        private int companion(int a, int offset) {
            if (seeds.length == 0) return 0;
            int other = seeds[offset % seeds.length];
            double high = -1;
            // Rotate the starting point to avoid a fixed prefix on tiny budgets.
            if (pairs.trained() > 0) {
                for (int j = 0; j < Math.min(12, seeds.length) && open(); j++) {
                    int b = seeds[(offset + j) % seeds.length];
                    if (a == b || !charge(target.length)) continue;
                    double value = pairs.score(target, graph.get(a).values, graph.get(b).values);
                    if (trace != null) trace.compared++;
                    if (value > high) {
                        high = value;
                        other = b;
                    }
                }
            }
            return other;
        }

        private void pair(int a, int b) {
            if (trace != null) trace.pairs++;
            combine(a, b);
        }

        private void grow(int[] beam, int level) {
            for (int i = 0; i < beam.length && open(); i++) {
                int a = beam[i];
                choose(a);
                functions(a);
                extend(MULTIPLY, a, a);
                if (open()) pair(a, (i + level) % dimensions);
                if (open()) pair(a, companion(a, i + 1));
            }
            for (int j = 0; j < dimensions && open(); j++) {
                for (int a : beam) {
                    if (!open()) return;
                    pair(a, j);
                }
            }
            if (level == 2) {
                for (int id = first; id < simple && open(); id++) {
                    functions(id);
                    for (int j = 0; j < dimensions && open(); j++) pair(id, j);
                }
            }
            for (int gap = 1; gap < beam.length && open(); gap++) {
                for (int i = 0; i + gap < beam.length && open(); i++) pair(beam[i], beam[i + gap]);
            }
        }

        private void connect(int end) {
            window(69);
            int[] pivots = new int[dimensions + seeds.length];
            int pos = 0;
            for (int i = 0; i < Math.max(dimensions, seeds.length); i++) {
                if (i < seeds.length) pivots[pos++] = seeds[i];
                if (i < dimensions) pivots[pos++] = i;
            }
            if (open()) {
                LinkedBranches.search(graph, target, binary, pivots, end, this, trace);
                if (trace != null) trace.linkedFits = count;
            }
        }

        private void backward() {
            int n = Math.min(20, dimensions + 1 + seeds.length);
            int[] operands = new int[n];
            for (int i = 0; i < n; i++) operands[i] = i <= dimensions ? i : seeds[i - dimensions - 1];
            int[] pool = new int[graph.size()];
            for (int i = 0; i < pool.length; i++) pool[i] = i;
            if (trace != null) trace.backward++;
            int matches = BackwardChain.search(graph, target, language, operands, pool, this);
            if (trace != null) trace.chains += matches;
        }

        private void sweep(int begin) {
            // Systematic diagonal coverage, including pairs with low or zero
            // learned scores and both orientations for noncommutative operators.
            for (int gap = 0; gap < simple - first && open(); gap++) {
                for (int i = first; i + gap < simple && open(); i++) {
                    if (trace != null) trace.sweeps++;
                    pair(i, i + gap);
                }
            }
            // Every generated descendant now has an opportunity to meet
            // shallow operands. Reuse earlier nodes rather than recomputing them.
            for (int i = begin; i < graph.size() && open(); i++) {
                functions(i);
                for (int j = 0; j < dimensions && open(); j++) pair(i, j);
                for (int j = first; j < simple && open(); j++) pair(i, j);
            }
        }
    }

    private DepthSearch depthSearch;
    private boolean structuralPass;

    private int importTerm(Expr tree) {
        if (tree instanceof VariableExpr v) return Integer.parseInt(v.name().substring(1));
        if (!(tree instanceof FunctionExpr f) || ScientificFormula.isLiteral(f) || done()) return -1;
        int a = importTerm(f.argument());
        if (a < 0) return -1;
        if (f.arguments().size() == 1) return extend(ScientificFormula.operation(f), a, -1);
        int b = importTerm(f.arguments().get(1));
        return b < 0 ? -1 : extend(ScientificFormula.operation(f), a, b);
    }

    private void choose(int id) {
        promoted++;
        if (trace != null) trace.flags[id] |= StructureTrace.CHOSEN;
    }

    private void rescore(int id, SubtermPrior prior, double[][] screenX) {
        if (!charge(target.length)) return;
        var node = graph.get(id);
        if (trace != null) trace.flags[id] |= StructureTrace.RANKED;
        if (prior.trained() > 0) {
            double learned = prior.score(screenX, target, node.values);
            relevance[id] = 0.4 * relevance[id] + 0.6 * learned / (1 + 0.015 * node.size);
        }
    }

    private long probeLimit() {
        return structuralPass ? Math.min(limit - work, 16L * target.length) : limit - work;
    }

    private void enumerate() {
        boolean varies = false;
        for (double t : target) varies |= t != target[0];
        if (!varies) return;
        initializeLeaves();
        int leaves = graph.size();
        // Exhaust the first layer, including self-products and ordered divisions.
        for (int a = 0; a < dimensions && !done(); a++) {
            functions(a);
            for (int b = 0; b < leaves && !done(); b++) combine(a, b);
        }
        int firstEnd = graph.size();
        // Parallel branches can share any node from this point on. Reserve
        // space for deeper levels even on wide inputs.
        int stop = Math.max(firstEnd, capacity / 5);
        for (int a = leaves; a < firstEnd && graph.size() < stop && !done(); a++) {
            functions(a);
            extend(MULTIPLY, a, a);
            for (int b = 0; b < dimensions + 1 && !done(); b++) combine(a, b);
        }
        int end = graph.size();
        if (done()) return;
        // Breadth-first coverage of distinct two-branch skeletons.
        for (int gap = 1; gap < firstEnd - leaves && !done() && graph.size() < capacity / 3; gap++) {
            for (int a = leaves; a + gap < firstEnd && !done() && graph.size() < capacity / 3; a++) {
                combine(a, a + gap);
            }
        }
        extendFeatures(leaves, end);
    }

    private void extendFeatures(int leaves, int end) {
        int start = leaves;
        for (int round = 0; round < 8 && !done(); round++) {
            int before = graph.size();
            int[] features = promote(start, before);
            // Retain a deterministic fraction of less correlated terms as well.
            int step = Math.max(1, (end - start) / Math.max(1, width));
            for (int u : features) {
                if (done()) break;
                extendFeature(u, leaves, features);
            }
            for (int a = start; a < end && !done(); a += step) {
                if (graph.get(a).variables == 0) continue;
                functions(a);
                for (int v = 0; v < dimensions && !done(); v++) combine(a, v);
            }
            if (graph.size() == before) return;
            start = before;
            end = graph.size();
        }
    }

    private void extendFeature(int u, int leaves, int[] features) {
        promoted++;
        functions(u);
        for (int b = 0; b < leaves && !done(); b++) combine(u, b);
        for (int v : features) {
            if (done()) break;
            if (v <= u) combine(u, v);
        }
        // Reintroduce the invented coordinate in a descendant branch.
        for (int a = 0; a < dimensions && !done(); a++) {
            for (Op op : binary) {
                int child = extend(op, a, u);
                if (child < 0 || done()) continue;
                functions(child);
                combine(child, u);
            }
        }
    }

    private void functions(int a) {
        for (Op op : unary) {
            if (done()) break;
            extend(op, a, -1);
        }
    }

    private void combine(int a, int b) {
        for (Op op : binary) {
            if (done()) break;
            extend(op, a, b);
            if (a != b && (op == SUBTRACT || op == DIVIDE)) extend(op, b, a);
        }
    }

    private boolean indexingLeaves;

    private void initializeLeaves() {
        // IDs 0..dimensions-1 are source columns. Reserve every leaf ID
        // before a match on just the screening rows can append a root.
        for (int i = 0; i < dimensions && !stopped; i++) leaf(i, 0);
        for (int v : new int[]{1, 0, 2, -1}) if (!stopped) leaf(-1, v);
        if (stopped) return;
        int leaves = graph.size();
        indexingLeaves = true;
        for (int i = 0; i < leaves && !done(); i++) inspect(i);
        indexingLeaves = false;
        // Preserve the append-only order of the join index as well.
        for (int i = leaves; i < graph.size() && !done(); i++) join.add(i, graph.get(i).values);
    }

    private void leaf(int column, double literal) {
        if (!charge(target.length)) return;
        double[] data = new double[target.length];
        for (int i = 0; i < data.length; i++) data[i] = column < 0 ? literal : x[rows[i]][column];
        graph.leaf(column, literal, data);
    }

    private int extend(Op op, int a, int b) {
        if (done() || !language.allows(operator(op)) || !charge(target.length)) return -1;
        int first = graph.size();
        int id = graph.intern(op, a, b);
        if (id == first) inspect(id);
        return id;
    }

    private void inspect(int id) {
        var node = graph.get(id);
        join.add(id, node.values);
        if (node.variables == 0) return;
        if (matches(node.values)) accept(id);
        if (done()) return;
        relevance[id] = score(node);
        for (Op op : binary) {
            if (!charge(target.length)) return;
            int mate = join.boundedMate(id, op, false, probeLimit());
            work += join.checkedWork();
            if (mate >= 0) root(op, id, mate);
            if (op == SUBTRACT || op == DIVIDE) {
                if (!charge(target.length)) return;
                mate = join.boundedMate(id, op, true, probeLimit());
                work += join.checkedWork();
                if (mate >= 0) root(op, mate, id);
            }
        }
    }

    private boolean matches(double[] v) {
        for (int i = 0; i < target.length; i++) {
            if (Math.abs(v[i] - target[i]) > TOLERANCE * Math.abs(target[i]) + 32 * Math.ulp(target[i])) return false;
        }
        return true;
    }

    private void root(Op op, int a, int b) {
        if (!charge(target.length)) return;
        joins++;
        int first = graph.size();
        int id = graph.intern(op, a, b);
        if (id < 0) return;
        if (id == first && !indexingLeaves) join.add(id, graph.get(id).values);
        if (matches(graph.get(id).values)) accept(id);
    }

    private void accept(int id) {
        if (!charge((long) graph.get(id).size * y.length)) return;
        var f = graph.formula(id);
        if (language.allows(f) && CompositionSearch.matches(f, x, y, TOLERANCE)) {
            if (depthSearch == null) selected = id;
            else depthSearch.retain(id);
        }
    }

    /** Rank an invented coordinate by absolute correlation and the trained structural prior. */
    private double score(ExpressionGraph.Node node) {
        if (node.op == null) return 0;
        double mx = 0, my = 0, xx = 0, yy = 0, xy = 0;
        for (int i = 0; i < target.length; i++) {
            double dx = node.values[i] - mx, dy = target[i] - my;
            mx += dx / (i + 1);
            my += dy / (i + 1);
            xx += dx * (node.values[i] - mx);
            yy += dy * (target[i] - my);
            xy += dx * (target[i] - my);
        }
        if (!(xx > 0) || !(yy > 0)) return 0;
        double corr = Math.abs(xy / Math.sqrt(xx) / Math.sqrt(yy));
        if (!Double.isFinite(corr)) return 0;
        double prior = ranking.score(operator(node.op), operator(graph.get(node.left).op),
                node.right < 0 ? null : operator(graph.get(node.right).op));
        return (corr + prior) / (1.0 + 0.015 * node.size);
    }

    /** Select one representative per root and set of input variables first. */
    private int[] promote(int start, int end) {
        int[] ids = new int[Math.min(width, end - start)];
        int count = 0;
        for (int id = start; id < end && ids.length > 0; id++) {
            if ((id & 63) == 0 && deadline.stopRequested()) { stopped = true; break; }
            var node = graph.get(id);
            if (relevance[id] <= 0 || node.op == null) continue;
            int slot = count;
            for (int k = 0; k < count; k++) {
                var old = graph.get(ids[k]);
                if (old.variables == node.variables && old.op == node.op) { slot = k; break; }
            }
            if (slot == ids.length) slot--;
            if (slot == count) count++;
            else if (relevance[id] <= relevance[ids[slot]]) continue;
            while (slot > 0 && relevance[id] > relevance[ids[slot - 1]]) {
                ids[slot] = ids[slot - 1];
                slot--;
            }
            ids[slot] = id;
        }
        return Arrays.copyOf(ids, count);
    }
}
