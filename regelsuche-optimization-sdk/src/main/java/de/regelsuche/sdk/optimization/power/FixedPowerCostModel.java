package de.regelsuche.sdk.optimization.power;

/** Caller-supplied model weights for general multiply, specialized square, each step,
 * and peak reusable value slots. These weights are not measured backend performance.
 */
public record FixedPowerCostModel(long multiplication, long square, long step, long liveSlot) {
    public FixedPowerCostModel {
        if (multiplication < 0 || square < 0 || step < 0 || liveSlot < 0) {
            throw new IllegalArgumentException("NEGATIVE_POWER_COST");
        }
    }

    de.regelsuche.math.algorithms.power.FixedPowerCostModel core() {
        return new de.regelsuche.math.algorithms.power.FixedPowerCostModel(multiplication, square, step, liveSlot);
    }
}
