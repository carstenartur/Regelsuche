package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitForSelectorState;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pixel-level visual regression tests for the math-rendering pipeline.
 *
 * <p>The tests are gated behind the {@code regelsuche.runVisualTests} system
 * property so ordinary local browser tests do not accidentally compare pixels
 * across unrelated host rendering stacks. The checkout-owned CI lifecycle runs
 * this class through the Maven-owned {@code BrowserSuiteContainerIT}, which uses
 * the policy-pinned Playwright browser image and exports actual and diff images
 * as retained evidence.</p>
 *
 * <p>Refresh baselines only in that pinned container by using the explicit
 * {@code regelsuche.updateScreenshots=true} property. The versioned visual
 * regression policy and its contract test bind the environment, tolerances and
 * exact baseline identities.</p>
 */
@EnabledIfSystemProperty(named = "regelsuche.runVisualTests", matches = "true")
class MathRenderingVisualTest {

    static final int VIEWPORT_WIDTH = 1400;
    static final int VIEWPORT_HEIGHT = 900;
    static final double DEVICE_SCALE_FACTOR = 1.0;
    static final String LOCALE = "en-US";
    static final String TIMEZONE_ID = "UTC";
    static final int GRAPH_OVERLAY_STABLE_MILLIS = 250;

    private static RegelsucheAppEnvironment app;
    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private Page page;

