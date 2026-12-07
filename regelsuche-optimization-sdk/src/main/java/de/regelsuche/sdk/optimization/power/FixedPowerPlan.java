package de.regelsuche.sdk.optimization.power;

import java.math.BigInteger;
import java.util.*;

/** A proposed multiplication schedule. Node 0 is the identity, node 1 is the base;
 * step i produces node i+2. Only FixedPowerVerifier establishes the claimed exponent.
 */
public record FixedPowerPlan(BigInteger exponent,List<Multiplication> multiplications,int resultIndex) {
    public static final int MAX_STEPS=de.regelsuche.math.algorithms.power.FixedPowerPlan.MAX_STEPS,
            MAX_EXPONENT_BITS=de.regelsuche.math.algorithms.power.FixedPowerPlan.MAX_EXPONENT_BITS;
    public record Multiplication(int left,int right) { }
    public FixedPowerPlan {
        boundedExponent(exponent);
        Objects.requireNonNull(multiplications);
        // Keep the core snapshot with the immutable SDK view. Verification needs no second copy
        // before it can check cancellation, state and work limits.
        if (multiplications.size() > MAX_STEPS) throw new IllegalArgumentException("POWER_STEP_LIMIT");
        if (!(multiplications instanceof Steps original && original.plan.exponent().equals(exponent)
                && original.plan.resultIndex() == resultIndex)) {
            var steps = new ArrayList<de.regelsuche.math.algorithms.power.FixedPowerPlan.Multiplication>();
            var iterator = multiplications.iterator();
            while (iterator.hasNext()) {
                if (steps.size() == MAX_STEPS) throw new IllegalArgumentException("POWER_STEP_LIMIT");
                var step = iterator.next();
                steps.add(new de.regelsuche.math.algorithms.power.FixedPowerPlan.Multiplication(step.left(), step.right()));
            }
            multiplications = new Steps(new de.regelsuche.math.algorithms.power.FixedPowerPlan(exponent, steps, resultIndex));
        }
    }

    private static final class Steps extends AbstractList<Multiplication> implements RandomAccess {
        private final de.regelsuche.math.algorithms.power.FixedPowerPlan plan;
        Steps(de.regelsuche.math.algorithms.power.FixedPowerPlan plan) { this.plan = plan; }
        @Override public int size() { return plan.multiplications().size(); }
        @Override public Multiplication get(int index) {
            var step = plan.multiplications().get(index);
            return new Multiplication(step.left(), step.right());
        }
    }

    de.regelsuche.math.algorithms.power.FixedPowerPlan core() { return ((Steps) multiplications).plan; }

    static FixedPowerPlan fromCore(de.regelsuche.math.algorithms.power.FixedPowerPlan plan) {
        return new FixedPowerPlan(plan.exponent(), new Steps(plan), plan.resultIndex());
    }

    static void boundedExponent(BigInteger exponent) {
        de.regelsuche.math.algorithms.power.FixedPowerPlan.boundedExponent(exponent);
    }
}
