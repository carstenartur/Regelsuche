package de.regelsuche.sdk.discovery.computation;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.SourceEvaluationTrace;
import org.junit.jupiter.api.Test;

class JavaComputationTransportTest {
    @Test void closedTypedSeedRejectsUnknownSchemasPropertiesCoercionsAndOversizedInput() {
        var source = JavaComputationDiscoveryTest.fieldInput(0x13, OptimizationBudget.DEFAULT);
        String json = JavaComputationJson.encode(source);
        assertEquals(source, JavaComputationJson.decode(json));
        assertEquals(source.toPlan().expression(), JavaComputationJson.decode(json).toPlan().expression());
        assertThrows(IllegalArgumentException.class, () -> JavaComputationJson.decode(json.replace("regelsuche.java-computation/v1", "other/v1")));
        assertThrows(IllegalArgumentException.class, () -> JavaComputationJson.decode(json.replaceFirst("\\{", "{\"extra\":true,")));
        assertThrows(IllegalArgumentException.class, () -> JavaComputationJson.decode(json.replace("\"goal\":", "\"goal\":\"READABILITY\",\"goal\":")));
        assertThrows(IllegalArgumentException.class, () -> JavaComputationJson.decode(json.replace("\"maximumWork\":2000000", "\"maximumWork\":\"2000000\"")));
        assertThrows(IllegalArgumentException.class, () -> JavaComputationJson.decode(json + json));
        assertThrows(IllegalArgumentException.class, () -> JavaComputationJson.decode(" ".repeat(JavaComputationInput.MAX_CHARACTERS + 1)));
    }
    @Test void syntheticTraceCallbackChargesTheActualExistingResolutionAndOccurrenceWalk() {
        var source = JavaComputationDiscoveryTest.fieldInput(0x13, OptimizationBudget.DEFAULT).toPlan();
        long[] work = {0};
        assertEquals(SourceEvaluationTrace.fromPlan(source), SourceEvaluationTrace.fromPlan(source, amount -> work[0] += amount));
        assertTrue(work[0] > source.resolveOutputs().work());
        assertThrows(IllegalStateException.class, () -> SourceEvaluationTrace.fromPlan(source, amount -> { throw new IllegalStateException("stop"); }));
    }
}
