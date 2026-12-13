package de.regelsuche.transform;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.scalar.ExactRational;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * Immutable, nonempty real interval with exact rational finite endpoints.
 *
 * <p>Use {@link #requirements(PatternExpr)} to attach a range to a Java rule
 * without constructing DSL text. The resulting templates retain the real
 * domain and the interval's open or closed bounds. For example:</p>
 *
 * <pre>{@code
 * PatternExpr x = PatternExpr.var("x");
 * List<RequiredAssumptionTemplate> guards =
 *     RuleValueRange.closedOpen(0, 10).requirements(x);
 * }</pre>
 *
 * <p>Endpoints and membership comparisons never use floating-point
 * approximations. Finite endpoints must be non-null; reversed intervals and
 * intervals with equal endpoints and any open boundary are rejected. A closed
 * interval with equal endpoints is a valid singleton.</p>
 */
public final class RuleValueRange {
    private static final RuleValueRange UNBOUNDED = new RuleValueRange(null, null);

    private final Bound lower;
    private final Bound upper;

    private RuleValueRange(Bound lower, Bound upper) {
        if (lower != null && upper != null) {
            int comparison = lower.value().compareTo(upper.value());
            if (comparison > 0) {
                throw new IllegalArgumentException("lower endpoint must not exceed upper endpoint");
            }
            if (comparison == 0 && (!lower.inclusive() || !upper.inclusive())) {
                throw new IllegalArgumentException("equal endpoints require a closed singleton interval");
            }
        }
        this.lower = lower;
        this.upper = upper;
    }

    /**
     * Returns {@code [lower, upper]}, including both exact endpoints.
     *
     * @throws NullPointerException if either endpoint is null
     * @throws IllegalArgumentException if the lower endpoint exceeds the upper
     */
    public static RuleValueRange closed(ExactRational lower, ExactRational upper) {
        return bounded(lower, true, upper, true);
    }

    /** Returns {@code [lower, upper]} with exact integral endpoints. */
    public static RuleValueRange closed(long lower, long upper) {
        return closed(ExactRational.integer(lower), ExactRational.integer(upper));
    }

    /**
     * Returns {@code (lower, upper)}, excluding both exact endpoints.
     *
     * @throws NullPointerException if either endpoint is null
     * @throws IllegalArgumentException if the lower endpoint is not less than the upper
     */
    public static RuleValueRange open(ExactRational lower, ExactRational upper) {
        return bounded(lower, false, upper, false);
    }

    /** Returns {@code (lower, upper)} with exact integral endpoints. */
    public static RuleValueRange open(long lower, long upper) {
        return open(ExactRational.integer(lower), ExactRational.integer(upper));
    }

    /**
     * Returns {@code [lower, upper)}, including only the lower exact endpoint.
     *
     * @throws NullPointerException if either endpoint is null
     * @throws IllegalArgumentException if the lower endpoint is not less than the upper
     */
    public static RuleValueRange closedOpen(ExactRational lower, ExactRational upper) {
        return bounded(lower, true, upper, false);
    }

    /** Returns {@code [lower, upper)} with exact integral endpoints. */
    public static RuleValueRange closedOpen(long lower, long upper) {
        return closedOpen(ExactRational.integer(lower), ExactRational.integer(upper));
    }

    /**
     * Returns {@code (lower, upper]}, including only the upper exact endpoint.
     *
     * @throws NullPointerException if either endpoint is null
     * @throws IllegalArgumentException if the lower endpoint is not less than the upper
     */
    public static RuleValueRange openClosed(ExactRational lower, ExactRational upper) {
        return bounded(lower, false, upper, true);
    }

    /** Returns {@code (lower, upper]} with exact integral endpoints. */
    public static RuleValueRange openClosed(long lower, long upper) {
        return openClosed(ExactRational.integer(lower), ExactRational.integer(upper));
    }

    /**
     * Returns all real values greater than or equal to the exact lower endpoint.
     *
     * @throws NullPointerException if the endpoint is null
     */
    public static RuleValueRange atLeast(ExactRational lower) {
        return new RuleValueRange(new Bound(Objects.requireNonNull(lower, "lower"), true), null);
    }

    /** Returns all real values greater than or equal to the integral lower endpoint. */
    public static RuleValueRange atLeast(long lower) {
        return atLeast(ExactRational.integer(lower));
    }

    /**
     * Returns all real values strictly greater than the exact lower endpoint.
     *
     * @throws NullPointerException if the endpoint is null
     */
    public static RuleValueRange greaterThan(ExactRational lower) {
        return new RuleValueRange(new Bound(Objects.requireNonNull(lower, "lower"), false), null);
    }

    /** Returns all real values strictly greater than the integral lower endpoint. */
    public static RuleValueRange greaterThan(long lower) {
        return greaterThan(ExactRational.integer(lower));
    }

    /**
     * Returns all real values less than or equal to the exact upper endpoint.
     *
     * @throws NullPointerException if the endpoint is null
     */
    public static RuleValueRange atMost(ExactRational upper) {
        return new RuleValueRange(null, new Bound(Objects.requireNonNull(upper, "upper"), true));
    }

    /** Returns all real values less than or equal to the integral upper endpoint. */
    public static RuleValueRange atMost(long upper) {
        return atMost(ExactRational.integer(upper));
    }

    /**
     * Returns all real values strictly less than the exact upper endpoint.
     *
     * @throws NullPointerException if the endpoint is null
     */
    public static RuleValueRange lessThan(ExactRational upper) {
        return new RuleValueRange(null, new Bound(Objects.requireNonNull(upper, "upper"), false));
    }

    /** Returns all real values strictly less than the integral upper endpoint. */
    public static RuleValueRange lessThan(long upper) {
        return lessThan(ExactRational.integer(upper));
    }

    /**
     * Returns the whole real line. Its requirements still include real-domain
     * membership, even though neither side has a finite bound.
     */
    public static RuleValueRange unbounded() {
        return UNBOUNDED;
    }

    /**
     * Tests whether an exact rational value belongs to this real interval.
     *
     * @throws NullPointerException if the value is null
     */
    public boolean contains(ExactRational value) {
        Objects.requireNonNull(value, "value");
        if (lower != null) {
            int comparison = value.compareTo(lower.value());
            if (comparison < 0 || (comparison == 0 && !lower.inclusive())) {
                return false;
            }
        }
        if (upper != null) {
            int comparison = value.compareTo(upper.value());
            if (comparison > 0 || (comparison == 0 && !upper.inclusive())) {
                return false;
            }
        }
        return true;
    }

    /** Tests an integral value for interval membership without rounding. */
    public boolean contains(long value) {
        return contains(ExactRational.integer(value));
    }

    /**
     * Compiles this interval into typed assumptions about a pattern expression.
     *
     * <p>The immutable result is ordered as real-domain membership, lower
     * bound, then upper bound, omitting absent bounds and structural duplicates.
     * A lower bound uses {@code expression - lower}; an upper bound uses
     * {@code upper - expression}. Closed boundaries require
     * {@link Assumption.Kind#NON_NEGATIVE}; open boundaries require
     * {@link Assumption.Kind#POSITIVE}. Exact endpoints are retained as numeric
     * pattern nodes.</p>
     *
     * <p>The expression can be a placeholder or a compound pattern. Templates
     * are instantiated through their ordinary binding contract; this method
     * neither evaluates them nor claims that symbolic requirements are proven.</p>
     *
     * @param expression the expression whose real value must lie in this interval
     * @return the ordered, immutable, duplicate-free assumption templates
     * @throws NullPointerException if the expression is null
     */
    public List<RequiredAssumptionTemplate> requirements(PatternExpr expression) {
        Objects.requireNonNull(expression, "expression");
        var requirements = new LinkedHashSet<RequiredAssumptionTemplate>();
        requirements.add(new RequiredAssumptionTemplate(Assumption.Kind.REAL, expression));
        if (lower != null) {
            requirements.add(lower.requirement(
                PatternExpr.op(BinaryOperator.SUB, expression, PatternExpr.num(lower.value()))));
        }
        if (upper != null) {
            requirements.add(upper.requirement(
                PatternExpr.op(BinaryOperator.SUB, PatternExpr.num(upper.value()), expression)));
        }
        return List.copyOf(requirements);
    }

    /** Compares exact endpoint values and whether each boundary is included. */
    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof RuleValueRange range
            && Objects.equals(lower, range.lower) && Objects.equals(upper, range.upper);
    }

    /** Returns a hash of the exact endpoint values and their boundary kinds. */
    @Override
    public int hashCode() {
        return Objects.hash(lower, upper);
    }

    /** Returns interval notation using canonical rational text for finite endpoints. */
    @Override
    public String toString() {
        String left = lower == null ? "(-infinity" :
            (lower.inclusive() ? "[" : "(") + lower.value().canonicalText();
        String right = upper == null ? "+infinity)" :
            upper.value().canonicalText() + (upper.inclusive() ? "]" : ")");
        return left + ", " + right;
    }

    private static RuleValueRange bounded(
        ExactRational lower,
        boolean includesLower,
        ExactRational upper,
        boolean includesUpper
    ) {
        return new RuleValueRange(
            new Bound(Objects.requireNonNull(lower, "lower"), includesLower),
            new Bound(Objects.requireNonNull(upper, "upper"), includesUpper));
    }

    private record Bound(ExactRational value, boolean inclusive) {
        private RequiredAssumptionTemplate requirement(PatternExpr difference) {
            return inclusive ? RequiredAssumptionTemplate.nonNegative(difference)
                : RequiredAssumptionTemplate.positive(difference);
        }
    }
}
