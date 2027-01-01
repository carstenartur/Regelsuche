package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/** Optional post-fit hypotheses. Domain assumptions apply only on the indicated half axes. */
public final class SymbolicRefinement {
    public record Result(ScientificFormula original, ScientificFormula selected, List<String> reasons) {
        public Result { reasons = List.copyOf(reasons); }
    }

    public enum Domain { PRESERVE, ABSOLUTE, OBSERVED_HALF_AXIS }
    private final Domain domain;
    private final double[][] samples;
    private final LongSupplier clock;
    private final long deadline;
    private final List<String> reasons = new ArrayList<>();

    private SymbolicRefinement(double[][] samples, LongSupplier clock, long deadline, Domain domain) {
        this.domain = java.util.Objects.requireNonNull(domain);
        this.samples = samples;
        this.clock = clock;
        this.deadline = deadline;
    }

    /** Caller supplies a monotone nanosecond clock. Every fifth row is reserved for confirmation. */
    public static Result propose(ScientificFormula model, double[][] x, double[] y,
                                 LongSupplier clock, long deadline) {
        return propose(model, x, y, clock, deadline, Domain.PRESERVE);
    }

    /** OBSERVED_HALF_AXIS is exploratory only. A change of sign can invalidate the result. */
    public static Result propose(ScientificFormula model, double[][] x, double[] y,
                                 LongSupplier clock, long deadline, Domain domain) {
        var keep = new Result(model, model, List.of());
        if (x.length != y.length) throw new IllegalArgumentException("observation count");
        var edit = suggest(model, x, clock, deadline, domain);
        if (edit.isEmpty()) return keep;
        var rewrite = edit.get();
        return RecoveryDiagnostics.validate(model, rewrite.formula(), x, y, "symbolic-constants",
                        RecoveryDiagnostics.Check.DICTIONARY, clock, deadline)
                .map(p -> new Result(model, p.alternative(), rewrite.details()))
                .orElse(keep);
    }

    /** Internal, unvalidated hypothesis. The caller must run the shared dictionary check. */
    record Edit(ScientificFormula formula, List<String> details) {}

    static Optional<Edit> suggest(ScientificFormula model, double[][] x,
                                  LongSupplier clock, long deadline, Domain domain) {
        if (x.length < 10 || model.portableTree().isEmpty() || model.depth() > 64
                || model.boundedOperationCount() > 500) return Optional.empty();
        var search = new SymbolicRefinement(x, clock, deadline, domain);
        if (search.done()) return Optional.empty();
        var candidate = search.rewrite(model.tree());
        if (search.reasons.isEmpty() || search.done() || candidate.depth() > 64
                || FormulaTreeOps.nodes(candidate.tree()) > 1024) return Optional.empty();
        return Optional.of(new Edit(candidate, List.copyOf(search.reasons)));
    }

    private boolean done() {
        return clock.getAsLong() >= deadline || Thread.currentThread().isInterrupted();
    }

    private ScientificFormula rewrite(Expr node) {
        if (done()) return literal(0); // discarded by the final deadline check
        if (node instanceof VariableExpr v) return input(index(v));
        var f = (FunctionExpr) node;
        if (isLiteral(f)) return constant(literalValue(f));
        Op op = operation(f);
        if (op == EXP) {
            var power = exponential(f.argument());
            if (power != null) return power;
        }
        if (op == LOG || op == SQRT) {
            var reduced = square(op, f.argument());
            if (reduced != null) return reduced;
        }
        var left = rewrite(f.argument());
        return f.arguments().size() == 1 ? left.unary(op) : left.binary(op, rewrite(right(f)));
    }

    private ScientificFormula constant(double value) {
        if (Math.rint(value) != value && Double.toString(Math.abs(value)).length() >= 10) {
            var exact = ConstantDictionary.match(value);
            if (exact != null) {
                reasons.add("constant");
                return exact;
            }
        }
        return literal(value);
    }

    private ScientificFormula exponential(Expr exponent) {
        if (!is(exponent, MULTIPLY)) return null;
        var product = (FunctionExpr) exponent;
        Expr a = product.argument(), b = right(product);
        if (is(a, LOG) || is(b, LOG)) {
            var log = (FunctionExpr) (is(a, LOG) ? a : b);
            if (!(log.argument() instanceof VariableExpr v) || sign(v) != 1) return null;
            // Leave independent exponents in their original representation.
            Expr power = log == a ? b : a;
            if (domain == Domain.PRESERVE && !contains(power, v)) return null;
            reasons.add(v.name() + ">0:exp-log");
            return input(index(v)).pow(rewrite(power));
        }
        if (a instanceof VariableExpr && b instanceof FunctionExpr) return basis(b, a);
        return basis(a, b);
    }

    private static boolean contains(Expr tree, VariableExpr variable) {
        if (tree instanceof VariableExpr v) return variable.equals(v);
        for (var child : ((FunctionExpr) tree).arguments())
            if (contains(child, variable)) return true;
        return false;
    }

    private ScientificFormula basis(Expr coefficient, Expr variable) {
        if (!(variable instanceof VariableExpr v) || !(coefficient instanceof FunctionExpr f)
                || !isLiteral(f)) return null;
        double c = literalValue(f);
        if (Math.abs(c) < 1e-6 || Math.abs(c) > 10 || c == Math.rint(c)) return null;
        var base = ConstantDictionary.match(Math.exp(c));
        if (base == null) return null;
        reasons.add("exponential-base");
        return base.pow(input(index(v)));
    }

    private ScientificFormula square(Op op, Expr term) {
        boolean inverse = is(term, DIVIDE) && ((FunctionExpr) term).argument().equals(literalTree(1));
        Expr squared = inverse ? right((FunctionExpr) term) : term;
        if (!is(squared, MULTIPLY)) return null;
        var product = (FunctionExpr) squared;
        if (!(product.argument() instanceof VariableExpr v) || !right(product).equals(v)) return null;
        // An absolute value is real-domain safe, but can change symbolic recognition.
        if (domain == Domain.PRESERVE) return null;
        if (domain == Domain.ABSOLUTE) {
            var magnitude = input(index(v)).abs();
            reasons.add("absolute-" + op.symbol);
            if (op == LOG) return literal(inverse ? -2 : 2).multiply(magnitude.log());
            return inverse ? literal(1).divide(magnitude) : magnitude;
        }
        int direction = sign(v);
        if (direction == 0) return null;
        var magnitude = direction > 0 ? input(index(v)) : literal(-1).multiply(input(index(v)));
        reasons.add(v.name() + (direction > 0 ? ">0:" : "<0:") + op.symbol);
        if (op == LOG) return literal(inverse ? -2 : 2).multiply(magnitude.log());
        return inverse ? literal(1).divide(magnitude) : magnitude;
    }

    private int sign(VariableExpr v) {
        int col = index(v), result = 0;
        for (int i = 0; i < samples.length; i++) {
            if (i % 5 == 4) continue;
            double x = samples[i][col];
            if (done() || !Double.isFinite(x) || x == 0 || result * x < 0) return 0;
            result = x > 0 ? 1 : -1;
        }
        for (int i = 4; i < samples.length; i += 5)
            if (!Double.isFinite(samples[i][col]) || !(samples[i][col] * result > 0)) return 0;
        return result;
    }

    private static int index(VariableExpr v) { return Integer.parseInt(v.name().substring(1)); }
    private static Expr right(FunctionExpr f) { return f.arguments().get(1); }
    private static boolean is(Expr e, Op op) {
        return e instanceof FunctionExpr f && !isLiteral(f) && operation(f) == op;
    }
}
