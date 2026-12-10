package de.regelsuche.math.algorithms.power;

import java.math.BigInteger;

/** Nonnegative, caller-supplied weights for one execution of a fixed power.
 * These are model weights, not a claim about elapsed time or allocated bytes.
 * A square receives the square weight instead of the general multiplication weight.
 * Every operation also receives the step weight. liveSlot weights the peak reusable
 * value slots, including the two slots reserved for identity and base.
 */
public record FixedPowerCostModel(long multiplication, long square, long step, long liveSlot) {
    public FixedPowerCostModel {
        if (multiplication < 0 || square < 0 || step < 0 || liveSlot < 0) {
            throw new IllegalArgumentException("NEGATIVE_POWER_COST");
        }
    }

    BigInteger score(int multiplications, int squares, int liveSlots) {
        // Long weights may be maximal. Exact accumulation must not reverse the ordering.
        return BigInteger.valueOf(multiplication).multiply(BigInteger.valueOf(multiplications))
                .add(BigInteger.valueOf(square).multiply(BigInteger.valueOf(squares)))
                .add(BigInteger.valueOf(step).multiply(BigInteger.valueOf((long) multiplications + squares)))
                .add(BigInteger.valueOf(liveSlot).multiply(BigInteger.valueOf(liveSlots)));
    }
}
