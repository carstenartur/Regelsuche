package de.regelsuche.sdk.optimization.iteration;

import de.regelsuche.math.algorithms.iteration.BinaryFieldArithmetic;
import de.regelsuche.math.algorithms.iteration.BinaryFieldPacking;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.function.BooleanSupplier;

/** Thin access to checked table-free binary-field plans; no Java-source trust is implied. */
public final class BinaryFieldSdk {
    private BinaryFieldSdk() { }
    public static BinaryFieldArithmetic.Result prepare(int modulus, IterationLimits limits, BooleanSupplier cancellation) {
        return BinaryFieldArithmetic.prepare(modulus, limits, cancellation);
    }
    public static BinaryFieldArithmetic.Result verify(int modulus, BinaryFieldArithmetic.Plan plan,
            IterationLimits limits, BooleanSupplier cancellation) {
        return BinaryFieldArithmetic.verify(modulus, plan, limits, cancellation);
    }
    public static BinaryFieldPacking.Result preparePacked(BinaryFieldArithmetic.Verified field, int lanes,
            IterationLimits limits, BooleanSupplier cancellation) {
        return BinaryFieldPacking.prepare(field, lanes, limits, cancellation);
    }
    public static BinaryFieldPacking.Result verifyPacked(BinaryFieldArithmetic.Verified field, BinaryFieldPacking.Plan plan,
            IterationLimits limits, BooleanSupplier cancellation) {
        return BinaryFieldPacking.verify(field, plan, limits, cancellation);
    }
}
