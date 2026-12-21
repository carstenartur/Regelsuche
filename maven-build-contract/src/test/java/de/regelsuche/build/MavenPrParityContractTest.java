package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenPrParityContractTest {
    @Test
    void skippedMissingAndFailedTestsCannotFillTheInventory(@TempDir Path root) throws Exception {
        var file = root.resolve("product/target/failsafe-reports/TEST-example.xml");
        Files.createDirectories(file.getParent());
        String xml = """
            <testsuite failures="0" errors="0">
             <testcase classname="A" name="x"/>
             <testcase classname="A" name="x"><skipped/></testcase>
            </testsuite>
            """;
        Files.writeString(file, xml);
        var actual = PrReportParityIT.inventory(root);
        assertEquals(Map.of("product/A#x", 1), actual);
        PrReportParityIT.requireAll(actual, actual);
        assertThrows(AssertionError.class, () -> PrReportParityIT.requireAll(Map.of(), actual));
        assertThrows(AssertionError.class, () -> PrReportParityIT.requireAll(Map.of("product/A#x", 2), actual));
        Files.writeString(file, xml.replace("<skipped/>", "<failure/>"));
        assertThrows(AssertionError.class, () -> PrReportParityIT.inventory(root));
    }
}
