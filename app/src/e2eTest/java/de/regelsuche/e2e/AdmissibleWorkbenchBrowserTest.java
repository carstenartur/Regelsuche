package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.TimeoutError;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Real HTTP, worker and browser file import; no mocked solver or worker. */
class AdmissibleWorkbenchBrowserTest {
    private static RegelsucheAppEnvironment app;
    private static Playwright playwright;
    private static Browser browser;
    private BrowserContext context;
    private Page page;
    private final List<String> errors = new ArrayList<>();
    private final List<String> writes = new ArrayList<>();
    private final List<String> lifecycle = new ArrayList<>();
    private final List<String> requestFailures = new ArrayList<>();
    private final Consumer<Request> recordWrites = request -> {
        if (!request.method().equals("GET")) writes.add(request.url());
    };
    @TempDir Path temporary;

    @BeforeAll static void boot() throws IOException {
        app = new RegelsucheAppEnvironment();
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
    }
    @AfterAll static void stop() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        if (app != null) app.close();
    }
    @BeforeEach void open() {
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1440, 1050));
        page = openWorkbench(newObservedPage(), app.baseUrl() + "/static/", this::newObservedPage);
    }
    @AfterEach void close() {
        try {
            assertTrue(errors.isEmpty(), errors.toString());
            assertTrue(writes.isEmpty(), "Local import must not upload files: " + writes);
        } finally { if (context != null) context.close(); }
    }
    private void observe(Page observed) {
        observed.onPageError(errors::add);
        observed.onRequestFailed(request -> record(requestFailures,
            request.method() + " " + request.url() + ": " + request.failure()));
        observed.onWorker(worker -> {
            record(lifecycle, "worker created: " + worker.url());
            worker.onClose(closed -> record(lifecycle, "worker closed: " + closed.url()));
        });
        observed.onLoad(loaded -> record(lifecycle, "page loaded: " + loaded.url()));
        observed.onCrash(crashed -> record(lifecycle, "page crashed: " + crashed.url()));
        observed.onClose(closed -> record(lifecycle, "page closed: " + closed.url()));
    }

    private Page newObservedPage() {
        Page observed = context.newPage();
        observe(observed);
        observed.onRequest(recordWrites);
        return observed;
    }

    Page openWorkbench(Page target, String origin, Supplier<Page> replacement) {
        return openWorkbench(target, origin, replacement, false);
    }

    private Page openWorkbench(Page target, String origin, Supplier<Page> replacement, boolean retryUsed) {
        var scriptInterrupted = new AtomicBoolean();
        Consumer<Request> detectNetworkChange = request -> {
            if ("script".equals(request.resourceType())
                    && request.url().startsWith(origin + "admissible-")
                    && "net::ERR_NETWORK_CHANGED".equals(request.failure())) {
                scriptInterrupted.set(true);
            }
        };
        target.onRequestFailed(detectNetworkChange);
        try {
            String url = origin + "admissible-workbench.html";
            boolean retryNavigation = false;
            try {
                target.navigate(url);
            } catch (PlaywrightException failure) {
                // Chromium may interrupt the top-level navigation while its
                // network interface changes. Retry only this specific transport
                // error, once; never retry server, page, or assertion failures.
                if (retryUsed || !isInterruptedNavigation(failure)) throw failure;
                record(lifecycle, "one retry after net::ERR_NETWORK_CHANGED during navigation");
                retryNavigation = true;
            }
            if (!retryNavigation) {
                if (scriptInterrupted.getAndSet(false)) {
                    assertFalse(retryUsed,
                        () -> "Workbench navigation and script load both interrupted. " + diagnostics(target));
                    target.reload();
                }
                assertFalse(scriptInterrupted.get(), () -> "Workbench script load interrupted twice. " + diagnostics(target));
                return target;
            }
        } catch (PlaywrightException failure) {
            // Keep the original failure and provide the real transport message
            // in CI logs; the Gradle test summary otherwise omits this detail.
            System.err.println("Workbench navigation failed: " + failure.getMessage()
                + "; " + diagnostics(target));
            throw failure;
        } finally {
            target.offRequestFailed(detectNetworkChange);
        }
        // The failed navigation can still commit chrome-error://chromewebdata/.
        // Close its target before retrying so that late commit cannot interrupt
        // the replacement page. Keep the same context and all recorded events.
        target.close();
        return openWorkbench(replacement.get(), origin, replacement, true);
    }

    private static boolean isInterruptedNavigation(PlaywrightException failure) {
        return failure.getMessage() != null && failure.getMessage().contains("net::ERR_NETWORK_CHANGED");
    }

    @Test void navigationRetryAcceptsOnlyTheKnownTransientTransportError() {
        assertTrue(isInterruptedNavigation(new PlaywrightException("Page.navigate: net::ERR_NETWORK_CHANGED")));
        assertFalse(isInterruptedNavigation(new PlaywrightException("Page.navigate: net::ERR_CONNECTION_REFUSED")));
        assertFalse(isInterruptedNavigation(new PlaywrightException("Page.navigate: Timeout 30000ms exceeded")));
    }

    private static void record(List<String> events, String event) {
        if (events.size() == 100) events.removeFirst();
        events.add(java.time.Instant.now() + " " + event);
    }
    private void awaitCertificates(Page observed, int count) {
        String expected = count + " Optimalitätszertifikate";
        try {
            observed.waitForFunction("""
                expected => document.querySelector('#status').textContent.includes(expected)
                    || !document.querySelector('#error').hidden
                """, expected);
        } catch (TimeoutError timeout) {
            throw certificateFailure(observed, "Certificate completion timed out. ", timeout);
        }
        if (!observed.locator("#status").innerText().contains(expected)) {
            throw certificateFailure(observed, "Expected " + expected + ". ", null);
        }
    }
    private AssertionError certificateFailure(Page observed, String prefix, Throwable cause) {
        String message = prefix + diagnostics(observed);
        System.err.println(message);
        return new AssertionError(message, cause);
    }
    private String diagnostics(Page observed) {
        String state;
        try {
            state = String.valueOf(observed.evaluate("""
                () => ({status: document.querySelector('#status').textContent,
                    error: document.querySelector('#error').textContent,
                    errorHidden: document.querySelector('#error').hidden})
                """));
        } catch (RuntimeException unavailable) {
            state = "Page state unavailable: " + unavailable;
        }
        return state + "; pageErrors=" + errors + "; requestFailures=" + requestFailures
            + "; lifecycle=" + lifecycle;
    }
    private void example() {
        page.locator("#example").click();
        awaitCertificates(page, 1);
    }
    private Path fixture() throws IOException {
        try (var raw = getClass().getResourceAsStream("/admissible/ci-window-128.json.gz")) {
            if (raw == null) throw new IOException("missing retained CI fixture");
            try (var input = new GZIPInputStream(raw)) {
                Path path = temporary.resolve("workbench.json");
                Files.write(path, input.readAllBytes());
                return path;
            }
        }
    }
    private void importFixture() throws IOException {
        page.locator("#bundle").setInputFiles(fixture());
        awaitCertificates(page, 2);
    }

    @Test void opensFromMainWorkbenchWithoutDiscardingExpression() throws IOException {
        // The expression page legitimately POSTs AST inspections. The no-upload
        // contract applies to the experiment document, including its popup.
        page.offRequest(recordWrites);
        context.onPage(experiment -> {
            experiment.onRequest(recordWrites);
            observe(experiment);
        });
        page.navigate(app.baseUrl());
        page.locator("input[name=expression]").fill("x + 7");
        Page experiment = page.waitForPopup(() -> page.locator("#openAdmissibleWorkbench").click());
        try {
            experiment.waitForLoadState();
            assertTrue(experiment.url().endsWith("/static/admissible-workbench.html"));
            assertEquals(Boolean.TRUE, experiment.evaluate("window.opener === null"));
            experiment.locator("#example").click();
            awaitCertificates(experiment, 1);
            experiment.locator("#bundle").setInputFiles(fixture());
            awaitCertificates(experiment, 2);
            assertEquals(2, experiment.locator("#comparisons tr").count());
            assertEquals("x + 7", page.locator("input[name=expression]").inputValue());

            // Negative control: a real deliberate POST from this exact popup
            // must be observed. Do not whitelist an API path or disable the guard.
            assertTrue(writes.isEmpty(), "Import attempted a write: " + writes);
            String probe = app.baseUrl() + "/static/admissible-workbench.html?upload-probe";
            experiment.evaluate("url => fetch(url, {method: 'POST', body: 'probe'}).then(() => null)", probe);
            assertEquals(List.of(probe), writes);
            writes.clear(); // Remove only the asserted, intentionally injected probe.
        } finally { experiment.close(); }
    }

    @Test void exploreAllSmallAlternativesAndReturn() {
        example();
        assertEquals(9, page.locator("#offsets span").count());
        page.locator("#branches button").click();
        assertEquals(5, page.locator("#offsets span").count());
        assertEquals(2, page.locator("#branches button").count());
        page.locator("#branches button").first().focus();
        page.keyboard().press("Enter");
        assertTrue(page.locator("#explanation").innerText().contains("nicht verbessern"));
        page.locator("#back").click();
        page.locator("#branches button").last().click();
        assertEquals(3, page.locator("#offsets span").count());
        page.locator("#root").click();
        assertEquals(9, page.locator("#offsets span").count());
    }
    @Test void importsRealCiProofsAndSwitchesStrategy() throws IOException {
        importFixture();
        assertEquals(2, page.locator("#comparisons tr").count());
        page.locator("#run").selectOption("1");
        assertTrue(page.locator("#proofStatus").innerText().contains("Maximum 28"));
        assertTrue(page.locator("#scope").innerText().contains("importierte Angaben"));
        page.locator("#tamper").click();
        assertTrue(page.locator("#tamperStatus").innerText().contains("abgewiesen"));
        assertEquals(2, page.locator("#comparisons tr").count());
        Path screenshot = Path.of("build/reports/admissible-workbench/desktop.png");
        Files.createDirectories(screenshot.getParent());
        page.screenshot(new Page.ScreenshotOptions().setPath(screenshot).setFullPage(true));
    }
    @Test void rejectsCorruptionAndDropsPreviousGoodResult() throws IOException {
        example();
        Path file = fixture();
        String text = Files.readString(file, StandardCharsets.UTF_8);
        text = text.replaceFirst("admissible-cardinality/v1", "wrong-proof/v1");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        page.locator("#bundle").setInputFiles(file);
        page.waitForFunction("!document.querySelector('#error').hidden");
        assertTrue(page.locator("#result").isHidden());
        example();
        assertTrue(page.locator("#result").isVisible());
    }
    @Test void delayedFileReadCannotOverwriteNewerExample() throws IOException {
        page.evaluate("""
            () => {
                const original = File.prototype.text;
                File.prototype.text = function() {
                    const file = this;
                    return new Promise(resolve => {
                        window.releaseOldRead = async () => resolve(await original.call(file));
                    });
                };
            }
            """);
        page.locator("#bundle").setInputFiles(fixture());
        example();
        page.evaluate("window.releaseOldRead()");
        assertEquals(1, page.locator("#comparisons tr").count());
        page.locator("#clear").click();
        assertTrue(page.locator("#result").isHidden());
        assertTrue(page.locator("#status").innerText().contains("Zurückgesetzt"));
    }
    @Test void mobileLayoutAndKeyboardRemainUsable() throws IOException {
        page.setViewportSize(390, 844);
        example();
        assertEquals(Boolean.TRUE, page.evaluate("document.documentElement.scrollWidth <= innerWidth"));
        page.locator("#branches button").focus();
        page.keyboard().press("Enter");
        assertEquals(2, page.locator("#branches button").count());
        Path screenshot = Path.of("build/reports/admissible-workbench/mobile.png");
        Files.createDirectories(screenshot.getParent());
        page.screenshot(new Page.ScreenshotOptions().setPath(screenshot).setFullPage(true));
    }
    @Test void rejectsOversizeBeforeReading() throws IOException {
        Path large = temporary.resolve("large.json");
        Files.writeString(large, " ".repeat(8_000_001));
        page.locator("#bundle").setInputFiles(large);
        assertTrue(page.locator("#error").innerText().contains("8 MB"));
        assertFalse(page.locator("#result").isVisible());
    }
    private void deliverLocal(String text) {
        page.evaluate("text => window.dispatchEvent(new CustomEvent('admissible:local-result', {detail: text}))", text);
    }
    @Test void liveResultAndReimportPreserveExploratoryScope() throws IOException {
        String original = Files.readString(fixture());
        deliverLocal(original);
        awaitCertificates(page, 2);
        assertTrue(page.locator("#summary").innerText().contains("Neue explorative Aufgabe"));
        assertTrue(page.locator("#proofStatus").innerText().contains("Maximum 28"));
        String live = (String) page.evaluate("""
            text => {
                const old = JSON.parse(text);
                return JSON.stringify({schema: 'admissible-workbench/v2', scope: 'exploratory',
                    sourceManifestSha256: old.sourceManifestSha256, selectedPolicy: old.selectedPolicy, runs: old.runs});
            }
            """, original);
        Path file = temporary.resolve("live.json"); Files.writeString(file, live);
        page.locator("#clear").click(); page.locator("#bundle").setInputFiles(file);
        awaitCertificates(page, 2);
        assertTrue(page.locator("#summary").innerText().contains("Kein Trainings- oder zurückgehaltener Testfall"));
        example();
        assertTrue(page.locator("#summary").innerText().startsWith("Lehrbeispiel:"));
    }
    @Test void localResultCannotBypassTheIndependentWorker() throws IOException {
        String original = Files.readString(fixture());
        deliverLocal(original);
        awaitCertificates(page, 2);
        deliverLocal(original.replaceFirst("admissible-cardinality/v1", "wrong-proof/v1"));
        page.waitForFunction("!document.querySelector('#error').hidden");
        assertTrue(page.locator("#result").isHidden());
        page.evaluate("window.dispatchEvent(new CustomEvent('admissible:local-result', {detail: {ok: true}}))");
        assertTrue(page.locator("#error").innerText().contains("Ungültiges"));
        deliverLocal(" ".repeat(8_000_001));
        assertTrue(page.locator("#error").innerText().contains("zu großes"));
    }

    @Test void independentProofGuardsRunInTheBrowser() {
        Object result = page.evaluate("""
            () => {
                const a = AdmissibleProof;
                const bad = [a.example.replace('1ff:2\\n', ''),
                    a.example.replace('155:3', '155:4'),
                    a.example.replace('155:3', '1:2\\n155:3'),
                    a.example.replace('[0, 2, 6, 8]', '[0, 2, 4, 6, 8]')];
                return bad.every(text => { try { a.parseProof(text); return false; } catch (_) { return true; } });
            }
            """);
        assertEquals(Boolean.TRUE, result);
    }
}
