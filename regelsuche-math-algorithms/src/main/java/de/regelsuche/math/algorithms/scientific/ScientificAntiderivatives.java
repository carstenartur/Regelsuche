package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Small, bounded scalar antiderivatives in the portable scientific expression language.
 * Rules implement analytic identities using binary64 coefficients, on connected open intervals
 * where source and result are finite and differentiable. They do not connect separate branches
 * across a pole. Scientific log is
 * the natural logarithm; no core-expression integrator or display parser is involved.
 */
public final class ScientificAntiderivatives {
    public enum Status { SUPPORTED, UNSUPPORTED, INVALID_FORMULA, LIMIT_EXCEEDED, CANCELLED }

    /**
     * Node visits include validation, rule dispatch and final-output validation.
     * maxOutputNodes bounds the particular; Primitive.formula adds exactly four nodes
     * per integration freedom, and the consuming candidate budget checks that full tree.
     */
    public record Limits(int maxInputNodes, int maxOutputNodes, int maxDepth, int maxWork) {
        public Limits {
            if (maxInputNodes < 1 || maxInputNodes > 512 || maxOutputNodes < 1 || maxOutputNodes > 1024
                    || maxDepth < 1 || maxDepth > 64 || maxWork < 0 || maxWork > 1_000_000) {
                throw new IllegalArgumentException("invalid antiderivative limits");
            }
        }
        public static Limits defaults() { return new Limits(256, 512, 32, 8192); }
    }

    /**
     * A particular primitive plus scalar homogeneous freedom on a connected interval:
     * C, or C + C1*x. Separate intervals may require separate constants; no branch joining
     * or trajectory interpretation is supplied by this scalar primitive API.
     * If a power rule would erase a source pole or real-domain restriction, the particular
     * has a denominator guard 1 + 0*source, retaining those undefined source points.
     * A later unconstrained ScientificFormulaFit may move its literal coefficients; that fit
     * is a new proposal and is not certified to retain the original differential identity.
     */
    public record Primitive(ScientificFormula particular, List<ScientificFormula> freedoms, int order) {
        public Primitive {
            Objects.requireNonNull(particular, "particular");
            freedoms = List.copyOf(freedoms);
            if (order < 1 || order > 2 || freedoms.size() != order) {
                throw new IllegalArgumentException("expected one or two integration freedoms");
            }
        }
        public ScientificFormula formula(double... coefficients) {
            Objects.requireNonNull(coefficients, "coefficients");
            if (coefficients.length != freedoms.size()) throw new IllegalArgumentException("one coefficient per freedom required");
            ScientificFormula result = particular;
            for (int i = 0; i < coefficients.length; i++) {
                if (!Double.isFinite(coefficients[i])) throw new IllegalArgumentException("nonfinite integration constant");
                result = result.add(ScientificFormula.literal(coefficients[i]).multiply(freedoms.get(i)));
            }
            return result;
        }
    }

    public record Result(Optional<Primitive> primitive, Status status, long nodeVisits, String detail) {
        public Result {
            Objects.requireNonNull(primitive, "primitive");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(detail, "detail");
            if (nodeVisits < 0 || primitive.isPresent() != (status == Status.SUPPORTED)) {
                throw new IllegalArgumentException("inconsistent antiderivative result");
            }
        }
    }

    private ScientificAntiderivatives() {}

    public static Result integrate(ScientificFormula formula, int order) {
        return integrate(formula, order, Limits.defaults());
    }

    public static Result integrate(ScientificFormula formula, int order, Limits limits) {
        Objects.requireNonNull(limits, "limits");
        if (order != 1 && order != 2) throw new IllegalArgumentException("only scalar orders one and two are supported");
        var work = new Work(limits);
        try {
            if (formula == null || formula.portableTree().isEmpty()) throw failure(Status.INVALID_FORMULA, "a portable formula is required");
            var source = read(formula.tree(), 0, new int[]{limits.maxInputNodes()}, work);
            var particular = integrate(source, order, work);
            // Most rules already carry their source restrictions. Guard only a rule that
            // broadens the real domain; no needless fitting parameters for exp/sin/etc.
            // Inside a denominator, a guard cannot become a separate affine basis term.
            if (needsGuard(source, order, work)) particular = particular.divide(c(1).add(c(0).multiply(source.formula)));
            read(particular.tree(), 0, new int[]{limits.maxOutputNodes()}, work);
            var freedoms = order == 1 ? List.of(c(1)) : List.of(c(1), ScientificFormula.input(0));
            return new Result(Optional.of(new Primitive(particular, freedoms, order)), Status.SUPPORTED, work.visits, "");
        } catch (Stopped stopped) {
            return new Result(Optional.empty(), stopped.status, work.visits, stopped.getMessage());
        }
    }

