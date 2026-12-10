package de.regelsuche.sdk.optimization.modular;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.modular.BarrettReduction;
import de.regelsuche.math.algorithms.modular.BarrettReduction.Interval;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.JavaExpressions;
import de.regelsuche.sdk.optimization.NumericKind;
import de.regelsuche.sdk.optimization.NumericOperation;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.search.program.ComputationBackend;
import java.math.BigInteger;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/** Value bounds are derived from the typed expression, never from unproved input ranges. */
public final class BarrettReductionSdk {
    private static final int MAX_NODES = 4096, MAX_BITS = 16384;
    private BarrettReductionSdk() { }

    public static BarrettReduction.Result verify(BarrettReduction.Request request,
            OptimizationBudget budget, CancellationToken cancellation) {
        return BarrettReduction.verify(request, limits(budget), cancellation::isCancelled);
    }

    /**
     * Prove a bounded argument then verify the actual kernel parameters on that interval. Variables
     * are unbounded; exact positive mod/modInverse results supply bounds when their evaluation succeeds.
     * This never proves totality or permits removing operand evaluations, exceptions or source effects.
     */
    public static BarrettReduction.Result project(BarrettReduction.Parameters parameters, Expr argument,
            Map<String, ComputationBackend.Type> inputs, OptimizationBudget budget, CancellationToken cancellation) {
        var work = new CertificateWork(limits(budget), cancellation::isCancelled);
        try {
            work.charge(1L + inputs.size());
            if (inputs.size() > 64) throw new IllegalArgumentException("BARRETT_INPUT_COUNT");
            work.cells(inputs.size());
            for (String name : inputs.keySet()) name(name, work);
            var bounds = new Bounds(Map.copyOf(inputs), work);
            var bound = bounds.range(argument, 0);
            if (bound.isEmpty()) return new BarrettReduction.Result(Optional.empty(), "BARRETT_UNBOUNDED_ARGUMENT", work.used());
            var result = BarrettReduction.verify(new BarrettReduction.Request(parameters, bound.get()),
                work.remainingLimits(inputs.size() + bounds.seen.size()), cancellation::isCancelled);
            work.chargeCompleted(result.work()); work.charge(0);
            return new BarrettReduction.Result(result.verified(), result.reason(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new BarrettReduction.Result(Optional.empty(), stop.getMessage(), work.used());
        } catch (IllegalArgumentException rejected) {
            return new BarrettReduction.Result(Optional.empty(), rejected.getMessage(), work.used());
        }
    }

    private static final class Bounds {
        private final Map<String, ComputationBackend.Type> inputs;
        private final CertificateWork work;
        private final Map<Expr, Optional<Interval>> seen = new IdentityHashMap<>();
        Bounds(Map<String, ComputationBackend.Type> inputs, CertificateWork work) { this.inputs = inputs; this.work = work; }

        Optional<Interval> range(Expr expression, int depth) {
            work.charge(1);
            if (depth > 64) throw new IllegalArgumentException("BARRETT_EXPRESSION_DEPTH");
            var cached = seen.get(expression); if (cached != null) return cached;
            if (seen.size() >= MAX_NODES) throw new IllegalArgumentException("BARRETT_EXPRESSION_SIZE");
            work.cells(inputs.size() + seen.size() + 1L);
            // Reserve before descending: unfinished ancestors occupy the same account.
            seen.put(expression, Optional.empty());
            if (expression instanceof VariableExpr variable) name(variable.name(), work);
            if (expression instanceof FunctionExpr function) {
                work.charge(function.name().length());
                if (function.name().length() > 64) throw new IllegalArgumentException("BARRETT_OPERATION_NAME");
            }
            if (JavaExpressions.kindOf(expression, inputs) != NumericKind.BIG_INTEGER)
                throw new IllegalArgumentException("BARRETT_BIG_INTEGER_REQUIRED");
            Optional<Interval> result;
            if (expression instanceof VariableExpr) result = Optional.empty();
            else if (JavaExpressions.isLiteral(expression)) {
                // Older SDK literal readers can call a denominator before returning its numerator.
                // Inspect both payload classes here, before delegating any virtual arithmetic.
                NumberExpr number = expression instanceof NumberExpr value ? value
                    : expression instanceof FunctionExpr function && function.arguments().size() == 1
                        && function.arguments().getFirst() instanceof NumberExpr value ? value : null;
                if (number == null) throw new IllegalArgumentException("BARRETT_LITERAL");
                check(number.value().numerator()); check(number.value().denominator());
                BigInteger value = check((BigInteger) JavaExpressions.literalValue(expression));
                result = Optional.of(new Interval(value, value));
            } else {
                NumericOperation operation = JavaExpressions.operationOf(expression)
                    .orElseThrow(() -> new IllegalArgumentException("BARRETT_UNSUPPORTED_OPERATION"));
                var operands = JavaExpressions.operands(expression);
                int arity = operation == NumericOperation.NEGATE ? 1 : 2;
                if (operands.size() != arity) throw new IllegalArgumentException("BARRETT_OPERATION_ARITY");
                var left = range(operands.getFirst(), depth + 1);
                var right = arity == 2 ? range(operands.get(1), depth + 1) : Optional.<Interval>empty();
                if ((operation == NumericOperation.MOD || operation == NumericOperation.MOD_INVERSE)
                        && right.isPresent() && point(right.get()) && right.get().minimum().signum() > 0) {
                    result = Optional.of(new Interval(BigInteger.ZERO, check(right.get().minimum().subtract(BigInteger.ONE))));
                } else if (operation == NumericOperation.NEGATE && left.isPresent()) {
                    result = Optional.of(new Interval(check(left.get().maximum().negate()), check(left.get().minimum().negate())));
                } else if (left.isPresent() && right.isPresent()) result = Optional.of(combine(operation, left.get(), right.get()));
                else if (operation == NumericOperation.ADD || operation == NumericOperation.SUBTRACT || operation == NumericOperation.MULTIPLY
                        || operation == NumericOperation.NEGATE || operation == NumericOperation.MOD || operation == NumericOperation.MOD_INVERSE)
                    result = Optional.empty();
                else throw new IllegalArgumentException("BARRETT_UNSUPPORTED_OPERATION");
            }
            seen.put(expression, result); return result;
        }

        private Interval combine(NumericOperation operation, Interval a, Interval b) {
            work.charge(1);
            return switch (operation) {
                case ADD -> new Interval(check(a.minimum().add(b.minimum())), check(a.maximum().add(b.maximum())));
                case SUBTRACT -> new Interval(check(a.minimum().subtract(b.maximum())), check(a.maximum().subtract(b.minimum())));
                case MULTIPLY -> {
                    BigInteger v1 = product(a.minimum(), b.minimum()), v2 = product(a.minimum(), b.maximum());
                    BigInteger v3 = product(a.maximum(), b.minimum()), v4 = product(a.maximum(), b.maximum());
                    yield new Interval(v1.min(v2).min(v3).min(v4), v1.max(v2).max(v3).max(v4));
                }
                default -> throw new IllegalArgumentException("BARRETT_UNSUPPORTED_OPERATION");
            };
        }
        private BigInteger product(BigInteger a, BigInteger b) {
            work.charge(1);
            if (a.abs().bitLength() + b.abs().bitLength() > MAX_BITS) throw new IllegalArgumentException("BARRETT_BOUND_BITS");
            return check(a.multiply(b));
        }
        private BigInteger check(BigInteger value) {
            if (value.getClass() != BigInteger.class || value.abs().bitLength() > MAX_BITS)
                throw new IllegalArgumentException("BARRETT_BOUND_BITS");
            return work.check(value);
        }
        private static boolean point(Interval range) { return range.minimum().equals(range.maximum()); }
    }

    private static void name(String name, CertificateWork work) {
        if (name == null) throw new IllegalArgumentException("BARRETT_INPUT_NAME");
        work.charge(name.length());
        if (name.length() > 256) throw new IllegalArgumentException("BARRETT_INPUT_NAME");
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
