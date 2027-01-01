package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.calculus.Differentiator;
import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * First and second real derivatives of one portable time formula, reusing the core Differentiator.
 * Binary64 literals are translated exactly; scientific natural log maps to the core's ln.
 * This prepares derivatives of an analytic model, never estimates derivatives from noisy samples.
 * Supported smooth branches are conservatively screened on the whole requested closed interval.
 */
public final class ScientificDerivatives {
    public enum Status { SUPPORTED, UNSUPPORTED, DOMAIN_UNRESOLVED, RESOURCE_LIMIT, NUMERICAL_FAILURE, CANCELLED }
    private static final int MAX_INPUT_NODES = 128;
    private static final int MAX_OUTPUT_NODES = 1024;
    private static final int MAX_DEPTH = 24;
    private ScientificDerivatives() {}

    /** Constructed only by the checked adapter. All original derivative assumptions are retained. */
    public static final class Jet {
        private final ScientificFormula displacement, velocity, acceleration;
        private final double lowerTime, upperTime;
        private final List<Assumption> assumptions;
        private Jet(ScientificFormula displacement, ScientificFormula velocity, ScientificFormula acceleration,
                    double lowerTime, double upperTime, List<Assumption> assumptions) {
            this.displacement = displacement; this.velocity = velocity; this.acceleration = acceleration;
            this.lowerTime = lowerTime; this.upperTime = upperTime; this.assumptions = List.copyOf(assumptions);
        }
        public ScientificFormula displacement() { return displacement; }
        public ScientificFormula velocity() { return velocity; }
        public ScientificFormula acceleration() { return acceleration; }
        public double lowerTime() { return lowerTime; }
        public double upperTime() { return upperTime; }
        public List<Assumption> assumptions() { return assumptions; }
    }

    /** Work counts adapter tree visits and conservative reservations for the bounded core calls. */
    public record Result(Optional<Jet> jet, Status status, long work, String reason) {
        public Result {
            Objects.requireNonNull(jet); Objects.requireNonNull(status); Objects.requireNonNull(reason);
            if (work < 0 || jet.isPresent() != (status == Status.SUPPORTED))
                throw new IllegalArgumentException("inconsistent derivative preparation result");
        }
    }

    public static Result differentiate(ScientificFormula source, double lowerTime, double upperTime,
                                       IterationLimits limits) {
        return differentiate(source, lowerTime, upperTime, limits, () -> false);
    }