    private record Affine(double slope, double intercept) {}
    private record Node(ScientificFormula.Op op, Node left, Node right, ScientificFormula formula,
                        boolean constant, double value, Affine affine) {}

    private static Node read(Expr tree, int depth, int[] nodes, Work work) {
        work.visit();
        if (depth > work.limits.maxDepth() || --nodes[0] < 0) throw failure(Status.LIMIT_EXCEEDED, "expression bounds exceeded");
        if (tree instanceof VariableExpr variable) {
            if (!variable.name().equals("x0")) throw failure(Status.INVALID_FORMULA, "only the single axis x0 is supported");
            return new Node(null, null, null, ScientificFormula.input(0), false, 0, new Affine(1, 0));
        }
        if (!(tree instanceof FunctionExpr function)) throw failure(Status.INVALID_FORMULA, "unsupported portable node");
        if (ScientificFormula.isLiteral(function)) {
            double value;
            try {
                value = ScientificFormula.literalValue(function);
                if (!Double.isFinite(value) || !ScientificFormula.literalTree(value).equals(function)) {
                    throw failure(Status.INVALID_FORMULA, "invalid finite binary64 literal");
                }
            } catch (IllegalArgumentException ex) { throw failure(Status.INVALID_FORMULA, "invalid binary64 literal"); }
            return new Node(null, null, null, c(value), true, value, new Affine(0, value));
        }
        ScientificFormula.Op op;
        try { op = ScientificFormula.operation(function); }
        catch (IllegalArgumentException ex) { throw failure(Status.INVALID_FORMULA, "unsupported portable operator"); }
        int arity = switch (op) { case ADD, SUBTRACT, MULTIPLY, DIVIDE, POWER -> 2; default -> 1; };
        if (function.arguments().size() != arity) throw failure(Status.INVALID_FORMULA, "invalid operator arity");
        var left = read(function.argument(), depth + 1, nodes, work);
        var right = arity == 1 ? null : read(function.arguments().get(1), depth + 1, nodes, work);
        var formula = right == null ? left.formula.unary(op) : left.formula.binary(op, right.formula);
        boolean constant = left.constant && (right == null || right.constant);
        double value = constant ? op.evaluate(left.value, right == null ? 0 : right.value) : 0;
        if (constant && !Double.isFinite(value)) throw failure(Status.INVALID_FORMULA, "nonfinite constant subexpression");
        return new Node(op, left, right, formula, constant, value, affine(op, left, right, constant, value));
    }

    private static Affine affine(ScientificFormula.Op op, Node left, Node right, boolean constant, double value) {
        if (constant) return new Affine(0, value);
        if (left.affine == null || right == null || right.affine == null) return null;
        Affine a = left.affine, b = right.affine;
        var result = switch (op) {
            case ADD -> new Affine(a.slope + b.slope, a.intercept + b.intercept);
            case SUBTRACT -> new Affine(a.slope - b.slope, a.intercept - b.intercept);
            case MULTIPLY -> a.slope == 0 ? new Affine(a.intercept * b.slope, a.intercept * b.intercept)
                    : b.slope == 0 ? new Affine(b.intercept * a.slope, b.intercept * a.intercept) : null;
            case DIVIDE -> b.slope == 0 && b.intercept != 0 ? new Affine(a.slope / b.intercept, a.intercept / b.intercept) : null;
            default -> null;
        };
        return result != null && Double.isFinite(result.slope) && Double.isFinite(result.intercept) ? result : null;
    }

    private static ScientificFormula integrate(Node node, int order, Work work) {
        work.visit();
        if (node.constant) return monomial(ScientificFormula.input(0), node.value, order);
        if (node.op == null) return power(node, 1, order);
        var left = node.left;
        var right = node.right;
        return switch (node.op) {
            case ADD -> integrate(left, order, work).add(integrate(right, order, work));
            case SUBTRACT -> integrate(left, order, work).subtract(integrate(right, order, work));
            case MULTIPLY -> {
                if (left.constant) yield c(left.value).multiply(integrate(right, order, work));
                if (right.constant) yield c(right.value).multiply(integrate(left, order, work));
                throw failure(Status.UNSUPPORTED, "products of nonconstant expressions are outside the bounded rules");
            }
            case DIVIDE -> {
                if (right.constant && right.value != 0) yield integrate(left, order, work).divide(c(right.value));
                if (left.constant) yield c(left.value).multiply(power(right, -1, order));
                throw failure(Status.UNSUPPORTED, "only a constant denominator or affine reciprocal is supported");
            }
            case POWER -> {
                if (!right.constant) throw failure(Status.UNSUPPORTED, "variable exponents are unsupported");
                yield power(left, right.value, order);
            }
            case SQRT -> power(left, 0.5, order);
            case EXP, SIN, COS, LOG, ABS -> elementary(node.op, left, order);
            default -> throw failure(Status.UNSUPPORTED, "no bounded rule for " + node.op);
        };
    }

