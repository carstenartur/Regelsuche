package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Parameterized, unit-aligned subexpressions supported by independent prior experiments. */
public record ScientificFragmentArchive(List<Fragment> fragments) {
    public ScientificFragmentArchive {
        fragments = List.copyOf(fragments);
        if (fragments.size() > 64 || fragments.stream().map(Fragment::key).distinct().count() != fragments.size()) {
            throw new IllegalArgumentException("at most 64 distinct fragments");
        }
    }

    public record Limits(int maximumFragments, int maximumNodes, int minimumSources, long maximumWork) {
        public Limits {
            if (maximumFragments < 1 || maximumFragments > 64 || maximumNodes < 2 || maximumNodes > 128
                    || minimumSources < 1 || minimumSources > 64 || maximumWork < 1 || maximumWork > 10_000_000) {
                throw new IllegalArgumentException("invalid fragment learning limits");
            }
        }
        public static Limits standard() { return new Limits(32, 32, 2, 200_000); }
    }

    /** Prototype constants are initialization values; the shared fitter can refine them on a new task. */
    public record Fragment(String key, ScientificFormula formula, List<ScientificLawArchive.Unit> units,
                           List<String> sourceIds, int nodes) {
        public Fragment {
            Objects.requireNonNull(key);
            Objects.requireNonNull(formula);
            units = List.copyOf(units);
            sourceIds = List.copyOf(sourceIds);
            if (key.isEmpty() || key.length() > 8192 || units.isEmpty() || units.size() > 8
                    || sourceIds.isEmpty() || sourceIds.size() > 64 || nodes < 2 || nodes > 128
                    || sourceIds.stream().anyMatch(id -> id.isBlank() || id.length() > 512)
                    || sourceIds.stream().distinct().count() != sourceIds.size()) {
                throw new IllegalArgumentException("invalid fragment metadata");
            }
            var tree = formula.portableTree().orElseThrow(() -> new IllegalArgumentException("fragment must be portable"));
            ScientificFormula.fromPortableTree(tree, units.size());
            validateFragment(tree, units, key, nodes);
        }
    }

    private static void validateFragment(Expr tree, List<ScientificLawArchive.Unit> units, String key, int nodes) {
        var axes = new LinkedHashMap<Integer, Integer>();
        var count = new int[1];
        var shape = new StringBuilder();
        var normalized = normalize(tree, false, axes, shape, count, new Work(100_000));
        if (count[0] != nodes || axes.size() != units.size() || !normalized.equals(tree)
                || !key.equals(shape + "|" + units)) {
            throw new IllegalArgumentException("fragment metadata does not match its canonical tree");
        }
    }

    public record Learning(ScientificFragmentArchive archive, int sourcesExamined, long work, boolean exhausted) {}
    public record Proposal(String key, ScientificFormula formula, List<String> sourceIds) {
        public Proposal { sourceIds = List.copyOf(sourceIds); }
    }
    public record Proposals(List<Proposal> proposals, int visitedMappings, boolean exhausted) {
        public Proposals { proposals = List.copyOf(proposals); }
    }

    private record Normalized(Expr tree, String shape, List<ScientificLawArchive.Unit> units, int nodes) {}
    private static final class Collected {
        private final Normalized normalized;
        private final LinkedHashSet<String> sources = new LinkedHashSet<>();
        private Collected(Normalized normalized) { this.normalized = normalized; }
    }

    /** Learns only from supplied frozen laws; no current target rows or validation scores are accepted. */
    public static Learning learn(ScientificLawArchive sources, Limits limits) {
        Objects.requireNonNull(sources);
        Objects.requireNonNull(limits);
        var work = new Work(limits.maximumWork());
        var collected = new LinkedHashMap<String, Collected>();
        int examined = 0;
        boolean exhausted = false;
        try {
            for (var entry : sources.entries()) {
                work.charge();
                var formula = entry.model().archiveFormula();
                if (entry.id().length() > 512) throw new IllegalArgumentException("source identifier exceeds 512 characters");
                if (formula.isPresent() && formula.get().portableTree().isPresent()) {
                    ScientificFormula.fromPortableTree(formula.get().tree(), entry.units().size());
                    collect(formula.get().tree(), entry, limits, work, collected, 0);
                }
                examined++;
            }
        } catch (Exhausted stop) {
            exhausted = true;
        }
        var fragments = new ArrayList<Fragment>();
        for (var item : collected.entrySet()) {
            var value = item.getValue();
            if (value.sources.size() >= limits.minimumSources()) {
                var normalized = value.normalized;
                fragments.add(new Fragment(item.getKey(), ScientificFormula.fromPortableTree(normalized.tree(),
                        normalized.units().size()), normalized.units(), List.copyOf(value.sources), normalized.nodes()));
            }
        }
        fragments.sort(Comparator.<Fragment>comparingInt(fragment -> fragment.sourceIds().size()).reversed()
                .thenComparing(Comparator.comparingInt(Fragment::nodes).reversed()).thenComparing(Fragment::key));
        if (fragments.size() > limits.maximumFragments()) fragments.subList(limits.maximumFragments(), fragments.size()).clear();
        return new Learning(new ScientificFragmentArchive(fragments), examined, work.used, exhausted);
    }

