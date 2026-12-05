package de.regelsuche.math.algorithms.design;

import static de.regelsuche.math.algorithms.design.MeasurementDesign.Goal.*;
import static de.regelsuche.math.algorithms.design.MeasurementDesignTest.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResistorDiagnosisDesignTest {
    @Test void optimalReadoutDependsOnMeasurementPrecision() {
        var net = new ResistorDiagnosisDesign.Network(4, List.of(edge("AC",0,2), edge("CB",2,1),
            edge("AD",0,3), edge("DB",3,1), edge("CD",2,3)));
        var source = ResistorDiagnosisDesign.singleFaults(net, ExactRational.integer(2), probes(4));
        var table = source.prepare(work());
        var nominal = table.states().getFirst().readings();
        assertEquals(List.of(ONE, q("5/8"), q("5/8"), q("5/8"), q("5/8"), q("1/2")), nominal);
        assertEquals(List.of(q("13/11"), q("10/11"), q("8/11"), q("7/11"), q("7/11"), q("6/11")),
            table.states().get(1).readings());
        assertEquals(ZERO, search(source,LARGEST_MARGIN,1,ZERO).plan().orElseThrow().gap().orElseThrow());
        assertEquals(q("1/24"), search(source,LARGEST_MARGIN,2,ZERO).plan().orElseThrow().gap().orElseThrow());
        assertEquals(q("1/11"), search(source,LARGEST_MARGIN,3,ZERO).plan().orElseThrow().gap().orElseThrow());
        assertEquals(2, search(source,CHEAPEST_ROBUST,6,ZERO).plan().orElseThrow().cost());
        assertEquals(3, search(source,CHEAPEST_ROBUST,6,q("3/100")).plan().orElseThrow().cost());
        assertEquals(3, search(source,CHEAPEST_ROBUST,6,q("1/48")).plan().orElseThrow().cost());
    }

    @Test void aStarAndItsEquivalentTriangleRemainIndistinguishable() {
        var star = new ResistorDiagnosisDesign.Network(4,List.of(edge("a",0,3),edge("b",1,3),edge("c",2,3)));
        var delta = new ResistorDiagnosisDesign.Network(3,List.of(triple(0,1),triple(0,2),triple(1,2)));
        var source = new ResistorDiagnosisDesign(List.of(new ResistorDiagnosisDesign.Scenario("Y",star),
            new ResistorDiagnosisDesign.Scenario("D",delta)), probes(3));
        var run = search(source,CHEAPEST_ROBUST,3,ZERO);
        assertEquals(MeasurementDesign.Status.NO_ROBUST_PLAN, run.status());
        assertEquals(ZERO, run.plan().orElseThrow().gap().orElseThrow());
        var table = source.prepare(work());
        for (var state : table.states()) assertEquals(List.of(q("2"),q("2"),q("2")), state.readings());
    }

    @Test void rejectDisconnectedNetworks() {
        var net = new ResistorDiagnosisDesign.Network(3,List.of(edge("a",0,1)));
        var source = new ResistorDiagnosisDesign(List.of(new ResistorDiagnosisDesign.Scenario("open",net)), probes(3));
        assertThrows(IllegalArgumentException.class, () -> source.prepare(work()));
    }

    private static ResistorDiagnosisDesign.Resistor edge(String name, int a, int b) {
        return new ResistorDiagnosisDesign.Resistor(name,a,b,ONE);
    }
    private static ResistorDiagnosisDesign.Resistor triple(int a, int b) {
        return new ResistorDiagnosisDesign.Resistor(a+"-"+b,a,b,q("3"));
    }
    private static List<ResistorDiagnosisDesign.Terminals> probes(int n) {
        var result = new ArrayList<ResistorDiagnosisDesign.Terminals>();
        for (int i = 0; i < n; i++)
            for (int j = i + 1; j < n; j++) result.add(new ResistorDiagnosisDesign.Terminals(i,j,1));
        return List.copyOf(result);
    }
    private static ExactRational q(String text) { return ExactRational.fromCanonicalText(text); }
}
