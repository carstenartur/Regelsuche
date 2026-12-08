package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.FilePayload;
import de.regelsuche.discovery.domain.*;
import de.regelsuche.discovery.domain.DiscoveryDomain.*;
import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.solver.ir.SolverIr;
import de.regelsuche.solver.ir.SolverIr.*;
import de.regelsuche.web.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DomainExportWorkspaceBrowserTest {
    @TempDir Path temporary;
    private WebWorkbenchServer server;
    private Playwright playwright;
    private Browser browser;
    private Page page;
    private String previous;
    private String firstId, secondId;
    private FilePayload[] files;
    private byte[] evidenceBytes;
    private final List<String> errors = new ArrayList<>();

    @BeforeEach void start() throws Exception {
        previous = System.getProperty("regelsuche.discovery.runs.directory");
        System.setProperty("regelsuche.discovery.runs.directory", temporary.resolve("runs").toString());
        Path source = temporary.resolve("source");
        firstId = export(source, "observed=1,4,9,16;holdout=25,36").manifest().contentHash();
        files = new FilePayload[4]; int index = 0;
        for (String name : List.of("domain.json", "evidence.json", "lifecycle-handoff.json", "export-manifest.json")) {
            byte[] bytes = Files.readAllBytes(source.resolve(name));
            files[index++] = new FilePayload(name, "application/json", bytes);
            if (name.equals("evidence.json")) evidenceBytes = bytes;
        }
        server = new WebWorkbenchServer("127.0.0.1", 0, new InMemoryExpressionGraphStore(),
            new InMemoryRuleInventoryRepository(), new DefaultTransformationExportService(), WebSecurityConfig.none());
        server.start(); playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        page = browser.newPage(new Browser.NewPageOptions().setViewportSize(1300, 900));
        page.onPageError(errors::add);
    }

    @AfterEach void stop() {
        try { assertTrue(errors.isEmpty(), errors.toString()); }
        finally {
            if (browser != null) browser.close(); if (playwright != null) playwright.close();
            if (server != null) server.stop();
            if (previous == null) System.clearProperty("regelsuche.discovery.runs.directory");
            else System.setProperty("regelsuche.discovery.runs.directory", previous);
        }
    }

    @Test void importsReviewsReplaysAndDownloadsTheOriginalSequenceExport() throws Exception {
        page.navigate(url("/discovery-domains.html"));
        assertEquals(1, page.locator("#importDomainExport").count(), "retained export import must be available");
        page.locator("#importDomainExport").setInputFiles(files);
        waitFor(firstId);
        assertEquals(5, page.locator("#retainedDomainExportDetail [data-resource]").count());
        String detail = page.locator("#retainedDomainExportDetail").textContent();
        assertTrue(detail.contains("observedTerms")); assertTrue(detail.contains("holdoutTerms"));
        assertTrue(detail.contains("FINITE_DIFFERENCE_WITNESS")); assertTrue(detail.contains("NOT_EVALUATED"));
        assertTrue(detail.contains("EXTERNAL_NOVELTY")); assertTrue(detail.contains("NOT_PRODUCED"));
        assertTrue(detail.contains("<img src=x onerror=alert(1)> public browser control"));
        assertEquals(0, page.locator("#retainedDomainExportDetail img").count(), "source reference must remain plain text");
        assertTrue(page.url().contains("export=" + firstId.substring(7)));
        page.locator("#replayDomainExport").click();
        page.waitForFunction("document.querySelector('#retainedDomainReplayStatus')?.dataset.status === 'IDENTICAL_CANONICAL_EVIDENCE'");
        var validate = page.locator("#validateDomainExport");
        assertEquals(1, validate.count(), "a retained export must expose the independent finite check");
        validate.click();
        waitForValidation("CONFIRMED_FINITE_DATA");
        assertTrue(page.locator("#retainedDomainValidationStatus").textContent().contains("endlichen Daten"));
        assertEquals("IDENTICAL_CANONICAL_EVIDENCE", page.locator("#retainedDomainReplayStatus").getAttribute("data-status"));
        var receipt = page.locator("#downloadDomainValidationReceipt");
        String receiptPath = receipt.getAttribute("href");
        assertTrue(receiptPath.matches("/api/discovery-domains/exports/" + firstId.substring(7) + "/validate/[0-9a-f]{64}"));
        var downloadedReceipt = page.waitForDownload(receipt::click);
        assertArrayEquals(page.request().get(url(receiptPath)).body(), Files.readAllBytes(downloadedReceipt.path()));
        assertEquals(firstId, page.locator("#retainedDomainExportDetail").getAttribute("data-run-id"));
        var download = page.waitForDownload(() -> page.locator("[data-original-file='evidence.json']").click());
        Path downloaded = temporary.resolve("downloaded-evidence.json"); download.saveAs(downloaded);
        assertArrayEquals(evidenceBytes, Files.readAllBytes(downloaded));
        page.reload(); waitFor(firstId);
        page.setViewportSize(390, 844);
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
        Path screenshot = Path.of("build/reports/domain-export-ui/sequence-narrow.png"); Files.createDirectories(screenshot.getParent());
        page.locator("#retainedDomainExportDetail").scrollIntoViewIfNeeded();
        page.screenshot(new Page.ScreenshotOptions().setPath(screenshot));
    }

    @Test void importsExpressionTargetReplaysAndHidesSequenceOnlyActions() throws Exception {
        var domain = new ExpressionRewriteDiscoveryDomain("x");
        var evidence = new DomainDiscoveryRunner().run("retained-expression", domain,
            DiscoverySeed.create("expression-source", domain.domainId(), "x + 0", "public browser control"),
            new DiscoveryBudget(2, 16, 32, 8, 8, 32)).evidence();
        Path source = temporary.resolve("expression");
        firstId = new DomainDiscoveryExport().write(source, evidence).contentHash();
        int index = 0;
        for (String name : List.of("domain.json", "evidence.json", "lifecycle-handoff.json", "export-manifest.json")) {
            files[index++] = new FilePayload(name, "application/json", Files.readAllBytes(source.resolve(name)));
        }
        page.navigate(url("/discovery-domains.html"));
        page.locator("#importDomainExport").setInputFiles(files);
        waitFor(firstId);
        var assessment = page.locator("#assessDomainExport");
        assertEquals(1, assessment.count());
        assessment.focus();
        page.keyboard().press("Enter");
        page.waitForFunction("document.querySelector('#domainAssessmentStatus')?.dataset.status === 'PROVED_POLYNOMIAL_IDENTITY'");
        var report = page.locator("#domainAssessmentResult");
        assertTrue(report.textContent().contains("POST_FREEZE_REVIEW_REQUIRED"));
        assertTrue(report.textContent().contains("MAX_DEPTH_ZERO"));
        assertTrue(page.locator("#downloadDomainAssessment").isVisible());
        String detail = page.locator("#retainedDomainExportDetail").textContent();
        assertTrue(detail.contains("Formel und Umschreibungsnachweis"), detail);
        assertTrue(detail.contains("expectedTarget"), detail);
        assertTrue(detail.contains("CANONICAL_EQUIVALENCE_TRACE"), detail);
        assertTrue(page.locator("#retainedDomainValidation").isHidden());
        assertTrue(page.locator("#retainedDomainModelProof").isHidden());
        assertTrue(page.locator("#validateDomainExport").isDisabled());
        assertTrue(page.locator("#proveDomainExportModel").isDisabled());
        page.locator("#replayDomainExport").click();
        page.waitForFunction("document.querySelector('#retainedDomainReplayStatus')?.dataset.status === 'IDENTICAL_CANONICAL_EVIDENCE'");
        var download = page.waitForDownload(() -> page.locator("[data-original-file='evidence.json']").click());
        assertArrayEquals(evidence.toCanonicalJson().getBytes(StandardCharsets.UTF_8), Files.readAllBytes(download.path()));
        page.reload(); waitFor(firstId);
        assertTrue(page.locator("#retainedDomainValidation").isHidden());
        page.setViewportSize(390, 844);
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
        Path screenshot = Path.of("build/reports/domain-export-ui/expression-narrow.png");
        Files.createDirectories(screenshot.getParent());
        page.locator("#retainedDomainExportDetail").scrollIntoViewIfNeeded();
        page.screenshot(new Page.ScreenshotOptions().setPath(screenshot));
    }

    @Test void importsLogicalSourceKeepsOriginalBytesAndExplainsUnavailableReplay() throws Exception {
        var domain = new ScopedLogicDiscoveryDomain(proposal -> {
            throw new AssertionError("source display must not call a proof receiver");
        }, 1024);
        var proposition = new Symbol("p");
        var consequence = new Symbol("q");
        var context = Obligation.create("browser-logical-source",
            List.of(new SymbolDeclaration("p", Sort.PROPOSITION), new SymbolDeclaration("q", Sort.PROPOSITION)),
            List.of(Theory.SCOPED_ANALYSIS), List.of(Predicate.holds("given", proposition),
                Predicate.holds("implies", new Call("implies", List.of(proposition, consequence)))), Goal.holds(proposition),
            RequestedEvidence.FORMAL_PROOF, new SourceProvenance("public-control", "browser", SolverIr.sha256("public context")));
        var evidence = new DomainDiscoveryRunner().run("logical-source-browser", domain,
            DiscoverySeed.create("context", domain.domainId(), context.toCanonicalJson(), "public browser control"),
            new DiscoveryBudget(2, 4, 4, 4, 4, 4)).evidence();
        Path source = temporary.resolve("logical");
        firstId = new DomainDiscoveryExport().write(source, evidence).contentHash();
        int index = 0;
        for (String name : List.of("domain.json", "evidence.json", "lifecycle-handoff.json", "export-manifest.json")) {
            files[index++] = new FilePayload(name, "application/json", Files.readAllBytes(source.resolve(name)));
        }
        page.navigate(url("/discovery-domains.html"));
        page.locator("#importDomainExport").setInputFiles(files);
        waitFor(firstId);
        assertTrue(page.locator("#retainedDomainExportDetail").textContent().contains("Logischer Kontext und gespeicherte Belegangaben"));
        assertEquals(5, page.locator("#retainedDomainExportDetail [data-resource]").count());
        assertTrue(page.locator("#replayDomainExport").isDisabled());
        assertTrue(page.locator("#retainedDomainReplayStatus").textContent().contains("Beweisprüfer"));
        for (String panel : List.of("#domainAssessment", "#retainedDomainValidation", "#retainedDomainModelProof")) {
            assertTrue(page.locator(panel).isHidden(), panel);
        }
        assertEquals(List.of(), page.evaluate("""
            () => {
                const original = window.fetch, calls = [];
                window.fetch = (...args) => { calls.push(String(args[0])); return original(...args); };
                for (const id of ['replayDomainExport', 'assessDomainExport', 'validateDomainExport', 'proveDomainExportModel']) {
                    document.getElementById(id).dispatchEvent(new Event('click'));
                }
                window.fetch = original;
                return calls;
            }
            """), "unavailable controls must not start an action even through a dispatched event");
        String rebuildSetting = "regelsuche.lean.rebuild.project";
        String originalSetting = System.setProperty(rebuildSetting, "");
        try {
            String candidateHash = evidence.candidateAttempts().getFirst().candidateHash();
            var check = page.locator("[data-scoped-candidate='" + candidateHash + "']");
            check.focus();
            page.keyboard().press("Enter");
            page.waitForSelector("#retainedDomainExportDetail [data-status='UNSUPPORTED']");
            assertTrue(page.locator("#retainedDomainExportDetail [role='status']").textContent().contains("zwei Lean-Projekte"));
            assertTrue(page.locator("#retainedDomainExportDetail").textContent().contains("Versuche: 4."));
            page.getByText("Gespeicherter Prüfbeleg mit Quellenbindung").click();
            assertTrue(page.locator("#retainedDomainExportDetail").textContent().contains("\"candidateHash\": \"" + candidateHash + "\""));
        } finally {
            if (originalSetting == null) System.clearProperty(rebuildSetting);
            else System.setProperty(rebuildSetting, originalSetting);
        }
        var download = page.waitForDownload(() -> page.locator("[data-original-file='evidence.json']").click());
        assertArrayEquals(evidence.toCanonicalJson().getBytes(StandardCharsets.UTF_8), Files.readAllBytes(download.path()));
        page.reload(); waitFor(firstId);
        assertTrue(page.locator("#replayDomainExport").isDisabled());
        page.waitForSelector("#retainedDomainExportDetail [data-status='UNSUPPORTED']");
        assertTrue(page.locator("[data-scoped-receipt]").isVisible());
        // Exercise rendering of a counterexample receipt separately from this true implication fixture.
        String downloadPath = page.locator("[data-scoped-receipt]").getAttribute("href");
        page.route("**" + downloadPath, route -> {
            var actual = route.fetch();
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            try {
                var body = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(actual.body());
                var model = body.putObject("counterexample");
                model.put("status", "FOUND").put("attempts", 2).put("witness", "p=TRUE, q=FALSE");
                body.putObject("proof").put("status", "NOT_RUN").put("backendConfigured", false);
                route.fulfill(new Route.FulfillOptions().setResponse(actual).setBody(body.toString()));
            } catch (java.io.IOException invalidFixture) { throw new IllegalStateException(invalidFixture); }
        });
        page.reload(); waitFor(firstId);
        page.waitForSelector("#retainedDomainExportDetail [data-status='NOT_RUN']");
        assertTrue(page.locator("#retainedDomainExportDetail").textContent().contains("p=TRUE, q=FALSE"));
        assertTrue(page.locator("#retainedDomainExportDetail").textContent().contains("Gegenbeispiel gefunden."));
        page.unroute("**" + downloadPath);
        page.reload(); waitFor(firstId);
        page.waitForSelector("#retainedDomainExportDetail [data-status='UNSUPPORTED']");
        page.setViewportSize(390, 844);
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
        Path screenshot = Path.of("build/reports/domain-export-ui/logical-narrow.png");
        Files.createDirectories(screenshot.getParent());
        page.locator("#retainedDomainExportDetail").scrollIntoViewIfNeeded();
        page.screenshot(new Page.ScreenshotOptions().setPath(screenshot));
    }

    @Test void lateReplayCannotReplaceTheNewerSelectedExport() throws Exception {
        var repository = new DomainExportWorkspaceRepository(temporary.resolve("runs-domain-exports"));
        repository.retain(export(temporary.resolve("first"), "observed=1,4,9,16;holdout=25,36"));
        secondId = repository.retain(export(temporary.resolve("second"), "observed=1,4,9,16;holdout=26")).runId();
        page.navigate(url("/static/discovery-domains.html#export=" + firstId.substring(7)));
        assertEquals(1, page.locator("#importDomainExport").count(), "retained export selection must be available");
        waitFor(firstId);
        page.evaluate("""
            () => {
                const original = window.fetch;
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (String(args[0]).endsWith('/replay')) {
                        const read = response.text.bind(response);
                        response.text = async () => { const text = await read(); window.oldReplayRead = true; return text; };
                    }
                    return response;
                };
            }
            """);
        var pending = new java.util.concurrent.atomic.AtomicReference<Route>();
        page.route("**/replay", pending::set);
        page.locator("#replayDomainExport").click(); page.waitForCondition(() -> pending.get() != null);
        page.locator("[data-domain-export='" + secondId + "']").click(); waitFor(secondId);
        var response = pending.get().fetch(); assertEquals(200, response.status());
        pending.get().fulfill(new Route.FulfillOptions().setResponse(response));
        page.waitForFunction("window.oldReplayRead === true");
        assertEquals(secondId, page.locator("#retainedDomainExportDetail").getAttribute("data-run-id"));
        assertFalse(page.locator("#retainedDomainReplayStatus").textContent().contains("reproduziert"));
        assertTrue(page.locator("#retainedDomainExportDetail").textContent().contains("REFUTED"));
    }

    @Test void lateFiniteValidationCannotReplaceTheCurrentReceipt() throws Exception {
        var repository = new DomainExportWorkspaceRepository(temporary.resolve("runs-domain-exports"));
        repository.retain(export(temporary.resolve("first"), "observed=1,4,9,16;holdout=25,36"));
        secondId = repository.retain(export(temporary.resolve("second"), "observed=1,4,9,16;holdout=26")).runId();
        page.navigate(url("/static/discovery-domains.html#export=" + firstId.substring(7)));
        waitFor(firstId);
        String oldPath = "/api/discovery-domains/exports/" + firstId.substring(7) + "/validate";
        page.evaluate("""
            path => {
                const original = window.fetch;
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (args[0] === path) {
                        const read = response.text.bind(response);
                        response.text = async () => { const text = await read(); window.oldValidationRead = true; return text; };
                    }
                    return response;
                };
            }
            """, oldPath);
        var pending = new java.util.concurrent.atomic.AtomicReference<Route>();
        page.route("**" + oldPath, pending::set);
        page.locator("#validateDomainExport").click();
        page.waitForCondition(() -> pending.get() != null);
        page.locator("[data-domain-export='" + secondId + "']").click();
        waitFor(secondId);
        assertFalse(page.locator("#downloadDomainValidationReceipt").isVisible());
        page.locator("#validateDomainExport").click();
        waitForValidation("NOT_EVALUATED_NO_SELECTED_CANDIDATE");
        String currentPath = page.locator("#downloadDomainValidationReceipt").getAttribute("href");
        assertTrue(currentPath.matches("/api/discovery-domains/exports/" + secondId.substring(7) + "/validate/[0-9a-f]{64}"));
        var lateResponse = pending.get().fetch();
        assertEquals(200, lateResponse.status());
        assertNotEquals(lateResponse.headers().get("location"), currentPath);
        pending.get().fulfill(new Route.FulfillOptions().setResponse(lateResponse));
        page.waitForFunction("window.oldValidationRead === true");
        assertEquals("NOT_EVALUATED_NO_SELECTED_CANDIDATE", page.locator("#retainedDomainValidationStatus").getAttribute("data-status"));
        assertEquals(currentPath, page.locator("#downloadDomainValidationReceipt").getAttribute("href"));
    }

    @Test void aRefutedSnapshotOffersItsAssessmentWithoutALiteratureSubject() throws Exception {
        var repository = new DomainExportWorkspaceRepository(temporary.resolve("runs-domain-exports"));
        String runId = repository.retain(export(temporary.resolve("refuted"), "observed=1,4,9,16;holdout=26")).runId();
        page.navigate(url("/discovery-domains.html#export=" + runId.substring(7)));
        waitFor(runId);
        page.locator("#assessDomainExport").click();
        page.waitForFunction("document.querySelector('#domainAssessmentStatus').dataset.status === 'NO_SELECTED_CANDIDATE'");
        assertTrue(page.locator("#domainAssessmentResult").textContent().contains("NO_VERIFIED_SUBJECT"));
        assertEquals(0, page.locator("#domainAssessmentResult .candidate-literature").count());
        assertTrue(page.locator("#downloadDomainAssessment").isVisible());
    }

    @ParameterizedTest
    @CsvSource({
        "assessment, /source, seedHash",
        "assessment, /externalNovelty/subject, candidateId",
        "validate, /source, selectedCandidateHash",
        "validate, /source/artifactBytes/0, byteHash"
    })
    void rejectsReceiptsBoundToDifferentSourceMaterial(String action, String objectPath, String field) {
        page.navigate(url("/discovery-domains.html"));
        page.locator("#importDomainExport").setInputFiles(files);
        waitFor(firstId);
        boolean assessing = action.equals("assessment");
        String button = assessing ? "assessDomainExport" : "validateDomainExport";
        String status = assessing ? "domainAssessmentStatus" : "retainedDomainValidationStatus";
        String link = assessing ? "downloadDomainAssessment" : "downloadDomainValidationReceipt";
        // Keep POST and historical GET consistent so that agreement between responses alone cannot pass.
        page.route(Pattern.compile(".*/" + action + "(/[0-9a-f]{64})?$"), route -> {
            var actual = route.fetch();
            try {
                var receipt = new JsonMapper().readTree(actual.body());
                var source = (ObjectNode) receipt.at(objectPath);
                source.put(field, "sha256:" + "f".repeat(64));
                route.fulfill(new Route.FulfillOptions().setResponse(actual).setBody(receipt.toString()));
            } catch (java.io.IOException invalidFixture) { throw new IllegalStateException(invalidFixture); }
        });
        page.locator("#" + button).click();
        page.waitForFunction("id => !document.getElementById(id).disabled", button);
        assertTrue(page.locator("#" + status).textContent().startsWith("Prüfung fehlgeschlagen:"));
        assertNull(page.locator("#" + status).getAttribute("data-status"));
        assertNull(page.locator("#" + link).getAttribute("href"));
    }

    @Test void rejectsAForeignReceiptLinkEvenWithAValidReceiptBody() throws Exception {
        var repository = new DomainExportWorkspaceRepository(temporary.resolve("runs-domain-exports"));
        repository.retain(export(temporary.resolve("first"), "observed=1,4,9,16;holdout=25,36"));
        page.navigate(url("/static/discovery-domains.html#export=" + firstId.substring(7)));
        waitFor(firstId);
        page.route("**/validate", route -> {
            var response = route.fetch();
            var headers = new HashMap<>(response.headers());
            headers.put("location", "https://example.invalid/foreign-receipt");
            route.fulfill(new Route.FulfillOptions().setResponse(response).setHeaders(headers));
        });
        page.locator("#validateDomainExport").click();
        page.waitForFunction("document.querySelector('#retainedDomainValidationStatus')?.textContent.startsWith('Prüfung fehlgeschlagen:')");
        assertFalse(page.locator("#downloadDomainValidationReceipt").isVisible());
        assertNull(page.locator("#downloadDomainValidationReceipt").getAttribute("href"));
    }

    private DomainDiscoveryExportVerifier.VerifiedDomainExport export(Path path, String payload) {
        var domain = new FiniteDifferenceSequenceDomain();
        var evidence = new DomainDiscoveryRunner().run("sequence-browser-control", domain,
            DiscoverySeed.create("source", domain.domainId(), payload, "<img src=x onerror=alert(1)> public browser control"),
            new DiscoveryBudget(4, 16, 32, 8, 8, 32)).evidence();
        new DomainDiscoveryExport().write(path, evidence);
        return new DomainDiscoveryExportVerifier().requireVerified(path);
    }
    private void waitFor(String runId) { page.waitForFunction("id => document.querySelector('#retainedDomainExportDetail')?.dataset.runId === id", runId); }
    private void waitForValidation(String status) {
        page.waitForFunction("status => document.querySelector('#retainedDomainValidationStatus')?.dataset.status === status", status);
    }
    private String url(String path) { return "http://127.0.0.1:" + server.boundPort() + path; }
}
