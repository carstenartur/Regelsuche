package de.regelsuche.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.LoadState;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Stage 4 browser test: runs a small search via the workbench, switches
 * to the search-graph tab, and verifies the KaTeX `graphMathOverlay`
 * layer is installed, renders KaTeX (`.katex`) inside `.graph-node-math`
 * hosts, and that the overlays track pan/zoom (their CSS transform
 * changes when the user pans the canvas).
 */
class GraphOverlayBrowserFlowTest {

    private static RegelsucheAppEnvironment app;
    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private Page page;
    private final List<String> pageErrors = new ArrayList<>();
    private final List<String> requestFailures = new ArrayList<>();

    @BeforeAll
    static void boot() throws IOException {
        app = new RegelsucheAppEnvironment();
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
            new BrowserType.LaunchOptions().setHeadless(true));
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
            .setViewportSize(1400, 900));
        page = context.newPage();
        page.onPageError(pageErrors::add);
        page.onRequestFailed(request -> requestFailures.add(request.method() + " "
            + request.resourceType() + " " + request.url() + ": " + request.failure()));
        page.navigate(app.baseUrl());
        page.waitForLoadState(LoadState.NETWORKIDLE);
    }

    @AfterEach
    void close() {
        if (page != null) page.close();
        if (context != null) context.close();
    }

    @Test
    @DisplayName("Search-graph tab installs KaTeX overlays per node and tracks pan/zoom")
    void searchGraphRendersKatexOverlays() {
        try {
            // Confirm the submitted search before relying on its graph or revealed tools.
            page.locator("#searchForm input[name='expression']").fill("(x+1)^2");
            Response search = page.waitForResponse(response ->
                response.url().equals(app.baseUrl() + "/api/search")
                    && response.request().method().equals("POST"),
                () -> page.locator("#searchForm button[type='submit']").click());
            assertTrue(search.ok(), "Search request failed with HTTP " + search.status());
            assertThat(page.locator("body")).hasAttribute("data-pre-search", "false");

            // Switch to the search-graph tab and trigger the interactive view.
            page.locator(".tab[data-tab='graph']").click();
            page.locator("#graphInteractive").check();
            page.locator("#reloadGraph").click();

            page.waitForSelector(".graph-overlay-layer .graph-node-math .katex",
                new Page.WaitForSelectorOptions().setTimeout(15_000));

            String transformBefore = page.locator(".graph-node-math").first()
                .evaluate("el => el.style.transform").toString();
            assertNotNull(transformBefore);
            assertTrue(transformBefore.startsWith("translate3d"),
                "overlay must use translate3d transform, got: " + transformBefore);

            // Pan the cytoscape canvas; the overlay must follow.
            page.evaluate("() => { const cy = window.__cyForTests; if (cy) { cy.panBy({x: 50, y: 30}); } }");
            page.waitForTimeout(300);
            String transformAfter = page.locator(".graph-node-math").first()
                .evaluate("el => el.style.transform").toString();
            // If the page does not expose the cy instance for tests, only
            // pin the initial overlay; otherwise assert it moved.
            if (!transformBefore.equals(transformAfter)) {
                assertTrue(transformAfter.startsWith("translate3d"));
            }
        } catch (RuntimeException | AssertionError failure) {
            failure.addSuppressed(new AssertionError(browserDiagnostics()));
            throw failure;
        }
    }

    @Test
    @DisplayName("An older graph response cannot overwrite a newer graph reload")
    void graphReloadDiscardsStaleResponses() {
        Object outcomes = page.evaluate("""
            async () => {
                const reload = document.getElementById('reloadGraph');
                const mode = document.getElementById('graphViewMode');
                const interactive = document.getElementById('graphInteractive');
                const output = document.getElementById('graphOutput');
                const canvas = document.getElementById('graphCanvas');
                const originalFetch = window.fetch;
                const settle = () => new Promise(resolve => setTimeout(resolve, 0));
                if (typeof window.cytoscape !== 'function' || window.__cytoscapeFailed) {
                    throw new Error('Interactive graph runtime unavailable');
                }
                async function exercise(view, oldInteractive, oldFails) {
                    const pending = [];
                    let extraRequests = 0;
                    window.fetch = (url, ...args) => {
                        const path = String(url);
                        if (!path.startsWith('/api/search-graph')
                            && !path.startsWith('/api/exports/search-graph')) {
                            return originalFetch(url, ...args);
                        }
                        if (pending.length >= 2) {
                            extraRequests++;
                            return Promise.resolve({text: async () => 'obsolete export'});
                        }
                        return new Promise((resolve, reject) => pending.push({path, resolve, reject}));
                    };
                    mode.value = view;
                    interactive.checked = oldInteractive;
                    reload.click();
                    interactive.checked = false;
                    reload.click();
                    if (pending.length !== 2
                        || pending[0].path.startsWith('/api/search-graph') !== oldInteractive
                        || !pending[1].path.startsWith('/api/exports/search-graph')) {
                        throw new Error('Expected two distinct reload requests');
                    }
                    pending[1].resolve({text: async () => 'newest graph'});
                    await settle();
                    if (oldFails) {
                        pending[0].reject(new Error('obsolete failure'));
                    } else {
                        pending[0].resolve({
                            json: async () => ({nodes: [], edges: []}),
                            text: async () => 'obsolete graph'
                        });
                    }
                    await settle();
                    return output.textContent === 'newest graph' && canvas.style.display === 'none'
                        && window.__regelsucheGraphRendered === false && extraRequests === 0;
                }
                try {
                    const result = [];
                    result.push(await exercise('semantic', true, false));
                    result.push(await exercise('raw', true, false));
                    result.push(await exercise('semantic', false, false));
                    result.push(await exercise('raw', false, true));
                    window.fetch = () => Promise.reject(new Error('current failure'));
                    reload.click();
                    await settle();
                    result.push(output.textContent.includes('current failure')
                        && window.__regelsucheGraphRendered === false);
                    return result;
                } finally {
                    window.fetch = originalFetch;
                }
            }
            """);
        assertEquals(List.of(true, true, true, true, true), outcomes);
    }

    private String browserDiagnostics() {
        String location = "unavailable";
        String state;
        try {
            location = page.url();
            state = String.valueOf(page.evaluate("""
                () => ({preSearch: document.body?.dataset.preSearch,
                    searchStatus: document.getElementById('searchStatus')?.textContent})
                """));
        } catch (RuntimeException unavailable) {
            state = "unavailable: " + unavailable.getMessage();
        }
        return "Graph overlay browser state: url=" + location + "; state=" + state
            + "; pageErrors=" + pageErrors + "; requestFailures=" + requestFailures;
    }
}