    @BeforeAll
    static void boot(@TempDir Path runs) throws IOException {
        String previous = System.setProperty("regelsuche.discovery.runs.directory", runs.toString());
        try {
            app = new RegelsucheAppEnvironment();
        } finally {
            if (previous == null) System.clearProperty("regelsuche.discovery.runs.directory");
            else System.setProperty("regelsuche.discovery.runs.directory", previous);
        }
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
            new BrowserType.LaunchOptions().setHeadless(true));
        assertEquals(VisualRegressionContractTest.expectedChromiumVersion(), browser.version(),
            "requires the Chromium version in the visual regression policy");
    }

    @AfterAll
    static void teardown() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        if (app != null) app.close();
    }

    @BeforeEach
    void openContext() {
        context = browser.newContext(new Browser.NewContextOptions()
            .setViewportSize(VIEWPORT_WIDTH, VIEWPORT_HEIGHT)
            .setDeviceScaleFactor(DEVICE_SCALE_FACTOR)
            .setLocale(LOCALE)
            .setTimezoneId(TIMEZONE_ID));
        page = context.newPage();
        page.navigate(app.baseUrl());
        page.waitForLoadState(LoadState.NETWORKIDLE);
    }

    @AfterEach
    void closeContext() {
        if (page != null) page.close();
        if (context != null) context.close();
    }

    @Test
    void retainedCandidateReplayRadarAndProofMatchBaselines() throws IOException {
        page.locator("[data-tab='runs']").click();
        page.locator("#nativeSearchSource").fill("x + 0");
        var admission = page.waitForResponse(response -> response.url().endsWith("/api/discovery-runs/operations")
            && response.request().method().equals("POST"), () -> page.locator("#startNativeSearch").click());
        assertEquals(202, admission.status(), admission::text);
        page.waitForSelector("#nativeSearchStatus[data-state='COMPLETED']");
        page.locator("#openNativeResult").click();
        var dossier = page.locator("#candidateDossierDetail");
        String candidate = dossier.getAttribute("data-candidate-id");
        String run = page.locator("#retainedRunId").textContent();

        page.locator("[data-review-role='SEARCH_GRAPH']").click();
        String edge = dossier.locator("[data-dossier-edge][aria-current='true']").getAttribute("data-dossier-edge");
        dossier.locator("#nativeGraphReplay").click();
        var replay = dossier.locator("#nativeReplaySelection");
        assertEquals("x + 0", replay.locator("[data-replay-expression='before']").textContent());
        assertEquals("x", replay.locator("[data-replay-expression='after']").textContent());
        assertEquals("root", replay.locator("[data-replay-occurrence]").textContent());
        ScreenshotDiffUtil.assertMatchesBaseline(replay, "candidate-replay");

        page.locator("[data-review-role='RULE_RADAR']").click();
        var result = page.locator("#candidateOccurrenceReviewResult[aria-busy='false']");
        var mapper = new JsonMapper();
        var radar = mapper.readTree(result.locator("pre").textContent());
        assertEquals(run, radar.path("runId").asText());
        assertEquals(candidate, radar.path("candidateId").asText());
        assertEquals(edge, radar.path("edgeSequence").asText());
        assertEquals(mapper.createArrayNode(), radar.path("occurrence"));
        assertEquals("REPRODUCED_EXACT_OCCURRENCE", radar.path("radarStatus").asText());
        var exact = new Locator.GetByTextOptions().setExact(true);
        assertTrue(result.getByText("Prüfbeleg " + radar.path("contentHash").asText(), exact).isVisible());
        ScreenshotDiffUtil.assertMatchesBaseline(result.getByRole(AriaRole.REGION,
            new Locator.GetByRoleOptions().setName("Regelradar · ast_add_zero_right")), "candidate-rule-radar");

        page.locator("[data-review-role='PROOF_OBLIGATIONS']").click();
        var proof = mapper.readTree(result.locator("pre").textContent());
        assertEquals(run, proof.path("runId").asText());
        assertEquals(candidate, proof.path("candidateId").asText());
        assertEquals(edge, proof.path("edgeSequence").asText());
        assertEquals(radar.path("occurrence"), proof.path("occurrence"));
        assertEquals("CONFIRMED", proof.path("verificationStatus").asText());
        assertTrue(result.getByText("Prüfbeleg " + proof.path("contentHash").asText(), exact).isVisible());
        assertTrue(result.getByText("Verpflichtung " + proof.path("obligation").path("contentHash").asText()
            + " · Annahmen keine", exact).isVisible());
        assertTrue(result.getByText("Backend " + proof.path("verification").path("backendId").asText()
            + " · " + proof.path("verification").path("resultHash").asText(), exact).isVisible());
        ScreenshotDiffUtil.assertMatchesBaseline(result.getByRole(AriaRole.REGION,
            new Locator.GetByRoleOptions().setName("Beweisverpflichtung · ast_add_zero_right")), "candidate-proof-obligation");
    }

    @Test
    @DisplayName("Visual baseline: deterministic matrix panel stays stable")
    void demoSummaryMatchesBaseline() throws IOException {
        openDemo("math-matrix");
        page.waitForSelector("#demoSummary .math-matrix-panel .katex",
            new Page.WaitForSelectorOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(15_000));
        ScreenshotDiffUtil.assertMatchesBaseline(
            page.locator("#demoSummary .math-matrix-panel"),
            "demo-summary");
    }

    @Test
    @DisplayName("Visual baseline: replay block math rendering stays stable")
    void replayBlockMatchesBaseline() throws IOException {
        openDemo("binomial");
        openReplayForSelectedDemoPath();
        page.waitForSelector("#replayCanvas .katex",
            new Page.WaitForSelectorOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(15_000));
        ScreenshotDiffUtil.assertMatchesBaseline(
            page.locator(".replay-derivation-block"),
            "replay-block");
    }

    @Test
    @DisplayName("Visual baseline: search-graph overlays stay stable")
    void searchGraphOverlayMatchesBaseline() throws IOException {
        openDemo("binomial");
        openInteractiveGraph();
        ScreenshotDiffUtil.assertMatchesBaseline(
            page.locator(".graph-overlay-layer .graph-node-math").first(),
            "search-graph-overlay");
    }

    @Test
    @DisplayName("Visual baseline: graph inspector math rendering stays stable")
    void inspectorMatchesBaseline() throws IOException {
        openDemo("binomial");
        openInteractiveGraph();
        page.evaluate("() => { const cy = window.__cyForTests; if (cy && cy.nodes().length) { cy.nodes()[0].emit('tap'); } }");
        page.waitForSelector("#graphInspector .graph-inspector-math .katex",
            new Page.WaitForSelectorOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(15_000));
        ScreenshotDiffUtil.assertMatchesBaseline(
            page.locator("#graphInspector .graph-inspector-math .katex").first(),
            "inspector");
    }

    @ParameterizedTest
    @ValueSource(strings = {"linear", "steps(1, end)", "javascript"})
    void overlayReadinessWaitsForMovingBackgroundLabel(String motion) {
        page.setContent("""
            <style>
              .graph-node-math { position: absolute; }
              #foreground { left: 80px; top: 20px; width: 120px; height: 32px;
                background: white; border-radius: 6px; z-index: 2; }
              #background { left: 30px; top: 28px; width: 240px; height: 16px;
                background: #eee; z-index: 1; }
            </style>
            <div class="graph-overlay-layer">
              <div id="foreground" class="graph-node-math"><span class="katex">x</span></div>
              <div id="background" class="graph-node-math graph-edge-math">
                <span class="katex">edge label</span>
              </div>
            </div>
            """);
        double foregroundX = ((Number) page.locator("#foreground")
            .evaluate("element => element.getBoundingClientRect().x")).doubleValue();
        page.evaluate("""
            motion => {
              window.__regelsucheVisualOverlayStability = null;
              const background = document.querySelector('#background');
              if (motion === 'javascript') {
                window.__movingBackground = {playState: 'running'};
                const start = performance.now();
                const frame = now => {
                  const progress = Math.min(1, (now - start) / 1200);
                  background.style.transform = 'translateX(' + 80 * progress + 'px)';
                  if (progress < 1) requestAnimationFrame(frame);
                  else window.__movingBackground.playState = 'finished';
                };
                requestAnimationFrame(frame);
              } else {
                window.__movingBackground = background.animate(
                  [{transform: 'translateX(0px)'}, {transform: 'translateX(80px)'}],
                  {duration: 1200, easing: motion, fill: 'forwards'});
              }
            }
            """, motion);

        waitForGraphOverlayToSettle();

        assertEquals("finished", page.evaluate("() => window.__movingBackground.playState"),
            "A stationary first formula must not release a screenshot while its background still moves");
        assertEquals(foregroundX, ((Number) page.locator("#foreground")
            .evaluate("element => element.getBoundingClientRect().x")).doubleValue());
        assertEquals(110.0, ((Number) page.locator("#background")
            .evaluate("element => element.getBoundingClientRect().x")).doubleValue());
    }

    private void openDemo(String demoId) {
        page.locator(".demo-button[data-demo='" + demoId + "']").click();
        page.waitForFunction(
            "() => window.__regelsucheDemoReady === true"
                + " && document.querySelector('#demoSummary')"
                + " && document.querySelector('#demoSummary').innerHTML.length > 50",
            null,
            new Page.WaitForFunctionOptions().setTimeout(60_000));
    }

    @SuppressWarnings("unchecked")
    private void openReplayForSelectedDemoPath() {
        String pathId = (String) page.evaluate(
            "() => window.__lastSelectedPathId == null"
                + " ? null : String(window.__lastSelectedPathId)");
        assertTrue(pathId != null && !pathId.isBlank(),
            "Demo must expose its selected path id");

        // Prevent the tab's first-use lazy loader from racing with the exact
        // path selection below and replacing the selector after our fetch.
        page.evaluate("() => {"
            + " const select = document.querySelector('#replayPathSelect');"
            + " if (select) select.dataset.loaded = '1';"
            + "}");
        page.locator(".tab[data-tab='replay']").click();
        page.waitForSelector("#tab-replay.active",
            new Page.WaitForSelectorOptions().setTimeout(5_000));

        Map<String, Object> selection = (Map<String, Object>) page.evaluate(
            "async pathId => {"
                + " const select = document.querySelector('#replayPathSelect');"
                + " if (!select) return { ok: false, diagnostic: 'missing replay selector' };"
                + " const response = await fetch('/api/paths?sort=score');"
                + " const raw = await response.text();"
                + " if (!response.ok) return { ok: false, diagnostic: 'HTTP '"
                + "   + response.status + ': ' + raw };"
                + " let data;"
                + " try { data = JSON.parse(raw); }"
                + " catch (error) { return { ok: false, diagnostic: 'invalid JSON: ' + error }; }"
                + " const path = (data.transformations || []).find(candidate =>"
                + "   String(candidate.id) === String(pathId));"
                + " if (!path) return { ok: false, diagnostic: 'path not found: ' + pathId };"
                + " select.innerHTML = '';"
                + " const option = document.createElement('option');"
                + " option.value = String(path.id);"
                + " option.textContent = String(path.id);"
                + " select.appendChild(option);"
                + " select.value = String(path.id);"
                + " select.dispatchEvent(new Event('change', { bubbles: true }));"
                + " window.__regelsucheReplayReady = false;"
                + " const canvas = document.querySelector('#replayCanvas');"
                + " if (canvas) canvas.innerHTML = '';"
                + " return { ok: true, pathId: String(path.id) };"
                + "}",
            pathId);
        assertTrue(Boolean.TRUE.equals(selection.get("ok")),
            "Could not select exact replay path " + pathId + ": "
                + selection.get("diagnostic"));

        page.locator("#replayLoad").click();
        page.waitForFunction(
            "pathId => {"
                + " const select = document.querySelector('#replayPathSelect');"
                + " return window.__regelsucheReplayReady === true"
                + "   && select && String(select.value) === String(pathId);"
                + "}",
            pathId,
            new Page.WaitForFunctionOptions().setTimeout(15_000));
        page.waitForSelector(".replay-step",
            new Page.WaitForSelectorOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(15_000));
    }

    private void openInteractiveGraph() {
        // A successful demo starts one graph refresh itself. Drain that request
        // before starting the visual-test-owned reload, otherwise the older
        // async request can replace the canvas after this test has begun
        // waiting on the newer request.
        page.waitForFunction(
            "() => window.__regelsucheGraphRendered === true",
            null,
            new Page.WaitForFunctionOptions().setTimeout(15_000));
        page.locator(".tab[data-tab='graph']").click();
        page.waitForSelector("#tab-graph.active",
            new Page.WaitForSelectorOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(5_000));
        page.evaluate("() => {"
            + " window.__regelsucheVisualOverlayStability = null;"
            + " window.__regelsucheGraphRendered = false;"
            + "}");
        page.locator("#graphInteractive").check();
        page.locator("#reloadGraph").click();
        page.waitForFunction(
            "() => window.__regelsucheGraphRendered === true"
                + " && document.querySelectorAll("
                + "'#graphCanvas .graph-overlay-layer .graph-node-math .katex'"
                + ").length > 0",
            null,
            new Page.WaitForFunctionOptions().setTimeout(15_000));
        assertTrue(page.locator("#graphCanvas").isVisible());
        waitForGraphOverlayToSettle();
    }

    private void waitForGraphOverlayToSettle() {
        page.waitForFunction(
            "settleMillis => {"
                + " const layer = document.querySelector('.graph-overlay-layer');"
                + " const hosts = layer ? Array.from(layer.querySelectorAll('.graph-node-math')) : [];"
                + " const moving = layer && layer.getAnimations({subtree: true})"
                + "   .some(animation => animation.pending || animation.playState === 'running');"
                + " if (!hosts.length || !hosts[0].querySelector('.katex') || moving) {"
                + "   window.__regelsucheVisualOverlayStability = null;"
                + "   return false;"
                + " }"
                // Rounded node corners also expose edge-label backgrounds and
                // shadows. A settled first node alone does not settle those pixels.
                + " const signature = hosts.map(host => {"
                + "   const rect = host.getBoundingClientRect();"
                + "   const style = window.getComputedStyle(host);"
                + "   return [host.dataset.nodeId || '', style.transform, style.opacity,"
                + "     rect.left.toFixed(3), rect.top.toFixed(3),"
                + "     rect.width.toFixed(3), rect.height.toFixed(3)].join('|');"
                + " }).join('||');"
                + " const now = performance.now();"
                + " const state = window.__regelsucheVisualOverlayStability;"
                + " if (!state || state.signature !== signature) {"
                + "   window.__regelsucheVisualOverlayStability = { signature, since: now };"
                + "   return false;"
                + " }"
                + " return now - state.since >= settleMillis;"
                + "}",
            GRAPH_OVERLAY_STABLE_MILLIS,
            new Page.WaitForFunctionOptions().setTimeout(15_000));
    }
}
