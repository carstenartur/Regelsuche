package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/** Bounded recovery proposals and precision diagnostics. Never pass reference expressions into candidate generation.
 * Alternatives do not overwrite the incumbent. Supply a monotone CPU clock. */
public final class RecoveryDiagnostics {
    private RecoveryDiagnostics() {}
    public record Proposal(ScientificFormula original, ScientificFormula alternative,
                           String rationale, double fit, double check) {}
    public record Ratio(int numerator, int denominator) {}
    public record Relation(int first, int second, int denominator,
                           ScientificFormula formula, double error) {}
    public record Resolution(BigDecimal term, BigDecimal halfUlp, boolean lostOnAddition) {}
    private static final double EPS = 5e-12;

    private static boolean close(double x, double expected) {
        return Double.isFinite(x) && Double.isFinite(expected) && expected != 0
            && Math.abs(x - expected) <= EPS * Math.abs(expected);
    }

    /** 1. Screen an omitted input on the original rows. A permutation alone
     * is no evidence that the measured residual contains a usable signal. */
    public static Optional<Proposal> restore(ScientificFormula original, int column,
            double[][] x, double[] y, LongSupplier clock, long end) {
        if (x.length < 10 || x.length != y.length) return Optional.empty();
        var z = input(column);
        var one = literal(1);
        var terms = new ArrayList<>(List.of(z, z.multiply(z), one.divide(z),
            one.divide(z.multiply(z)), z.log(), z.exp(), z.sin()));
        for (int j = 0; j < x[0].length; j++) {
            if (j == column) continue;
            var w = input(j);
            terms.add(one.divide(z.multiply(w)));
            terms.add(one.divide(z.multiply(z).multiply(w.log())));
            terms.add(w.divide(z));
        }
        Proposal best = null;
        for (var term : terms) {
            if (clock.getAsLong() >= end || Thread.currentThread().isInterrupted())
                return Optional.empty();
            double coefficient = fit(original, term, x, y, clock, end);
            if (!Double.isFinite(coefficient) || coefficient == 0) continue;
            double n = Math.rint(coefficient);
            if (close(coefficient, n)) coefficient = n;
            var candidate = original.add(literal(coefficient).multiply(term));
            var p = validate(original, candidate, x, y, "residual", true, clock, end);
            if (p.isPresent() && (best == null || p.get().fit() < best.fit()))
                best = p.get();
        }
        return clock.getAsLong() < end ? Optional.ofNullable(best) : Optional.empty();
    }

    private static double fit(ScientificFormula f, ScientificFormula t, double[][] x,
                              double[] y, LongSupplier clock, long end) {
        double dot = 0, norm = 0;
        for (int i = 0; i < y.length; i++) {
            if (i % 5 == 4) continue;
            if (clock.getAsLong() >= end) return Double.NaN;
            double residual = y[i] - f.applyAsDouble(x[i]);
            double basis = t.applyAsDouble(x[i]);
            dot = Math.fma(residual, basis, dot);
            norm = Math.fma(basis, basis, norm);
        }
        return norm > 0 && Double.isFinite(norm) ? dot / norm : Double.NaN;
    }

    /** 2. Compare on each training row and the confirmation split.
     * Externally measured score and domain checks remain separate. */
    public static Optional<Proposal> validate(ScientificFormula old, ScientificFormula candidate,
            double[][] x, double[] y, String reason, boolean requireGain,
            LongSupplier clock, long end) {
        return validate(old, candidate, x, y, reason, requireGain ? Check.RESIDUAL : Check.EQUIVALENT,
                clock, end);
    }

    private static double tolerance(double target) { return 1e-8 + 1e-6 * Math.abs(target); }

    static boolean acceptable(double before, double after, double target, Check policy) {
        double scale = Math.abs(target);
        if (policy == Check.DICTIONARY) {
            scale = Math.max(scale, Math.abs(before));
            if (Math.abs(after - before) > 1e-10 * scale) return false;
        }
        double u = Math.abs(before - target), v = Math.abs(after - target);
        return Double.isFinite(u) && Double.isFinite(v) && v <= tolerance(target)
                && v <= u + 128 * Math.ulp(scale);
    }

    /** Preserve each family's original acceptance conditions in the common row check. */
    enum Check { EQUIVALENT, RESIDUAL, DICTIONARY }

