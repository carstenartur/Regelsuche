package de.regelsuche.sdk.optimization.iteration;

import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.math.algorithms.iteration.BinaryByteFieldTable;
import de.regelsuche.math.algorithms.iteration.OrderedInputPrefix;
import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import de.regelsuche.math.algorithms.iteration.TableXorContraction;
import de.regelsuche.math.algorithms.iteration.TableXorLoopInterchange;
import de.regelsuche.math.algorithms.iteration.TableXorPacking;
import java.util.List;
import java.util.Optional;

/** Portable representation, reference evaluation and optional field qualification of byte table reductions. */
public final class TableXorReductionSdk {
    private TableXorReductionSdk() {}

    public static TableXorReduction describe(List<TableXorReduction.Axis> order, TableXorReduction.Storage storage) {
        return new TableXorReduction(order, storage);
    }

    public static byte[][] evaluate(TableXorReduction reduction, byte[][] table, byte[][] coefficients,
                                    byte[][] inputs, int inputCount, int outputCount, int offset, int byteCount) {
        return TableXorContraction.evaluate(reduction, table, coefficients, inputs,
                inputCount, outputCount, offset, byteCount);
    }

    public static Optional<OrderedInputPrefix.Schedule> orderedPrefixPlan(TableXorReduction reduction, int width) {
        return OrderedInputPrefix.plan(reduction, width);
    }

    public static boolean verifyOrderedPrefix(TableXorReduction reduction, OrderedInputPrefix.Schedule schedule) {
        return OrderedInputPrefix.verify(reduction, schedule);
    }

    /** Keep the input row outermost and traverse contiguous positions inside each output row. */
    public static Optional<TableXorLoopInterchange.Plan> contiguousPositionPlan(TableXorReduction source) {
        return contiguousPositionPlan(source, TableXorReduction.Axis.INPUT);
    }

    /** Select either input- or output-row reuse. The adapter must establish the returned guard obligations. */
    public static Optional<TableXorLoopInterchange.Plan> contiguousPositionPlan(TableXorReduction source,
                                                                               TableXorReduction.Axis retainedRow) {
        return TableXorLoopInterchange.plan(source, retainedRow);
    }

    /** Verify the conditional schedule against its source before checking the frontend's concrete guards. */
    public static boolean verifyLoopInterchange(TableXorReduction source, TableXorLoopInterchange.Plan plan) {
        return TableXorLoopInterchange.verify(source, plan);
    }

    /** Layout for arbitrary byte lookups, conditional on stable/disjoint access and an
     * actual output count in 1..maximumOutputCount. No GF(2)-linearity is required.
     */
    public static Optional<TableXorPacking.Plan> packedOutputPlan(TableXorReduction source, int maximumOutputCount) {
        return TableXorPacking.plan(source, maximumOutputCount);
    }

    /** Replay the source-bound packing identity; the frontend must prove its emitted Java and guards. */
    public static boolean verifyPackedOutput(TableXorReduction source, TableXorPacking.Plan plan) {
        return TableXorPacking.verify(source, plan);
    }

    /** Compile joint parity lookups from the caller's observed byte map and coefficient matrix. */
    public static Optional<PackedParity> preparePackedParity(byte[][] table, byte[][] matrix,
                                                                 int inputCount, int outputCount) {
        return PackedParityPlan.prepare(table, matrix, inputCount, outputCount).map(PackedParity::new);
    }

    /** Rebuild with shared XOR discovery instead of direct packing. Does not read or fill the cache. */
    public static Optional<PackedParity> preparePackedParityWithXorSearch(byte[][] table, byte[][] matrix,
                                                                          int inputCount, int outputCount) {
        return PackedParityPlan.prepareWithXorSearch(table, matrix, inputCount, outputCount).map(PackedParity::new);
    }

    /**
     * Caller-supplied calibration for one matrix, runtime and shard size.
     * Thresholds are the first call counts supported by the calibration.
     * Zero means no measured crossover. A stored class still has to warm up.
     * The caller must establish that a specialized encoder matches the source.
     */
    public record ParityCalibration(int shardBytes, long buildCalls, long storedCalls) {
        public ParityCalibration {
            if (shardBytes <= 0 || buildCalls < 0 || storedCalls < 0
                    || (buildCalls > 0 && (storedCalls == 0 || buildCalls < storedCalls))) {
                throw new IllegalArgumentException("Invalid parity thresholds");
            }
        }

        /** Select once per series. Unknown sizes and unconfirmed crossovers use direct packing. */
        public boolean useGenerated(int bytes, long expectedCalls, boolean stored) {
            if (expectedCalls < 0) throw new IllegalArgumentException("Negative call count");
            long threshold = stored ? storedCalls : buildCalls;
            return bytes == shardBytes && threshold > 0 && expectedCalls >= threshold;
        }
    }

    /** Verified snapshot of a caller-supplied joint linear byte map. Safe for concurrent readers. */
    public static final class PackedParity {
        private final PackedParityPlan plan;
        private PackedParity(PackedParityPlan plan) {
            this.plan = plan;
        }

        /** Recheck coefficient values and selected multiplication rows before using a mutable source. */
        public boolean matchesSource(byte[][] table, byte[][] matrix, int inputCount, int outputCount) {
            return plan.matchesSource(table, matrix, inputCount, outputCount);
        }

        /** Evaluate a valid range on independent destinations. False leaves every destination untouched. */
        public boolean encode(byte[][] inputs, byte[][] outputs, int offset, int length) {
            return plan.encode(inputs, outputs, offset, length);
        }
    }

    public static Optional<BinaryByteFieldTable.Verified> verifyBinaryField(byte[][] table) {
        return BinaryByteFieldTable.verify(table);
    }
}
