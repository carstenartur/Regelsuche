package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

/** Squared-loss gradient boosting. Each stage fits a centered one-term correction to the current residual. */
final class ResidualRules {
    enum Family { LOCAL, HINGE }
    private static final double STEP = 0.6;
    private final Sample data;
    private final Family family;
    private final List<Direction> directions = new ArrayList<>();
    private final List<ScientificFormula> active = new ArrayList<>();
    private final double[] residual;
    private int stages;

    private record Direction(ScientificFormula term, double[] unit) {
        double projection(double[] r) {
            double dot = 0;
            for (int i = 0; i < r.length; i++) dot += unit[i] * r[i];
            return dot;
        }
    }

    ResidualRules(Sample data, Family family) {
        this.data = data;
        this.family = family;
        int p = data.x()[0].length;
        for (int j = 0; j < p; j++) active.add(input(j));
        var start = SymbolicFit.fit(data.x(), data.y(), active, 0.1).formula();
        residual = data.y().clone();
        for (int i = 0; i < residual.length; i++) residual[i] -= start.applyAsDouble(data.x()[i]);
        for (int j = 0; j < p; j++) knots(j);
    }

    // Cuts are learned from the current fitting fold only.
    private void knots(int j) {
        double[] sorted = Arrays.stream(data.x()).mapToDouble(x -> x[j]).sorted().toArray();
        int n = sorted.length;
        double previous = Double.NaN;
        for (int k = 1; k < 8; k++) {
            int rank = (int) ((long) n * k / 8);
            if (rank == 0) continue;
            double cut = 0.5 * sorted[rank - 1] + 0.5 * sorted[rank];
            if (cut == previous || cut >= sorted[n - 1]) continue;
            previous = cut;
            var delta = input(j).subtract(literal(cut));
            if (family == Family.HINGE) {
                add(delta.add(delta.abs()).multiply(literal(0.5)));
            } else {
                // Strict step, including an exact zero at the cut.
                var gate = delta.sign().subtract(literal(0.5)).sign().add(literal(1)).multiply(literal(0.5));
                add(gate);
                add(gate.multiply(delta));
            }
        }
    }

    private Direction direction(ScientificFormula term) {
        var col = SparseAdditiveSearch.column(data.x(), "", term.boundedOperationCount(), term);
        if (col == null) return null;
        double[] unit = col.values();
        double mean = Arrays.stream(unit).average().orElseThrow();
        double norm = Math.sqrt(unit.length) * col.scale();
        for (int i = 0; i < unit.length; i++) unit[i] = (unit[i] - mean) / norm;
        return new Direction(term, unit);
    }

    private void add(ScientificFormula term) {
        var direction = direction(term);
        if (direction != null) directions.add(direction);
    }

    private Direction best(List<Direction> options) {
        double score = 0;
        Direction winner = null;
        for (var candidate : options) {
            double improvement = Math.abs(candidate.projection(residual));
            if (improvement > score) {
                score = improvement;
                winner = candidate;
            }
        }
        return winner;
    }

    private void update(Direction direction) {
        double weight = STEP * direction.projection(residual);
        for (int i = 0; i < residual.length; i++) residual[i] -= weight * direction.unit[i];
        active.add(direction.term);
    }

    /** Per-fold state is extended monotonically. A previously selected checkpoint is a frozen fit. */
    SymbolicFit extend(int target) {
        while (stages < target) {
            var next = best(directions);
            if (next == null) break;
            update(next);
            var products = new ArrayList<Direction>();
            for (int j = 0; j < data.x()[0].length; j++) {
                int axis = j;
                double center = Arrays.stream(data.x()).mapToDouble(row -> row[axis]).average().orElseThrow();
                var interaction = next.term.multiply(input(j).subtract(literal(center)));
                var term = direction(interaction);
                if (term != null) products.add(term);
            }
            var localSlope = best(products);
            if (localSlope != null) update(localSlope);
            stages++;
        }
        var unique = new LinkedHashMap<Expr, ScientificFormula>();
        for (var term : active) unique.putIfAbsent(term.tree(), term);
        // Joint refit of all intercepts and slopes. Quantile knots are discrete structure choices.
        return SymbolicFit.fit(data.x(), data.y(), List.copyOf(unique.values()), 1);
    }
}
