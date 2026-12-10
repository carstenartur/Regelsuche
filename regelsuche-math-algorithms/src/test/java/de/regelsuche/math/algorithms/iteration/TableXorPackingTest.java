package de.regelsuche.math.algorithms.iteration;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.ast.iteration.TableXorReduction.Axis;
import de.regelsuche.ast.iteration.TableXorReduction.Storage;
import de.regelsuche.math.algorithms.iteration.TableXorLoopInterchange.Guard;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class TableXorPackingTest {
    @Test void arbitraryNonlinearTablesAgreeWithIndependentContractionForEveryCapacityAndPrefix() {
        byte[][] table = new byte[256][256];
        for (int coefficient = 0; coefficient < 256; coefficient++) {
            for (int value = 0; value < 256; value++) {
                table[coefficient][value] = (byte) (7 + 17 * coefficient + value * value);
            }
        }
        byte[][] coefficients = {{0, 1, -1}, {2, -128, 9}, {127, 43, 0}, {-7, 0, 19}};
        byte[][] inputs = new byte[3][263];
        for (int input = 0; input < inputs.length; input++) {
            for (int position = 0; position < inputs[input].length; position++) {
                inputs[input][position] = (byte) (position + 31 * input);
            }
        }
        // This would not qualify for the older linear-byte-map parity compiler.
        assertNotEquals(0, table[0][0]);
        assertTrue(PackedParityPlan.prepare(table, coefficients, 3, 4).isEmpty());
        for (var source : sources()) {
            for (int capacity = 1; capacity <= 4; capacity++) {
                var plan = TableXorPacking.plan(source, capacity).orElseThrow();
                assertTrue(TableXorPacking.verify(source, plan));
                for (int outputs = 1; outputs <= capacity; outputs++) {
                    byte[][] expected = TableXorContraction.evaluate(source, table, coefficients,
                            inputs, 3, outputs, 7, 256);
                    byte[][] packed = evaluate(plan, table, coefficients, inputs, outputs, 7, 256);
                    for (int output = 0; output < outputs; output++) assertArrayEquals(expected[output], packed[output]);
                }
            }
        }
    }

    @Test void verifierRejectsWrongSourceMissingGuardsAndMutatedLayouts() {
        var source = sources().getFirst();
        var plan = TableXorPacking.plan(source, 4).orElseThrow();
        assertFalse(TableXorPacking.verify(sources().get(1), plan));
        for (var absent : Guard.values()) {
            var guards = EnumSet.allOf(Guard.class);
            guards.remove(absent);
            assertFalse(TableXorPacking.verify(source, new TableXorPacking.Plan(source, plan.shifts(), guards)));
        }
        for (var shifts : List.of(List.<Integer>of(), List.of(8), List.of(0, 0), List.of(0, 8, 24, 16),
                List.of(0, 8, 16, 32), List.of(0, 8, 16, -8), List.of(0, 8, 16, 56))) {
            assertFalse(TableXorPacking.verify(source, new TableXorPacking.Plan(source, shifts, plan.guards())));
        }
        assertFalse(TableXorPacking.verify(null, plan));
        assertFalse(TableXorPacking.verify(source, null));
        assertTrue(TableXorPacking.plan(source, 0).isEmpty());
        assertTrue(TableXorPacking.plan(source, 5).isEmpty());
        assertTrue(TableXorPacking.plan(null, 4).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> new TableXorPacking.Plan(source, List.of(0, 8, 16, 24, 32), plan.guards()));
    }

    @Test void topLaneUsesUnsignedExtractionAndSnapshotsRemainImmutable() {
        var source = sources().getFirst();
        var shifts = new ArrayList<>(List.of(0, 8, 16, 24));
        var guards = EnumSet.allOf(Guard.class);
        var plan = new TableXorPacking.Plan(source, shifts, guards);
        shifts.set(3, 32);
        guards.clear();
        assertTrue(TableXorPacking.verify(source, plan));
        int packed = 0x80 << plan.shifts().get(3);
        assertTrue(packed < 0);
        assertEquals(128, (packed >>> plan.shifts().get(3)) & 0xff);
        assertThrows(UnsupportedOperationException.class, () -> plan.shifts().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.guards().clear());
    }

    private static List<TableXorReduction> sources() {
        var sources = new ArrayList<TableXorReduction>();
        for (var first : Axis.values()) {
            for (var second : Axis.values()) {
                for (var third : Axis.values()) {
                    if (first == second || first == third || second == third) continue;
                    var order = List.of(first, second, third);
                    sources.add(new TableXorReduction(order, Storage.FIRST_STORE_THEN_XOR));
                    if (third == Axis.INPUT) sources.add(new TableXorReduction(order, Storage.ZERO_XOR_REDUCE_THEN_STORE));
                }
            }
        }
        return sources;
    }

    private static byte[][] evaluate(TableXorPacking.Plan plan, byte[][] table, byte[][] coefficients,
            byte[][] inputs, int outputs, int offset, int count) {
        var result = new byte[outputs][count];
        for (int position = 0; position < count; position++) {
            int reduction = 0;
            for (int input = 0; input < inputs.length; input++) {
                int contribution = 0;
                for (int output = 0; output < outputs; output++) {
                    int value = Byte.toUnsignedInt(table[Byte.toUnsignedInt(coefficients[output][input])]
                            [Byte.toUnsignedInt(inputs[input][offset + position])]);
                    contribution |= value << plan.shifts().get(output);
                }
                reduction ^= contribution;
            }
            for (int output = 0; output < outputs; output++) {
                result[output][position] = (byte) (reduction >>> plan.shifts().get(output));
            }
        }
        return result;
    }
}
