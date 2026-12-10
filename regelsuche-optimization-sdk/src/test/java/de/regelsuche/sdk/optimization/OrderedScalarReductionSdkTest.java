package de.regelsuche.sdk.optimization;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction.Axis;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderedScalarReductionSdkTest {
    @Test void exposesOnlyConditionalCheckedPlansAndForwardsTheRequestBudget() {
        var source = new OrderedScalarReduction.Reduction(OrderedScalarReduction.Scalar.INT64, 1,
            List.of(Axis.TERM, Axis.BLOCK), OrderedScalarReduction.Storage.PRIVATE_ARRAY);
        var budget = new OptimizationBudget(1000, 100, 8, 1000);
        var proof = OrderedScalarReductionSdk.search(source, budget, () -> false).verified().orElseThrow();
        assertEquals(5, proof.callerObligations().size());
        assertTrue(OrderedScalarReductionSdk.verify(source, proof.plan(), budget, () -> false).verified().isPresent());
        assertEquals("CANCELLED", OrderedScalarReductionSdk.verify(source, proof.plan(), budget, () -> true).reason());
        assertEquals("WORK_LIMIT", OrderedScalarReductionSdk.search(source,
            new OptimizationBudget(1, 100, 8, 1000), () -> false).reason());
    }
}
