package de.regelsuche.browser;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.model.Frame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;
import org.w3c.dom.Element;

/** Run the actual Workbench, its complete Java browser suite and the pixel baselines in one network namespace. */
class BrowserSuiteContainerIT {
    private static final String SCREENSHOTS = "app/src/e2eTest/resources/screenshots";
    private static final List<String> INPUTS = List.of("README.md", "pom.xml", "regelsuche-browser-tests/pom.xml",
        "config/quality/container-image-policy.json", SCREENSHOTS, "docs/assets/ast-rule-radar.svg",
        "docs/index.html", "docs/demos/recorded-discovery.html",
        "browser/formellabor/formula.js", "browser/formellabor/discovery.js",
        "browser/formellabor/calibration.js", "browser/formellabor/firmware.js",
        "browser/formellabor/calibration-report.js",
        "browser/formellabor/models.js", "browser/formellabor/diagnostics.js",
        "docs/generated/autonomous-discovery-walkthrough-exact-v2/representative-search.svg");

    @Test
    void allBrowserTestsAndEveryVisualBaselineExecuteOnThePinnedRuntime(@TempDir Path probeReports) throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        Path target = Path.of(System.getProperty("regelsuche.browser.target"));
        Path reports = target.resolve("reports/browser");
        Files.createDirectories(reports);
        JsonNode policy = new ObjectMapper().readTree(root.resolve(SCREENSHOTS + "/visual-regression-policy.json").toFile());
        String pinned = System.getProperty("regelsuche.browser.image");
        assertNotNull(pinned, "Maven must bind the Playwright image");
        assertEquals(policy.required("environment").required("containerImage").textValue(), pinned,
            "The Maven browser runtime must match the visual policy before starting Docker");
        assertTrue(pinned.matches("mcr\\.microsoft\\.com/playwright/java:v[0-9.]+-noble@sha256:[0-9a-f]{64}"));
        try (var worker = new GenericContainer<>(DockerImageName.parse(pinned))
                .withCommand("sleep", "infinity")
                .withWorkingDirectory("/workspace")
                .withEnv("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")
                .withEnv("REGELSUCHE_VISUAL_REPORT_DIR", "/workspace/results/visual")
                .withCopyFileToContainer(MountableFile.forHostPath(target.resolve("browser-lib")), "/worker/lib")
                .withCopyFileToContainer(MountableFile.forHostPath(target.resolve("test-classes")), "/worker/tests")) {
            for (String path : INPUTS) {
                worker.withCopyFileToContainer(MountableFile.forHostPath(root.resolve(path)), "/workspace/" + path);
            }
            worker.start();
            assertEquals(0, worker.execInContainer("mkdir", "-p", "/workspace/results/visual", "/workspace/build/reports",
                "/workspace/app/build/reports").getExitCode());
            verifyStreamingLogs(worker, probeReports);
            long exitCode = execWithStreamingLogs(worker, reports.resolve("stdout.log"), reports.resolve("stderr.log"),
                "java", "--enable-native-access=ALL-UNNAMED", "-Dregelsuche.runVisualTests=true",
                "-Dregelsuche.repositoryRoot=/workspace", "-cp", "/worker/tests:/worker/lib/*", "org.junit.platform.console.ConsoleLauncher",
                "execute", "--select-package=de.regelsuche.e2e",
                // The Git-fixture tests run on the Maven host, not in the pinned offline image.
                "--exclude-classname=.*\\.DocumentationScreenshotsTest",
                "--fail-if-no-tests", "--disable-ansi-colors",
                "--reports-dir=/workspace/results/junit");
            var archived = worker.execInContainer("tar", "-czf", "/evidence.tgz", "-C", "/workspace", "results", "build/reports", "app/build/reports");
            assertEquals(0, archived.getExitCode(), archived.getStderr());
            worker.copyFileFromContainer("/evidence.tgz", reports.resolve("evidence.tgz").toString());
            if (exitCode != 0) {
                // Failed jobs do not reach the normal evidence upload. Keep the JUnit
                // failure summary visible without dumping the entire browser log.
                try (var lines = Files.lines(reports.resolve("stdout.log"))) {
                    lines.map(String::stripLeading)
                        .filter(line -> line.startsWith("JUnit Jupiter:") || line.startsWith("=> "))
                        .limit(40)
                        .forEach(line -> System.err.println("Browser test " + line.substring(0, Math.min(800, line.length()))));
                } catch (IOException | java.io.UncheckedIOException e) {
                    System.err.println("Cannot read browser failure summary " + e);
                }
            }
            assertEquals(0L, exitCode, () -> "Browser suite failed. Captured output and screenshots: " + reports);
            Path xml = reports.resolve("jupiter.xml");
            worker.copyFileFromContainer("/workspace/results/junit/TEST-junit-jupiter.xml", xml.toString());
            requireCompleteJUnitReport(xml);
            var baselines = policy.required("baselines").properties();
            assertFalse(baselines.isEmpty());
            for (var entry : baselines) {
                String baseline = entry.getKey();
                assertTrue(baseline.matches("[a-z0-9-]+\\.png"));
                String stem = baseline.substring(0, baseline.length() - 4);
                String actual = stem + ".actual.png";
                worker.copyFileFromContainer("/workspace/results/visual/" + actual, reports.resolve(actual).toString());
                assertTrue(Files.size(reports.resolve(actual)) > 0, actual);
                String comparison = stem + ".comparison.json";
                worker.copyFileFromContainer("/workspace/results/visual/" + comparison, reports.resolve(comparison).toString());
                JsonNode receipt = new ObjectMapper().readTree(reports.resolve(comparison).toFile());
                assertEquals("PASSED", receipt.required("status").asText());
                if (receipt.required("changedPixels").asLong() > 0) {
                    String difference = stem + ".diff.png";
                    worker.copyFileFromContainer("/workspace/results/visual/" + difference, reports.resolve(difference).toString());
                }
            }
        }
    }

    /** Write raw Docker exec frames as they arrive, even before the JUnit process exits. */
    private static long execWithStreamingLogs(GenericContainer<?> worker, Path stdout, Path stderr,
            String... command) throws Exception {
        var docker = worker.getDockerClient();
        String id = docker.execCreateCmd(worker.getContainerId())
            .withAttachStdout(true).withAttachStderr(true).withCmd(command).exec().getId();
        try (var out = Files.newOutputStream(stdout);
                var err = Files.newOutputStream(stderr);
                var callback = new ResultCallback.Adapter<Frame>() {
                    @Override
                    public void onNext(Frame frame) {
                        if (frame == null || frame.getPayload() == null) {
                            return;
                        }
                        try {
                            switch (frame.getStreamType()) {
                                case STDOUT -> out.write(frame.getPayload());
                                case STDERR -> err.write(frame.getPayload());
                                default -> throw new IOException("Unexpected Docker exec stream: " + frame.getStreamType());
                            }
                        } catch (IOException failure) {
                            onError(failure);
                        }
                    }
                }) {
            docker.execStartCmd(id).exec(callback).awaitCompletion();
        }
        var result = docker.inspectExecCmd(id).exec();
        assertTrue(Boolean.FALSE.equals(result.isRunning()), "Docker exec must have finished");
        assertNotNull(result.getExitCodeLong(), "Docker exec must report its exit status");
        return result.getExitCodeLong().longValue();
    }

    /** Exercise the real transport with output that has no newline and a deliberately blocked process. */
    private static void verifyStreamingLogs(GenericContainer<?> worker, Path reports) throws Exception {
        Path stdout = reports.resolve("stdout.log");
        Path stderr = reports.resolve("stderr.log");
        String release = "/tmp/regelsuche-browser-stream-probe-release";
        var probe = new FutureTask<Long>(() -> execWithStreamingLogs(worker, stdout, stderr,
            "timeout", "30s", "sh", "-c",
            "printf out; printf err >&2; while [ ! -e \"$1\" ]; do sleep 0.1; done; exit 7",
            "probe", release));
        Thread.ofVirtual().start(probe);
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            while (!probe.isDone() && System.nanoTime() < deadline) {
                if (Files.exists(stdout) && Files.exists(stderr)
                        && Files.size(stdout) >= 3 && Files.size(stderr) >= 3) {
                    break;
                }
                Thread.sleep(50);
            }
            assertEquals("out", Files.readString(stdout));
            assertEquals("err", Files.readString(stderr));
            assertFalse(probe.isDone(), "Both streams must be retained before the process exits");
            assertEquals(0, worker.execInContainer("touch", release).getExitCode());
            assertEquals(7L, probe.get(30, TimeUnit.SECONDS).longValue());
        } finally {
            probe.cancel(true);
        }
    }

    @Test
    void receiptRejectsMissingFormerVisualSelection(@TempDir Path temp) throws Exception {
        Path xml = temp.resolve("junit.xml");
        List<String> cases = List.of(
            "<testcase classname=\"de.regelsuche.e2e.MathRenderingVisualTest\" name=\"demoSummaryMatchesBaseline()\"/>",
            "<testcase classname=\"de.regelsuche.e2e.VisualRegressionContractTest\" name=\"policyMatchesExecutableEnvironmentAndPinnedContainer()\"/>",
            "<testcase classname=\"de.regelsuche.e2e.VisualRegressionContractTest\" name=\"policyBindsEveryCommittedBaselineByLengthAndGitBlobIdentity()\"/>",
            "<testcase classname=\"de.regelsuche.e2e.ProofJobPanelBrowserFlowTest\" name=\"cancelsRunningProofJobAndRetainsTerminalRecord()\"/>");
        writeReceipt(xml, cases);
        requireCompleteJUnitReport(xml);
        for (String missing : cases) {
            writeReceipt(xml, cases.stream().filter(value -> !value.equals(missing)).toList());
            AssertionError failure = assertThrows(AssertionError.class, () -> requireCompleteJUnitReport(xml));
            assertTrue(failure.getMessage().contains("Missing required browser test"));
        }
    }

    private static void writeReceipt(Path xml, List<String> cases) throws IOException {
        Files.writeString(xml, "<testsuite tests=\"" + cases.size()
            + "\" skipped=\"0\" errors=\"0\" failures=\"0\">"
            + String.join("", cases) + "</testsuite>");
    }

    private static void requireCompleteJUnitReport(Path xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Element suite = factory.newDocumentBuilder().parse(xml.toFile()).getDocumentElement();
        assertEquals("testsuite", suite.getTagName());
        assertTrue(Integer.parseInt(suite.getAttribute("tests")) > 0);
        for (String count : List.of("skipped", "errors", "failures")) assertEquals("0", suite.getAttribute(count), count);
        // Preserve the explicit selection of the retired visual container.
        // Every baseline also has its own real screenshot/receipt check above.
        requireCase(suite, "MathRenderingVisualTest", null);
        requireCase(suite, "VisualRegressionContractTest", "policyMatchesExecutableEnvironmentAndPinnedContainer");
        requireCase(suite, "VisualRegressionContractTest", "policyBindsEveryCommittedBaselineByLengthAndGitBlobIdentity");
        requireCase(suite, "ProofJobPanelBrowserFlowTest", "cancelsRunningProofJobAndRetainsTerminalRecord");
    }

    private static void requireCase(Element suite, String simpleClassName, String method) {
        String className = "de.regelsuche.e2e." + simpleClassName;
        var cases = suite.getElementsByTagName("testcase");
        for (int index = 0; index < cases.getLength(); index++) {
            Element testCase = (Element) cases.item(index);
            if (!className.equals(testCase.getAttribute("classname"))) {
                continue;
            }
            String name = testCase.getAttribute("name");
            if (method == null || method.equals(name) || (method + "()").equals(name)) {
                return;
            }
        }
        fail("Missing required browser test: " + className + (method == null ? "" : "#" + method));
    }
}
