package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Bounded post-fit search for (a * constant + b) / d. Only an observed improvement
 * on both partitions supports a substitution. A close literal alone is insufficient.
 */
final class CompositeConstants {
    private CompositeConstants() {}

    // Store compact recipes and build expression trees only for matching coefficients.
    private record Recipe(double value, ScientificFormula base, int factor, int offset, int divisor) {
        ScientificFormula expression(double target) {
            var result = factor == 1 ? base : literal(factor).multiply(base);
            if (offset != 0) result = result.add(literal(offset));
            if (divisor != 1) result = result.divide(literal(divisor));
            return Math.copySign(1, target) == Math.copySign(1, value) ? result : literal(-1).multiply(result);
        }
    }

    private static final class Index {
        static final List<Recipe> SORTED = create();

        private static List<Recipe> create() {
            var rows = new ArrayList<Recipe>();
            var one = literal(1);
            var pi = literal(4).multiply(one.atan());
            var e = one.exp();
            var bases = new ArrayList<>(List.of(pi, e, one.divide(pi), one.divide(e), pi.multiply(pi),
                    one.divide(pi.multiply(pi)), pi.sqrt(), literal(2).multiply(pi).sqrt(),
                    pi.multiply(literal(2).sqrt()), e.multiply(pi), pi.log()));
            for (int i : new int[]{2, 3, 5, 6, 7, 10, 11, 13}) {
                bases.add(literal(i).sqrt());
                bases.add(literal(i).log());
                bases.add(one.divide(literal(i).log()));
            }
            for (var base : bases) {
                double unit = base.applyAsDouble(new double[0]);
                for (int a = 1; a <= 6; a++) {
                    for (int b = -4; b <= 4; b++) {
                        for (int d = 1; d <= 8; d++) {
                            if (gcd(gcd(a, Math.abs(b)), d) == 1)
                                rows.add(new Recipe((a * unit + b) / d, base, a, b, d));
                        }
                    }
                }
            }
            for (int d = 2; d <= 16; d++) {
                for (int n = 1; n < d; n++) {
                    if (gcd(n, d) == 1) {
                        var log = literal(n).divide(literal(d)).log();
                        rows.add(new Recipe(Math.log((double) n / d), log, 1, 0, 1));
                    }
                }
            }
            rows.sort(Comparator.comparingDouble(r -> Math.abs(r.value())));
            return List.copyOf(rows);
        }

        private static int gcd(int a, int b) {
            return b == 0 ? a : gcd(b, a % b);
        }
    }

    /** Optional shared initialization before a series of independent time-limited searches. */
    static void warmUp() {
        if (Index.SORTED.isEmpty()) throw new IllegalStateException("empty constant index");
    }

