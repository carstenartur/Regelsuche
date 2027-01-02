package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class ArchiveProgramTest {
    @Test void documentedArchivePreservesOperationOrderAndAllowances() {
        var script = SearchScript.archive();
        var program = script.asFlow().orElseThrow();
        assertEquals(37000, program.milliseconds());
        assertEquals(Integer.MAX_VALUE, program.operationLimit());
        assertEquals(8192, program.withOperationLimit(8192).operationLimit());
        assertEquals(List.of("adaptive", "refit", "combine", "expand", "structure", "learned", "symbolic",
                "polynomial", "partition", "share", "merge", "local", "transfer", "rewrite", "abstract"),
                program.steps().stream().map(s -> s.operation().name().toLowerCase(Locale.ROOT)).toList());
        assertArrayEquals(new long[]{12500,1000,3000,7000,5500,7000,10000,9000,9000,3000,3000,5000,3000,4000,6000},
                program.steps().stream().mapToLong(SearchFlow.Step::milliseconds).toArray());
    }
}
