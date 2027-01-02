package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/** Complete polynomial spaces on centered coordinates. Use pivoted QR, then emit nested Horner form. */
final class PolynomialPlan {
    private PolynomialPlan() {}

    private static final class Node {
        double constant;
        final TreeMap<Integer, Node> factors = new TreeMap<>();

        ScientificFormula emit(ScientificFormula[] axes) {
            ScientificFormula sum = constant == 0 ? null : ScientificFormula.literal(constant);
            for (var entry : factors.entrySet()) {
                var term = axes[entry.getKey()].multiply(entry.getValue().emit(axes));
                sum = sum == null ? term : sum.add(term);
            }
            return sum == null ? ScientificFormula.literal(0) : sum;
        }
    }

    private record Column(int[] factors, ScientificFormula term) {}

    private static void extend(List<Column> columns, ScientificFormula[] axes, int[] path, int pos,
                               ScientificFormula product, int cap) {
        for (int j = pos == 0 ? 0 : path[pos - 1]; j < axes.length && columns.size() <= cap; j++) {
            path[pos] = j;
            var term = product == null ? axes[j] : product.multiply(axes[j]);
            if (pos + 1 == path.length) columns.add(new Column(path.clone(), term));
            else extend(columns, axes, path, pos + 1, term, cap);
        }
    }

    private static ScientificFormula[] coordinates(double[][] x) {
        var axes = new ScientificFormula[x[0].length];
        for (int j = 0; j < axes.length; j++) {
            int k = j;
            double mean = Arrays.stream(x).mapToDouble(r -> r[k]).average().orElseThrow();
            double sd = Math.sqrt(Arrays.stream(x).mapToDouble(r -> (r[k] - mean) * (r[k] - mean)).average().orElseThrow());
            axes[j] = sd > 0 && Double.isFinite(sd) ? ScientificFormula.normalizedInput(j, mean, sd)
                    : ScientificFormula.input(j);
        }
        return axes;
    }

    static void run(Sample sample, EquationSearchDeadline deadline, BiConsumer<String, ScientificFormula> retain) {
        var axes = coordinates(sample.x());
        var columns = new ArrayList<Column>();
        // The dense QR workspace holds columns of length rows + columns and a triangular factor.
        long bytes = Math.min(SearchResources.remaining(),Runtime.getRuntime().maxMemory());
        int n = sample.y().length;
        int cap = (int)Math.min(Integer.MAX_VALUE, Math.sqrt(bytes/32.0 + 0.25*n*n) - 0.5*n);
        for (int degree = 1; degree <= 5 && !deadline.stopRequested(); degree++) {
            String stage = "polynomial/" + degree;
            extend(columns, axes, new int[degree], 0, null, cap);
            if (columns.size() > cap || !SearchResources.fits(32L*columns.size()*(n+(long)columns.size()))) {
                SearchTrace.record(stage, "COLUMN_LIMIT", null, cap);
                break;
            }
            SymbolicFit fit;
            try {
                fit = SymbolicFit.fit(sample.x(), sample.y(), columns.stream().map(Column::term).toList(), 0);
            } catch (ArithmeticException ex) {
                SearchTrace.record(stage, "FIT_FAILED", null, columns.size());
                continue;
            }
            var root = new Node();
            root.constant = fit.intercept;
            for (int i = 0; i < fit.weights.length; i++) {
                if (fit.weights[i] == 0) continue;
                Node node = root;
                for (int j : columns.get(i).factors) node = node.factors.computeIfAbsent(j, ignored -> new Node());
                node.constant = fit.weights[i];
            }
            var formula = root.emit(axes).shared();
            SearchTrace.record(stage, "TREE_NODES", formula, FormulaTreeOps.nodes(formula.tree()));
            SearchTrace.record(stage, "SHARED_NODES", formula, SharedFormula.compile(formula).nodes());
            SearchTrace.record(stage, "SHARED_OPS", formula, formula.directOperationCount());
            if (!sample.domain().accepts(formula)) {
                SearchTrace.record(stage, "DOMAIN", formula, Double.NaN);
            } else retain.accept(stage, formula);
        }
    }
}
