package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.RecoveryDiagnostics.*;
import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.FormulaRefinement.Candidate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Explicit opt-in postprocessing. No task IDs, reference formulas or test points.
 * The original predictor is retained for comparison and fallback. */
public final class RecoveryAlternatives {

    public record TinyTerm(double dominant, BigDecimal coefficient, BigDecimal exponent) {}
    public record Report(ScientificFormula original, List<Proposal> candidates,
                         List<Resolution> diagnostics, boolean expired) {
        public Report {
            candidates = List.copyOf(candidates);
            diagnostics = List.copyOf(diagnostics);
        }

        /** Reproduce the broad historical policy for comparison only.
         * This can introduce reciprocals and lose symbolic matches.
         * No target, metric or task identifier is an input.
         * Additional diagnostic branches are recorded separately and never used
         * as a second chance after scoring. */
        public ScientificFormula selectedForReplay() {
            return select(true);
        }

        /** Only use validated shared coefficients. All logarithm variants remain diagnostics. */
        public ScientificFormula selectedConservatively() {
            return select(false);
        }

        /**
         * Opt-in for positive real arguments. The caller must guarantee finite positive
         * z and 1/z throughout the intended domain. Training checks do not prove this.
         * Replace log(1/z) by -log(z) only if every rewritten (outermost) log
         * has this form. Inner logs stay unchanged. This removes divisions without introducing new reciprocals.
         * This rule does not preserve complex principal values in general.
         */
        public ScientificFormula selectedForPositiveRealLogs() {
            var choice = selectedForReplay();
            if (choice == original || onlyReciprocalLogs(original.tree(), z -> true)) return choice;
            return selectedConservatively();
        }

        private ScientificFormula select(boolean allowLogs) {
            if (expired) return original;
            ScientificFormula selected = original;
            for (var candidate : candidates) {
                if ("joint-scale".equals(candidate.rationale())) return candidate.alternative();
                if (allowLogs && selected == original && "log-all".equals(candidate.rationale()))
                    selected = candidate.alternative();
            }
            return selected;
        }

    }

    /** Stop at the same outer logarithms as the rewriting visitor. */
    private static boolean onlyReciprocalLogs(Expr node, Predicate<Expr> allowed) {
        if (!(node instanceof FunctionExpr function) || isLiteral(function)) return true;
        if (operation(function) == Op.LOG) {
            if (!op(function.argument(), Op.DIVIDE)) return false;
            var fraction = (FunctionExpr) function.argument();
            return fraction.argument().equals(literalTree(1)) && allowed.test(right(fraction));
        }
        for (var child : function.arguments()) {
            if (!onlyReciprocalLogs(child, allowed)) return false;
        }
        return true;
    }

    /** Reject observed violations even when a later operation masks Infinity or zero. */
    private boolean validReciprocal(Expr denominator) {
        var formula = ScientificFormula.fromPortableTree(denominator, x[0].length);
        // Reading the CPU clock can cost more than evaluating the reciprocal.
        for (int i = 0; i < x.length; i++) {
            if (Thread.currentThread().isInterrupted() || (i % 8 == 0 && done())) return false;
            double z = formula.applyAsDouble(x[i]);
            if (!(z > 0) || !Double.isFinite(z) || !Double.isFinite(1 / z)) return false;
        }
        return !done();
    }

    private final ScientificFormula model;
    private final double[][] x;
    private final double[] y;
    private final LongSupplier clock;
    private final long end;
    private final Map<Expr, Candidate> candidates = new LinkedHashMap<>();
    private final List<Resolution> diagnostics = new ArrayList<>();
    private final Set<SearchCapability> enabled;

    private RecoveryAlternatives(ScientificFormula f, double[][] x, double[] y,
                                 Set<SearchCapability> enabled, LongSupplier clock, long end) {
        if (x.length < 10 || y.length != x.length || x[0].length == 0
                || x[0].length > ScientificFormula.MAX_INPUTS)
            throw new IllegalArgumentException("dimensions");
        for (var row : x) if (row.length != x[0].length)
            throw new IllegalArgumentException("ragged matrix");
        this.model = f;
        this.x = x;
        this.y = y;
        this.enabled = enabled;
        this.clock = clock;
        this.end = end;
    }

    /** Compatibility entry point for reproducing historical comparisons, including log introduction. */
    public static Report inspect(ScientificFormula f, double[][] x, double[] y,
                                 List<TinyTerm> tiny, LongSupplier clock, long end) {
        var stages = EnumSet.of(COMMON_FACTORS, JOINT_SCALE, RECIPROCAL_LOGS,
                INTEGER_RELATIONS, MISSING_VARIABLES, HIGH_PRECISION);
        var work = new RecoveryAlternatives(f, x, y, stages, clock, end);
        work.historical(tiny);
        var proposals = work.candidates.values().stream().map(c -> new Proposal(
                f, c.formula(), c.details().getFirst(), c.fit(), c.check())).toList();
        return new Report(f, proposals, work.diagnostics, work.done());
    }