    static Optional<Proposal> validate(ScientificFormula old, ScientificFormula candidate,
            double[][] x, double[] y, String reason, Check policy,
            LongSupplier clock, long end) {
        if (y.length != x.length || y.length < 10) return Optional.empty();
        double[] a = new double[2], b = new double[2];
        for (int i = 0; i < y.length; i++) {
            // Bound clock overhead for short, pure expression trees. Every row still
            // checks interruption and every candidate has a final deadline check.
            if (Thread.currentThread().isInterrupted() || (i % 8 == 0 && clock.getAsLong() >= end))
                return Optional.empty();
            double before = old.applyAsDouble(x[i]), after = candidate.applyAsDouble(x[i]);
            double limit = tolerance(y[i]);
            double u = Math.abs(before-y[i]), v = Math.abs(after-y[i]);
            if (!acceptable(before, after, y[i], policy)) return Optional.empty();
            int split = i % 5 == 4 ? 1 : 0;
            a[split] = Math.max(a[split], u / limit);
            b[split] = Math.max(b[split], v / limit);
        }
        if (policy == Check.RESIDUAL && !(b[0] < a[0] * .5 && b[1] < a[1] * .5)) return Optional.empty();
        if (Thread.currentThread().isInterrupted() || clock.getAsLong() >= end) return Optional.empty();
        return Optional.of(new Proposal(old, candidate, reason, b[0], b[1]));
    }

    /** sqrt(c*z*z*(1+w)) = sqrt(c)*abs(z)*sqrt(1+w).
     * An explicit positive domain contract may remove abs, never sample signs. */
    public static ScientificFormula scaledRoot(ScientificFormula z, ScientificFormula w,
            ScientificFormula scale, boolean positiveDomain) {
        return scale.sqrt().multiply(positiveDomain ? z : z.abs()).multiply(literal(1).add(w).sqrt());
    }

