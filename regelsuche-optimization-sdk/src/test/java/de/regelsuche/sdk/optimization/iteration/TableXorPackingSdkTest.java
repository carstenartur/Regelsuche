package de.regelsuche.sdk.optimization.iteration;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.ast.iteration.TableXorReduction.Axis;
import de.regelsuche.ast.iteration.TableXorReduction.Storage;
import de.regelsuche.math.algorithms.iteration.TableXorPacking;
import java.util.List;
import org.junit.jupiter.api.Test;

class TableXorPackingSdkTest {
    @Test void facadeExposesTheSamePortableSourceBoundLayout() {
        var source = new TableXorReduction(List.of(Axis.OUTPUT, Axis.POSITION, Axis.INPUT),
                Storage.ZERO_XOR_REDUCE_THEN_STORE);
        for (int capacity = 1; capacity <= 4; capacity++) {
            var plan = TableXorReductionSdk.packedOutputPlan(source, capacity).orElseThrow();
            assertEquals(TableXorPacking.plan(source, capacity).orElseThrow(), plan);
            assertTrue(TableXorReductionSdk.verifyPackedOutput(source, plan));
            assertEquals(List.of(0, 8, 16, 24).subList(0, capacity), plan.shifts());
        }
        assertTrue(TableXorReductionSdk.packedOutputPlan(source, 5).isEmpty());
        var plan = TableXorReductionSdk.packedOutputPlan(source, 4).orElseThrow();
        var different = new TableXorReduction(List.of(Axis.POSITION, Axis.OUTPUT, Axis.INPUT), source.storage());
        assertFalse(TableXorReductionSdk.verifyPackedOutput(different, plan));
    }
}
