package de.regelsuche.sdk.optimization.power;

import de.regelsuche.sdk.optimization.*;
import java.math.BigInteger;
import de.regelsuche.math.algorithms.power.CompiledPower;

/** Replays exponent addition without invoking chain search. The result is conditional
 * on caller-proved total, associative multiplication with a two-sided identity in one domain.
 * Overflowing, throwing, nonassociative, or effectful operations do not satisfy that premise.
 */
public final class FixedPowerVerifier {
    public record Verification(boolean verified,String reason,long work) { }
    public Verification verify(BigInteger expectedExponent, FixedPowerPlan plan, boolean totalAssociativeMultiplicationWithIdentity,
            OptimizationBudget budget, CancellationToken cancellation) {
        var result = new de.regelsuche.math.algorithms.power.FixedPowerVerifier().verify(expectedExponent, plan == null ? null : plan.core(), totalAssociativeMultiplicationWithIdentity,
                SharedPowerSdk.limits(budget), cancellation::isCancelled);
        return new Verification(result.verified(), result.reason(), result.work());
    }

    /** Verify the expected exponent and compile the checked multiplication schedule in one bounded call. */
    public CompiledPower.Compilation compile(BigInteger expectedExponent, FixedPowerPlan plan,
            boolean totalAssociativeMultiplicationWithIdentity, OptimizationBudget budget, CancellationToken cancellation) {
        return CompiledPower.compile(expectedExponent, plan == null ? null : plan.core(),
                totalAssociativeMultiplicationWithIdentity, SharedPowerSdk.limits(budget), cancellation::isCancelled);
    }
}
