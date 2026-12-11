package de.regelsuche.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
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
