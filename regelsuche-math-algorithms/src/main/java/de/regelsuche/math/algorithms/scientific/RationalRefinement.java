package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.HashSet;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Recover compact rationals in an already fitted expression. The expression must
 * already approximate the observations. A replacement must explain every observation
 * to rounding precision on both partitions. This is a hypothesis, not a proof.
 */
final class RationalRefinement {
    private RationalRefinement() {}

    static Optional<ScientificFormula> propose(ScientificFormula original, double[][] x, double[] y,
                                                 EquationSearchDeadline deadline) {
        if (deadline.stopRequested() || x.length < 10 || x.length != y.length
                || original.portableTree().isEmpty() || original.depth() > 48 || original.boundedOperationCount() > 300)
            return Optional.empty();
        var tree = original.tree();
        if (!uncertain(tree)) return Optional.empty();
        for (int i = 0; i < x.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return Optional.empty();
            double error = Math.abs(original.applyAsDouble(x[i]) - y[i]);
            if (!(error <= 1e-8 + 1e-6 * Math.abs(y[i]))) return Optional.empty();
        }
        var exact = polynomial(tree, x, y, deadline);
        // ExactObservedPolynomial has already verified the rational identity on every
        // dyadic observation, independently of Horner rounding in the returned tree.
        if (exact.isPresent() && precise(original, exact.get(), x, y, deadline, true)) return exact;
        var rewrite = rationalize(tree);
        if (rewrite.tree().equals(tree) || !integralLeaves(rewrite.tree()) || !precise(original, rewrite, x, y, deadline, false)) return Optional.empty();
        return Optional.of(rewrite);
    }

    /** Bound every row and prevent a small systematic degradation inside either partition. */
    private static boolean precise(ScientificFormula original, ScientificFormula model, double[][] x, double[] y,
                                   EquationSearchDeadline deadline, boolean exactOnData) {
        double[] before = new double[2], after = new double[2];
        for (int i = 0; i < y.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return false;
            int part = i % 5 == 4 ? 1 : 0;
            double actual = model.applyAsDouble(x[i]);
            double ulp = Math.ulp(y[i]);
            double error = Math.abs(actual - y[i]) / ulp;
            if (!(error <= 64)) return false;
            before[part] += Math.abs(original.applyAsDouble(x[i]) - y[i]) / ulp;
            after[part] += error;
        }
        return exactOnData || (after[0] <= before[0] && after[1] <= before[1]);
    }

    private static boolean integralLeaves(Expr tree) {
        if (!(tree instanceof FunctionExpr f)) return true;
        if (isLiteral(f)) return literalValue(f) == Math.rint(literalValue(f));
        for (var c : f.arguments()) if (!integralLeaves(c)) return false;
        return true;
    }

    private static boolean uncertain(Expr tree) {
        if (!(tree instanceof FunctionExpr f)) return false;
        if (isLiteral(f)) {
            double v = Math.abs(literalValue(f));
            return v != Math.rint(v) && Double.toString(v).length() >= 10;
        }
        for (var c : f.arguments()) if (uncertain(c)) return true;
        return false;
    }

    /** Reuse the exact interpolation engine only for existing single-axis polynomials. */
    private static Optional<ScientificFormula> polynomial(Expr tree, double[][] x, double[] y,
                                                          EquationSearchDeadline deadline) {
        int[] column = {-1};
        int degree = degree(tree, column);
        if (degree < 1 || degree > 6 || column[0] < 0 || deadline.stopRequested()) return Optional.empty();
        var unique = new HashSet<Double>();
        for (int i = 0; i < x.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return Optional.empty();
            if (i % 5 != 4) unique.add(x[i][column[0]]);
        }
        if (unique.size() < degree + 2) return Optional.empty();
        var checks = new HashSet<Double>();
        for (int i = 4; i < x.length; i += 5) if (!unique.contains(x[i][column[0]])) checks.add(x[i][column[0]]);
        if (checks.size() < 2) return Optional.empty();
        var fast = IntegralInterpolation.fit(x, y, column[0], degree, deadline);
        if (fast.isPresent() || deadline.stopRequested()) return fast;
        var axis = new double[x.length][1];
        for (int i = 0; i < x.length; i++) axis[i][0] = x[i][column[0]];
        int[][] parts = {IntStream.range(0, y.length).filter(i -> i%5 != 4).toArray(),
                IntStream.range(0, y.length).filter(i -> i%10 == 4).toArray(),
                IntStream.range(0, y.length).filter(i -> i%10 == 9).toArray()};
        var fits = ExactObservedPolynomial.fit(axis, y, parts);
        if (fits.size() != 1 || deadline.stopRequested()) return Optional.empty();
        var formula = fits.getFirst().archiveFormula();
        if (formula.isEmpty() || degree(formula.get().tree(), new int[]{-1}) != degree) return Optional.empty();
        return Optional.of(remap(formula.get().tree(), column[0]));
    }