    private static ScientificFormula match(double value) {
        double target = Math.abs(value);
        if (!(target > 0 && target < 100) || target == Math.rint(target)
                || Double.toString(target).length() < 10) return null;
        var rows = Index.SORTED;
        double radius = target * 5e-12;
        int low = 0, high = rows.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (Math.abs(rows.get(mid).value()) < target - radius) low = mid + 1;
            else high = mid;
        }
        ScientificFormula best = null;
        for (int i = low; i < rows.size(); i++) {
            var recipe = rows.get(i);
            double candidate = Math.abs(recipe.value());
            if (candidate > target + radius) break;
            // Do not choose between genuinely different constants within the matching window.
            if (candidate - Math.abs(rows.get(low).value()) > 16 * Math.ulp(target)) return null;
            var expression = recipe.expression(value);
            if (best == null || expression.boundedOperationCount() < best.boundedOperationCount()) best = expression;
        }
        return best;
    }

    static Optional<ScientificFormula> propose(ScientificFormula original, double[][] x, double[] y,
                                               EquationSearchDeadline deadline) {
        if (deadline.stopRequested() || x.length < 10 || x.length != y.length
                || original.portableTree().isEmpty() || original.depth() > 48 || original.boundedOperationCount() > 300)
            return Optional.empty();
        var replacements = new LinkedHashMap<Double, ScientificFormula>();
        if (!collect(original.tree(), replacements, deadline) || replacements.isEmpty() || deadline.stopRequested())
            return Optional.empty();
        var candidate = rewrite(original.tree(), replacements, null);
        if (candidate.depth() > 64 || FormulaTreeOps.nodes(candidate.tree()) > 1024
                || !improves(original, candidate, x, y, deadline)) return Optional.empty();
        // One large improvement must not hide a second, unjustified change to a true decimal.
        if (replacements.size() > 1) {
            for (Double key : replacements.keySet()) {
                if (deadline.stopRequested() || !improves(rewrite(original.tree(), replacements, key),
                        candidate, x, y, deadline)) return Optional.empty();
            }
        }
        return deadline.stopRequested() ? Optional.empty() : Optional.of(candidate);
    }

    private static boolean collect(Expr node, Map<Double, ScientificFormula> replacements,
                                   EquationSearchDeadline deadline) {
        if (!(node instanceof FunctionExpr function)) return true;
        if (isLiteral(function)) {
            double value = literalValue(function);
            if (value != Math.rint(value)) {
                if (deadline.stopRequested()) return false;
                replacements.computeIfAbsent(value, CompositeConstants::match);
            }
            return replacements.size() <= 3;
        }
        for (var child : function.arguments()) if (!collect(child, replacements, deadline)) return false;
        return true;
    }

    private static ScientificFormula rewrite(Expr node, Map<Double, ScientificFormula> replacements, Double skip) {
        if (node instanceof VariableExpr v) return input(Integer.parseInt(v.name().substring(1)));
        var function = (FunctionExpr) node;
        if (isLiteral(function)) {
            double value = literalValue(function);
            var replacement = replacements.get(value);
            return replacement == null || (skip != null && skip == value) ? literal(value) : replacement;
        }
        var op = operation(function);
        if (op == Op.EXP && function.argument() instanceof FunctionExpr product && !isLiteral(product)
                && operation(product) == Op.MULTIPLY) {
            for (int i = 0; i < 2; i++) {
                if (product.arguments().get(i) instanceof FunctionExpr f && isLiteral(f)) {
                    double value = literalValue(f);
                    if (skip != null && skip == value) continue;
                    var base = shortBase(replacements.get(value));
                    if (base != null) return base.pow(rewrite(product.arguments().get(1 - i), replacements, skip));
                }
            }
        }
        var left = rewrite(function.argument(), replacements, skip);
        return function.arguments().size() == 1 ? left.unary(op)
                : left.binary(op, rewrite(function.arguments().get(1), replacements, skip));
    }

    /** For exp(log(p/q) * x), use a positive, terminating decimal base when one
     * literal replaces a division. Never round a non-terminating expansion. */
    private static ScientificFormula shortBase(ScientificFormula coefficient) {
        if (coefficient == null || !(coefficient.tree() instanceof FunctionExpr f)
                || isLiteral(f) || operation(f) != Op.LOG
                || !(f.argument() instanceof FunctionExpr ratio) || isLiteral(ratio) || operation(ratio) != Op.DIVIDE
                || !(ratio.argument() instanceof FunctionExpr a) || !isLiteral(a)
                || !(ratio.arguments().get(1) instanceof FunctionExpr b) || !isLiteral(b)) return null;
        int n = (int) literalValue(a);
        int d = (int) literalValue(b);
        if (n <= 0 || d <= 0 || n != literalValue(a) || d != literalValue(b)) return null;
        for (int scale = 1; scale <= 10000; scale *= 10) {
            if ((long) n * scale % d == 0) return literal((double) n / d);
        }
        return null;
    }

    private static boolean improves(ScientificFormula original, ScientificFormula candidate, double[][] x,
                                    double[] y, EquationSearchDeadline deadline) {
        double[] before = new double[2], after = new double[2];
        for (int i = 0; i < y.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return false;
            double prior = original.applyAsDouble(x[i]);
            double revised = candidate.applyAsDouble(x[i]);
            if (!RecoveryDiagnostics.acceptable(prior, revised, y[i], RecoveryDiagnostics.Check.EQUIVALENT))
                return false;
            double ulp = Math.ulp(y[i]);
            double error = Math.abs(revised - y[i]) / ulp;
            if (!(error <= 64) || Math.abs(prior - y[i]) > 1e-8 + 1e-6 * Math.abs(y[i])) return false;
            int part = i % 5 == 4 ? 1 : 0;
            before[part] += Math.abs(prior - y[i]) / ulp;
            after[part] += error;
        }
        return after[0] * 2 < before[0] && after[1] * 2 < before[1];
    }
}
