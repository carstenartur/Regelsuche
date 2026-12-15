package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.WaitForSelectorState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Drives the production workbench and proves that API candidates, radial AST
 * points, keyboard interaction, explicit preview/application and correlated
 * search edges form one coherent user flow.
 */
class RuleRadarBrowserFlowTest {
    private static final boolean RECORD_DOCS = Boolean.parseBoolean(
        System.getProperty("regelsuche.recordDocs", "false"));
    private static final Path SCREENSHOT = Paths.get("..", "docs", "assets", "screenshots", "ast-rule-radar.png")
        .toAbsolutePath().normalize();
    private static final Pattern CANDIDATE_COUNTS = Pattern.compile(
        ", (\\d+) dargestellte Anwendungen, (\\d+) ausgelassen, (\\d+) insgesamt$");

    private static RegelsucheAppEnvironment app;
    private static Playwright playwright;
    private static Browser browser;
    private BrowserContext context;
    private Page page;

    @BeforeAll
    static void boot() throws IOException {
        app = new RegelsucheAppEnvironment();
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        if (RECORD_DOCS) {
            Files.createDirectories(SCREENSHOT.getParent());
        }
    }

    @AfterAll
    static void shutdown() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        if (app != null) app.close();
    }

    @BeforeEach
    void open() {
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1500, 1050));
        page = context.newPage();
        page.navigate(app.baseUrl());
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        page.locator(".tab[data-tab='ruleIde']").click();
        page.waitForSelector("#tab-ruleIde.active .radar-move-point",
            new Page.WaitForSelectorOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(20_000));
    }

    @AfterEach
    void close() {
        if (page != null) page.close();
        if (context != null) context.close();
    }

    @Test
    @DisplayName("AST-Regelradar: candidates, keyboard, apply and search correlation")
    void completeRuleRadarFlow() throws IOException {
        Locator points = page.locator("#radarTree .radar-move-point");
        Locator rows = page.locator("#radarCandidateRows tr");
        assertTrue(points.count() > 0);
        assertEquals(rows.count(), points.count(),
            "radial point count must equal the accessible candidate table count");
        assertTrue(points.first().getAttribute("aria-label").contains("Position"));
        assertEquals("button", points.first().getAttribute("role"));
        assertEquals("0", points.first().getAttribute("tabindex"));

        Locator treeNodes = page.locator("#radarTree .radar-ast-node");
        for (int index = 0; index < treeNodes.count(); index++) {
            Locator node = treeNodes.nth(index);
            Matcher matcher = CANDIDATE_COUNTS.matcher(node.getAttribute("aria-label"));
            assertTrue(matcher.find());
            int visible = Integer.parseInt(matcher.group(1));
            int omitted = Integer.parseInt(matcher.group(2));
            int total = Integer.parseInt(matcher.group(3));
            assertEquals(visible, node.locator(".radar-move-point").count(),
                "each visual circle must contain exactly its advertised visible API candidates");
            assertEquals(total, visible + omitted,
                "the accessible count must reconcile visible and explicitly omitted candidates");
        }

        // Focus alone exposes the full details and a projected global edge;
        // activation remains a separate explicit action.
        points.first().focus();
        page.waitForSelector("#radarCandidateDetail code",
            new Page.WaitForSelectorOptions().setState(WaitForSelectorState.VISIBLE));
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains("Candidate-ID"));
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains("Vollständiger Zustand"));
        assertTrue(page.locator("#radarProjectedEdge").innerText().contains("Projizierte Suchkante"));
        page.keyboard().press("Enter");

        // Select the deterministic root simplification from the equivalent
        // table surface and apply only after the preview is visible.
        Locator addZeroRow = page.locator("#radarCandidateRows tr")
            .filter(new Locator.FilterOptions().setHasText("ast_add_zero_right"));
        assertTrue(addZeroRow.count() >= 1);
        addZeroRow.first().locator("button").click();
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains("ast_add_zero_right"));
        assertTrue(page.locator("#radarApply").isEnabled());
        String before = page.locator("#radarExpression").inputValue();
        page.locator("#radarApply").click();
        page.waitForFunction("before => document.querySelector('#radarExpression').value !== before", before,
            new Page.WaitForFunctionOptions().setTimeout(10_000));
        String after = page.locator("#radarExpression").inputValue();
        assertFalse(after.equals(before));
        assertFalse(after.endsWith("+ 0"));
        assertTrue(page.locator("#radarUndo").isEnabled());

        // Undo restores the state, then target-free bounded search exposes the
        // actual candidate edge even when its successor is canonically merged
        // back into the retained start state.
        page.locator("#radarUndo").click();
        page.waitForFunction("before => document.querySelector('#radarExpression').value === before", before,
            new Page.WaitForFunctionOptions().setTimeout(10_000));
        assertTrue(page.locator("#radarApplyStatus").innerText().contains("Rückgängig"));
        page.locator("#radarGoal").fill("");
        page.locator("#radarRunSearch").click();
        page.waitForSelector("#radarSearchGraph .radar-search-edge",
            new Page.WaitForSelectorOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(20_000));

        Locator stateButton = page.locator("#radarSearchGraph .radar-search-state").last();
        assertTrue(stateButton.count() == 1);
        stateButton.click();
        waitForRadarInspection();
        assertFalse(page.locator("#radarExpression").inputValue().isBlank());

        Locator edgeButton = page.locator("#radarSearchGraph .radar-search-edge").first();
        String edgeCandidateId = edgeButton.getAttribute("data-search-candidate");
        edgeButton.click();
        waitForRadarInspection();
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains(edgeCandidateId));
        assertEquals(1, page.locator("#radarTree .radar-move-point.selected").count());

        page.locator("#radarSearchGraph details summary").click();
        Locator event = page.locator("#radarSearchGraph [data-search-event-candidate]").last();
        assertTrue(event.count() == 1);
        String eventCandidateId = event.getAttribute("data-search-event-candidate");
        event.click();
        waitForRadarInspection();
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains(eventCandidateId));
        assertEquals(1, page.locator("#radarTree .radar-move-point.selected").count());

        if (RECORD_DOCS) {
            page.locator("#tab-ruleIde").screenshot(
                new Locator.ScreenshotOptions().setPath(SCREENSHOT).setAnimations(ScreenshotAnimations.DISABLED));
            assertTrue(Files.size(SCREENSHOT) > 10_000,
                "documentation screenshot must be generated by the browser test");
        }
    }

    @Test
    void keyboardCandidateActivationPreservesFocusAndHighlightsBothViews() {
        Locator points = page.locator("#radarTree .radar-move-point");
        assertTrue(points.count() >= 2);
        assertEquals(points.count(), page.locator("#radarTree .radar-move-point[aria-pressed='false']").count());
        assertEquals(page.locator("#radarCandidateRows [data-row-candidate]").count(),
            page.locator("#radarCandidateRows [data-row-candidate][aria-pressed='false']").count());
        Locator first = points.first();
        String firstId = first.getAttribute("data-candidate-id");
        first.focus();
        assertEquals(1, page.locator("#radarTree .radar-move-point.selected").count());
        assertEquals(firstId, page.locator("#radarTree .radar-move-point.selected").getAttribute("data-candidate-id"));
        assertEquals(firstId, page.locator("#radarCandidateRows tr.selected button").getAttribute("data-row-candidate"));
        assertRadarAccessibleSelection(firstId);

        page.keyboard().press("Enter");
        assertEquals(Boolean.TRUE, first.evaluate("el => el === document.activeElement"));
        page.keyboard().press("Tab");
        Locator second = points.nth(1);
        assertEquals(Boolean.TRUE, second.evaluate("el => el === document.activeElement"));
        String secondId = second.getAttribute("data-candidate-id");
        page.keyboard().press("Space");
        assertEquals(Boolean.TRUE, second.evaluate("el => el === document.activeElement"));
        assertEquals(secondId, page.locator("#radarCandidateRows tr.selected button").getAttribute("data-row-candidate"));

        assertRadarAccessibleSelection(secondId);
        Locator rowButton = page.locator("#radarCandidateRows [data-row-candidate]").first();
        String rowId = rowButton.getAttribute("data-row-candidate");
        rowButton.focus();
        page.keyboard().press("Enter");
        assertEquals(Boolean.TRUE, rowButton.evaluate("el => el === document.activeElement"));
        page.keyboard().press("Space");
        assertEquals(Boolean.TRUE, rowButton.evaluate("el => el === document.activeElement"));
        assertEquals(rowId, page.locator("#radarTree .radar-move-point.selected").getAttribute("data-candidate-id"));
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains(rowId));
        assertRadarAccessibleSelection(rowId);
        assertTrue(rowButton.getAttribute("aria-label").startsWith("Auswählen: Regel "));
        assertTrue(rowButton.getAttribute("aria-label").contains(" an Position "));
        page.locator("#radarZoomIn").click();
        assertRadarAccessibleSelection(rowId);
        page.locator("#radarZoomOut").click();
        assertRadarAccessibleSelection(rowId);
    }

    private void assertRadarAccessibleSelection(String candidateId) {
        Locator selectedPoint = page.locator("#radarTree .radar-move-point[aria-pressed='true']");
        Locator selectedRow = page.locator("#radarCandidateRows [data-row-candidate][aria-pressed='true']");
        assertEquals(1, selectedPoint.count());
        assertEquals(1, selectedRow.count());
        assertEquals(candidateId, selectedPoint.getAttribute("data-candidate-id"));
        assertEquals(candidateId, selectedRow.getAttribute("data-row-candidate"));
        assertEquals(page.locator("#radarTree .radar-move-point").count() - 1,
            page.locator("#radarTree .radar-move-point[aria-pressed='false']").count());
        assertEquals(page.locator("#radarCandidateRows [data-row-candidate]").count() - 1,
            page.locator("#radarCandidateRows [data-row-candidate][aria-pressed='false']").count());
    }

    @Test
    void obsoleteApplyResponsesCannotReplaceANewerInspection() {
        delayRadarApplyResponses();
        selectAddZeroCandidate();
        page.locator("#radarApply").click();
        waitForDelayedApply(0);

        inspectExpression("(y + 1)^2 + 0");
        String currentExpression = page.locator("#radarExpression").inputValue();
        assertTrue(currentExpression.contains("y"));
        String currentCandidate = selectAddZeroCandidate();
        String currentStatus = page.locator("#radarApplyStatus").innerText();
        releaseDelayedApply(0, false);
        assertEquals(currentExpression, page.locator("#radarExpression").inputValue());
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains(currentCandidate));
        assertEquals(currentStatus, page.locator("#radarApplyStatus").innerText());
        assertFalse(page.locator("#radarUndo").isEnabled());
        assertTrue(page.locator("#radarApply").isEnabled());

        page.locator("#radarApply").click();
        waitForDelayedApply(1);
        inspectExpression("(z + 1)^2 + 0");
        String latestExpression = page.locator("#radarExpression").inputValue();
        assertTrue(latestExpression.contains("z"));
        String latestCandidate = selectAddZeroCandidate();
        String latestStatus = page.locator("#radarApplyStatus").innerText();
        releaseDelayedApply(1, true);
        assertEquals(latestExpression, page.locator("#radarExpression").inputValue());
        assertTrue(page.locator("#radarCandidateDetail").innerText().contains(latestCandidate));
        assertEquals(latestStatus, page.locator("#radarApplyStatus").innerText());
        assertFalse(page.locator("#radarUndo").isEnabled());
    }

    @Test
    void pendingApplyIsNotSubmittedTwiceAndUndoUsesItsOriginalSource() {
        delayRadarApplyResponses();
        selectAddZeroCandidate();
        String before = page.locator("#radarExpression").inputValue();
        page.locator("#radarApply").click();
        waitForDelayedApply(0);
        assertFalse(page.locator("#radarApply").isEnabled());
        page.locator("#radarApply").evaluate("el => el.dispatchEvent(new Event('click', {bubbles:true}))");
        assertEquals(1, ((Number) page.evaluate("window.pendingRadarApplies.length")).intValue());
        releaseDelayedApply(0, false);
        page.waitForFunction("before => document.querySelector('#radarExpression').value !== before", before);
        assertTrue(page.locator("#radarUndo").isEnabled());
        page.locator("#radarUndo").click();
        waitForRadarInspection();
        assertEquals(before, page.locator("#radarExpression").inputValue());
        assertFalse(page.locator("#radarUndo").isEnabled());
    }

    @Test
    void failedOrEmptyInspectionDoesNotLeaveAnApplicableOldCandidate() {
        selectAddZeroCandidate();
        assertTrue(page.locator("#radarApply").isEnabled());
        page.evaluate("""
            () => {
                const originalFetch = window.fetch;
                window.restoreRadarFetch = () => { window.fetch = originalFetch; };
                window.fetch = (url, options) => url === '/api/rule-radar/inspect'
                    ? Promise.resolve(new Response('controlled inspection failure', {status:500}))
                    : originalFetch(url, options);
            }
            """);
        inspectExpression("(y + 1)^2 + 0");
        assertTrue(page.locator("#radarStatus").innerText().contains("controlled inspection failure"));
        assertEquals(0, page.locator("#radarTree .radar-move-point").count());
        assertEquals(0, page.locator("#radarCandidateRows [data-row-candidate]").count());
        assertFalse(page.locator("#radarApply").isEnabled());

        page.evaluate("window.restoreRadarFetch()");
        inspectExpression("(y + 1)^2 + 0");
        selectAddZeroCandidate();
        inspectExpression("");
        assertTrue(page.locator("#radarStatus").innerText().contains("Bitte einen Ausdruck eingeben"));
        assertEquals(0, page.locator("#radarTree .radar-move-point").count());
        assertFalse(page.locator("#radarApply").isEnabled());
    }

    @Test
    void manualInputChangesInvalidateCurrentInspection() {
        delayRadarApplyResponses();
        selectAddZeroCandidate();
        page.locator("#radarExpression").fill("(y + 1)^2 + 0");
        assertInspectionInvalidated();
        page.locator("#radarApply").evaluate("el => el.dispatchEvent(new Event('click', {bubbles:true}))");
        assertEquals(0, ((Number) page.evaluate("window.pendingRadarApplies.length")).intValue());

        inspectExpression("(y + 1)^2 + 0");
        selectAddZeroCandidate();
        page.locator("#radarAssumptionAck").evaluate("el => el.checked = true");
        page.locator("#radarAssumptions").fill("y != 0");
        assertInspectionInvalidated();
        assertFalse(page.locator("#radarAssumptionAck").isChecked());

        page.locator("#radarAssumptions").fill("");
        inspectExpression("(y + 1)^2 + 0");
        selectAddZeroCandidate();
        page.locator("#radarKnowledgeProfile").selectOption("ALL");
        assertInspectionInvalidated();
        page.locator("#radarKnowledgeProfile").selectOption("CORE");
        inspectExpression("(y + 1)^2 + 0");
        selectAddZeroCandidate();
        assertTrue(page.locator("#radarApply").isEnabled());
    }

    @Test
    void editingWithoutInspectionInvalidatesPendingApply() {
        delayRadarApplyResponses();
        selectAddZeroCandidate();
        page.locator("#radarApply").click();
        waitForDelayedApply(0);
        String edited = "(y + 1)^2 + 0";
        page.locator("#radarExpression").fill(edited);
        assertInspectionInvalidated();
        releaseDelayedApply(0, false);
        assertEquals(edited, page.locator("#radarExpression").inputValue());
        assertInspectionInvalidated();
        assertFalse(page.locator("#radarUndo").isEnabled());
    }

    @Test
    void editingWithoutInspectionInvalidatesPendingInspection() {
        page.evaluate("""
            () => {
                const originalFetch = window.fetch;
                window.pendingRadarInspection = null;
                window.fetch = (url, options) => {
                    if (url !== '/api/rule-radar/inspect') return originalFetch(url, options);
                    return new Promise((resolve, reject) => {
                        originalFetch(url, options).then(async response => {
                            const body = await response.text();
                            window.pendingRadarInspection = {
                                ok: response.ok,
                                release: () => resolve(new Response(body, {
                                    status: response.status, statusText: response.statusText
                                }))
                            };
                        }).catch(reject);
                    });
                };
            }
            """);
        page.locator("#radarInspect").click();
        page.waitForFunction("() => window.pendingRadarInspection !== null", null,
            new Page.WaitForFunctionOptions().setTimeout(20_000));
        assertTrue((Boolean) page.evaluate("window.pendingRadarInspection.ok"));
        String edited = "(z + 1)^2 + 0";
        page.locator("#radarExpression").fill(edited);
        assertInspectionInvalidated();
        page.evaluate("""
            async () => {
                window.pendingRadarInspection.release();
                await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
            }
            """);
        assertEquals(edited, page.locator("#radarExpression").inputValue());
        assertInspectionInvalidated();
    }

    @Test
    void undoRemainsRetryableUntilCurrentInspectionSucceeds() {
        selectAddZeroCandidate();
        String before = page.locator("#radarExpression").inputValue();
        page.locator("#radarApply").click();
        page.waitForFunction("before => document.querySelector('#radarExpression').value !== before", before,
            new Page.WaitForFunctionOptions().setTimeout(10_000));
        String after = page.locator("#radarExpression").inputValue();
        delayRadarUndoInspections();

        startDelayedUndo(0);
        assertFalse(page.locator("#radarUndo").isEnabled());
        assertFalse(page.locator("#radarApplyStatus").innerText().startsWith("Rückgängig:"));
        page.locator("#radarUndo").evaluate("el => el.dispatchEvent(new Event('click', {bubbles:true}))");
        assertEquals(1, ((Number) page.evaluate("window.pendingRadarUndos.length")).intValue());
        releaseDelayedUndo(0, "failure");
        assertUndoRetryable(after);

        startDelayedUndo(1);
        releaseDelayedUndo(1, "invalid");
        assertUndoRetryable(after);

        startDelayedUndo(2);
        String edited = "(z + 1)^2 + 0";
        page.locator("#radarExpression").fill(edited);
        releaseDelayedUndo(2, "success");
        assertEquals(edited, page.locator("#radarExpression").inputValue());
        assertInspectionInvalidated();
        assertTrue(page.locator("#radarUndo").isEnabled());

        startDelayedUndo(3);
        releaseDelayedUndo(3, "success");
        waitForRadarInspection();
        assertEquals(before, page.locator("#radarExpression").inputValue());
        assertTrue(page.locator("#radarApplyStatus").innerText().startsWith("Rückgängig:"));
        assertFalse(page.locator("#radarUndo").isEnabled());
    }

    private void assertUndoRetryable(String expression) {
        waitForRadarInspection();
        assertEquals(expression, page.locator("#radarExpression").inputValue());
        assertTrue(page.locator("#radarUndo").isEnabled());
        assertFalse(page.locator("#radarApply").isEnabled());
        assertTrue(page.locator("#radarApplyStatus").innerText().contains("Rückgängig nicht ausgeführt"));
    }

    private void delayRadarUndoInspections() {
        page.evaluate("""
            () => {
                const originalFetch = window.fetch;
                window.pendingRadarUndos = [];
                window.fetch = (url, options) => {
                    if (url !== '/api/rule-radar/inspect') return originalFetch(url, options);
                    const request = {ready:false};
                    window.pendingRadarUndos.push(request);
                    return new Promise((resolve, reject) => {
                        originalFetch(url, options).then(async response => {
                            const body = await response.text();
                            request.ok = response.ok;
                            request.release = () => resolve(new Response(body, {
                                status:response.status, statusText:response.statusText
                            }));
                            request.invalid = () => resolve(new Response(JSON.stringify({
                                ...JSON.parse(body), valid:false,
                                diagnostics:[{message:'controlled invalid undo expression'}]
                            })));
                            request.fail = () => reject(new Error('controlled undo failure'));
                            request.ready = true;
                        }).catch(reject);
                    });
                };
            }
            """);
    }

    private void startDelayedUndo(int index) {
        page.locator("#radarUndo").click();
        page.waitForFunction("index => window.pendingRadarUndos[index]?.ready === true", index,
            new Page.WaitForFunctionOptions().setTimeout(20_000));
        assertTrue((Boolean) page.evaluate("index => window.pendingRadarUndos[index].ok", index));
    }

    private void releaseDelayedUndo(int index, String mode) {
        page.evaluate("""
            async ([index, mode]) => {
                const request = window.pendingRadarUndos[index];
                if (mode === 'failure') request.fail();
                else if (mode === 'invalid') request.invalid();
                else request.release();
                await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
            }
            """, java.util.List.of(index, mode));
    }

    private void assertInspectionInvalidated() {
        assertTrue(page.locator("#radarStatus").innerText().contains("Radar erneut berechnen"));
        assertFalse(page.locator("#radarApply").isEnabled());
        assertEquals(0, page.locator("#radarTree .radar-move-point").count());
        assertEquals(0, page.locator("#radarCandidateRows [data-row-candidate]").count());
    }

    private String selectAddZeroCandidate() {
        Locator button = page.locator("#radarCandidateRows tr")
            .filter(new Locator.FilterOptions().setHasText("ast_add_zero_right")).first().locator("button");
        String candidate = button.getAttribute("data-row-candidate");
        button.click();
        return candidate;
    }

    private void inspectExpression(String expression) {
        page.locator("#radarExpression").fill(expression);
        page.locator("#radarInspect").click();
        waitForRadarInspection();
    }

    private void delayRadarApplyResponses() {
        page.evaluate("""
            () => {
                const originalFetch = window.fetch;
                window.pendingRadarApplies = [];
                window.fetch = (url, options) => {
                    if (url !== '/api/rule-radar/apply') return originalFetch(url, options);
                    const request = {ready:false};
                    window.pendingRadarApplies.push(request);
                    return new Promise((resolve, reject) => {
                        originalFetch(url, options).then(async response => {
                            const body = await response.text();
                            request.ok = response.ok;
                            request.release = () => resolve({
                                ok:response.ok, statusText:response.statusText,
                                text:() => Promise.resolve(body)
                            });
                            request.fail = () => reject(new Error('obsolete transport failure'));
                            request.ready = true;
                        }).catch(reject);
                    });
                };
            }
            """);
    }

    private void waitForDelayedApply(int index) {
        page.waitForFunction("index => window.pendingRadarApplies[index]?.ready === true", index,
            new Page.WaitForFunctionOptions().setTimeout(20_000));
        assertTrue((Boolean) page.evaluate("index => window.pendingRadarApplies[index].ok", index));
    }

    private void releaseDelayedApply(int index, boolean fail) {
        page.evaluate("""
            async ([index, fail]) => {
                const request = window.pendingRadarApplies[index];
                if (fail) request.fail(); else request.release();
                await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
            }
            """, java.util.List.of(index, fail));
    }

    private void waitForRadarInspection() {
        page.waitForFunction(
            "() => { const s = document.querySelector('#radarStatus');"
                + " return s && !s.textContent.includes('werden im Backend berechnet'); }",
            null,
            new Page.WaitForFunctionOptions().setTimeout(20_000));
    }

    @Test
    void onlyLatestRadarSearchCanPublishItsGraphOrError() {
        page.locator("#radarSearchDepth").fill("1");
        page.locator("#radarSearchStates").fill("4");
        page.locator("#radarSearchMoves").fill("8");
        delayRadarSearchResponses();

        startDelayedRadarSearch("(y + 1)^2 + 0", 0);
        startDelayedRadarSearch("(z + 1)^2 + 0", 1);
        releaseRadarSearch(1, false);
        page.waitForSelector("#radarSearchGraph .radar-search-state");
        String latestGraph = page.locator("#radarSearchGraph").innerText();
        String latestSummary = page.locator("#radarSearchSummary").innerText();
        assertTrue(latestGraph.contains("z"));
        releaseRadarSearch(0, false);
        assertEquals(latestGraph, page.locator("#radarSearchGraph").innerText());
        assertEquals(latestSummary, page.locator("#radarSearchSummary").innerText());

        startDelayedRadarSearch("(y + 1)^2 + 0", 2);
        assertEquals(0, page.locator("#radarSearchGraph .radar-search-state").count());
        startDelayedRadarSearch("(z + 1)^2 + 0", 3);
        releaseRadarSearch(3, false);
        page.waitForSelector("#radarSearchGraph .radar-search-state");
        latestGraph = page.locator("#radarSearchGraph").innerText();
        latestSummary = page.locator("#radarSearchSummary").innerText();
        releaseRadarSearch(2, true);
        assertEquals(latestGraph, page.locator("#radarSearchGraph").innerText());
        assertEquals(latestSummary, page.locator("#radarSearchSummary").innerText());

        startDelayedRadarSearch("(w + 1)^2 + 0", 4);
        releaseRadarSearch(4, true);
        assertTrue(page.locator("#radarSearchSummary").innerText().contains("controlled search failure"));
        assertEquals(0, page.locator("#radarSearchGraph .radar-search-state").count());

        startDelayedRadarSearch("(y + 1)^2 + 0", 5);
        releaseRadarSearch(5, false);
        page.waitForSelector("#radarSearchGraph .radar-search-state");
        assertTrue(page.locator("#radarSearchGraph").innerText().contains("y"));
    }

    @Test
    void editingSearchInputsInvalidatesPendingAndCompletedGraphs() {
        page.locator("#radarSearchDepth").fill("1");
        page.locator("#radarSearchStates").fill("4");
        page.locator("#radarSearchMoves").fill("8");
        delayRadarSearchResponses();

        startDelayedRadarSearch("(y + 1)^2 + 0", 0);
        page.locator("#radarExpression").fill("(z + 1)^2 + 0");
        assertSearchInvalidated();
        releaseRadarSearch(0, false);
        assertSearchInvalidated();

        startDelayedRadarSearch("(z + 1)^2 + 0", 1);
        page.locator("#radarAssumptions").fill("z != 0");
        assertSearchInvalidated();
        releaseRadarSearch(1, true);
        assertSearchInvalidated();

        startDelayedRadarSearch("(z + 1)^2 + 0", 2);
        releaseRadarSearch(2, false);
        page.waitForSelector("#radarSearchGraph .radar-search-state");
        page.locator("#radarSearchDepth").fill("2");
        assertSearchInvalidated();

        startDelayedRadarSearch("(z + 1)^2 + 0", 3);
        releaseRadarSearch(3, false);
        page.waitForSelector("#radarSearchGraph .radar-search-state");
        page.locator("#radarKnowledgeProfile").selectOption("ALL");
        assertSearchInvalidated();

        page.locator("#radarKnowledgeProfile").selectOption("CORE");
        startDelayedRadarSearch("(z + 1)^2 + 0", 4);
        releaseRadarSearch(4, false);
        page.waitForSelector("#radarSearchGraph .radar-search-state");
        assertTrue(page.locator("#radarSearchGraph").innerText().contains("z"));
    }

    private void assertSearchInvalidated() {
        assertTrue(page.locator("#radarSearchSummary").innerText().contains("Suchgraph erneut erzeugen"));
        assertEquals(0, page.locator("#radarSearchGraph button").count());
    }

    private void delayRadarSearchResponses() {
        page.evaluate("""
            () => {
                const originalFetch = window.fetch;
                window.pendingRadarSearches = [];
                window.fetch = (url, options) => {
                    if (url !== '/api/rule-radar/search') return originalFetch(url, options);
                    const request = {ready:false};
                    window.pendingRadarSearches.push(request);
                    return new Promise((resolve, reject) => {
                        originalFetch(url, options).then(async response => {
                            const body = await response.text();
                            request.ok = response.ok;
                            request.release = () => resolve(new Response(body, {
                                status:response.status, statusText:response.statusText
                            }));
                            request.fail = () => reject(new Error('controlled search failure'));
                            request.ready = true;
                        }).catch(reject);
                    });
                };
            }
            """);
    }

    private void startDelayedRadarSearch(String expression, int index) {
        page.locator("#radarExpression").fill(expression);
        page.locator("#radarRunSearch").click();
        page.waitForFunction("index => window.pendingRadarSearches[index]?.ready === true", index,
            new Page.WaitForFunctionOptions().setTimeout(20_000));
        assertTrue((Boolean) page.evaluate("index => window.pendingRadarSearches[index].ok", index));
    }

    private void releaseRadarSearch(int index, boolean fail) {
        page.evaluate("""
            async ([index, fail]) => {
                const request = window.pendingRadarSearches[index];
                if (fail) request.fail(); else request.release();
                await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
            }
            """, java.util.List.of(index, fail));
    }
}
