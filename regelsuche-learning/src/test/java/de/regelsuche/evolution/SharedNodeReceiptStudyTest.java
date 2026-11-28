package de.regelsuche.evolution;

import static de.regelsuche.evolution.HornerTransferStudyTest.JSON;
import static de.regelsuche.evolution.HornerTransferStudyTest.writeJson;
import static de.regelsuche.evolution.SharedNodeCountStudyTest.Arm.NATIVE;
import static de.regelsuche.evolution.SharedNodeCountStudyTest.Arm.SHARED;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Public development study comparing the same primitive search with two native objective implementations. */
@EnabledIfSystemProperty(named = "receipts.output", matches = ".+")
class SharedNodeReceiptStudyTest {
    @Test void comparePaidNodeCounts() throws Exception {
        var prior = JSON.readTree(Path.of(System.getProperty("receipts.research"),
            "prospective-local-tactics", "results", "subtree-comparison.json").toFile());
        var panels = new ArrayList<>(RetainedTacticDevelopmentTest.panels());
        for (var family : List.of("C", "D")) {
            panels.add(new RetainedTacticDevelopmentTest.Panel(family, RetainedTacticStudyTest.DEADLINE,
                AdmissionTransferCases.panel(family, "27bb13a8c861578912ef968ab73b2d06cb95fce7")));
        }
        var published = LocalTransferCases.panel("892dcabf9fd24967009e225663940f62cc74010e");
        var inputs = published.stream().map(c -> new PairedTacticCases.Input(PairedTacticCases.Family.A,
            c.index(), new PairedTacticCases.Stratum(c.stages(), c.variant(), c.cap()), c.source(), c.target())).toList();
        panels.add(new RetainedTacticDevelopmentTest.Panel("E", RetainedTacticStudyTest.DEADLINE, inputs));
        var order = switch (System.getProperty("receipts.rotation", "0")) {
            case "0" -> List.of(SHARED, NATIVE);
            case "1" -> List.of(NATIVE, SHARED);
            default -> throw new IllegalArgumentException("expected rotation zero or one");
        };
        var report = new TreeMap<String,TreeMap<SharedNodeCountStudyTest.Arm,SharedNodeCountStudyTest.Summary>>();
        for (var panel : panels) {
            var arms = new TreeMap<SharedNodeCountStudyTest.Arm,SharedNodeCountStudyTest.Summary>();
            for (var arm : order) {
                var measured = SharedNodeCountStudyTest.measure(arm, panel, null);
                if (arm == SHARED) assertEquals(prior.required(panel.name()).required("SHARED").toString(),
                    JSON.valueToTree(measured).toString());
                arms.put(arm, measured);
            }
            report.put(panel.name(), arms);
        }
        writeJson(Path.of(System.getProperty("receipts.output")), report);
    }
}
