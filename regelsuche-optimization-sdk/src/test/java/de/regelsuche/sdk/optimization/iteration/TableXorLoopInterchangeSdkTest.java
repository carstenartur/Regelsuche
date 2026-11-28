package de.regelsuche.sdk.optimization.iteration;

import static de.regelsuche.ast.iteration.TableXorReduction.Axis.INPUT;
import static de.regelsuche.ast.iteration.TableXorReduction.Axis.OUTPUT;
import static de.regelsuche.ast.iteration.TableXorReduction.Axis.POSITION;
import static de.regelsuche.ast.iteration.TableXorReduction.Storage.FIRST_STORE_THEN_XOR;
import static de.regelsuche.ast.iteration.TableXorReduction.Storage.ZERO_XOR_REDUCE_THEN_STORE;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.ast.iteration.TableXorReduction.Axis;
import de.regelsuche.math.algorithms.iteration.TableXorLoopInterchange.Guard;
import de.regelsuche.math.algorithms.iteration.TableXorLoopInterchange.Plan;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TableXorLoopInterchangeSdkTest {
    private static final TableXorReduction POSITION_FIRST = TableXorReductionSdk.describe(List.of(POSITION, OUTPUT, INPUT), ZERO_XOR_REDUCE_THEN_STORE);
    private static final TableXorReduction OUTPUT_FIRST = TableXorReductionSdk.describe(List.of(OUTPUT, POSITION, INPUT), ZERO_XOR_REDUCE_THEN_STORE);

    @Test
    void checksTheExactSourceTargetLocalityAndAllGuardObligations() {
        Plan plan = TableXorReductionSdk.contiguousPositionPlan(POSITION_FIRST).orElseThrow();
        assertEquals(List.of(INPUT, OUTPUT, POSITION), plan.target().order());
        assertEquals(FIRST_STORE_THEN_XOR, plan.target().storage());
        assertTrue(TableXorReductionSdk.verifyLoopInterchange(POSITION_FIRST, plan));
        assertFalse(TableXorReductionSdk.verifyLoopInterchange(OUTPUT_FIRST, plan));
        assertFalse(TableXorReductionSdk.verifyLoopInterchange(POSITION_FIRST, null));
        assertFalse(TableXorReductionSdk.verifyLoopInterchange(POSITION_FIRST,
            new Plan(POSITION_FIRST, plan.target(), OUTPUT, plan.guards())));
        assertFalse(TableXorReductionSdk.verifyLoopInterchange(POSITION_FIRST,
            new Plan(POSITION_FIRST, OUTPUT_FIRST, OUTPUT, plan.guards())));
        assertEquals(EnumSet.allOf(Guard.class), plan.guards());
        for (Guard removed : Guard.values()) {
            var incomplete = EnumSet.copyOf(plan.guards());
            incomplete.remove(removed);
            assertFalse(TableXorReductionSdk.verifyLoopInterchange(POSITION_FIRST,
                new Plan(POSITION_FIRST, plan.target(), INPUT, incomplete)));
        }
        assertTrue(TableXorReductionSdk.contiguousPositionPlan(plan.target()).isEmpty());
        assertTrue(TableXorReductionSdk.contiguousPositionPlan(POSITION_FIRST, POSITION).isEmpty());
    }

    @Test
    void independentlyExecutesBothTargetOrdersOnArbitraryNonfieldTables() {
        var random = new Random(695937);
        byte[][] table = bytes(random, 256, 256);
        byte[][] inputs = bytes(random, 7, 12);
        byte[][] coefficients = bytes(random, 4, 7);
        var sources = List.of(POSITION_FIRST, OUTPUT_FIRST,
            TableXorReductionSdk.describe(List.of(POSITION, INPUT, OUTPUT), FIRST_STORE_THEN_XOR));
        for (TableXorReduction source : sources) {
            for (Axis outer : List.of(INPUT, OUTPUT)) {
                Plan plan = TableXorReductionSdk.contiguousPositionPlan(source, outer).orElseThrow();
                assertTrue(TableXorReductionSdk.verifyLoopInterchange(source, plan));
                verifyGeometries(plan, table, coefficients, inputs);
            }
        }
    }

    private static void verifyGeometries(Plan plan, byte[][] table, byte[][] coefficients, byte[][] inputs) {
        for (int inputCount : List.of(1, 2, 7)) {
            for (int outputCount : List.of(0, 1, 4)) {
                for (int count : List.of(0, 1, 9)) {
                    var expected = TableXorReductionSdk.evaluate(plan.source(), table, coefficients, inputs, inputCount, outputCount, 2, count);
                    var actual = execute(plan, table, coefficients, inputs, inputCount, outputCount, 2, count);
                    assertTrue(Arrays.deepEquals(expected, actual));
                }
            }
        }
    }

    // Execute target axes and storage literally; the independent reference uses a scalar XOR fold.
    private static byte[][] execute(Plan plan, byte[][] table, byte[][] coefficients, byte[][] inputs,
                                    int inputCount, int outputCount, int offset, int count) {
        var result = new byte[outputCount][count];
        for (byte[] row : result) Arrays.fill(row, (byte) 0xa7);
        boolean inputFirst = plan.target().order().getFirst() == INPUT;
        for (int outer = 0; outer < (inputFirst ? inputCount : outputCount); outer++) {
            for (int inner = 0; inner < (inputFirst ? outputCount : inputCount); inner++) {
                int input = inputFirst ? outer : inner;
                int output = inputFirst ? inner : outer;
                byte[] lookup = table[Byte.toUnsignedInt(coefficients[output][input])];
                for (int p = 0; p < count; p++) {
                    byte term = lookup[Byte.toUnsignedInt(inputs[input][offset + p])];
                    if (input == 0) result[output][p] = term;
                    else result[output][p] ^= term;
                }
            }
        }
        return result;
    }

    private static byte[][] bytes(Random random, int rows, int columns) {
        byte[][] result = new byte[rows][columns];
        for (byte[] row : result) random.nextBytes(row);
        return result;
    }
}
