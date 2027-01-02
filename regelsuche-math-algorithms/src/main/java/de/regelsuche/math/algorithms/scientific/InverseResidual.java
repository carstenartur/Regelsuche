package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Search the inverse additive residual for a sparse denominator containing an
 * omitted axis z. With r = y - original, test D = f (a + b/t) / r where
 * D = z^p g + w. The small dictionary reuses existing subexpressions f and g.
 * Solve r D / f instead of explicitly dividing by a possibly tiny residual.
 * Also test the direct product r = a z^p g before attempting inversion.
 * Two fitting observations propose small integers, the remaining fitting rows
 * must agree, then the untouched fifth rows can only veto the proposal.
 */
final class InverseResidual {
    private static final int MAX_FACTORS = 8;
    private static final int MAX_COLUMNS = 8;

    private final ScientificFormula original;
    private final double[][] x;
    private final double[] y;
    private final int used;
    private final Point u;
    private final Point v;
    private final List<Factor> factors;
    private final EquationSearchDeadline deadline;
    private ScientificFormula match;

    private InverseResidual(ScientificFormula original, double[][] x, double[] y, int used,
                            Point u, Point v, List<Factor> factors, EquationSearchDeadline deadline) {
        this.original = original;
        this.x = x;
        this.y = y;
        this.used = used;
        this.u = u;
        this.v = v;
        this.factors = factors;
        this.deadline = deadline;
    }

    private record Point(double[] row, double residual) {}
    private record Factor(ScientificFormula model, double first, double second) {}

    static Optional<ScientificFormula> propose(ScientificFormula original, double[][] x, double[] y,
                                               EquationSearchDeadline deadline) {
        if (deadline.stopRequested() || x.length < 15 || x.length != y.length || x[0].length < 2
                || x[0].length > MAX_COLUMNS || original.portableTree().isEmpty()
                || original.boundedOperationCount() > 32) return Optional.empty();
        int width = x[0].length;
        List<Expr> nodes = FormulaTreeOps.subtrees(original.tree());
        int used = usedColumns(nodes);
        if (used == 0 || Integer.bitCount(used) == width) return Optional.empty();
        var first = anchor(original, x, y, 0, deadline);
        var second = anchor(original, x, y, x.length / 2, deadline);
        if (first == null || second == null || first.row == second.row) return Optional.empty();
        var factors = collectFactors(nodes, width, first, second, deadline);
        if (factors.isEmpty()) return Optional.empty();
        var search = new InverseResidual(original, x, y, used, first, second, factors, deadline);
        return search.searchMissingInputs(width);
    }

    private static int usedColumns(List<Expr> nodes) {
        int used = 0;
        for (var node : nodes) {
            if (node instanceof VariableExpr v) used |= 1 << Integer.parseInt(v.name().substring(1));
        }
        return used;
    }

    /** The unit factor comes first. Discard the whole list if the search is cancelled. */
    private static List<Factor> collectFactors(List<Expr> nodes, int width, Point first, Point second,
                                               EquationSearchDeadline deadline) {
        var factors = new ArrayList<Factor>();
        factors.add(new Factor(literal(1), 1, 1));
        for (var node : nodes) {
            if (deadline.stopRequested()) return List.of();
            if (FormulaTreeOps.literal(node)) continue;
            var model = ScientificFormula.fromPortableTree(node, width);
            double a = model.applyAsDouble(first.row), b = model.applyAsDouble(second.row);
            if (a != b && Double.isFinite(a) && Double.isFinite(b)) factors.add(new Factor(model, a, b));
            if (factors.size() == MAX_FACTORS) break;
        }
        return factors;
    }

    private Optional<ScientificFormula> searchMissingInputs(int width) {
        for (int z = 0; z < width; z++) {
            if ((used & (1 << z)) != 0 || Math.abs(u.row[z]) == Math.abs(v.row[z])) continue;
            var candidate = fit(z);
            if (candidate != null) {
                if (accurate(original, candidate, x, y, z, true, deadline)) return Optional.of(candidate);
                return Optional.empty();
            }
            if (deadline.stopRequested()) return Optional.empty();
        }
        return Optional.empty();
    }

    private static Point anchor(ScientificFormula original, double[][] x, double[] y, int start,
                                EquationSearchDeadline deadline) {
        for (int i = start; i < x.length; i++) {
            if (i % 5 == 4) continue;
            if (i % 8 == 0 && deadline.stopRequested()) return null;
            double v = original.applyAsDouble(x[i]);
            double r = y[i] - v;
            if (Double.isFinite(r) && Math.abs(r) > 65536 * Math.max(Math.ulp(y[i]), Math.ulp(v)))
                return new Point(x[i], r);
        }
        return null;
    }

