package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.*;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import de.regelsuche.discovery.representation.TargetFreeRepresentationDiscoveryRun;
import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.web.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CandidateDossierBrowserTest {
    private static final TargetFreeRepresentationDiscoveryRun.RunBundle BUNDLE =
        TargetFreeRepresentationDiscoveryRun.run("0123456789abcdef0123456789abcdef01234567");
    @TempDir Path temporary;
    private WebWorkbenchServer server;
    private Playwright playwright;
    private Browser browser;
    private Page page;
    private String previousDirectory;
    private final List<String> errors = new ArrayList<>();

    @BeforeEach void start() throws Exception {
        previousDirectory = System.getProperty("regelsuche.discovery.runs.directory");
        System.setProperty("regelsuche.discovery.runs.directory", temporary.resolve("runs").toString());
        server = new WebWorkbenchServer("127.0.0.1", 0, new InMemoryExpressionGraphStore(),
            new InMemoryRuleInventoryRepository(), new DefaultTransformationExportService(), WebSecurityConfig.none());
        server.start();
        try (var client = HttpClient.newHttpClient()) {
            var response = client.send(HttpRequest.newBuilder(URI.create(url("/api/discovery-runs")))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(BUNDLE.workspace().toCanonicalJson())).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, response.statusCode());
        }
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        page = browser.newPage(new Browser.NewPageOptions().setViewportSize(1360, 1000));
        page.onPageError(errors::add);
        page.onConsoleMessage(message -> { if (message.type().equals("error") && !message.text().contains("favicon.ico")
            && !message.text().contains("404")) errors.add(message.text()); });
    }

    @AfterEach void stop() {
        try { assertTrue(errors.isEmpty(), errors.toString()); }
        finally {
            if (browser != null) browser.close();
            if (playwright != null) playwright.close();
            if (server != null) server.stop();
            if (previousDirectory == null) System.clearProperty("regelsuche.discovery.runs.directory");
            else System.setProperty("regelsuche.discovery.runs.directory", previousDirectory);
        }
    }

    @Test void explainsMissingLocalDossierAndKeepsTheRequestedRunWhenImported() {
        page.navigate(url("/#run=" + digest() + "&artifact=PATH_REPLAY"));
        var status = page.locator("#candidateDossierStatus");
        page.waitForFunction("() => /DOSSIER_NOT_RETAINED|lokal noch nicht gespeichert/.test("
            + "document.querySelector('#candidateDossierStatus')?.textContent || '')");
        assertTrue(status.textContent().contains("lokal noch nicht gespeichert"), status.textContent());
        assertTrue(status.textContent().contains(BUNDLE.scenario().contentHash()), status.textContent());
        assertFalse(status.textContent().contains("HTTP 404"), status.textContent());
        assertEquals(0, page.locator("#candidateDossierDetail").count());
        assertTrue(page.locator("#importCandidateDossier").isEnabled());
        assertEquals("true", page.locator("[data-artifact-role='PATH_REPLAY']").getAttribute("aria-current"));

        page.locator("#importCandidateDossier").setInputFiles(new FilePayload("scenario.json", "application/json",
            BUNDLE.scenario().toCanonicalJson().getBytes(StandardCharsets.UTF_8)));
        page.waitForSelector("#candidateDossierDetail");
        assertEquals(BUNDLE.workspace().runId(), page.locator("#retainedRunId").textContent());
        assertEquals("true", page.locator("[data-artifact-role='PATH_REPLAY']").getAttribute("aria-current"));
        assertTrue(status.textContent().contains("Gespeicherter Beleg geöffnet"), status.textContent());
    }

    @ParameterizedTest @ValueSource(strings = {"/", "/index.html", "/static/index.html"})
    void reviewsExactCandidateAndGraphEvidenceAcrossReloadAndKeyboardSelection(String entry) throws Exception {
        page.navigate(url(entry + "#run=" + digest()));
        page.locator("#importCandidateDossier").setInputFiles(new FilePayload("scenario.json", "application/json",
            BUNDLE.scenario().toCanonicalJson().getBytes(StandardCharsets.UTF_8)));
        String bridgeId = BUNDLE.scenario().content().discoveredBridge().stateHash();
        page.waitForFunction("id => document.querySelector('#candidateDossierDetail')?.textContent.includes(id)", bridgeId);
        var detail = page.locator("#candidateDossierDetail");
        assertTrue(detail.textContent().contains("SYMBOLICALLY_VERIFIED"));
        assertTrue(detail.textContent().contains("rule:sympy.trig.pythagorean"));
        assertTrue(detail.textContent().contains("semanticValueOccurrences"));
        assertEquals("EXECUTED", detail.locator("[data-capability-evidence]").getAttribute("data-capability-evidence"));
        assertTrue(detail.locator("[data-capability-evidence]").textContent().contains("rule:sympy.trig.pythagorean"));
        // A legend mentioning TRUE/FALSE/CONFLICT is not a real guard
        // evaluation. This public retained fixture does not carry one.
        var observedGuard = detail.locator("[data-guard-evidence-status]");
        assertEquals(1, observedGuard.count());
        assertEquals("UNKNOWN", observedGuard.getAttribute("data-guard-evidence-status"));
        assertEquals("NOT_RETAINED", observedGuard.getAttribute("data-guard-evidence-source"));
        assertTrue(observedGuard.textContent().contains("Keine Guard-Auswertungen"));
        assertEquals(0, detail.locator("[data-guard-evidence-status='TRUE'], "
            + "[data-guard-evidence-status='FALSE'], "
            + "[data-guard-evidence-status='CONFLICT']").count());
        assertTrue(detail.textContent().contains("Statuslegende: TRUE"));
        assertTrue(detail.textContent().contains("Nicht im Artefakt"));
        assertTrue(page.url().contains("candidate="));
        var graphEdges = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Gespeicherte Graphkanten"));
        var graphButton = graphEdges.getByRole(AriaRole.BUTTON).first();
        graphButton.focus(); page.keyboard().press("Enter");
        assertTrue(page.url().contains("edge="));
        assertTrue(page.url().contains("artifact=SEARCH_GRAPH"));
        assertEquals(1, graphEdges.locator("[aria-current='true']").count());
        var graphEvidence = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Exakte gespeicherte Graphkante"));
        assertEquals("candidateGraphEvidence", graphEvidence.getAttribute("id"));
        assertTrue(graphEvidence.textContent().contains("applicationKey"));
        assertTrue(Boolean.TRUE.equals(graphEvidence.evaluate("node => document.activeElement === node")));
        page.reload();
        page.waitForFunction("id => document.querySelector('#candidateDossierDetail')?.textContent.includes(id)", bridgeId);
        assertTrue(page.url().contains("edge="));
        assertEquals(1, graphEdges.locator("[aria-current='true']").count());
        graphEvidence.locator("button").click();
        assertFalse(page.url().contains("edge="));
        assertEquals(0, graphEvidence.count());
        assertEquals(0, graphEdges.locator("[aria-current='true']").count());
        var selectedCandidateButton = page.locator("button[data-candidate-id='" + bridgeId + "']");
        assertEquals(1, selectedCandidateButton.count());
        assertEquals("true", selectedCandidateButton.getAttribute("aria-pressed"));
        assertTrue(Boolean.TRUE.equals(selectedCandidateButton.evaluate("node => document.activeElement === node")));
        var other = BUNDLE.scenario().content().search().candidateStates().stream()
            .filter(state -> !state.stateHash().equals(bridgeId)).findFirst().orElseThrow();
        var otherButton = page.locator("[data-candidate-id='" + other.stateHash() + "']");
        otherButton.focus(); page.keyboard().press("Enter");
        assertEquals(other.stateHash(), page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        assertFalse(page.locator("#candidateDossierDetail").textContent().contains("SYMBOLICALLY_VERIFIED"));
        assertEquals(0, page.locator("#candidateDossierDetail [data-capability-evidence]").count());
        assertTrue((Boolean) page.evaluate("document.activeElement.dataset.candidateId === '" + other.stateHash() + "'"));
        page.locator("[data-candidate-id='" + bridgeId + "']").first().click();
        if (entry.equals("/")) {
            page.locator("[data-review-role='PROOF_OBLIGATIONS']").click();
            page.waitForFunction("document.querySelector('#candidateOccurrenceReview')?.textContent.includes('OUTSIDE_BOUNDED_POLYNOMIAL_FRAGMENT')");
            assertEquals(bridgeId, page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
            Path evidence = Path.of("build/reports/candidate-dossier-ui"); Files.createDirectories(evidence);
            page.locator("#candidateDossierDetail").evaluate("element => element.scrollIntoView({block: 'start'})");
            page.screenshot(new Page.ScreenshotOptions().setPath(evidence.resolve("dossier-desktop.png")));
            page.setViewportSize(390, 844);
            page.locator("#candidateDossierDetail").evaluate("element => element.scrollIntoView({block: 'start'})");
            page.screenshot(new Page.ScreenshotOptions().setPath(evidence.resolve("dossier-narrow.png")));
            assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"),
                () -> String.valueOf(page.evaluate("({width: innerWidth, document: document.documentElement.scrollWidth, overflow: [...document.querySelectorAll('body *')].filter(e => e.scrollWidth > e.clientWidth + 1 && getComputedStyle(e).overflowX === 'visible').map(e => [e.tagName,e.id,e.className,e.scrollWidth,e.clientWidth,e.textContent.slice(0,40)])})")));
        }
    }

    @Test void reviewsSourceAndCandidateMeasuresAndExecutedSuccessorsWithoutOpeningReceiptJson() throws Exception {
        page.setViewportSize(390, 844);
        page.navigate(url("/#run=" + digest()));
        page.locator("#importCandidateDossier").setInputFiles(new FilePayload("scenario.json", "application/json",
            BUNDLE.scenario().toCanonicalJson().getBytes(StandardCharsets.UTF_8)));
        page.locator("[data-review-role='RULE_RADAR']").click();
        var result = page.locator("#candidateOccurrenceReviewResult[aria-busy='false']");
        var receipt = new com.fasterxml.jackson.databind.json.JsonMapper().readTree(result.locator("pre").textContent());
        var comparison = receipt.required("candidateComparison");
        assertEquals(BUNDLE.scenario().content().discoveredBridge().stateHash(), receipt.required("candidateId").asText());
        assertFalse(result.locator("pre").isVisible());
        var details = result.locator("details").first();
        details.locator("summary").first().focus();
        page.keyboard().press("Enter");

        var measures = details.getByRole(AriaRole.TABLE, new Locator.GetByRoleOptions().setName("Rohe Beschreibungsmaße"));
        assertTrue(measures.isVisible(), "The two retained metric vectors must be readable in the dossier");
        assertEquals(List.of("Maß", "Quelle", "Endkandidat"), measures.locator("thead th").allTextContents());
        var nodes = measures.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("AST-Knoten"));
        assertEquals(List.of(comparison.at("/source/description/astNodeCount").asText(),
            comparison.at("/candidate/description/astNodeCount").asText()), nodes.locator("td").allTextContents());
        assertEquals(9, measures.locator("tbody tr").count());

        for (String side : List.of("source", "candidate")) {
            var observation = comparison.required(side);
            var successors = observation.required("oneStepSuccessors");
            assertTrue(successors.size() > 0);
            var list = details.getByRole(AriaRole.LIST, new Locator.GetByRoleOptions().setName(
                side.equals("source") ? "Folgeschritte der Quelle" : "Folgeschritte des Endkandidaten"));
            assertEquals(successors.size(), list.getByRole(AriaRole.LISTITEM).count());
            var step = successors.get(0);
            var first = list.getByRole(AriaRole.LISTITEM).first();
            assertEquals(step.required("target").asText(), first.locator("code").first().textContent());
            assertTrue(first.innerText().contains(step.required("rule").asText()));
            assertTrue(first.innerText().contains("Paket " + step.required("pack").asText()));
            assertTrue(first.innerText().contains("Lizenz " + step.required("license").asText()));
            var assumptions = step.required("requiredAssumptions").valueStream().map(node -> node.asText()).toList();
            assertTrue(first.innerText().contains("Voraussetzungen · " + (assumptions.isEmpty() ? "keine" : String.join(", ", assumptions))));
            first.locator("summary").focus();
            page.keyboard().press("Enter");
            assertEquals(step.required("applicationKey").asText(), first.locator("details code").innerText());
        }
        assertFalse(result.locator("pre").isVisible());
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
    }

    @Test void duplicatesAVisibleSeedChangeAndComparesWithImmutableParent() {
        page.navigate(url("/#run=" + digest()));
        page.locator("#duplicateRunSeed").fill("9223372036854775807");
        page.locator("#duplicateRetainedRun button").click();
        page.waitForFunction("document.querySelector('#retainedRunStatus').textContent.includes('NOT_STARTED')");
        page.waitForFunction("document.querySelector('#runComparisonDetail').textContent.includes('plan.deterministicSeed')");
        assertTrue(page.locator("#retainedRunDetail").textContent().contains(BUNDLE.workspace().runId()));
        assertTrue(page.locator("#runComparisonDetail").textContent().contains("plan.deterministicSeed"));
        assertTrue(page.locator("#runComparisonDetail").textContent().contains("9223372036854775807"));
        assertEquals(0, page.locator(".run-candidate-dossier [data-candidate-id]").count());
        String parentId = page.locator("#retainedRunId").textContent();
        page.locator("#duplicateRunSeed").fill("-0");
        page.locator("#duplicateRetainedRun button").click();
        page.waitForFunction("parent => (!document.querySelector('#downloadRetainedRun').disabled && document.querySelector('#retainedRunId').textContent !== parent) || document.querySelector('#duplicateRetainedRun')?.textContent.includes('fehlgeschlagen')", parentId);
        assertNotEquals(parentId, page.locator("#retainedRunId").textContent(), "an exact zero seed change must accept canonical normalization");
    }

    @ParameterizedTest @ValueSource(strings = {"/", "/index.html", "/static/index.html"})
    void preservesRoleOnlyDeepLinksWhenDefaultCandidateLoads(String entry) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var response = client.send(HttpRequest.newBuilder(URI.create(url("/api/discovery-runs/" + digest() + "/dossier")))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(BUNDLE.scenario().toCanonicalJson())).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, response.statusCode(), response.body());
        }
        String target = entry + "#run=" + digest() + "&artifact=PATH_REPLAY";
        page.navigate(url(target));
        page.waitForSelector("#candidateDossierDetail");
        assertEquals("PATH_REPLAY", page.evaluate("new URLSearchParams(location.hash.slice(1)).get('artifact')"));
        assertEquals("true", page.locator("[data-artifact-role='PATH_REPLAY']").getAttribute("aria-current"));
        page.reload();
        page.waitForSelector("#candidateDossierDetail");
        assertEquals("PATH_REPLAY", page.evaluate("new URLSearchParams(location.hash.slice(1)).get('artifact')"));
        var other = BUNDLE.scenario().content().search().candidateStates().stream()
            .filter(state -> !state.stateHash().equals(BUNDLE.scenario().content().discoveredBridge().stateHash())).findFirst().orElseThrow();
        page.navigate(url(target + "&candidate=" + other.stateHash()));
        page.waitForFunction("id => document.querySelector('#candidateDossierDetail')?.dataset.candidateId === id", other.stateHash());
        assertEquals("PATH_REPLAY", page.evaluate("new URLSearchParams(location.hash.slice(1)).get('artifact')"));
    }

    @Test void rejectsForeignCandidateEvidenceAndLateResponses() throws Exception {
        page.navigate(url("/"));
        try (var script = getClass().getResourceAsStream("/candidate-dossier-state-controls.js")) {
            assertNotNull(script);
            page.addScriptTag(new Page.AddScriptTagOptions().setContent(new String(script.readAllBytes(), StandardCharsets.UTF_8)));
        }
        assertEquals("candidate correlation and stale-response controls passed", page.evaluate(
            "input => window.candidateDossierStateControls(JSON.parse(input.run), JSON.parse(input.artifact))",
            Map.of("run", BUNDLE.workspace().toCanonicalJson(), "artifact", BUNDLE.scenario().toCanonicalJson())));
    }

    @Test void aLateDuplicationResponseCannotReplaceNewerArtifactSelection() {
        page.navigate(url("/#run=" + digest()));
        page.locator("#duplicateRunSeed").fill("9");
        page.evaluate("""
            () => {
                const original = window.fetch;
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (String(args[0]).endsWith('/duplicate')) {
                        const read = response.text.bind(response);
                        response.text = async () => {
                            const raw = await read();
                            queueMicrotask(() => { window.duplicateResponseRead = true; });
                            return raw;
                        };
                    }
                    return response;
                };
            }
            """);
        var pending = new java.util.concurrent.atomic.AtomicReference<Route>();
        page.route("**/duplicate", pending::set);
        page.locator("#duplicateRetainedRun button").click();
        page.waitForCondition(() -> pending.get() != null);
        page.locator("[data-artifact-role='PROOF_OBLIGATIONS'] button").click();
        var response = pending.get().fetch();
        assertEquals(201, response.status());
        pending.get().fulfill(new Route.FulfillOptions().setResponse(response));
        page.waitForFunction("window.duplicateResponseRead === true");
        assertEquals(BUNDLE.workspace().runId(), page.locator("#retainedRunId").textContent());
        assertTrue(page.url().contains("artifact=PROOF_OBLIGATIONS"));
    }

    private static String digest() { return BUNDLE.workspace().runId().substring(7); }
    private String url(String path) { return "http://127.0.0.1:" + server.boundPort() + path; }
}
