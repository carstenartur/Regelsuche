package de.regelsuche.math.algorithms.iteration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import static de.regelsuche.math.algorithms.iteration.IterationPolynomial.Unavailable;
import static de.regelsuche.math.algorithms.iteration.IterationPolynomial.Work;

/** Checked computed scalar-times-vector products in disjoint byte lanes, without an operand-indexed table. */
public final class BinaryFieldPacking {
    private BinaryFieldPacking() { }

    public record Plan(int modulus, List<Integer> shifts, long selectionMask) {
        public Plan {
            Objects.requireNonNull(shifts);
            var bounded = new ArrayList<Integer>();
            for (Integer shift : shifts) {
                if (bounded.size() == Long.BYTES) throw new IllegalArgumentException("BINARY_PACKING_LANE_LIMIT");
                bounded.add(Objects.requireNonNull(shift));
            }
            shifts = List.copyOf(bounded);
        }
    }
    public record Result(Optional<Verified> verified, String reason, long work) { }

    public static final class Verified {
        private final BinaryFieldArithmetic.Domain field;
        private final Plan plan;
        private Verified(BinaryFieldArithmetic.Domain field, Plan plan) { this.field = field; this.plan = plan; }
        public Plan plan() { return plan; }
        /** The fixed public degree controls the loop; secret operands only participate in bit arithmetic. */
        public long multiply(int scalar, long values) {
            long result = 0;
            int multiple = scalar & field.mask();
            for (int bit = 0; bit < field.degree(); bit++) {
                result ^= ((values >>> bit) & plan.selectionMask()) * multiple;
                multiple = ((multiple << 1) ^ (plan.modulus() & -(multiple >>> (field.degree() - 1)))) & field.mask();
            }
            return result;
        }
    }

    public static Result prepare(BinaryFieldArithmetic.Verified field, int lanes, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(field);
        return prepare(field.domain(), lanes, limits, cancellation);
    }

    public static Result prepare(BinaryFieldArithmetic.Domain field, int lanes, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(field);
        if (lanes < 1 || lanes > Long.BYTES) return new Result(Optional.empty(), "BINARY_PACKING_LANE_LIMIT", 0);
        var shifts = new ArrayList<Integer>(); long selector = 0;
        for (int lane = 0; lane < lanes; lane++) { shifts.add(lane * 8); selector |= 1L << (lane * 8); }
        return verify(field, new Plan(field.modulus(), shifts, selector), limits, cancellation);
    }

    /** Independent layout and no-carry check. Integer multiplication of 0/1 byte lanes
     * by one value below 256 has disjoint eight-bit supports. Its distributivity, followed
     * by bitwise XOR, establishes the map for every packed word from its bit projections.
     */
    public static Result verify(BinaryFieldArithmetic.Verified field, Plan plan, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(field);
        return verify(field.domain(), plan, limits, cancellation);
    }

    public static Result verify(BinaryFieldArithmetic.Domain field, Plan plan, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(field); Objects.requireNonNull(plan);
        var work = new Work(limits, cancellation, 0);
        try {
            int lanes = plan.shifts().size();
            work.charge(lanes + 1L);
            if (plan.modulus() != field.modulus() || lanes < 1 || lanes > Long.BYTES || lanes > limits.maximumTerms())
                throw new Unavailable("BINARY_PACKING_SOURCE_OR_LAYOUT");
            long selector = 0;
            for (int lane = 0; lane < lanes; lane++) {
                int shift = plan.shifts().get(lane);
                if (shift != lane * 8) throw new Unavailable("BINARY_PACKING_OVERLAPPING_OR_REORDERED_LANES");
                selector |= 1L << shift;
            }
            if (selector != plan.selectionMask()) throw new Unavailable("BINARY_PACKING_SELECTION_MASK");
            for (int scalar = 0; scalar <= field.mask(); scalar++) {
                int multiple = scalar;
                for (int bit = 0; bit < field.degree(); bit++) {
                    work.charge(field.degree() + 2L * lanes);
                    if (multiple != field.multiply(scalar, 1 << bit) || multiple < 0 || multiple > 255)
                        throw new Unavailable("BINARY_PACKING_SCALAR_BASIS");
                    long allLanes = selector * multiple;
                    for (int lane = 0; lane < lanes; lane++) {
                        int shift = plan.shifts().get(lane);
                        if (((allLanes >>> shift) & 255) != multiple)
                            throw new Unavailable("BINARY_PACKING_CARRY");
                        long contribution = (1L << shift) * multiple;
                        // Highest lane wraps only above bit 63, where neither source nor output has a bit.
                        if ((contribution >>> shift) != multiple || (shift > 0 && (contribution & ((1L << shift) - 1)) != 0))
                            throw new Unavailable("BINARY_PACKING_PROJECTION");
                    }
                    multiple = ((multiple << 1) ^ (plan.modulus() & -(multiple >>> (field.degree() - 1)))) & field.mask();
                }
            }
            return new Result(Optional.of(new Verified(field, plan)), "VERIFIED_COMPUTED_BINARY_PACKING", work.used());
        } catch (Unavailable stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }
}
