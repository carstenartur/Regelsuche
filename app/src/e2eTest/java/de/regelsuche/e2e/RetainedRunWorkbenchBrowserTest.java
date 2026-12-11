package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.*;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import de.regelsuche.discovery.representation.*;
import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.web.WebSecurityConfig;
import de.regelsuche.web.WebWorkbenchServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Real immutable HTTP repository and browser; no current global search data. */
class RetainedRunWorkbenchBrowserTest {
    @TempDir Path temporary;
    private WebWorkbenchServer server;
    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;
    private static final String TEST_REVISION = "0123456789abcdef0123456789abcdef01234567";
    private String previousDirectory;
    private final List<String> errors = new ArrayList<>();
    private RepresentationDiscoveryRunWorkspace first;
    private RepresentationDiscoveryRunWorkspace second;

    @BeforeEach void start() throws Exception {
        previousDirectory = System.getProperty("regelsuche.discovery.runs.directory");
        System.setProperty("regelsuche.discovery.runs.directory", temporary.resolve("runs").toString());
        server = new WebWorkbenchServer("127.0.0.1", 0, new InMemoryExpressionGraphStore(),
            new InMemoryRuleInventoryRepository(), new DefaultTransformationExportService(), WebSecurityConfig.none());
        server.start();
        first = RepresentationDiscoveryRunWorkspace.create(
            RepresentationDiscoveryRunInput.expression("sin(x)^2 + cos(x)^2", List.of("x is real")),
            plan(42), RepresentationDiscoveryRunOutcome.created(), RepresentationDiscoveryRunWorkspace.notProducedArtifacts(), revisions());
        second = RepresentationDiscoveryRunWorkspace.duplicateWithOnePlanChange(first, plan(Long.MAX_VALUE), revisions());
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1360, 1000));
        page = context.newPage();
        page.onPageError(errors::add);
    }

    @AfterEach void stop() {
        try { assertTrue(errors.isEmpty(), errors.toString()); }
        finally {
            if (context != null) context.close();
            if (browser != null) browser.close();
            if (playwright != null) playwright.close();
            if (server != null) server.stop();
            if (previousDirectory == null) System.clearProperty("regelsuche.discovery.runs.directory");
            else System.setProperty("regelsuche.discovery.runs.directory", previousDirectory);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/static/index.html"})
    void retainsImportsDeepLinksSelectionsAndOriginalBytes(String entryPoint) throws Exception {
        List<String> consoleErrors = new ArrayList<>();
        page.onConsoleMessage(message -> {
            if (message.type().equals("error") && !message.text().contains("favicon.ico")) {
                consoleErrors.add(message.text());
            }
        });
        page.navigate(url(entryPoint));
        page.locator("[data-tab='runs']").click();
        page.locator("#importRetainedRun").setInputFiles(new FilePayload("run.json", "application/json", first.toCanonicalJson().getBytes(StandardCharsets.UTF_8)));
        ready(first);
        assertEquals("runDetailTitle", page.evaluate("document.activeElement.id"));
        assertTrue(page.locator("#retainedRunDetail").textContent().contains("Noch nicht deklariert"));
        assertTrue(page.locator("[data-tab='graph']").isDisabled());
        page.locator("[data-artifact-role='PATH_REPLAY'] button").click();
        assertTrue(page.url().contains("artifact=PATH_REPLAY"));
        page.reload();
        ready(first);
        assertEquals("true", page.locator("[data-artifact-role='PATH_REPLAY']").getAttribute("aria-current"));
        assertTrue(page.locator("[data-artifact-role='PATH_REPLAY']").textContent().contains("NOT_PRODUCED_FOR_THIS_RUN"));
        var download = page.waitForDownload(() -> page.locator("#downloadRetainedRun").click());
        Path saved = temporary.resolve("download.json"); download.saveAs(saved);
        assertEquals(first.toCanonicalJson(), Files.readString(saved));
        page.locator("#leaveRetainedRun").click();
        assertFalse(page.locator("[data-tab='graph']").isDisabled());
        assertEquals(0, page.locator("body.retained-run").count());
        assertTrue(consoleErrors.isEmpty(), consoleErrors.toString());
    }

    @Test void keyboardOpeningHistoryEntersTheManifestAndLeavingReturnsToTheWorkbench() throws Exception {
        retain(first);
        page.navigate(url("/static/index.html"));
        page.locator("[data-tab='runs']").click();
        page.locator("[data-run-digest='" + digest(first) + "']").press("Enter");
        ready(first);
        assertTrue((Boolean) page.locator("#runDetailTitle").evaluate("heading => heading === document.activeElement"));
        page.keyboard().press("Tab");
        assertEquals("downloadRetainedRun", page.evaluate("document.activeElement.id"));
        page.locator("#leaveRetainedRun").press("Enter");
        var workbench = page.locator("[data-tab='workbench']");
        assertEquals("true", workbench.getAttribute("aria-selected"));
        assertTrue((Boolean) workbench.evaluate("tab => tab === document.activeElement"));
    }

    @Test void realRetentionFailureIsVisibleAfterReloadWithoutAPublishedWorkspace() throws Exception {
        Files.writeString(temporary.resolve("runs-dossiers"), "deliberately unavailable test repository");
        page.navigate(url("/static/index.html"));
        page.locator("[data-tab='runs']").click();
        page.locator("#startNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='FAILED']");
        assertTrue(page.locator("#nativeSearchStatus").textContent().contains("FileAlreadyExistsException"));
        page.reload();
        page.waitForSelector("#nativeSearchStatus[data-state='FAILED']");
        assertTrue(page.locator("#openNativeResult").isHidden());
    }

    @Test void canStopAPausedNativeOperationAndReopenItsTerminalReceipt() {
        page.navigate(url("/static/index.html"));
        page.locator("[data-tab='runs']").click();
        page.locator("#nativeStartPaused").check();
        page.locator("#startNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='PAUSED']");
        String operationUrl = page.url();
        page.locator("#stopNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='CANCELLED']");
        assertTrue(page.locator("#nativeSearchStatus").textContent().contains("OPERATOR_STOP"));
        page.navigate(operationUrl);
        page.waitForSelector("#nativeSearchStatus[data-state='CANCELLED']");
        assertTrue(page.locator("#openNativeResult").isHidden());
    }

    @Test void delayedNativeHistoryFailureCannotOverwriteNewlyAdmittedOperation() {
        page.navigate(url("/#runs"));
        page.locator("[data-tab='runs']").click();
        page.evaluate("""
            () => {
                const original = window.fetch.bind(window);
                window.fetch = (...args) => {
                    if (new URL(args[0], location.href).pathname === '/api/discovery-runs/operations'
                            && (!args[1]?.method || args[1].method === 'GET')) {
                        return new Promise((resolve, reject) => {
                            window.rejectNativeHistory = () => reject(new Error('delayed history failure'));
                        });
                    }
                    return original(...args);
                };
            }
            """);
        page.locator("#nativeSearchHistory summary").click();
        page.waitForFunction("typeof window.rejectNativeHistory === 'function'");
        page.locator("#nativeStartPaused").check();
        page.locator("#startNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='PAUSED']");
        String admitted = page.locator("#nativeSearchStatus").textContent();
        String operationId = (String) page.evaluate("new URL(location.href).searchParams.get('operation')");
        assertEquals(operationId, page.locator("#nativeOperationHistory").inputValue());
        page.evaluate("window.rejectNativeHistory()");
        page.waitForFunction("document.querySelector('#nativeOperationHistoryStatus').textContent.includes('delayed history failure')");
        assertEquals(admitted, page.locator("#nativeSearchStatus").textContent());
        assertEquals("PAUSED", page.locator("#nativeSearchStatus").getAttribute("data-state"));
        assertEquals(operationId, page.locator("#nativeOperationHistory").inputValue());
        assertFalse(page.locator("#stopNativeSearch").isDisabled());
        page.locator("#stopNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='CANCELLED']");
    }

    @Test void admittedNativePremisesRemainBoundAcrossControlReloadAndRunOpening() {
        page.setViewportSize(390, 844);
        page.navigate(url("/#runs"));
        page.locator("[data-tab='runs']").click();
        page.getByLabel("Anfangsprämissen (optional)").fill("x≠0\nx != 0\n0.0 != (x)\nnot(x=0)");
        page.locator("#nativeStartPaused").check();
        page.locator("#startNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='PAUSED']");
        String expected = "Gebundene Anfangsprämissen: x != 0";
        assertEquals(expected, page.locator("#nativeSearchPremises").textContent());
        String operationUrl = page.url();
        page.reload();
        page.waitForSelector("#nativeSearchStatus[data-state='PAUSED']");
        assertEquals(expected, page.locator("#nativeSearchPremises").textContent());
        page.locator("#nativeSearchAssumptions").fill("x = 0");
        page.locator("#pauseNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='COMPLETED']");
        assertEquals(expected, page.locator("#nativeSearchPremises").textContent());
        page.locator("#openNativeResult").click();
        page.waitForSelector("#candidateDossierDetail");
        assertTrue(page.locator("#retainedRunDetail").textContent().contains("x != 0"));
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
        page.navigate(operationUrl);
        page.waitForSelector("#nativeSearchStatus[data-state='COMPLETED']");
        assertEquals(expected, page.locator("#nativeSearchPremises").textContent());
    }

    @ParameterizedTest
    @CsvSource({"poll,assumptions", "control,assumptions", "poll,source", "poll,profile",
        "control,budget", "control,revision", "start,source", "start,profile",
        "start,assumptions", "start,missingAssumptions", "start,emptyAssumptions", "start,extraAssumptions",
        "poll,completedMissingResult", "poll,completedMalformedResult", "poll,liveWithResult", "poll,failedWithResult",
        "start,progressMissing", "poll,progressNegativeVisited", "control,progressOverBudget",
        "poll,progressFractionalQueued", "poll,progressStringGenerated", "start,progressUnsafeEvents",
        "poll,progressMissingEvents", "poll,progressArrayPruned", "poll,progressNegativePrune",
        "control,progressMalformedMinimum", "poll,progressCorruptCompleted"})
    void changedNativeReceiptCannotReplaceAdmittedContext(String mode, String field) {
        page.navigate(url("/#runs"));
        page.locator("[data-tab='runs']").click();
        page.locator("#nativeSearchSource").fill("x + 0");
        page.locator("#nativeSearchAssumptions").fill("x != 0");
        page.locator("#nativeStartPaused").check();
        if (!"start".equals(mode)) {
            page.locator("#startNativeSearch").click();
            page.waitForSelector("#nativeSearchStatus[data-state='PAUSED']");
            assertEquals("Gebundene Anfangsprämissen: x != 0", page.locator("#nativeSearchPremises").textContent());
        }

        // Corrupt only the selected real HTTP response at the browser boundary.
        // The persisted backend record remains unchanged.
        page.evaluate("""
            ([mode, field]) => {
                const original = window.fetch.bind(window);
                const id = new URL(location.href).searchParams.get('operation');
                const target = '/api/discovery-runs/operations'
                    + (mode === 'start' ? '' : '/' + id + (mode === 'control' ? '/resume' : ''));
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (new URL(args[0], location.href).pathname !== target || !response.ok) return response;
                    const receipt = await response.json();
                    const op = receipt.operation;
                    switch (field) {
                        case 'assumptions': op.assumptions = ['x = 0']; break;
                        case 'missingAssumptions': delete op.assumptions; break;
                        case 'emptyAssumptions': op.assumptions = []; break;
                        case 'extraAssumptions': op.assumptions.push('z > 0'); break;
                        case 'source': op.source = 'y + 0'; break;
                        case 'profile': op.profile = 'extended'; break;
                        case 'budget': op.budget.maxVisitedExpressions = 32; break;
                        case 'revision': op.repositoryRevision = (op.repositoryRevision.startsWith('a') ? 'b' : 'a').repeat(40); break;
                        case 'completedMissingResult': op.status = 'COMPLETED'; op.workspaceRunId = null; break;
                        case 'completedMalformedResult': op.status = 'COMPLETED'; op.workspaceRunId = 'invalid'; break;
                        case 'liveWithResult': op.workspaceRunId = 'sha256:' + 'b'.repeat(64); break;
                        case 'failedWithResult': op.status = 'FAILED'; op.workspaceRunId = 'sha256:' + 'b'.repeat(64); break;
                        case 'progressMissing': delete op.progress; break;
                        case 'progressNegativeVisited': op.progress.visited = -1; break;
                        case 'progressOverBudget': op.progress.visited = op.budget.maxVisitedExpressions + 1; break;
                        case 'progressFractionalQueued': op.progress.queued = 0.5; break;
                        case 'progressStringGenerated': op.progress.generated = '0'; break;
                        case 'progressUnsafeEvents': op.progress.events = Number.MAX_SAFE_INTEGER + 1; break;
                        case 'progressMissingEvents': delete op.progress.events; break;
                        case 'progressArrayPruned': op.progress.pruned = []; break;
                        case 'progressNegativePrune': op.progress.pruned = {DEPTH_LIMIT: -1}; break;
                        case 'progressMalformedMinimum': op.progress.fewestAstNodes = {value: -1, expression: 'x', stateCanonicalHash: 'x'}; break;
                        case 'progressCorruptCompleted':
                            op.status = 'COMPLETED';
                            op.workspaceRunId = 'sha256:' + 'b'.repeat(64);
                            op.progress.visited = op.budget.maxVisitedExpressions + 1;
                            break;
                        default: throw new Error('unexpected regression case');
                    }
                    return new Response(JSON.stringify(receipt), {
                        status: response.status, headers: {'Content-Type': 'application/json'}
                    });
                };
            }
            """, List.of(mode, field));
        if ("start".equals(mode)) page.locator("#startNativeSearch").click();
        if ("control".equals(mode)) page.locator("#pauseNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='ERROR']");
        String expected = field.startsWith("progress") ? "Ungültige Fortschrittsdaten des Suchauftrags"
            : "start".equals(mode) ? "Suchauftrag entspricht nicht der Eingabe"
            : field.endsWith("Result") ? "Ungültige Ergebnisbindung des Suchauftrags"
            : "assumptions".equals(field) ? "Annahmenkontext hat sich geändert" : "Ausführungsparameter haben sich geändert";
        assertTrue(page.locator("#nativeSearchStatus").textContent().contains(expected));
        assertEquals("", page.locator("#nativeSearchPremises").textContent());
        assertEquals("", page.locator("#nativeSearchProgress").textContent());
        assertEquals("", page.locator("#nativeSearchMinima").textContent());
        assertTrue(page.locator("#openNativeResult").isHidden());
        assertTrue(page.locator("#pauseNativeSearch").isDisabled());
        assertTrue(page.locator("#stopNativeSearch").isDisabled());
    }

    @Test void startsAndReopensAnActualRetainedNativeSearchAtNarrowWidth() throws Exception {
        page.setViewportSize(390, 844);
        page.navigate("http://127.0.0.1:" + server.boundPort() + "/#runs");
        page.locator("[data-tab='runs']").click();
        assertEquals(1,page.locator("#nativeSearchSource").count());
        page.locator("#nativeSearchSource").fill("x + 0");
        page.locator("#nativeStartPaused").check();
        page.locator("#startNativeSearch").focus();
        page.keyboard().press("Enter");
        page.waitForSelector("#nativeSearchStatus[data-state='PAUSED']");
        page.locator("#pauseNativeSearch").click();
        page.waitForFunction("document.querySelector('#nativeSearchStatus')?.dataset.state === 'COMPLETED'");
        assertTrue(page.locator("#nativeSearchProgress").textContent().contains("Besucht"));
        page.locator("#openNativeResult").press("Enter");
        page.waitForFunction("location.hash.includes('run=') && document.querySelector('#candidateDossierDetail') !== null");
        assertTrue((Boolean) page.locator("#runDetailTitle").evaluate("heading => heading === document.activeElement"));
        var candidate = page.locator("#candidateDossierDetail").getAttribute("data-candidate-id");
        page.locator("[data-review-role='RULE_RADAR']").focus();
        page.keyboard().press("Enter");
        page.waitForFunction("document.querySelector('#candidateOccurrenceReview')?.textContent.includes('REPRODUCED_EXACT_OCCURRENCE')");
        var review = page.locator("#candidateOccurrenceReview");
        review.getByText("Zusätzlichen Annahmekontext untersuchen").click();
        review.getByLabel("Zu prüfende Voraussetzung").fill("x != 0");
        for (var input : java.util.Map.of("UNKNOWN", "", "TRUE", "x != 0", "FALSE", "x = 0", "CONFLICT", "x != 0\nx = 0").entrySet()) {
            review.getByLabel("Prämissen").fill(input.getValue());
            review.getByText("Voraussetzung prüfen", new com.microsoft.playwright.Locator.GetByTextOptions().setExact(true)).click();
            page.waitForSelector("[data-review-guard='" + input.getKey() + "']");
            var originalPremises = review.locator("[data-review-premises='run']");
            var supplementalPremises = review.locator("[data-review-premises='supplemental']");
            assertTrue(originalPremises.isVisible());
            assertTrue(supplementalPremises.isVisible());
            assertEquals(input.getValue().isEmpty() ? List.of() : List.of(input.getValue().split("\\n")),
                supplementalPremises.locator("li").allTextContents());
            if (input.getValue().isEmpty()) {
                assertTrue(supplementalPremises.textContent().contains("Keine Prämissen"));
            }
        }
        verifiesCandidateReviewRepositoryFailureAndRecovery(review);
        page.locator("#workbenchToolGroups summary").click();
        page.locator("#workbenchToolChoice").selectOption("review/PROOF_OBLIGATIONS");
        page.waitForFunction("document.querySelector('#candidateOccurrenceReview')?.textContent.includes('Gleichheitsprüfung · CONFIRMED')");
        var receipt = review.locator("a[href*='/candidate-evidence/']");
        try (var client = HttpClient.newHttpClient()) {
            var reopened = client.send(HttpRequest.newBuilder(URI.create(url(receipt.getAttribute("href")))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(200, reopened.statusCode(), reopened.body());
            assertEquals(review.locator("pre").textContent(), reopened.body());
        }
        Path captures = Path.of("build/reports/retained-run-ui");
        Files.createDirectories(captures);
        review.screenshot(new com.microsoft.playwright.Locator.ScreenshotOptions().setPath(captures.resolve("bound-proof-narrow.png")));
        assertEquals(candidate,page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        String exactUrl = page.url();
        page.reload();
        page.waitForSelector("#candidateOccurrenceReview [data-review-role='PROOF_OBLIGATIONS'][aria-pressed='true']");
        assertEquals(exactUrl,page.url());
        review.locator("[data-verification-status='CONFIRMED']").waitFor();
        // The contextual menu returns to the dossier without dropping the bound occurrence.
        page.locator("#workbenchToolGroups summary").click();
        page.locator("#workbenchToolChoice").selectOption("review/CANDIDATE_DOSSIERS");
        String dossierUrl = exactUrl.replace("artifact=PROOF_OBLIGATIONS", "artifact=CANDIDATE_DOSSIERS");
        assertEquals(dossierUrl, page.url());
        assertEquals(candidate, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        assertEquals(0, review.locator("pre, [role=status]").count());
        assertTrue((Boolean) review.locator("[data-review-role='CANDIDATE_DOSSIERS']").evaluate("e => e === document.activeElement"));
        page.reload();
        review.locator("[data-review-role='CANDIDATE_DOSSIERS'][aria-pressed='true']").waitFor();
        assertEquals(dossierUrl, page.url());
        assertEquals(0, review.locator("pre, [role=status]").count());
        review.locator("[data-review-role='PROOF_OBLIGATIONS']").focus();
        page.keyboard().press("Enter");
        review.locator("[data-verification-status='CONFIRMED']").waitFor();
        assertEquals(exactUrl, page.url());
        assertEquals(candidate, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"),
            () -> String.valueOf(page.evaluate("[document.documentElement.scrollWidth, innerWidth, ...Array.from(document.querySelectorAll('body *')).filter(e => e.getBoundingClientRect().right > innerWidth + 1 || e.scrollWidth > e.clientWidth + 1 && getComputedStyle(e).overflowX === 'visible').slice(0,24).map(e => [e.tagName,e.id,e.className,Math.round(e.getBoundingClientRect().right),e.scrollWidth,e.clientWidth])]")));
    }

    private void verifiesCandidateReviewRepositoryFailureAndRecovery(com.microsoft.playwright.Locator review) throws Exception {
        String runId = page.locator("#retainedRunId").textContent();
        Path blocker = temporary.resolve("runs-candidate-reviews").resolve(runId.substring(7)).resolve("invalid-entry");
        String earlier = review.locator("pre").textContent();
        String earlierHref = review.locator("a[href*='/candidate-evidence/']").getAttribute("href");
        var action = review.getByText("Voraussetzung prüfen", new com.microsoft.playwright.Locator.GetByTextOptions().setExact(true));
        // A guard outside the selected source must fail before reaching the receipt store.
        review.getByLabel("Zu prüfende Voraussetzung").fill("y != 0");
        review.getByLabel("Prämissen").fill("y != 0");
        var invalid = page.waitForResponse(response -> response.url().endsWith("/candidate-evidence")
            && response.request().method().equals("POST"), () -> action.click());
        assertEquals(400, invalid.status(), invalid::text);
        var invalidError = new com.fasterxml.jackson.databind.json.JsonMapper().readTree(invalid.text());
        assertEquals("INVALID_REVIEW", invalidError.path("code").asText());
        assertEquals("review guard refers to a symbol outside the selected source", invalidError.path("message").asText());
        page.waitForFunction("document.querySelector('#candidateOccurrenceReview [role=status]')?.textContent.includes('HTTP 400 · INVALID_REVIEW')");
        assertEquals(0, review.locator("pre, [data-review-guard], a[href*='/candidate-evidence/']").count());

        // Use an admitted but previously unretained guard, so retention must inspect the repository.
        review.getByLabel("Zu prüfende Voraussetzung").fill("x != 1");
        review.getByLabel("Prämissen").fill("x != 1");
        Files.writeString(blocker, "deliberately invalid repository entry");
        try {
            var failed = page.waitForResponse(response -> response.url().endsWith("/candidate-evidence")
                && response.request().method().equals("POST"), () -> action.click());
            assertEquals(500, failed.status(), failed::text);
            var error = new com.fasterxml.jackson.databind.json.JsonMapper().readTree(failed.text());
            assertEquals("RUN_REPOSITORY_FAILURE", error.path("code").asText());
            page.waitForFunction("document.querySelector('#candidateOccurrenceReview [role=status]')?.textContent.includes('HTTP 500 · RUN_REPOSITORY_FAILURE')");
            assertEquals(0, review.locator("pre, [data-review-guard], a[href*='/candidate-evidence/']").count());
        } finally {
            Files.deleteIfExists(blocker);
        }
        action.click();
        review.locator("[data-review-guard='TRUE']").waitFor();
        assertEquals("x != 1", review.locator("[data-review-premises='supplemental'] li").textContent());
        try (var client = HttpClient.newHttpClient()) {
            var reopened = client.send(HttpRequest.newBuilder(URI.create(url(earlierHref))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(200, reopened.statusCode(), reopened.body());
            assertEquals(earlier, reopened.body());
        }
    }

    @Test void reviewsTheFullExtendedGraphBudgetOnANarrowScreen() throws Exception {
        page.setViewportSize(390, 844);
        page.navigate(url("/#runs"));
        page.locator("[data-tab='runs']").click();
        page.locator("#nativeSearchSource").fill("(x+0)*(x+0)");
        page.locator("#nativeSearchProfile").selectOption("extended");
        page.locator("#startNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='COMPLETED']");
        assertTrue(page.locator("#nativeSearchProgress").textContent().contains("Besucht 32 von 32"));
        assertTrue(page.locator("#nativeSearchStatus").textContent().contains("VISITED_STATE_BUDGET"));
        page.locator("#openNativeResult").click();
        page.waitForSelector("#candidateDossierDetail");
        page.locator("[data-review-role='SEARCH_GRAPH']").click();
        var graph = page.locator("#candidateGraphEvidence");
        assertTrue(graph.isVisible());
        var id = page.locator("#candidateDossierDetail").getAttribute("data-candidate-id");
        page.locator("#nativeGraphReplay").focus();
        page.keyboard().press("Enter");
        page.waitForSelector("#nativeReplaySelection");
        assertEquals(id, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        String replayUrl = page.url();
        String generation = page.locator("#nativeReplaySelection").getAttribute("data-generation-sequence");
        page.locator("[data-review-role='CANDIDATE_DOSSIERS']").focus();
        page.keyboard().press("Enter");
        assertEquals(replayUrl.replace("artifact=PATH_REPLAY", "artifact=CANDIDATE_DOSSIERS"), page.url());
        assertEquals(generation, page.locator("#nativeReplaySelection").getAttribute("data-generation-sequence"));
        assertEquals(id, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        page.locator("[data-review-role='PATH_REPLAY']").focus();
        page.keyboard().press("Enter");
        assertEquals(replayUrl, page.url());
        assertEquals(generation, page.locator("#nativeReplaySelection").getAttribute("data-generation-sequence"));
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
    }

    @Test void reviewsALongNativeFormulaAndItsBoundedFrontierOnANarrowScreen() throws Exception {
        String symbol = "surfaceTemperatureCoefficientOfTheReferenceSample";
        String source = "(" + symbol + " + 0) * (" + symbol + " + 0)";
        page.setViewportSize(390, 844);
        page.navigate(url("/#tab=runs"));
        page.locator("#nativeSearchSource").fill(source);
        page.locator("#nativeSearchProfile").selectOption("extended");
        var admission = page.waitForResponse(response -> response.url().endsWith("/api/discovery-runs/operations")
            && response.request().method().equals("POST"), () -> page.locator("#startNativeSearch").click());
        assertEquals(202, admission.status(), admission::text);
        var status = page.locator("#nativeSearchStatus[data-state='COMPLETED'], #nativeSearchStatus[data-state='FAILED']");
        status.waitFor();
        assertEquals("COMPLETED", status.getAttribute("data-state"), status::innerText);
        assertTrue(page.locator("#nativeSearchProgress").textContent().contains("Besucht 32 von 32"));
        page.locator("#openNativeResult").click();
        page.locator("[data-review-role='RULE_RADAR']").click();
        var result = page.locator("#candidateOccurrenceReviewResult[aria-busy='false']");
        var comparison = new com.fasterxml.jackson.databind.json.JsonMapper()
            .readTree(result.locator("pre").textContent()).required("candidateComparison");
        assertEquals(source, comparison.at("/source/expression").asText());
        var details = result.locator("details").first();
        details.locator("summary").first().focus();
        page.keyboard().press("Enter");
        var table = details.getByRole(AriaRole.TABLE, new Locator.GetByRoleOptions().setName("Rohe Beschreibungsmaße"));
        var variables = table.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("Variablen"));
        assertTrue(variables.innerText().contains(symbol));
        var stored = comparison.at("/source/oneStepSuccessors");
        assertTrue(stored.size() > 0);
        var successors = details.getByRole(AriaRole.LIST, new Locator.GetByRoleOptions().setName("Folgeschritte der Quelle"));
        assertEquals(stored.size(), successors.getByRole(AriaRole.LISTITEM).count());
        assertEquals(stored.get(0).required("target").asText(), successors.locator("li > code").first().innerText());
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
    }

    @Test void keepsAnUnsupportedPolynomialProofOpenAndBoundToTheSelectedCandidate() throws Exception {
        page.navigate(url("/#runs"));
        page.locator("[data-tab='runs']").click();
        page.locator("#nativeSearchSource").fill("sin(x) + 0");
        page.locator("#startNativeSearch").click();
        page.waitForSelector("#nativeSearchStatus[data-state='COMPLETED']");
        page.locator("#openNativeResult").click();
        page.waitForSelector("#candidateDossierDetail");
        String candidate = page.locator("#candidateDossierDetail").getAttribute("data-candidate-id");
        page.locator("[data-review-role='PROOF_OBLIGATIONS']").focus();
        page.keyboard().press("Enter");
        var review = page.locator("#candidateOccurrenceReview");
        review.locator("[data-verification-status='OUTSIDE_BOUNDED_POLYNOMIAL_FRAGMENT']").waitFor();
        assertTrue(review.textContent().contains("Gleichheitsverpflichtung bleibt offen"));
        assertEquals(candidate, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        var receiptLink = review.locator("a[href*='/candidate-evidence/']");
        try (var client = HttpClient.newHttpClient()) {
            var response = client.send(HttpRequest.newBuilder(URI.create(url(receiptLink.getAttribute("href")))).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), response.body());
            var receipt = new com.fasterxml.jackson.databind.json.JsonMapper().readTree(response.body());
            assertEquals(candidate, receipt.path("candidateId").asText());
            assertTrue(receipt.path("obligation").isObject());
            assertFalse(receipt.has("verification"));
            assertFalse(receipt.has("solverResult"));
        }
        String boundUrl = page.url();
        page.reload();
        review.locator("[data-verification-status='OUTSIDE_BOUNDED_POLYNOMIAL_FRAGMENT']").waitFor();
        assertEquals(boundUrl, page.url());
        assertEquals(candidate, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void keyboardComparisonClosesAndReturnsFocusEvenOnHttpFailure(boolean failed) throws Exception {
        retain(first);
        retain(second);
        if (failed) {
            page.route(url("/api/discovery-runs/" + digest(second)), route -> route.fulfill(
                new com.microsoft.playwright.Route.FulfillOptions().setStatus(404).setContentType("application/json")
                    .setBody("{\"code\":\"RUN_NOT_FOUND\",\"message\":\"Comparison unavailable\"}")));
        }
        page.navigate(url("/static/index.html"));
        page.locator("[data-tab='runs']").click();
        page.locator("#retainedRunInput").fill(first.runId());
        page.locator("#retainedRunInput").press("Enter");
        ready(first);
        assertEquals("runDetailTitle", page.evaluate("document.activeElement.id"));

        var trigger = page.locator("[data-compare-digest='" + digest(second) + "']");
        trigger.press("Enter");
        page.waitForFunction("text => document.querySelector('#runComparisonDetail').textContent.includes(text)",
            failed ? "RUN_NOT_FOUND" : "9223372036854775807");
        assertEquals("runComparisonTitle", page.evaluate("document.activeElement.id"));
        page.keyboard().press("Tab");
        assertEquals("closeRunComparison", page.evaluate("document.activeElement.id"));
        page.keyboard().press("Enter");
        assertTrue(page.locator("#retainedRunComparison").isHidden());
        assertTrue((Boolean) trigger.evaluate("button => button === document.activeElement"));
        assertEquals(first.runId(), page.locator("#retainedRunId").textContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"success", "failed", "closed"})
    void keyboardDuplicationKeepsComparisonAndNewManifestReachable(String outcome) throws Exception {
        retain(first);
        page.setViewportSize(390, 844);
        page.navigate(url("/static/index.html#run=" + digest(first)));
        ready(first);
        var pending = holdParentComparison();
        page.locator("#duplicateRunSeed").fill(Long.toString(Long.MAX_VALUE));
        page.locator("#duplicateRetainedRun button").press("Enter");
        ready(second);
        page.waitForCondition(() -> pending.get() != null);
        assertEquals("runComparisonTitle", page.evaluate("document.activeElement.id"));
        page.keyboard().press("Tab");
        assertEquals("closeRunComparison", page.evaluate("document.activeElement.id"));
        if (outcome.equals("closed")) page.keyboard().press("Enter");
        completeParentComparison(pending.get(), outcome.equals("failed"));
        page.waitForFunction("window.duplicateComparisonRead === true");
        if (!outcome.equals("closed")) {
            page.waitForFunction("text => document.querySelector('#runComparisonDetail').textContent.includes(text)",
                outcome.equals("failed") ? "RUN_NOT_FOUND" : "plan.deterministicSeed");
            assertEquals("closeRunComparison", page.evaluate("document.activeElement.id"));
            page.keyboard().press("Enter");
        }
        assertTrue(page.locator("#retainedRunComparison").isHidden());
        assertEquals("runDetailTitle", page.evaluate("document.activeElement.id"));
        assertEquals(second.runId(), page.locator("#retainedRunId").textContent());
        page.keyboard().press("Tab");
        assertEquals("downloadRetainedRun", page.evaluate("document.activeElement.id"));
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
    }

    private AtomicReference<Route> holdParentComparison() {
        var pending = new AtomicReference<Route>();
        page.route("**/api/discovery-runs/" + digest(first), pending::set);
        page.evaluate("""
            digest => {
                const original = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (String(args[0]) === '/api/discovery-runs/' + digest) {
                        const read = response.text.bind(response);
                        response.text = async () => {
                            const raw = await read();
                            window.duplicateComparisonRead = true;
                            return raw;
                        };
                    }
                    return response;
                };
            }
            """, digest(first));
        return pending;
    }

    private void completeParentComparison(Route pending, boolean failed) {
        var original = pending.fetch();
        try {
            assertEquals(200, original.status());
            assertEquals(first.toCanonicalJson(), original.text(), "parent remains immutable after duplication");
            pending.fulfill(failed ? new Route.FulfillOptions().setStatus(404).setContentType("application/json")
                .setBody("{\"code\":\"RUN_NOT_FOUND\",\"message\":\"Comparison unavailable\"}")
                : new Route.FulfillOptions().setResponse(original));
        } finally {
            original.dispose();
        }
    }

    @Test void comparesExactLongSeedsAndRemainsUsableOnNarrowViewports() throws Exception {
        retain(first); retain(second);
        page.navigate(url("/static/index.html#run=" + digest(first)));
        ready(first);
        page.locator("[data-compare-digest='" + digest(second) + "']").click();
        page.waitForFunction("document.querySelector('#runComparisonDetail').textContent.includes('9223372036854775807')");
        assertTrue(page.locator("#runComparisonDetail").textContent().contains("plan.deterministicSeed"));
        assertEquals("sha256:" + digest(first), page.locator("#retainedRunId").textContent());
        Path evidence = Path.of("build/reports/retained-run-ui"); Files.createDirectories(evidence);
        page.screenshot(new Page.ScreenshotOptions().setPath(evidence.resolve("comparison-desktop.png")));
        page.setViewportSize(390, 844);
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
        page.screenshot(new Page.ScreenshotOptions().setPath(evidence.resolve("comparison-narrow.png")));
        var select = page.locator("[data-artifact-role='SEARCH_GRAPH'] button");
        select.focus(); page.keyboard().press("Enter");
        assertEquals("true", page.locator("[data-artifact-role='SEARCH_GRAPH']").getAttribute("aria-current"));
        assertTrue((Boolean) page.evaluate("document.activeElement.closest('[data-artifact-role]').dataset.artifactRole === 'SEARCH_GRAPH'"));
    }

    @Test void rejectsInvalidImportsAndMissingHistoricalRunsVisibly() throws Exception {
        page.navigate(url("/static/index.html#run=" + "f".repeat(64)));
        page.waitForFunction("document.querySelector('#retainedRunStatus').textContent.includes('RUN_NOT_FOUND')");
        assertTrue(page.locator("#downloadRetainedRun").isDisabled());
        assertEquals(0, page.locator(".run-artifact").count());
        page.locator("#importRetainedRun").setInputFiles(new FilePayload("invalid.json", "application/json", "{}".getBytes(StandardCharsets.UTF_8)));
        page.waitForFunction("document.querySelector('#retainedRunStatus').textContent.includes('INVALID_RUN_WORKSPACE')");
        assertEquals(0, page.locator(".run-artifact").count());
    }

    @Test void distinguishesUnusedBudgetFromUnknownTotalWorkUntilTheRunEnds() throws Exception {
        for (var state : List.of(RepresentationDiscoveryRunOutcome.TerminalState.RUNNING,
                RepresentationDiscoveryRunOutcome.TerminalState.COMPLETED)) {
            var outcome = RepresentationDiscoveryRunOutcome.create(state, state.name(), Long.MAX_VALUE, 13,
                sha("work"), sha("runtime"));
            var run = RepresentationDiscoveryRunWorkspace.create(first.input(), first.plan(), outcome,
                RepresentationDiscoveryRunWorkspace.notProducedArtifacts(), revisions());
            retain(run);
            page.navigate(url("/static/index.html#run=" + digest(run)));
            ready(run);
            assertEquals("9223372036854775794", page.locator("#retainedRunDetail tr")
                .filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText("Unverbrauchtes Budget"))
                .locator("td").textContent());
            assertEquals(state == RepresentationDiscoveryRunOutcome.TerminalState.RUNNING ? "Unbekannt" : "13",
                page.locator("#retainedRunDetail tr")
                    .filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText("Gesamtarbeit bis zum Abschluss"))
                    .locator("td").textContent());
        }
    }

    @Test void rejectsLateResponsesAndChecksImmutableDtoAndIntegerContracts() throws Exception {
        page.navigate(url("/static/index.html"));
        try (var script = getClass().getResourceAsStream("/run-workspace-state-controls.js")) {
            assertNotNull(script);
            page.addScriptTag(new Page.AddScriptTagOptions().setContent(new String(script.readAllBytes(), StandardCharsets.UTF_8)));
        }
        assertEquals("Retained run state, budget, identity and selection controls passed",
            page.evaluate("raw => window.runWorkspaceStateControls(JSON.parse(raw))", first.toCanonicalJson()));
    }

    private void ready(RepresentationDiscoveryRunWorkspace run) {
        page.waitForFunction("id => document.querySelector('#retainedRunId').textContent === id && !document.querySelector('#downloadRetainedRun').disabled", run.runId());
    }
    private String url(String path) { return "http://127.0.0.1:" + server.boundPort() + path; }
    private static String digest(RepresentationDiscoveryRunWorkspace run) { return run.runId().substring(7); }
    private void retain(RepresentationDiscoveryRunWorkspace run) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            var response = client.send(HttpRequest.newBuilder(URI.create(url("/api/discovery-runs")))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(run.toCanonicalJson())).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, response.statusCode(), response.body());
        }
    }
    private static RepresentationDiscoveryRunPlan plan(long seed) {
        return RepresentationDiscoveryRunPlan.create(RepresentationDiscoveryInformationBoundary.Track.R2_CATALOG_BLIND_POST_HOC_BRIDGE,
            sha("boundary"), sha("inventory"), sha("packs"), sha("catalog"), "target-free-breadth-first/v1",
            "pareto-archive/v1", "representation-discovery/v1", sha("budget"), seed, List.of("internal:java25"));
    }
    private static RepresentationDiscoveryRevisionEvidence revisions() {
        return RepresentationDiscoveryRevisionEvidence.create(TEST_REVISION, "run-browser-test/v1");
    }
    private static String sha(String value) {
        try { return "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception exception) { throw new IllegalStateException(exception); }
    }
}
