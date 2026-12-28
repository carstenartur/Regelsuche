package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;

/** Accept only reports downloaded by the workflow into a fresh runner directory. */
class PrReportImportIT {
    @Test
    void importVerifiedReportsBeforeTheSlowTestAndScriptChecks() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        Path staged = Path.of(env("PR_EVIDENCE")).toRealPath();
        assertEquals("pull_request", env("GITHUB_EVENT_NAME"));
        assertEquals(env("GITHUB_SHA"), QualityCollectionCheckout.identity(root).required("revision").asText());
        String binding = String.join(" ", env("GITHUB_SHA"), env("GITHUB_RUN_ID"), env("GITHUB_RUN_ATTEMPT"));
        for (String lane : List.of("jmh", "proof", "browser", "reproduction"))
            assertEquals(binding, Files.readString(staged.resolve(lane + ".binding")).strip());
        suite(staged, "jmh", "benchmark.ApplicationBenchmarksIT", 2);
        suite(staged, "sympy-jmh", "benchmark.SympyFactorizationContainerIT", 1);
        suite(staged, "browser-tests", "browser.BrowserSuiteContainerIT", 2);
        suite(staged, "proof-tests", "proofworker.CheckedProofContainerIT", 1);
        suite(staged, "quality-aggregate", "release.MavenPublicReproductionIT", 1);
        var imports = List.of(
            new Import("jmh", "reports/jmh", "failsafe-reports"),
            new Import("sympy-jmh", "reports/jmh", "failsafe-reports"),
            new Import("proof-tests", "reports/checked-proof", "failsafe-reports"),
            new Import("browser-tests", "reports/browser", "failsafe-reports"),
            new Import("quality-aggregate", "reports/maven-public-reproduction", "surefire-reports"));
        for (Import evidence : imports) {
            Path target = staged.resolve("regelsuche-" + evidence.module() + "/target");
            for (String relative : List.of(evidence.reportDirectory(), evidence.testReportDirectory())) {
                Path source = target.resolve(relative);
                requirePlainPath(target, source);
                try (var files = Files.walk(source)) {
                    for (Path file : files.toList()) {
                        assertFalse(Files.isSymbolicLink(file));
                        if (Files.isDirectory(file)) continue;
                        assertTrue(Files.isRegularFile(file));
                        Path destination = root.resolve(staged.relativize(file));
                        Files.createDirectories(destination.getParent());
                        // Never overwrite local evidence. Materialize a new copy within this reactor.
                        Files.copy(file, destination);
                    }
                }
            }
        }
    }

    private record Import(String module, String reportDirectory, String testReportDirectory) { }

    private static void requirePlainPath(Path target, Path source) {
        Path current = target;
        assertFalse(Files.isSymbolicLink(current));
        for (Path element : target.relativize(source)) {
            current = current.resolve(element);
            assertFalse(Files.isSymbolicLink(current));
        }
        assertTrue(Files.isDirectory(source), "missing imported evidence directory: " + source);
    }

    private static String env(String name) {
        return Objects.requireNonNull(System.getenv(name), name);
    }

    static void suite(Path staged, String module, String test, int expected) throws Exception {
        String name = "de.regelsuche." + test;
        String reports = module.equals("quality-aggregate") ? "surefire-reports" : "failsafe-reports";
        Path file = staged.resolve("regelsuche-" + module + "/target/" + reports + "/TEST-" + name + ".xml");
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var suite = factory.newDocumentBuilder().parse(file.toFile()).getDocumentElement();
        assertEquals("testsuite", suite.getTagName());
        assertEquals(name, suite.getAttribute("name"));
        assertEquals(Integer.toString(expected), suite.getAttribute("tests"));
        assertEquals(expected, suite.getElementsByTagName("testcase").getLength());
        for (String status : List.of("errors", "failures", "skipped"))
            assertEquals("0", suite.getAttribute(status), name + " " + status);
        for (String element : List.of("error", "failure", "skipped"))
            assertEquals(0, suite.getElementsByTagName(element).getLength());
    }
}