    private static int degree(Expr tree, int[] axis) {
        if (tree instanceof VariableExpr v) {
            int index = Integer.parseInt(v.name().substring(1));
            if (axis[0] < 0) axis[0] = index;
            return axis[0] == index ? 1 : -1;
        }
        var f = (FunctionExpr)tree;
        if (isLiteral(f)) return 0;
        if (f.arguments().size() != 2) return -1;
        int a = degree(f.argument(), axis);
        Expr right = f.arguments().get(1);
        int b = degree(right, axis);
        if (a < 0 || b < 0 || a > 6 || b > 6) return -1;
        return switch (operation(f)) {
            case ADD, SUBTRACT -> Math.max(a, b);
            case MULTIPLY -> a + b;
            case DIVIDE -> b == 0 ? a : -1;
            case POWER -> {
                double d = right instanceof FunctionExpr r && isLiteral(r) ? literalValue(r) : Double.NaN;
                yield d > 0 && d <= 6 && d == Math.rint(d) ? a * (int)d : -1;
            }
            default -> -1;
        };
    }

    private static ScientificFormula remap(Expr node, int column) {
        if (node instanceof VariableExpr) return input(column);
        var f = (FunctionExpr)node;
        if (isLiteral(f)) return literal(literalValue(f));
        return remap(f.argument(), column).binary(operation(f), remap(f.arguments().get(1), column));
    }

    private static ScientificFormula rationalize(Expr node) {
        if (node instanceof VariableExpr v) return input(Integer.parseInt(v.name().substring(1)));
        var f = (FunctionExpr)node;
        if (isLiteral(f)) return fraction(literalValue(f));
        if (operation(f) == ADD) {
            if (roundoff(f.argument())) return rationalize(f.arguments().get(1));
            if (roundoff(f.arguments().get(1))) return rationalize(f.argument());
        }
        var left = rationalize(f.argument());
        return f.arguments().size() == 1 ? left.unary(operation(f))
                : left.binary(operation(f), rationalize(f.arguments().get(1)));
    }

    private static boolean roundoff(Expr node) {
        return node instanceof FunctionExpr product && !isLiteral(product) && operation(product) == MULTIPLY
                && product.argument() instanceof FunctionExpr f && isLiteral(f)
                && Math.abs(literalValue(f)) < 8 * Math.ulp(1.0)
                && product.arguments().get(1) instanceof VariableExpr;
    }

    /** Bounded convergents. Near matches are permitted for small denominators only. */
    private static ScientificFormula fraction(double value) {
        double magnitude = Math.abs(value);
        if (value == Math.rint(value) || magnitude > 4096 || magnitude < 1.0 / 1025)
            return literal(value);
        double next = magnitude;
        long p0=0, p1=1, q0=1, q1=0;
        for (int i=0; i<24 && next<=4096; i++) {
            long a = (long)next;
            long p = a*p1+p0, q = a*q1+q0;
            if (q>1024 || p>65536) break;
            if (p>0 && Math.abs(magnitude-(double)p/q) <= (q<=16 ? 5e-7 : 5e-12)*magnitude) {
                var numerator = literal(value<0 ? -p : p);
                return q==1 ? numerator : numerator.divide(literal(q));
            }
            p0=p1; p1=p; q0=q1; q1=q;
            next=1/(next-a);
        }
        return literal(value);
    }
}