    private ScientificFormula fit(int z) {
        double powerU = 1, powerV = 1;
        for (int power = 1; power <= 3; power++) {
            powerU *= u.row[z];
            powerV *= v.row[z];
            for (var g : factors) {
                if (deadline.stopRequested()) return null;
                if (directProduct(z, power, g, powerU, powerV)) return match;
                if (searchFractions(z, power, g, powerU, powerV)) return match;
            }
        }
        return null;
    }

    private ScientificFormula product(int z, int power, Factor g) {
        var term = power == 1 ? input(z) : input(z).pow(literal(power));
        return g == factors.getFirst() ? term : term.multiply(g.model);
    }

    private boolean directProduct(int z, int power, Factor g, double powerU, double powerV) {
        double ratio = u.residual / (powerU * g.first);
        double scale = Math.rint(ratio);
        if (scale != 0 && Math.abs(scale) <= 8 && Math.abs(ratio - scale) <= 1e-4
                && Math.abs(v.residual / (powerV * g.second) - scale) <= 1e-4) {
            var term = product(z, power, g);
            if (scale != 1) term = literal(scale).multiply(term);
            return accept(original.add(term), z);
        }
        return false;
    }

    /** Stop on the first fitting match or an exhausted budget. Only a match sets the result. */
    private boolean searchFractions(int z, int power, Factor g, double powerU, double powerV) {
        for (int w = -1; w < u.row.length; w++) {
            if (w >= 0 && (used & (1 << w)) == 0) continue;
            double d1 = powerU * g.first + (w < 0 ? 0 : u.row[w]);
            double d2 = powerV * g.second + (w < 0 ? 0 : v.row[w]);
            for (var f : factors) {
                double h1 = u.residual * d1 / f.first;
                double h2 = v.residual * d2 / f.second;
                if (searchCoefficients(z, power, g, w, f, h1, h2)) return true;
            }
        }
        return false;
    }

    private boolean searchCoefficients(int z, int power, Factor g, int w, Factor f, double h1, double h2) {
        for (int t = -1; t < u.row.length; t++) {
            if (t >= 0 && (used & (1 << t)) == 0) continue;
            var coefficients = solve(h1, h2, t);
            if (coefficients == null) continue;
            if (deadline.stopRequested()) return true;
            var denominator = product(z, power, g);
            if (w >= 0) denominator = denominator.add(input(w));
            var numerator = coefficients.numerator(t);
            if (f != factors.getFirst()) numerator = f.model.multiply(numerator);
            if (accept(original.add(numerator.divide(denominator)), z)) return true;
        }
        return false;
    }

    private record Coefficients(double a, double b) {
        ScientificFormula numerator(int t) {
            return t < 0 ? literal(a) : literal(a).add(literal(b).divide(input(t)));
        }
    }

    /** Solve h = a + b/t at both anchors. A missing t means a constant numerator. */
    private Coefficients solve(double h1, double h2, int t) {
        double b = t < 0 ? 0 : Math.rint((h1 - h2) / (1 / u.row[t] - 1 / v.row[t]));
        if (!(Math.abs(b) <= 8) || (t >= 0 && b == 0)) return null;
        double p = t < 0 ? 0 : b / u.row[t];
        double q = t < 0 ? 0 : b / v.row[t];
        double a = Math.rint(h1 - p);
        if (!(Math.abs(a) <= 8) || (a == 0 && b == 0)
                || !(Math.abs(h1 - (a + p)) <= 1e-4)
                || !(Math.abs(h2 - (a + q)) <= 1e-4)) return null;
        return new Coefficients(a, b);
    }

    private boolean accept(ScientificFormula candidate, int z) {
        if (!accurate(original, candidate, x, y, z, false, deadline)) return false;
        match = candidate;
        return true;
    }

    private static boolean accurate(ScientificFormula original, ScientificFormula candidate, double[][] x,
                                    double[] y, int z, boolean check, EquationSearchDeadline deadline) {
        int count = 0;
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < y.length; i++) {
            if ((i % 5 == 4) != check) continue;
            if (i % 8 == 0 && deadline.stopRequested()) return false;
            double before = original.applyAsDouble(x[i]), after = candidate.applyAsDouble(x[i]);
            double error = Math.abs(y[i] - after);
            if (!Double.isFinite(before) || !(error <= 32 * Math.ulp(y[i]))) return false;
            if (Math.abs(y[i] - before) > 65536 * Math.max(Math.ulp(y[i]), Math.ulp(before))) {
                min = Math.min(min, x[i][z]);
                max = Math.max(max, x[i][z]);
                count++;
            }
        }
        return count >= (check ? 3 : 8) && min < max && !deadline.stopRequested();
    }
}