    static FormulaRefinement.Result generate(ScientificFormula f, double[][] x, double[] y,
            Set<SearchCapability> enabled, List<TinyTerm> tiny, EquationSearchDeadline deadline,
            Map<SearchCapability, ActivationMode> modes) {
        var work = new RecoveryAlternatives(f, x, y, enabled, () -> deadline.stopRequested() ? 1L : 0L, 1L);
        work.search(tiny, deadline, modes);
        return FormulaRefinement.Result.completed(f, List.copyOf(work.candidates.values()),
                work.diagnostics, deadline);
    }

    private boolean automaticChoice(Map<SearchCapability, ActivationMode> modes) {
        if (candidates.isEmpty()) return false;
        for (var c : enabled) if (modes.get(c) != ActivationMode.AUTO) return false;
        return true;
    }

    /** A completed decision outranks additional AUTO work. Explicit requests still
     * collect alternatives. In either case the same outer deadline is used. */
    private void search(List<TinyTerm> tiny, EquationSearchDeadline deadline,
                        Map<SearchCapability, ActivationMode> modes) {
        var tree = portable();
        if (tree != null) {
            scaleAndLogs(tree, false);
            if (automaticChoice(modes)) return;
        }
        // Integral data with a polynomial structure are cheaper to reconstruct
        // directly than to send through the dictionary term by term.
        boolean exactFirst = modes.get(RATIONAL_REFINEMENT) == ActivationMode.AUTO
                && enabled.contains(RATIONAL_REFINEMENT) && integralFittingData();
        if (exactFirst) {
            rational(deadline);
            if (automaticChoice(modes)) return;
        }
        dictionary();
        if (automaticChoice(modes)) return;
        if (!exactFirst) {
            rational(deadline);
            if (automaticChoice(modes)) return;
        }
        measure(COMPOSITE_CONSTANTS, () -> CompositeConstants.propose(model, x, y, deadline)
                .ifPresent(value -> offer(value, COMPOSITE_CONSTANTS, List.of("composite-constant"))));
        if (automaticChoice(modes)) return;
        measure(INVERSE_RESIDUALS, () -> InverseResidual.propose(model, x, y, deadline)
                .ifPresent(value -> offer(value, INVERSE_RESIDUALS, List.of("inverse-residual"))));
        if (automaticChoice(modes)) return;
        measure(REAL_NORMALIZATION, () -> RealFormulaNormalization.propose(model, x, y, deadline)
                .ifPresent(value -> offer(value, REAL_NORMALIZATION, List.of("real-normalization"))));
        if (tree != null) {
            commonFactors(tree);
            diagnostics(tree);
        }
        precision(tiny);
    }

    private boolean integralFittingData() {
        for (int i = 0; i < y.length; i++) {
            if (i % 5 != 4 && y[i] != Math.rint(y[i])) return false;
        }
        return true;
    }

    private void rational(EquationSearchDeadline deadline) {
        measure(RATIONAL_REFINEMENT, () -> RationalRefinement.propose(model, x, y, deadline)
                .ifPresent(value -> offer(value, RATIONAL_REFINEMENT, List.of("rational-reconstruction"))));
    }

    private void measure(SearchCapability stage, Runnable task) {
        if (run(stage)) SearchCosts.measure(stage, () -> {
            task.run();
            return null;
        });
    }

    private boolean done() {
        return clock.getAsLong() >= end || Thread.currentThread().isInterrupted();
    }

    private boolean run(SearchCapability stage) {
        return enabled.contains(stage) && !done();
    }

    private void historical(List<TinyTerm> tiny) {
        var tree = portable();
        if (tree != null) {
            commonFactors(tree);
            scaleAndLogs(tree, true);
            diagnostics(tree);
        }
        precision(tiny);
    }

    private void dictionary() {
        measure(SYMBOLIC_CONSTANTS, () ->
                SymbolicRefinement.suggest(model, x, clock, end, SymbolicRefinement.Domain.PRESERVE)
                        .ifPresent(edit -> offer(edit.formula(), SYMBOLIC_CONSTANTS, edit.details())));
    }

    private ScientificFormula portable() {
        if (requiresTree() && !done() && model.portableTree().isPresent() && model.depth() <= 48
                && model.boundedOperationCount() <= 300 && FormulaTreeOps.nodes(model.tree()) <= 1024) {
            return model;
        }
        return null;
    }

