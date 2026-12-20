package de.regelsuche.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.LoadState;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OpenApiBrowserFlowTest {
    private static RegelsucheAppEnvironment app;
    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private Page page;
    private List<String> externalRequests;

    @BeforeAll
    static void boot() throws IOException {
        app = new RegelsucheAppEnvironment();
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterAll
    static void shutdown() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        if (app != null) app.close();
    }

    @BeforeEach
    void open() {
        externalRequests = new ArrayList<>();
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1440, 1000));
        page = context.newPage();
        context.route("**/*", route -> {
            String url = route.request().url();
            if (url.startsWith(app.baseUrl() + "/")) {
                route.resume();
            } else {
                externalRequests.add(url);
                route.abort();
            }
        });
        page.navigate(app.baseUrl() + "/static/openapi/index.html");
        page.waitForLoadState(LoadState.NETWORKIDLE);
        page.waitForFunction("() => document.querySelector('#swagger-ui')?.dataset.state === 'ready'");
    }

    @AfterEach
    void close() {
        if (page != null) page.close();
        if (context != null) context.close();
    }

    @Test
    void servesAllPinnedBytesAndDecodesEveryMathFontWithoutExternalNetwork() throws IOException {
        String manifest;
        try (var source = Objects.requireNonNull(getClass().getResourceAsStream("/web/vendor-sha256.txt"))) {
            manifest = new String(source.readAllBytes(), StandardCharsets.US_ASCII);
        }
        page.navigate(app.baseUrl() + "/");
        page.waitForFunction("() => window.katex && window.cytoscape && window.renderMathInElement");
        assertEquals("0.18.11", page.evaluate("() => katex.version"));
        assertEquals("3.35.0", page.evaluate("() => cytoscape.version"));
        page.locator("[data-tab='help']").click();
        page.locator("a[href='/static/vendor-notices.html']").click();
        assertTrue(page.getByText("SIL Open Font License 1.1").isVisible());
        assertEquals(manifest, page.evaluate("async () => (await fetch('vendor-sha256.txt')).text()"));
        Object fonts = page.evaluate("""
            async manifest => {
                const css = await (await fetch('vendor/katex/katex.min.css')).text();
                const referencedFonts = new Set(Array.from(css.matchAll(/fonts\\/[\\w.-]+/g), m => 'vendor/katex/' + m[0]));
                let decoded = 0;
                for (const line of manifest.trim().split('\\n')) {
                    const [sha, path] = line.split('  ');
                    const response = await fetch(path);
                    if (!response.ok) throw new Error(path + ' HTTP ' + response.status);
                    const bytes = await response.arrayBuffer();
                    const hash = new Uint8Array(await crypto.subtle.digest('SHA-256', bytes));
                    if (Array.from(hash, b => b.toString(16).padStart(2, '0')).join('') !== sha) {
                        throw new Error(path + ' SHA-256 differs');
                    }
                    if (path.includes('/fonts/')) {
                        if (!referencedFonts.delete(path)) throw new Error(path + ' missing from KaTeX CSS');
                        const face = await new FontFace('VerifiedFont' + decoded, bytes).load();
                        document.fonts.add(face);
                        if (face.status !== 'loaded') throw new Error('Font decode failed: ' + path);
                        decoded++;
                    }
                }
                if (referencedFonts.size) throw new Error('Unlisted CSS fonts: ' + [...referencedFonts]);
                return decoded;
            }
            """, manifest);
        assertEquals(60, fonts);
        assertTrue(externalRequests.isEmpty(), externalRequests.toString());
    }

    @Test
    @DisplayName("Official Swagger UI renders the complete API locally without external requests")
    void rendersOfflineSwaggerUiAndOpensProofJobContract() {
        assertTrue(externalRequests.isEmpty(), "Swagger UI must stay offline: " + externalRequests);
        assertEquals(1, page.locator("#swagger-ui[data-state='ready']").count());
        assertTrue(page.locator(".opblock").count() >= 45);
        assertTrue(page.locator(".opblock-tag").allTextContents().stream()
            .anyMatch(text -> text.contains("Search")));
        assertTrue(page.locator(".opblock-tag").allTextContents().stream()
            .anyMatch(text -> text.contains("Proof Jobs")));
        assertTrue(page.locator(".opblock-tag").allTextContents().stream()
            .anyMatch(text -> text.contains("Rule Radar")));

        Locator filter = page.locator(".operation-filter-input");
        assertEquals(1, filter.count());
        Locator visibleSections = page.locator(".opblock-tag-section:visible");
        int unfilteredSectionCount = visibleSections.count();
        assertTrue(unfilteredSectionCount > 1, "Swagger UI must render multiple sections before filtering");
        filter.fill("Proof Jobs");
        // React may defer rendering the filtered tag list. Wait for the intended
        // state, not for the already true condition that some tags are present.
        assertThat(visibleSections).hasCount(1);
        assertThat(visibleSections).containsText("Proof Jobs");
        filter.fill("");
        assertThat(visibleSections).hasCount(unfilteredSectionCount);

        Locator submitJob = page.locator(".opblock")
            .filter(new Locator.FilterOptions().setHasText("submitProofJob"));
        assertEquals(1, submitJob.count());
        assertTrue(submitJob.innerText().contains("/api/proof/jobs"));
        submitJob.locator(".opblock-summary").click();
        page.waitForFunction("() => Array.from(document.querySelectorAll('.opblock'))"
            + ".some(block => {"
            + " const text = block.textContent || '';"
            + " return text.includes('submitProofJob')"
            + " && block.querySelector('.opblock-body')"
            + " && text.includes('leftPattern')"
            + " && text.includes('201')"
            + " && text.includes('400');"
            + "})");
        String contract = submitJob.innerText();
        assertTrue(contract.contains("leftPattern"));
        assertTrue(contract.contains("201"));
        assertTrue(contract.contains("400"));
    }
}
