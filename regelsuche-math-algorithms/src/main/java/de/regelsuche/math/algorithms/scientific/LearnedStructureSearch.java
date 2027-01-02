package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Fold;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Study;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Three layers of small polynomial regressions. Structure, depth and coefficients
 * are learned from training groups only. Omitted interactions stay absent.
 * Each fold propagates its own fitted parents. Internal scores drive search and
 * are unsuitable as estimates of generalization. Keep an outer validation set.
 */
public final class LearnedStructureSearch {
    private LearnedStructureSearch() {}

    /** RANDOM retains random parents but still selects the best final proposal. */
    public enum Routing { VALIDATED, RANDOM }

    /** The expression takes training units. Its range is checked on the supplied box. */
    public record Proposal(ScientificFormula formula, String structure, int depth, double internalRmse) {}
    public record Report(Optional<Proposal> best, int attempted, int certified, boolean stopped,
                         FormulaLeaders leaders) {
        public Report(Optional<Proposal> best, int attempted, int certified, boolean stopped) {
            this(best, attempted, certified, stopped, new FormulaLeaders(List.of()));
        }
    }

    private static final int WIDTH = 4;
    private static final int LAYERS = 3;
    private static final int PER_LAYER = 96;
    private static final double PENALTY = 0.01;

    private enum Gate {
        LINE, CURVE, SUM, PRODUCT, INTERACTION, QUADRATIC;

        List<ScientificFormula> terms(ScientificFormula a, ScientificFormula b) {
            return switch (this) {
                case LINE -> List.of(a);
                case CURVE -> List.of(a, a.multiply(a));
                case SUM -> List.of(a, b);
                case PRODUCT -> List.of(a.multiply(b));
                case INTERACTION -> List.of(a, b, a.multiply(b));
                case QUADRATIC -> List.of(a, b, a.multiply(b), a.multiply(a), b.multiply(b));
            };
        }
    }

    // Last slot is the certified full-training refit. It never feeds an inner fold.
    private record Node(String name, int depth, List<ScientificFormula> models, double loss) {
        ScientificFormula at(int i) { return models.get(i); }
        Proposal proposal() { return new Proposal(models.getLast(), name, depth, loss); }
    }

    private record Edge(Gate gate, Node a, Node b) {
        Node fit(Study study) {
            var models = new ArrayList<ScientificFormula>();
            double error = 0;
            int n = 0;
            for (int i = 0; i <= study.folds.size(); i++) {
                if (study.stopped()) return null;
                Fold fold = i == study.folds.size() ? null : study.folds.get(i);
                Sample s = fold == null ? study.data : fold.train();
                var terms = gate.terms(a.at(i), b.at(i));
                var model = s.domain().certify(SymbolicFit.fit(s.x(), s.y(), terms, PENALTY));
                models.add(model);
                if (fold == null) break;
                for (int j : fold.held()) {
                    double diff = model.applyAsDouble(study.data.x()[j]) - study.data.y()[j];
                    error += diff * diff;
                    n++;
                }
            }
            if (!Double.isFinite(error)) return null;
            String name = gate + "(" + a.name + (a == b ? "" : "," + b.name) + ")";
            return new Node(name, 1 + Math.max(a.depth, b.depth), models, Math.sqrt(error / n));
        }
    }

    /** Same proposal limits, splits and final ranking in both routing modes. */
    public static Report discover(double[][] x, double[] y, long[] groups, Domain domain, long seed,
                                  Routing routing, EquationSearchDeadline deadline) {
        return discover(x, y, groups, domain, seed, routing, deadline, (stage, formula) -> {});
    }

    static Report discover(double[][] x, double[] y, long[] groups, Domain domain, long seed,
                           Routing routing, EquationSearchDeadline deadline,
                           java.util.function.BiConsumer<String, ScientificFormula> retain) {
        Objects.requireNonNull(routing);
        Objects.requireNonNull(deadline);
        return discover(new Study(x, y, groups, domain, seed, deadline), seed, routing, retain);
    }

    static Report discover(Study study, long seed, Routing routing,
                           java.util.function.BiConsumer<String, ScientificFormula> retain) {
        var x = study.data.x();
        var inputs = new ArrayList<Node>();
        for (int i = 0; i < x[0].length; i++) {
            inputs.add(new Node("x" + i, 0, Collections.nCopies(study.folds.size() + 1,
                    ScientificFormula.input(i)), Double.POSITIVE_INFINITY));
        }
        List<Node> parents = inputs;
        var random = new Random(seed);
        Node best = null;
        var book = new FormulaLeaders.Book(x, study.data.y(), study.data.domain(), v -> v);
        int tried = 0, accepted = 0;
        for (int layer = 0; layer < LAYERS && !parents.isEmpty() && !study.stopped(); layer++) {
            var candidates = edges(parents, inputs, layer);
            Collections.shuffle(candidates, new Random(seed + layer));
            var next = new ArrayList<Node>();
            for (var edge : candidates.subList(0, Math.min(PER_LAYER, candidates.size()))) {
                if (study.stopped()) {
                    SearchTrace.record("layer/" + layer, "BUDGET", null, Double.NaN);
                    break;
                }
                tried++;
                Node node = evaluate(study,edge,layer);
                if (node == null) continue;
                accepted++;
                retain.accept("layer/" + layer, node.proposal().formula());
                book.offer("layer/" + layer, node.proposal().formula(), node.loss);
                next.add(node);
                if (best == null || node.loss < best.loss) best = node;
            }
            parents = selectParents(next,routing,random,layer);
        }
        return new Report(Optional.ofNullable(best).map(Node::proposal), tried, accepted, study.stopped(), book.snapshot());
    }

    private static Node evaluate(Study study, Edge edge, int layer) {
        try {
            var node = edge.fit(study);
            if (node == null)
                SearchTrace.record("layer/" + layer, study.stopped() ? "BUDGET" : "NONFINITE", null, Double.NaN);
            return node;
        } catch (ArithmeticException rejected) {
            SearchTrace.record("layer/" + layer, "FIT_REJECTED", null, Double.NaN);
            return null;
        }
    }

    private static List<Node> selectParents(List<Node> next, Routing routing, Random random, int layer) {
        if (routing == Routing.RANDOM) Collections.shuffle(next, random);
        else next.sort(Comparator.comparingDouble(Node::loss));
        if (SearchTrace.active() && layer + 1 < LAYERS) {
            for (int i = 0; i < next.size(); i++) {
                var node = next.get(i);
                SearchTrace.record("layer/" + layer, i < WIDTH ? "PARENT" : "WIDTH_PRUNED",
                        node.proposal().formula(), node.loss);
            }
        }
        return next.subList(0, Math.min(WIDTH, next.size()));
    }

    private static List<Edge> edges(List<Node> parents, List<Node> inputs, int layer) {
        var result = new ArrayList<Edge>();
        for (int i = 0; i < parents.size(); i++) {
            Node a = parents.get(i);
            if (layer == 0) result.add(new Edge(Gate.LINE, a, a));
            result.add(new Edge(Gate.CURVE, a, a));
            for (int j = 0; j < i; j++) pair(result, a, parents.get(j));
            if (layer > 0) for (Node input : inputs) pair(result, a, input);
        }
        return result;
    }

    private static void pair(List<Edge> edges, Node a, Node b) {
        for (var gate : List.of(Gate.SUM, Gate.PRODUCT, Gate.INTERACTION, Gate.QUADRATIC))
            edges.add(new Edge(gate, a, b));
    }
}