    private static void collect(Expr node, ScientificLawArchive.Entry source, Limits limits, Work work,
            Map<String, Collected> collected, int depth) {
        work.charge();
        if (depth > 64) return;
        if (!(node instanceof FunctionExpr function) || ScientificFormula.isLiteral(function)) return;
        var axes = new LinkedHashMap<Integer, Integer>();
        var count = new int[1];
        var shape = new StringBuilder();
        var tree = normalize(node, false, axes, shape, count, work);
        if (count[0] >= 2 && count[0] <= limits.maximumNodes() && !axes.isEmpty()) {
            var units = axes.keySet().stream().map(source.units()::get).toList();
            var key = shape + "|" + units;
            if (key.length() <= 8192) {
                var normalized = new Normalized(tree, shape.toString(), units, count[0]);
                var known = collected.get(key);
                // A fixed admission bound prevents an oversized learned library before final ranking.
                if (known == null && collected.size() < 4096) {
                    known = new Collected(normalized);
                    collected.put(key, known);
                }
                if (known != null) known.sources.add(source.id());
            }
        }
        for (var child : function.arguments()) collect(child, source, limits, work, collected, depth + 1);
    }

    private static Expr normalize(Expr node, boolean fixedExponent, Map<Integer, Integer> axes,
            StringBuilder shape, int[] count, Work work) {
        work.charge();
        count[0]++;
        if (node instanceof VariableExpr variable) {
            int original = Integer.parseInt(variable.name().substring(1));
            int mapped = axes.computeIfAbsent(original, ignored -> axes.size());
            shape.append('x').append(mapped);
            return new VariableExpr("x" + mapped);
        }
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) {
            double value = ScientificFormula.literalValue(function);
            if (!Double.isFinite(value)) throw new IllegalArgumentException("nonfinite fragment constant");
            shape.append(fixedExponent ? function.name() : "parameter");
            return function;
        }
        shape.append(function.name()).append('(');
        var children = new ArrayList<Expr>();
        for (int i = 0; i < function.arguments().size(); i++) {
            if (i > 0) shape.append(',');
            children.add(normalize(function.arguments().get(i), function.name().equals("power") && i == 1,
                    axes, shape, count, work));
        }
        shape.append(')');
        return new FunctionExpr(function.name(), children);
    }

    public List<Proposal> propose(List<ScientificLawArchive.Unit> targetUnits, int maximumProposals, int maximumMappings) {
        return proposeWithDiagnostics(targetUnits, maximumProposals, maximumMappings).proposals();
    }

    /** Binds compatible dimensions and performs declared affine unit conversions, without evaluating target data. */
    public Proposals proposeWithDiagnostics(List<ScientificLawArchive.Unit> targetUnits,
            int maximumProposals, int maximumMappings) {
        targetUnits = List.copyOf(targetUnits);
        if (targetUnits.isEmpty() || targetUnits.size() > 8 || maximumProposals < 0 || maximumProposals > 4096
                || maximumMappings < 0 || maximumMappings > 100_000) throw new IllegalArgumentException("invalid proposal limits");
        var proposals = new ArrayList<Proposal>();
        var expressions = new LinkedHashSet<String>();
        var visited = new int[1];
        for (var fragment : fragments) {
            if (proposals.size() >= maximumProposals || visited[0] >= maximumMappings) break;
            if (fragment.units().size() <= targetUnits.size()) {
                bind(fragment, targetUnits, new int[fragment.units().size()], 0, 0,
                        maximumProposals, maximumMappings, visited, proposals, expressions);
            }
        }
        return new Proposals(proposals, visited[0], !fragments.isEmpty()
                && (visited[0] >= maximumMappings || proposals.size() >= maximumProposals));
    }

    private static void bind(Fragment fragment, List<ScientificLawArchive.Unit> targetUnits, int[] axes,
            int depth, int used, int maximumProposals, int maximumMappings, int[] visited,
            List<Proposal> proposals, LinkedHashSet<String> expressions) {
        if (visited[0] >= maximumMappings || proposals.size() >= maximumProposals) return;
        visited[0]++;
        if (depth == axes.length) {
            var substitutions = new ScientificFormula[axes.length];
            for (int i = 0; i < axes.length; i++) {
                var from = targetUnits.get(axes[i]);
                var to = fragment.units().get(i);
                var input = ScientificFormula.input(axes[i]);
                if (!from.equals(to)) input = input.multiply(ScientificFormula.literal(from.scale()))
                        .add(ScientificFormula.literal(from.offset())).subtract(ScientificFormula.literal(to.offset()))
                        .divide(ScientificFormula.literal(to.scale()));
                substitutions[i] = input;
            }
            var formula = fragment.formula().withInputs(substitutions);
            if (expressions.add(formula.expression())) proposals.add(new Proposal(fragment.key(), formula, fragment.sourceIds()));
            return;
        }
        for (int column = 0; column < targetUnits.size() && visited[0] < maximumMappings
                && proposals.size() < maximumProposals; column++) {
            if ((used & (1 << column)) == 0
                    && fragment.units().get(depth).dimension().equals(targetUnits.get(column).dimension())) {
                axes[depth] = column;
                bind(fragment, targetUnits, axes, depth + 1, used | (1 << column), maximumProposals,
                        maximumMappings, visited, proposals, expressions);
            }
        }
    }

    private static final class Work {
        private final long maximum;
        private long used;
        private Work(long maximum) { this.maximum = maximum; }
        private void charge() { if (used == maximum) throw new Exhausted(); used++; }
    }

    private static final class Exhausted extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private Exhausted() { super(null, null, false, false); }
    }
}
