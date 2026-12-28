package de.regelsuche.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Serves the actual Pages entry at its project prefix, using the existing browser worker. */
class PublicHomepageBrowserTest {
    private static Path root;
    private static HttpServer server;
    private static Playwright playwright;
    private static Browser browser;
    private static String baseUrl;

    @BeforeAll
    static void start() throws Exception {
        root = repositoryRoot();
        Map<String, byte[]> pages = Map.of(
            "/Regelsuche/", Files.readAllBytes(root.resolve("docs/index.html")),
            "/Regelsuche/demos/recorded-discovery.html",
                Files.readAllBytes(root.resolve("docs/demos/recorded-discovery.html")));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                byte[] content = pages.get(exchange.getRequestURI().getPath());
                if (content == null) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(200, content.length);
                exchange.getResponseBody().write(content);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/Regelsuche/";
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterAll
    static void stop() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        if (server != null) server.stop(0);
    }

    @ParameterizedTest
    @ValueSource(ints = {320, 390, 1280})
    void visitorsCanReachBothLanguagesTutorialsAndTheDemoWithoutHorizontalScrolling(int width) throws Exception {
        try (var context = browser.newContext(new Browser.NewContextOptions().setViewportSize(width, 900))) {
            Page page = context.newPage();
            // The worker serves the real pages locally. Live status badges must not
            // hold the load event open while the external services are unavailable.
            page.route(Pattern.compile("^https://(?:github[.]com/carstenartur/Regelsuche/actions/workflows/"
                    + "gradle[.]yml/badge[.]svg|img[.]shields[.]io/endpoint)[?]"), route -> route.abort());
            List<String> errors = new ArrayList<>();
            page.onPageError(errors::add);
            assertEquals(200, page.navigate(baseUrl).status());
            assertThat(page.locator("h1")).hasText("See how a result is found.");
            assertThat(page.locator(".badges img")).hasCount(4);
            assertEquals("en", page.locator("html").getAttribute("lang"));
            assertEquals("de", page.locator("#deutsch").getAttribute("lang"));
            assertTrue((Boolean) page.evaluate(
                "document.documentElement.scrollWidth <= window.innerWidth"), "Horizontal overflow at " + width);

            page.keyboard().press("Tab");
            assertThat(page.locator(".skip")).isFocused();
            assertThat(page.locator(".skip")).isVisible();
            page.keyboard().press("Enter");
            assertThat(page).hasURL(baseUrl + "#main");
            assertThat(page.locator("#main")).isFocused();
            for (String tutorial : List.of("symbolic-exploration", "equation-discovery", "checked-java-plans")) {
                assertThat(page.locator(".cards a[href='https://github.com/carstenartur/Regelsuche/blob/main/docs/tutorials/"
                    + tutorial + ".md']")).isVisible();
            }
            assertThat(page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Start with the Java SDK").setExact(true)))
                .hasAttribute("href", "https://github.com/carstenartur/Regelsuche/blob/main/docs/start-here.md");

            Path reports = root.resolve("app/build/reports/public-homepage");
            Files.createDirectories(reports);
            page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                .setPath(reports.resolve("homepage-" + width + ".png")));
            page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Deutsch").setExact(true)).click();
            assertThat(page).hasURL(baseUrl + "#deutsch");
            page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Aufgezeichnete Demo öffnen").setExact(true)).click();
            assertEquals(baseUrl + "demos/recorded-discovery.html", page.url());
            assertThat(page.locator("h1")).hasCount(1);
            assertEquals(List.of(), errors, "Public entry or demo script errors");
        }
    }

    private static Path repositoryRoot() {
        String configured = System.getProperty("regelsuche.repositoryRoot");
        if (configured != null) return Path.of(configured);
        for (Path candidate = Path.of("").toAbsolutePath().normalize(); candidate != null;
                candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("pom.xml"))
                    && Files.isRegularFile(candidate.resolve("README.md"))) return candidate;
        }
        throw new IllegalStateException("Could not locate the repository root");
    }
}
