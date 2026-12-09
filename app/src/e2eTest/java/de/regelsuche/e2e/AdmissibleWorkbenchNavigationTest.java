package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.TimeoutError;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Exercises navigation ordering without starting a browser or an HTTP server. */
class AdmissibleWorkbenchNavigationTest {
    private static final String ORIGIN = "http://127.0.0.1:12345/static/";
    private static final String NETWORK_CHANGED = "Page.navigate: net::ERR_NETWORK_CHANGED";
    private static final String ERROR_PAGE = "Navigation interrupted by chrome-error://chromewebdata/";

    @Test void closesFailedTargetBeforeCreatingReplacementAndReturnsReplacement() {
        var first = new StubPage();
        var second = new StubPage();
        var replacements = new AtomicInteger();
        first.navigate = () -> {
            // Reusing this target exposes the late error-page navigation seen in CI.
            throw new PlaywrightException(first.navigations == 1 ? NETWORK_CHANGED : ERROR_PAGE);
        };

        Page result = open(first, replacement(first, second, replacements));

        assertSame(second.page, result);
        assertEquals(1, first.navigations);
        assertEquals(1, second.navigations);
        assertEquals(1, replacements.get());
        assertFalse(second.closed);
        assertTrue(second.requestFailures.isEmpty(), "Temporary detector must be removed after success");
    }

    @Test void propagatesSecondNavigationFailureWithoutAnotherReplacement() {
        for (String message : List.of(NETWORK_CHANGED, ERROR_PAGE)) {
            var first = new StubPage();
            var second = new StubPage();
            var replacements = new AtomicInteger();
            var failure = new PlaywrightException(message);
            first.navigate = () -> { throw new PlaywrightException(NETWORK_CHANGED); };
            second.navigate = () -> { throw failure; };

            assertSame(failure, assertThrows(PlaywrightException.class,
                () -> open(first, replacement(first, second, replacements))));

            assertEquals(1, replacements.get());
            assertEquals(1, second.navigations);
            assertEquals(0, second.reloads);
            assertTrue(second.requestFailures.isEmpty());
        }
    }

    @Test void neverRetriesOtherNavigationFailures() {
        for (PlaywrightException failure : List.of(
                new PlaywrightException("Page.navigate: net::ERR_CONNECTION_REFUSED"),
                new PlaywrightException("Page.navigate: net::ERR_HTTP_RESPONSE_CODE_FAILURE"),
                new PlaywrightException(ERROR_PAGE),
                new TimeoutError("Page.navigate: Timeout 30000ms exceeded"))) {
            var first = new StubPage();
            first.navigate = () -> { throw failure; };

            assertSame(failure, assertThrows(PlaywrightException.class,
                () -> open(first, () -> { throw new AssertionError("Unexpected replacement"); })));

            assertEquals(1, first.navigations);
            assertFalse(first.closed);
            assertTrue(first.requestFailures.isEmpty());
        }
    }

    @Test void navigationRetryConsumesTheScriptReloadBudget() {
        var first = new StubPage();
        var second = new StubPage();
        var replacements = new AtomicInteger();
        first.navigate = () -> { throw new PlaywrightException(NETWORK_CHANGED); };
        second.navigate = second::interruptScript;

        AssertionError failure = assertThrows(AssertionError.class,
            () -> open(first, replacement(first, second, replacements)));

        assertTrue(failure.getMessage().contains("navigation and script load both interrupted"));
        assertEquals(1, replacements.get());
        assertEquals(0, second.reloads);
        assertTrue(second.requestFailures.isEmpty());
    }

    @Test void scriptInterruptionStillGetsOnlyOneReload() {
        var first = new StubPage();
        first.navigate = first::interruptScript;

        assertSame(first.page, open(first, () -> { throw new AssertionError("Unexpected replacement"); }));

        assertEquals(1, first.navigations);
        assertEquals(1, first.reloads);
        assertFalse(first.closed);
        assertTrue(first.requestFailures.isEmpty());
    }

    @Test void secondScriptInterruptionFailsWithoutAnotherReload() {
        var first = new StubPage();
        first.navigate = first::interruptScript;
        first.reload = first::interruptScript;

        AssertionError failure = assertThrows(AssertionError.class,
            () -> open(first, () -> { throw new AssertionError("Unexpected replacement"); }));

        assertTrue(failure.getMessage().contains("script load interrupted twice"));
        assertEquals(1, first.reloads);
        assertTrue(first.requestFailures.isEmpty());
    }

    private static Page open(StubPage first, Supplier<Page> replacement) {
        return new AdmissibleWorkbenchBrowserTest().openWorkbench(first.page, ORIGIN, replacement);
    }

    private static Supplier<Page> replacement(StubPage first, StubPage second, AtomicInteger replacements) {
        return () -> {
            assertTrue(first.closed, "Failed target must close before a replacement is created");
            assertTrue(first.requestFailures.isEmpty(), "Detach temporary detector before closing its target");
            replacements.incrementAndGet();
            return second.page;
        };
    }

    private static final class StubPage {
        private final List<Consumer<Request>> requestFailures = new ArrayList<>();
        private Runnable navigate = () -> {};
        private Runnable reload = () -> {};
        private int navigations;
        private int reloads;
        private boolean closed;
        private final Page page = (Page) Proxy.newProxyInstance(Page.class.getClassLoader(),
            new Class<?>[] {Page.class}, (proxy, method, arguments) -> {
                switch (method.getName()) {
                    case "navigate" -> {
                        assertFalse(closed, "Cannot navigate a closed target");
                        assertEquals(ORIGIN + "admissible-workbench.html", arguments[0]);
                        navigations++;
                        navigate.run();
                    }
                    case "reload" -> { reloads++; reload.run(); }
                    case "close" -> {
                        assertTrue(requestFailures.isEmpty(), "Detach temporary detector before close");
                        closed = true;
                    }
                    case "onRequestFailed" -> requestFailures.add(requestListener(arguments[0]));
                    case "offRequestFailed" -> requestFailures.remove(arguments[0]);
                    case "evaluate" -> { return Map.of("status", "fixture", "error", "", "errorHidden", true); }
                    default -> throw new AssertionError("Unexpected Page call: " + method.getName());
                }
                return null;
            });

        private void interruptScript() {
            Request failed = (Request) Proxy.newProxyInstance(Request.class.getClassLoader(),
                new Class<?>[] {Request.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "resourceType" -> "script";
                    case "url" -> ORIGIN + "admissible-workbench.js";
                    case "failure" -> "net::ERR_NETWORK_CHANGED";
                    default -> throw new AssertionError("Unexpected Request call: " + method.getName());
                });
            List.copyOf(requestFailures).forEach(listener -> listener.accept(failed));
        }

        @SuppressWarnings("unchecked")
        private static Consumer<Request> requestListener(Object value) {
            return (Consumer<Request>) value;
        }
    }
}