    /** 3. Bounded integer relation q*value = a*u + b*v.
     * Reject materially distinct alternatives inside the matching window. */
    public static Optional<Relation> relation(double value, ScientificFormula u,
            ScientificFormula v, LongSupplier clock, long end) {
        if (!Double.isFinite(value) || value == 0) return Optional.empty();
        double left = u.applyAsDouble(new double[0]);
        double right = v.applyAsDouble(new double[0]);
        Relation best = null;
        for (int q = 1; q <= 8; q++) {
            for (int a = -6; a <= 6; a++) {
                if (clock.getAsLong() >= end || Thread.currentThread().isInterrupted())
                    return Optional.empty();
                if (a == 0) continue;
                for (int b = -6; b <= 6; b++) {
                    if (b == 0) continue;
                    double z = (a * left + b * right) / q;
                    if (!close(z, value)) continue;
                    if (best != null && Math.abs(z - best.formula().applyAsDouble(new double[0]))
                            > 16 * Math.ulp(value)) return Optional.empty();
                    if (best == null || Math.abs(z - value) < best.error()) {
                        var f = literal(a).multiply(u).add(literal(b).multiply(v)).divide(literal(q));
                        best = new Relation(a, b, q, f, Math.abs(z - value));
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** 4. Infer one common factor, preserving signs and coefficient order. */
    public static List<Ratio> proportional(double... values) {
        if (values.length < 2 || !Double.isFinite(values[0]) || values[0] == 0) return List.of();
        var result = new ArrayList<Ratio>();
        for (double coefficient : values) {
            double ratio = coefficient / values[0];
            if (coefficient == 0) { result.add(new Ratio(0, 1)); continue; }
            Ratio item = null;
            for (int q = 1; q <= 12; q++) {
                double n = Math.rint(q * ratio);
                if (Math.abs(n) <= 16 && close(ratio, n / q)) {
                    item = new Ratio((int)n, q);
                    break;
                }
            }
            if (item == null) return List.of();
            result.add(item);
        }
        return List.copyOf(result);
    }

    /** Recover a scaled binomial cubic from the coefficients in ascending order.
     * Input model outer*sqrt(inner/P(x)), real branch with P and inner positive. */
    public static Optional<ScientificFormula> cubic(ScientificFormula x, double outer,
            double inner, double... p) {
        if (p.length != 4 || !(p[0] > 0) || !(inner > 0)) return Optional.empty();
        double k = Math.rint(p[1] / (3*p[0]));
        if (k == 0 || Math.abs(k) > 16 || !close(p[1]/p[0],3*k)
                || !close(p[2]/p[0],3*k*k) || !close(p[3]/p[0],k*k*k))
            return Optional.empty();
        double gain = outer * Math.sqrt(inner / p[0]);
        if (!close(gain,1)) return Optional.empty();
        return Optional.of(literal(1).add(literal(k).multiply(x))
            .pow(literal(-3).divide(literal(2))));
    }

    /** Input outer*inner/(a+b*(x/d)^2), d nonzero. */
    public static Optional<ScientificFormula> quadratic(ScientificFormula x, double outer,
            double inner, double a, double b, double d) {
        if (a == 0 || d == 0 || !close(b / a / d / d, 1)) return Optional.empty();
        double scaled = outer * inner / a * Math.PI;
        double n = Math.rint(scaled);
        if (Math.abs(n) > 16 || !close(scaled, n)) return Optional.empty();
        var pi = literal(4).multiply(literal(1).atan());
        return Optional.of(literal(n).divide(pi.multiply(literal(1).add(x.multiply(x)))));
    }

    /** 5. Generate a second notation on the shared positive real domain.
     * This is not a floating-point identity when reciprocals overflow. */
    public static Optional<ScientificFormula> logVariant(ScientificFormula original, int columns) {
        if (original.portableTree().isEmpty() || original.depth() > 48
                || original.boundedOperationCount() > 300) return Optional.empty();
        return logVariant(original, columns, Integer.MAX_VALUE);
    }

    static Optional<ScientificFormula> logVariant(ScientificFormula original, int columns, int limit) {
        if (original.portableTree().isEmpty() || original.depth() > 48 || original.boundedOperationCount() > 300) return Optional.empty();
        int[] count = {0, limit};
        var variant = visit(original.tree(), columns, count);
        if (count[0] == 0 || variant.depth() > 64 || FormulaTreeOps.nodes(variant.tree()) > 1024)
            return Optional.empty();
        return Optional.of(variant);
    }

    private static ScientificFormula visit(Expr e, int cols, int[] count) {
        if (!(e instanceof FunctionExpr f) || isLiteral(f))
            return ScientificFormula.fromPortableTree(e, cols);
        var op = operation(f);
        if (op == Op.LOG && count[0] < count[1]) {
            count[0]++;
            if (f.argument() instanceof FunctionExpr div && !isLiteral(div)
                    && operation(div) == Op.DIVIDE && div.argument().equals(literalTree(1))) {
                var base = ScientificFormula.fromPortableTree(div.arguments().get(1), cols);
                return literal(-1).multiply(base.log());
            }
            var arg = ScientificFormula.fromPortableTree(f.argument(), cols);
            return literal(-1).multiply(literal(1).divide(arg).log());
        }
        var a = visit(f.argument(), cols, count);
        return f.arguments().size() == 1 ? a.unary(op)
            : a.binary(op, visit(f.arguments().get(1), cols, count));
    }

    /** 6. Recompute coefficient*exp(exponent) before binary64 rounding.
     * Bounded range reduction and Taylor summation at two precisions.
     * Numerical diagnostic only. It cannot restore information absent from the data. */
    public static Resolution resolution(double dominant, BigDecimal coefficient,
            BigDecimal exponent, int digits) {
        if (!Double.isFinite(dominant) || digits < 20 || digits > 500
                || exponent.abs().compareTo(BigDecimal.valueOf(10000)) > 0)
            throw new IllegalArgumentException("precision or range");
        var mc = new MathContext(digits, RoundingMode.HALF_EVEN);
        var low = exp(exponent, digits+16).multiply(coefficient,mc);
        var high = exp(exponent, digits+32).multiply(coefficient,mc);
        if (low.compareTo(high) != 0) throw new ArithmeticException("unstable rounding");
        double neighbour = Math.nextAfter(dominant, high.signum() < 0
            ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY);
        if (!Double.isFinite(neighbour)) throw new ArithmeticException("overflow boundary");
        var centre = new BigDecimal(dominant);
        var half = new BigDecimal(neighbour).subtract(centre).abs().divide(BigDecimal.valueOf(2));
        return new Resolution(high, half, centre.add(high).doubleValue() == dominant);
    }

    private static BigDecimal exp(BigDecimal x, int digits) {
        var mc = new MathContext(digits, RoundingMode.HALF_EVEN);
        int shifts = 0;
        while (x.abs().compareTo(BigDecimal.ONE) > 0) {
            x = x.divide(BigDecimal.valueOf(2), mc);
            shifts++;
        }
        var term = BigDecimal.ONE;
        var sum = BigDecimal.ONE;
        for (int i=1; i<=digits*3; i++) {
            term = term.multiply(x,mc).divide(BigDecimal.valueOf(i),mc);
            var next = sum.add(term,mc);
            if (next.compareTo(sum) == 0) {
                for (int j=0; j<shifts; j++) sum = sum.multiply(sum,mc);
                return sum;
            }
            sum = next;
        }
        throw new ArithmeticException("series did not converge");
    }
}
