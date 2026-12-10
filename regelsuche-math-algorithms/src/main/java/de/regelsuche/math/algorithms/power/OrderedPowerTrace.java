package de.regelsuche.math.algorithms.power;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Specializes public binary loop control without reassociating any operation.
 * A run invokes result = multiply(result, base), when selected, followed by
 * base = square(base), including the final unused square. Operations may throw,
 * mutate, return aliases, or be nonassociative. A consumer must independently
 * bind this exact source loop, identity read, operand evaluation and fallback.
 */
public final class OrderedPowerTrace {
    private OrderedPowerTrace() { }

    /** Repeats one original iteration, with its public bit already known. */
    public record Run(boolean multiply, int repetitions) {
        public Run {
            if (repetitions < 1 || repetitions > FixedPowerPlan.MAX_EXPONENT_BITS)
                throw new IllegalArgumentException("ORDERED_POWER_RUN_LIMIT");
        }
    }

    /** Untrusted proposal. Verification does not infer a field or a monoid. */
    public record Plan(BigInteger exponent, List<Run> runs) {
        public Plan {
            FixedPowerPlan.boundedExponent(exponent);
            Objects.requireNonNull(runs);
            var bounded = new ArrayList<Run>();
            for (Run run : runs) {
                if (bounded.size() == FixedPowerPlan.MAX_EXPONENT_BITS)
                    throw new IllegalArgumentException("ORDERED_POWER_RUN_LIMIT");
                bounded.add(Objects.requireNonNull(run));
            }
            runs = List.copyOf(bounded);
        }
    }

    /** Only the independent replay below can issue this receipt. */
    public static final class Verified {
        private final Plan plan;
        private Verified(Plan plan) { this.plan = plan; }
        public Plan plan() { return plan; }
        public int multiplications() { return plan.exponent().bitCount(); }
        public int squares() { return plan.exponent().bitLength(); }
    }

    public record Result(Optional<Verified> verified, String reason, long work) { }

    /** Adjacent equal bits share a fixed-count loop; operation order is unchanged. */
    public static Result specialize(BigInteger exponent, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new PowerWork(limits, cancellation);
        try {
            work.exponent(exponent);
            var runs = new ArrayList<Run>();
            for (int bit = 0; bit < exponent.bitLength();) {
                work.charge(1);
                boolean selected = exponent.testBit(bit);
                int start = bit++;
                while (bit < exponent.bitLength() && exponent.testBit(bit) == selected) {
                    work.charge(1); bit++;
                }
                if (runs.size() >= limits.maximumTerms()) throw new PowerWork.Unavailable("STATE_LIMIT");
                runs.add(new Run(selected, bit - start));
            }
            var plan = new Plan(exponent, runs);
            check(exponent, plan, work);
            return new Result(Optional.of(new Verified(plan)), "VERIFIED_ORDERED_POWER_TRACE", work.used);
        } catch (PowerWork.Unavailable stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used);
        }
    }

    public static Result verify(BigInteger expected, Plan proposal, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new PowerWork(limits, cancellation);
        try {
            check(expected, Objects.requireNonNull(proposal), work);
            return new Result(Optional.of(new Verified(proposal)), "VERIFIED_ORDERED_POWER_TRACE", work.used);
        } catch (PowerWork.Unavailable stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used);
        }
    }

    private static void check(BigInteger expected, Plan plan, PowerWork work) {
        work.exponent(expected); work.exponent(plan.exponent());
        if (!expected.equals(plan.exponent())) throw new PowerWork.Unavailable("ORDERED_POWER_SOURCE_MISMATCH");
        if (plan.runs().size() > work.budget.maximumTerms()) throw new PowerWork.Unavailable("STATE_LIMIT");
        // Replay by consuming the exact integer, independently of synthesis's bit index.
        BigInteger remaining = expected;
        int consumed = 0;
        for (Run run : plan.runs()) {
            work.charge(1);
            for (int i = 0; i < run.repetitions(); i++) {
                work.charge(1L + (remaining.bitLength() + 63) / 64);
                if (remaining.signum() == 0 || remaining.and(BigInteger.ONE).signum() != (run.multiply() ? 1 : 0))
                    throw new PowerWork.Unavailable("ORDERED_POWER_TRACE_MISMATCH");
                remaining = remaining.shiftRight(1);
                if (++consumed > FixedPowerPlan.MAX_EXPONENT_BITS)
                    throw new PowerWork.Unavailable("ORDERED_POWER_RUN_LIMIT");
            }
        }
        if (remaining.signum() != 0 || consumed != expected.bitLength())
            throw new PowerWork.Unavailable("ORDERED_POWER_TRACE_MISMATCH");
    }
}