    private static ScientificFormula monomial(ScientificFormula x, double value, int order) {
        double coefficient = value / (order == 2 ? 2 : 1);
        if (value != 0 && coefficient == 0) throw failure(Status.UNSUPPORTED, "primitive coefficient underflows");
        return c(coefficient).multiply(order == 1 ? x : x.pow(c(2)));
    }

    private static boolean needsGuard(Node node, int order, Work work) {
        work.visit();
        if (node.constant || node.op == null) return false;
        return switch (node.op) {
            case ADD, SUBTRACT -> needsGuard(node.left, order, work) | needsGuard(node.right, order, work);
            case MULTIPLY -> needsGuard(node.left.constant ? node.right : node.left, order, work);
            case DIVIDE -> node.right.constant && needsGuard(node.left, order, work);
            case POWER -> {
                double p = node.right.value;
                double next = p + order;
                boolean specialLogRule = p == -1 || order == 2 && p == -2;
                yield !specialLogRule && (p < 0 && next >= 0 || p != Math.rint(p) && next == Math.rint(next));
            }
            default -> false;
        };
    }

    private static double slope(Node argument) {
        if (argument.affine == null || argument.affine.slope == 0) {
            throw failure(Status.UNSUPPORTED, "a nonconstant affine argument is required");
        }
        return argument.affine.slope;
    }

    private static ScientificFormula power(Node argument, double exponent, int order) {
        double a = slope(argument);
        var u = argument.formula;
        if (order == 1 && exponent == -1) return u.abs().log().divide(c(a));
        if (order == 2 && exponent == -1) return u.multiply(u.abs().log()).subtract(u).divide(c(a)).divide(c(a));
        if (order == 2 && exponent == -2) return c(-1).multiply(u.abs().log()).divide(c(a)).divide(c(a));
        double next = exponent + order;
        double coefficient = 1 / a / (exponent + 1);
        if (order == 2) coefficient = coefficient / a / (exponent + 2);
        if (!Double.isFinite(next) || next - exponent != order || !Double.isFinite(coefficient) || coefficient == 0) {
            throw failure(Status.UNSUPPORTED, "primitive coefficients are not representable");
        }
        return c(coefficient).multiply(u.pow(c(next)));
    }

    private static ScientificFormula elementary(ScientificFormula.Op op, Node argument, int order) {
        double a = slope(argument);
        var u = argument.formula;
        ScientificFormula result = switch (op) {
            case EXP -> u.exp();
            case SIN -> order == 1 ? c(-1).multiply(u.cos()) : c(-1).multiply(u.sin());
            case COS -> order == 1 ? u.sin() : c(-1).multiply(u.cos());
            case LOG -> order == 1 ? u.multiply(u.log()).subtract(u)
                    : u.pow(c(2)).multiply(c(0.5).multiply(u.log()).subtract(c(0.75)));
            case ABS -> order == 1 ? c(0.5).multiply(u).multiply(u.abs()) : c(1.0 / 6).multiply(u.abs().pow(c(3)));
            default -> throw failure(Status.UNSUPPORTED, "unsupported elementary rule");
        };
        result = result.divide(c(a));
        return order == 1 ? result : result.divide(c(a));
    }

    private static ScientificFormula c(double value) { return ScientificFormula.literal(value); }
    private static Stopped failure(Status status, String message) { return new Stopped(status, message); }
    private static final class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final Status status;
        private Stopped(Status status, String message) { super(message, null, false, false); this.status = status; }
    }
    private static final class Work {
        private final Limits limits;
        private long visits;
        private Work(Limits limits) { this.limits = limits; }
        private void visit() {
            if (Thread.currentThread().isInterrupted()) throw failure(Status.CANCELLED, "interrupted");
            if (visits >= limits.maxWork()) throw failure(Status.LIMIT_EXCEEDED, "node-visit budget exhausted");
            visits++;
        }
    }
}
