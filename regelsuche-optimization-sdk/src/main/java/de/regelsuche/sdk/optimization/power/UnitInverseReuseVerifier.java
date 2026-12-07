package de.regelsuche.sdk.optimization.power;

import de.regelsuche.sdk.optimization.*;

/** Independent conditional monoid theorem. Powers of x commute with x; if x^k has a
 * two-sided inverse y, x commutes with y as well, so x^(k-1)y is a two-sided inverse of x.
 * There is no commutativity or primality assumption about the surrounding algebra.
 */
public final class UnitInverseReuseVerifier {
    public record Verification(boolean verified,String reason,long work) { }
    public Verification verify(UnitInverseReusePlan.Premises expected, UnitInverseReusePlan plan,
            OptimizationBudget budget, CancellationToken cancellation) {
        var result = new de.regelsuche.math.algorithms.power.UnitInverseReuseVerifier().verify(UnitInverseReusePlan.core(expected), plan == null ? null : plan.core(),
                SharedPowerSdk.limits(budget), cancellation::isCancelled);
        return new Verification(result.verified(), result.reason(), result.work());
    }
}