    private void precision(List<TinyTerm> tiny) {
        measure(HIGH_PRECISION, () -> {
            for (var term : tiny) {
                if (done()) break;
                var check = resolution(term.dominant(), term.coefficient(), term.exponent(), 80);
                if (!done()) diagnostics.add(check);
            }
        });
    }

    private boolean requiresTree() {
        return enabled.contains(COMMON_FACTORS) || enabled.contains(JOINT_SCALE)
                || enabled.contains(RECIPROCAL_LOGS) || enabled.contains(INTEGER_RELATIONS)
                || enabled.contains(MISSING_VARIABLES);
    }

    private void commonFactors(ScientificFormula tree) {
        measure(COMMON_FACTORS, () -> factorRoot(tree.tree())
                .ifPresent(f -> offer(f, COMMON_FACTORS, List.of("root-scale"))));
    }

    private void scaleAndLogs(ScientificFormula tree, boolean historical) {
        measure(JOINT_SCALE, () -> density(tree.tree())
                .ifPresent(f -> offer(f, JOINT_SCALE, List.of("joint-scale"))));
        measure(RECIPROCAL_LOGS, () -> {
            if (!historical && !onlyReciprocalLogs(tree.tree(), this::validReciprocal)) return;
            logVariant(tree, x[0].length).ifPresent(f -> offer(f, RECIPROCAL_LOGS, List.of("log-all")));
            if (historical && !done())
                logVariant(tree, x[0].length, 1).ifPresent(f -> offer(f, RECIPROCAL_LOGS, List.of("log-first")));
        });
    }

    private void diagnostics(ScientificFormula tree) {
        measure(INTEGER_RELATIONS, () -> offer(replace(tree.tree()), INTEGER_RELATIONS, List.of("integer-relation")));
        measure(MISSING_VARIABLES, () -> {
            for (int j = 0; j < x[0].length && !done(); j++) {
                if (!uses(tree.tree(), j))
                    restore(tree, j, x, y, clock, end)
                            .ifPresent(p -> offer(p.alternative(), MISSING_VARIABLES, List.of("residual")));
            }
        });
    }

    private void offer(ScientificFormula f, SearchCapability reason, List<String> details) {
        SearchCosts.generated(reason, 1);
        if (done() || !SearchGrammar.current().allows(f) || f.depth() > 64 || FormulaTreeOps.nodes(f.tree()) > 1024
                || model.tree().equals(f.tree()) || candidates.containsKey(f.tree())) return;
        SearchCosts.admitted(reason, 1);
        var check = switch (reason) {
            case MISSING_VARIABLES -> Check.RESIDUAL;
            case SYMBOLIC_CONSTANTS -> Check.DICTIONARY;
            default -> Check.EQUIVALENT;
        };
        validate(model, f, x, y, details.getFirst(), check, clock, end).ifPresent(p -> {
            if (done()) return;
            SearchCosts.validated(reason, 1);
            candidates.put(f.tree(), new Candidate(f, reason, details, p.fit(), p.check()));
        });
    }

    private static boolean uses(Expr e, int col) {
        if (e instanceof VariableExpr v) return v.name().equals("x"+col);
        for (var child : ((FunctionExpr)e).arguments()) if (uses(child,col)) return true;
        return false;
    }

    private ScientificFormula replace(Expr e) {
        if (done()) return literal(0); // whole proposal is discarded at deadline
        if (e instanceof VariableExpr v) return input(index(v));
        var f = (FunctionExpr)e;
        if (isLiteral(f)) return reconstruct(literalValue(f));
        var a = replace(f.argument());
        return f.arguments().size()==1 ? a.unary(operation(f))
            : a.binary(operation(f),replace(right(f)));
    }

    private ScientificFormula reconstruct(double value) {
        if (value == Math.rint(value) || Math.abs(value)<1e-8) return literal(value);
        var basis = List.of(literal(1),literal(4).multiply(literal(1).atan()),literal(1).exp(),
            literal(2).sqrt(),literal(3).sqrt(),literal(5).sqrt(),literal(2).log(),literal(10).log());
        ScientificFormula best = null;
        for (int i=0; i<basis.size(); i++) for (int j=i+1; j<basis.size(); j++) {
            if (done()) return literal(value);
            var r = relation(value,basis.get(i),basis.get(j),clock,end);
            if (r.isEmpty()) continue;
            var other = r.get().formula();
            if (best != null && Math.abs(best.applyAsDouble(new double[0])
                    - other.applyAsDouble(new double[0])) > 16*Math.ulp(value)) return literal(value);
            if (best == null || best.boundedOperationCount()>other.boundedOperationCount()) best=other;
        }
        return best == null ? literal(value) : best;
    }

