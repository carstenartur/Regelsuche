package de.regelsuche.math.algorithms.design;

import static de.regelsuche.math.algorithms.design.MeasurementDesignTest.LIMITS;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MeasurementGreedyBaselineTest {
    @Test void countsEveryAmbiguousOrientationAndPublishesEachGain() {
        var nine = choose(OpticalMaskDesign.allWords(9, OpticalMaskDesign.singleFlips(9)), 2, ZERO);
        assertEquals(List.of(step(0,4)), nine.steps());
        assertEquals(ExactRational.integer(8), nine.plan().gap().orElseThrow());
        assertEquals(4, nine.requiredPairs());
        var twelve = choose(OpticalMaskDesign.allWords(12, OpticalMaskDesign.singleFlips(12)), 2, ZERO);
        assertEquals(List.of(step(0,24), step(5,8)), twelve.steps());
        assertEquals(ExactRational.integer(16), twelve.plan().gap().orElseThrow());
        assertEquals(32, twelve.requiredPairs());
        assertEquals(0, twelve.remainingPairs());
    }

    @Test void bridgeNoiseChangesTheGreedyCoverage() {
        var net = new ResistorDiagnosisDesign.Network(4, List.of(edge("AC",0,2),edge("CB",2,1),edge("AD",0,3),
                edge("DB",3,1),edge("CD",2,3)));
        var probes = new ArrayList<ResistorDiagnosisDesign.Terminals>();
        for (int i = 0; i < 4; i++)
            for (int j = i + 1; j < 4; j++) probes.add(new ResistorDiagnosisDesign.Terminals(i,j,1));
        var source = ResistorDiagnosisDesign.singleFaults(net, ExactRational.integer(2), probes);
        var noiseless = choose(source, 6, ZERO);
        assertEquals(List.of(step(1,14),step(3,1)), noiseless.steps());
        assertEquals(ExactRational.fromCanonicalText("1/24"), noiseless.plan().gap().orElseThrow());
        for (String error : List.of("1/48","3/100")) {
            var noisy = choose(source, 6, ExactRational.fromCanonicalText(error));
            assertEquals(List.of(step(1,9),step(3,5),step(5,1)), noisy.steps());
            assertEquals(ExactRational.fromCanonicalText("1/11"), noisy.plan().gap().orElseThrow());
            assertEquals(0, noisy.remainingPairs());
        }
    }

    @Test void greedyMayStallWhenAnAffordablePlanExistsAndUsesGainPerCost() {
        var source = coverageInstance(1);
        var shortResult = MeasurementGreedyBaseline.search(source, 2, ZERO, LIMITS, () -> false);
        assertEquals("GREEDY_STALLED", shortResult.reason());
        assertEquals(1, shortResult.choice().orElseThrow().remainingPairs());
        var run = choose(source, 3, ZERO);
        assertEquals(List.of(step(0,4),step(1,1),step(2,1)), run.steps());
        var exact = MeasurementDesignTest.search(source, MeasurementDesign.Goal.CHEAPEST_ROBUST, 2, ZERO);
        assertEquals(List.of(1,2), exact.plan().orElseThrow().probes());
        assertEquals(List.of(step(1,3),step(2,3)), choose(coverageInstance(2), 2, ZERO).steps());
        var aborted = MeasurementGreedyBaseline.search(source, 2, ZERO, LIMITS, () -> true);
        assertEquals("CANCELLED", aborted.reason());
        assertTrue(aborted.choice().isEmpty());
    }

    private static MeasurementDesign.Table coverageInstance(int firstCost) {
        var probes = List.of(new MeasurementDesign.Probe("A",firstCost),new MeasurementDesign.Probe("B",1),
                new MeasurementDesign.Probe("C",1));
        var rows = new ArrayList<MeasurementDesign.State>();
        for (int i = 0; i < 6; i++) {
            String group = Integer.toString(i);
            rows.add(new MeasurementDesign.State("a"+i, "left", group, List.of(ZERO,ZERO,ZERO)));
            rows.add(new MeasurementDesign.State("b"+i, "right", group, List.of(i < 4 ? ONE : ZERO,
                    i == 0 || i == 1 || i == 4 ? ONE : ZERO, i == 2 || i == 3 || i == 5 ? ONE : ZERO)));
        }
        return new MeasurementDesign.Table(probes, rows);
    }

    private static MeasurementGreedyBaseline.Choice choose(MeasurementDesign.Source source, int budget, ExactRational error) {
        return MeasurementGreedyBaseline.search(source, budget, error, LIMITS, () -> false).choice().orElseThrow();
    }
    private static MeasurementGreedyBaseline.Step step(int index, int count) { return new MeasurementGreedyBaseline.Step(index,count); }
    private static ResistorDiagnosisDesign.Resistor edge(String name, int a, int b) {
        return new ResistorDiagnosisDesign.Resistor(name,a,b,ONE);
    }
}