    public static Result differentiate(ScientificFormula source, double lowerTime, double upperTime,
                                       IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        if (!Double.isFinite(lowerTime) || !Double.isFinite(upperTime) || lowerTime > upperTime)
            throw new IllegalArgumentException("finite ordered time interval required");
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(32L * MAX_OUTPUT_NODES);
            if (source.boundedOperationCount() > MAX_INPUT_NODES || source.depth() > MAX_DEPTH)
                return stopped(Status.RESOURCE_LIMIT, work, "SOURCE_STRUCTURE_LIMIT");
            ScientificFormula checked;
            try {
                checked = ScientificFormula.fromPortableTree(source.portableTree()
                        .orElseThrow(() -> new UnsupportedOperationException("PORTABLE_SOURCE_REQUIRED")), 1);
            } catch (IllegalArgumentException unsupportedSource) {
                return stopped(Status.UNSUPPORTED, work, "PORTABLE_TIME_SOURCE_REQUIRED");
            }
            Adapter adapter = new Adapter(work, lowerTime, upperTime);
            Expr original = adapter.toCore(checked.tree(), 0, new int[]{MAX_INPUT_NODES});
            if (!adapter.smooth(checked.tree())) return stopped(Status.DOMAIN_UNRESOLVED, work, "SOURCE_SMOOTH_INTERVAL_UNRESOLVED");
            Differentiator differentiator = new Differentiator();
            // The core has no per-node callback. Reserve a conservative quadratic number of work
            // units before each bounded differentiation; adapter/output visits are charged as well.
            work.charge(16L * MAX_INPUT_NODES * MAX_INPUT_NODES);
            var first = differentiator.differentiateWithAssumptions(original, "x0");
            ScientificFormula velocity = adapter.toScientific(first.formula(), 0, new int[]{MAX_OUTPUT_NODES});
            int firstNodes = Math.addExact(Math.multiplyExact(velocity.boundedOperationCount(), 2), 1);
            work.charge(16L * firstNodes * firstNodes);
            var second = differentiator.differentiateWithAssumptions(first.formula(), "x0");
            ScientificFormula acceleration = adapter.toScientific(second.formula(), 0, new int[]{MAX_OUTPUT_NODES});
            if (!adapter.finite(checked) || !adapter.finite(velocity) || !adapter.finite(acceleration))
                return stopped(Status.DOMAIN_UNRESOLVED, work, "DERIVATIVE_FINITE_INTERVAL_UNRESOLVED");
            var assumptions = new ArrayList<Assumption>(first.assumptions());
            assumptions.addAll(second.assumptions());
            return new Result(Optional.of(new Jet(checked, velocity, acceleration, lowerTime, upperTime, assumptions)),
                    Status.SUPPORTED, work.used(), "CORE_DERIVATIVES_ON_CHECKED_SMOOTH_INTERVAL");
        } catch (CertificateWork.Stop stop) {
            return stopped("CANCELLED".equals(stop.getMessage()) ? Status.CANCELLED : Status.RESOURCE_LIMIT, work, stop.getMessage());
        } catch (UnsupportedOperationException unsupported) {
            return stopped(Status.UNSUPPORTED, work, unsupported.getMessage());
        } catch (ArithmeticException numerical) {
            return stopped(Status.NUMERICAL_FAILURE, work, numerical.getMessage());
        }
    }

    private static Result stopped(Status status, CertificateWork work, String reason) {
        return new Result(Optional.empty(), status, work.used(), reason);
    }

    private static final class Adapter {
        private final CertificateWork work;
        private final double lower, upper;
        Adapter(CertificateWork work, double lower, double upper) { this.work = work; this.lower = lower; this.upper = upper; }

        Expr toCore(Expr source, int depth, int[] remaining) {
            visit(depth, remaining);
            if (source instanceof VariableExpr variable) return variable;
            var function = (FunctionExpr) source;
            if (ScientificFormula.isLiteral(function)) {
                double value = ScientificFormula.literalValue(function);
                if (!Double.isFinite(value)) throw new ArithmeticException("NONFINITE_SOURCE_LITERAL");
                return new NumberExpr(ExactRational.fromDecimal(new BigDecimal(value)));
            }
            var op = ScientificFormula.operation(function);
            Expr left = toCore(function.argument(), depth + 1, remaining);
            if (function.arguments().size() == 2) return new BinaryExpr(left, switch (op) {
                case ADD -> BinaryOperator.ADD; case SUBTRACT -> BinaryOperator.SUB;
                case MULTIPLY -> BinaryOperator.MUL; case DIVIDE -> BinaryOperator.DIV; case POWER -> BinaryOperator.POW;
                default -> throw new UnsupportedOperationException("UNSUPPORTED_BINARY_DERIVATIVE");
            }, toCore(function.arguments().get(1), depth + 1, remaining));
            return switch (op) {
                case SIN -> new FunctionExpr("sin", left);
                case COS -> new FunctionExpr("cos", left);
                case EXP -> new FunctionExpr("exp", left);
                case LOG -> new FunctionExpr("ln", left);
                case SQRT -> new BinaryExpr(left, BinaryOperator.POW, new NumberExpr(new ExactRational(BigInteger.ONE, BigInteger.TWO)));
                default -> throw new UnsupportedOperationException("CORE_DERIVATIVE_UNSUPPORTED_" + op);
            };
        }

        ScientificFormula toScientific(Expr source, int depth, int[] remaining) {
            visit(depth, remaining);
            if (source instanceof VariableExpr variable) {
                if (!variable.name().equals("x0")) throw new UnsupportedOperationException("TIME_AXIS_REQUIRED");
                return ScientificFormula.input(0);
            }
            if (source instanceof NumberExpr number) return exactLiteral(number.value());
            if (source instanceof BinaryExpr binary) {
                ScientificFormula left = toScientific(binary.left(), depth + 1, remaining);
                ScientificFormula right = toScientific(binary.right(), depth + 1, remaining);
                return switch (binary.operator()) {
                    case ADD -> left.add(right); case SUB -> left.subtract(right); case MUL -> left.multiply(right);
                    case DIV -> left.divide(right); case POW -> left.pow(right);
                };
            }
            if (!(source instanceof FunctionExpr function) || function.arguments().size() != 1)
                throw new UnsupportedOperationException("CORE_DERIVATIVE_NOT_PORTABLE");
            ScientificFormula argument = toScientific(function.argument(), depth + 1, remaining);
            return switch (function.name()) {
                case "sin" -> argument.sin(); case "cos" -> argument.cos();
                case "exp" -> argument.exp(); case "ln" -> argument.log();
                default -> throw new UnsupportedOperationException("CORE_DERIVATIVE_FUNCTION_NOT_PORTABLE");
            };
        }

        private ScientificFormula exactLiteral(ExactRational rational) {
            double rounded = rational.toBigDecimal(MathContext.DECIMAL128).doubleValue();
            if (Double.isFinite(rounded) && ExactRational.fromDecimal(new BigDecimal(rounded)).equals(rational))
                return ScientificFormula.literal(rounded);
            double numerator = exactInteger(rational.numerator()), denominator = exactInteger(rational.denominator());
            return ScientificFormula.literal(numerator).divide(ScientificFormula.literal(denominator));
        }
        private static double exactInteger(BigInteger integer) {
            double value = integer.doubleValue();
            if (!Double.isFinite(value) || !new BigDecimal(value).toBigIntegerExact().equals(integer))
                throw new UnsupportedOperationException("DERIVATIVE_CONSTANT_NOT_EXACTLY_PORTABLE");
            return value;
        }

        boolean smooth(Expr expression) {
            work.charge(1);
            if (expression instanceof VariableExpr) return true;
            var function = (FunctionExpr) expression;
            if (ScientificFormula.isLiteral(function)) return true;
            var op = ScientificFormula.operation(function);
            boolean positiveBranch = op == ScientificFormula.Op.SQRT;
            if (op == ScientificFormula.Op.POWER) {
                Expr exponent = function.arguments().get(1);
                positiveBranch = !(exponent instanceof FunctionExpr literal && ScientificFormula.isLiteral(literal)
                        && ScientificFormula.literalValue(literal) == Math.rint(ScientificFormula.literalValue(literal)));
            }
            if (positiveBranch) {
                ScientificFormula argument = ScientificFormula.fromPortableTree(function.argument(), 1);
                if (!FormulaDomain.finiteOn(argument, new double[]{lower}, new double[]{upper}, Double.MIN_VALUE, Double.MAX_VALUE)) return false;
            }
            for (Expr child : function.arguments()) if (!smooth(child)) return false;
            return true;
        }

        boolean finite(ScientificFormula formula) {
            work.charge(2L * formula.boundedOperationCount() + 1);
            return FormulaDomain.finiteOn(formula, new double[]{lower}, new double[]{upper});
        }
        private void visit(int depth, int[] remaining) {
            work.charge(1);
            if (depth > MAX_DEPTH || --remaining[0] < 0) throw new CertificateWork.Stop("DERIVATIVE_TREE_LIMIT");
        }
    }
}