    private static int index(VariableExpr v) { return Integer.parseInt(v.name().substring(1)); }
    private static Expr right(FunctionExpr f) { return f.arguments().get(1); }
    private static boolean op(Expr e, Op expected) {
        return e instanceof FunctionExpr f && !isLiteral(f) && operation(f)==expected;
    }
    private static double constant(Expr e) {
        if (!(e instanceof FunctionExpr f)) return Double.NaN;
        if (isLiteral(f)) return literalValue(f);
        return op(e,Op.DIVIDE) ? constant(f.argument())/constant(right(f)) : Double.NaN;
    }

    // (a/b) / sqrt(c*z*z + c*z*z*w). Preserve the absolute value of z.
    private Optional<ScientificFormula> factorRoot(Expr e) {
        if (!op(e,Op.MULTIPLY)) return Optional.empty();
        var times = (FunctionExpr)e;
        if (!op(right(times),Op.DIVIDE)) return Optional.empty();
        var div = (FunctionExpr)right(times);
        if (constant(div.argument())!=1 || !op(right(div),Op.SQRT)) return Optional.empty();
        var radicand = ((FunctionExpr)right(div)).argument();
        if (!op(radicand,Op.ADD)) return Optional.empty();
        var plus = (FunctionExpr)radicand;
        if (!op(plus.argument(),Op.MULTIPLY) || !op(right(plus),Op.MULTIPLY))
            return Optional.empty();
        var left = (FunctionExpr)plus.argument();
        var other = (FunctionExpr)right(plus);
        if (!left.argument().equals(other.argument()) || !op(right(left),Op.MULTIPLY)
                || !op(right(other),Op.MULTIPLY)) return Optional.empty();
        var zz = (FunctionExpr)right(left);
        var product = (FunctionExpr)right(other);
        double c = constant(left.argument());
        if (!zz.argument().equals(right(zz)) || !product.argument().equals(zz)
                || !Double.isFinite(c) || c<=0) return Optional.empty();
        int n=x[0].length;
        var z=ScientificFormula.fromPortableTree(zz.argument(),n);
        var w=ScientificFormula.fromPortableTree(right(product),n);
        var top=ScientificFormula.fromPortableTree(times.argument(),n);
        var pi=literal(4).multiply(literal(1).atan());
        var scale=Math.abs(c*4*Math.PI*Math.PI-1)<5e-12
            ? literal(1).divide(literal(4).multiply(pi.multiply(pi))) : literal(c);
        return Optional.of(top.divide(scaledRoot(z,w,scale,false)));
    }

    /** Infer a scaled univariate polynomial in a denominator without display parsing. */
    static Optional<ScientificFormula> density(Expr root) {
        if (!op(root,Op.MULTIPLY)) return Optional.empty();
        var times = (FunctionExpr)root;
        double outer = constant(times.argument());
        Expr body = right(times);
        boolean radical = op(body,Op.SQRT);
        if (radical) body = ((FunctionExpr)body).argument();
        if (!Double.isFinite(outer) || !op(body,Op.DIVIDE)) return Optional.empty();
        var fraction = (FunctionExpr)body;
        double inner = constant(fraction.argument());
        var p = new Polynomial();
        if (!Double.isFinite(inner) || !p.sum(right(fraction)) || p.column < 0)
            return Optional.empty();
        double[] a = p.values;
        var variable = input(p.column);
        if (radical) return cubic(variable,outer,inner,a);
        if (a[1]!=0 || a[3]!=0) return Optional.empty();
        return quadratic(variable,outer,inner,a[0],a[2],1);
    }

    private static final class Polynomial {
        final double[] values = new double[4];
        int column = -1;
        int degree;
        double factor;

        boolean sum(Expr e) {
            if (op(e,Op.ADD)) {
                var f = (FunctionExpr)e;
                return sum(f.argument()) && sum(right(f));
            }
            degree=0;
            factor=1;
            if (!product(e) || degree>3 || !Double.isFinite(factor)) return false;
            values[degree]+=factor;
            return Double.isFinite(values[degree]);
        }

        boolean product(Expr e) {
            if (e instanceof VariableExpr v) {
                if (column>=0 && column!=index(v)) return false;
                column=index(v);
                return ++degree<=3;
            }
            var f = (FunctionExpr)e;
            if (op(e,Op.MULTIPLY)) return product(f.argument()) && product(right(f));
            if (op(e,Op.DIVIDE)) {
                double d=constant(right(f));
                if (!Double.isFinite(d) || d==0) return false;
                factor/=d;
                return product(f.argument());
            }
            if (!isLiteral(f)) return false;
            factor*=literalValue(f);
            return true;
        }
    }
}
