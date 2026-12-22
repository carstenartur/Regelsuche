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

    @Test
    void reproductionWorkerEnablesNativeAccessForItsMavenTestJvm() throws Exception {
        String workflow = Files.readString(MavenPomTestSupport.repositoryRoot()
            .resolve(".github/workflows/gradle.yml"));
        int start = workflow.indexOf("      - name: Run the original independent source builds and container checks");
        int end = workflow.indexOf("      - name: Bind worker to this attempt", start);
        assertTrue(start >= 0 && end > start, "missing isolated reproduction worker");
        String worker = workflow.substring(start, end);
        assertTrue(worker.contains("-Dtest=MavenPublicReproductionIT"));
        assertTrue(worker.contains("-DargLine=--enable-native-access=ALL-UNNAMED"),
            "the isolated reproduction test JVM must retain the full reactor native-access contract");
    }

    @Test
    void importedEvidenceRetainsNativeAccessInsideBothTrialReactors() throws Exception {
        String pom = Files.readString(MavenPomTestSupport.repositoryRoot()
            .resolve("regelsuche-quality-aggregate/pom.xml"));
        int start = pom.indexOf("<id>pr-evidence</id>");
        int end = pom.indexOf("</profile>", start);
        assertTrue(start >= 0 && end > start, "missing opt-in PR evidence profile");
        String profile = pom.substring(start, end);
        assertTrue(profile.contains("<id>import-current-pr-reports</id>"));
        assertTrue(profile.contains("<argLine>@{argLine} --enable-native-access=ALL-UNNAMED</argLine>"),
            "importing bound reports must retain the full reactor native-access contract");
    }

    @Test
    void partitionedReactorsKeepAllFullModulesAndSkipOnlyImportedAuthorities() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        String workflow = Files.readString(root.resolve(".github/workflows/gradle.yml"));
        assertFalse(workflow.contains("-pl '!regelsuche-jmh,!regelsuche-sympy-jmh"),
            "trial reactors must retain every full module and its supply-chain report");
        String pom = Files.readString(root.resolve("pom.xml"));
        int start = pom.indexOf("<id>pr-evidence</id>");
        int end = pom.indexOf("</profile>", start);
        assertTrue(start >= 0 && end > start, "missing root partition profile");
        String profile = pom.substring(start, end);
        for (String id : java.util.List.of("measure-and-verify-application-benchmarks",
                "measure-containerized-factorization", "run-pinned-browser-suite",
                "qualify-pinned-lean-and-smt")) {
            assertTrue(profile.contains("<id>" + id + "</id>"), id);
        }
        assertEquals(4, profile.split("<skipITs>true</skipITs>", -1).length - 1);
        assertFalse(profile.contains("<skipTests>") || profile.contains("<goals>"),
            "the trial profile may skip only the four imported Failsafe executions");
    }
}
