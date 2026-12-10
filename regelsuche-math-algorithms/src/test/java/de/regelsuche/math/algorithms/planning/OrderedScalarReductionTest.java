package de.regelsuche.math.algorithms.planning;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction.Axis;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction.Reduction;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction.Scalar;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction.Storage;
import java.util.List;
import java.util.Set;
import java.util.Random;
import org.junit.jupiter.api.Test;

class OrderedScalarReductionTest {
    private static final IterationLimits LIMITS = new IterationLimits(1000, 100, 1000);

    @Test void preservesOrderedWrappingUpdatesAcrossEmptyAndMultipleLaneReductions() {
        var random = new Random(0xacc01234);
        for (Scalar scalar : Scalar.values()) for (int lanes = 1; lanes <= 8; lanes++) {
            var source = source(scalar, lanes);
            var proof = OrderedScalarReduction.search(source, LIMITS, () -> false).verified().orElseThrow();
            assertEquals(Set.of(OrderedScalarReduction.Guard.values()), proof.callerObligations());
            for (int blocks = 0; blocks < 7; blocks++) for (int terms = 0; terms < 7; terms++) {
                long[][] input = randomInputs(random, terms, blocks * lanes);
                assertArrayEquals(termMajor(scalar, lanes, blocks, input), blockMajor(scalar, lanes, blocks, input));
            }
        }
    }

    private static long[][] randomInputs(Random random, int terms, int cells) {
        long[][] input = new long[terms][cells];
        for (long[] row : input) for (int cell = 0; cell < row.length; cell++) row[cell] = random.nextLong();
        return input;
    }

    private static long[] termMajor(Scalar scalar, int lanes, int blocks, long[][] input) {
        long[] output = new long[blocks * lanes];
        for (int term = 0; term < input.length; term++) for (int block = 0; block < blocks; block++)
            for (int lane = 0; lane < lanes; lane++) {
                int cell = block * lanes + lane;
                output[cell] = fold(scalar, output[cell], input[term][cell], term);
            }
        return output;
    }

    private static long[] blockMajor(Scalar scalar, int lanes, int blocks, long[][] input) {
        long[] output = new long[blocks * lanes];
        for (int block = 0; block < blocks; block++) {
            long[] locals = new long[lanes];
            for (int term = 0; term < input.length; term++) for (int lane = 0; lane < lanes; lane++)
                locals[lane] = fold(scalar, locals[lane], input[term][block * lanes + lane], term);
            for (int lane = 0; lane < lanes; lane++) output[block * lanes + lane] = locals[lane];
        }
        return output;
    }

    // A deliberately noncommutative update catches changed per-cell term order as well as narrowing.
    private static long fold(Scalar scalar, long previous, long value, int term) {
        long result = (previous ^ value) * 31 + term;
        return scalar == Scalar.INT32 ? (int)result : result;
    }

    @Test void independentCheckerRejectsWrongWidthLaneCountStorageScheduleAndMissingGuards() {
        var source = source(Scalar.INT32, 2);
        var plan = OrderedScalarReduction.search(source, LIMITS, () -> false).verified().orElseThrow().plan();
        for (Reduction target : List.of(source,
                new Reduction(Scalar.INT64, 2, plan.target().order(), Storage.BLOCK_LOCALS),
                new Reduction(Scalar.INT32, 1, plan.target().order(), Storage.BLOCK_LOCALS),
                new Reduction(Scalar.INT32, 2, source.order(), Storage.BLOCK_LOCALS))) {
            assertTrue(OrderedScalarReduction.verify(source, new OrderedScalarReduction.Plan(source, target, plan.guards()),
                LIMITS, () -> false).verified().isEmpty());
        }
        assertTrue(OrderedScalarReduction.verify(source,
            new OrderedScalarReduction.Plan(source, plan.target(), Set.of()), LIMITS, () -> false).verified().isEmpty());
        assertEquals("CANCELLED", OrderedScalarReduction.verify(source, plan, LIMITS, () -> true).reason());
        assertEquals("WORK_LIMIT", OrderedScalarReduction.verify(source, plan, new IterationLimits(1, 100, 1000), () -> false).reason());
    }

    private static Reduction source(Scalar scalar, int lanes) {
        return new Reduction(scalar, lanes, List.of(Axis.TERM, Axis.BLOCK), Storage.PRIVATE_ARRAY);
    }
}
