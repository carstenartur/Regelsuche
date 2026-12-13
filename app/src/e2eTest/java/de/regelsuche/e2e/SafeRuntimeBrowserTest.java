package de.regelsuche.e2e;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import de.regelsuche.json.JsonReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Real product controls, backend authority, downloaded evidence and fresh import. */
class SafeRuntimeBrowserTest {
    private static RegelsucheAppEnvironment app;
    private static Playwright playwright;
    private static Browser browser;
    private BrowserContext context;
    private Page page;
    private final List<String> errors = new ArrayList<>();
    @TempDir Path temporary;

    @BeforeAll static void boot() throws Exception {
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
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1360, 1000));
        page = context.newPage();
        page.onPageError(errors::add);
        page.navigate(app.baseUrl());
    }
    @AfterEach void close() {
        try { assertTrue(errors.isEmpty(), errors.toString()); }
        finally { context.close(); }
    }

    @Test void runtimeStatusDistinguishesSuccessfulReplayFromCompletedSearch() throws Exception {
        select("DIRECT_V1", "x+0", "ast_add_zero_right");
        page.locator("[name=runtimeWork]").fill("0");
        var response = page.waitForResponse(r -> r.url().endsWith("/api/search"), this::submit);
        assertEquals("BUDGET_INCONCLUSIVE", new ObjectMapper().readTree(response.text())
            .at("/evidence/status").asText());
        var status = page.locator("#searchStatus");
        assertEquals("status", status.getAttribute("class"));
        assertTrue(status.textContent().contains("Suchlauf unvollständig"), status.textContent());

        var download = page.waitForDownload(() -> page.locator("#runtimeExport").click());
        Path artifact = temporary.resolve("budget-status.json");
        download.saveAs(artifact);
        page.reload();
        page.locator("#runtimeImport").setInputFiles(artifact);
        page.waitForFunction("document.querySelector('#runtimeSummary').textContent.includes('Gesamter Replay bestätigt')");
        assertEquals("status", status.getAttribute("class"));
        assertTrue(status.textContent().contains("Runtime-Replay bestätigt"), status.textContent());
        assertTrue(status.textContent().contains("Suchlauf unvollständig"), status.textContent());
        assertFalse(page.locator("#runtimeExport").isDisabled());

        select("DIRECT_V1", "x+0", "ast_add_zero_right");
        page.locator("[name=runtimeWork]").fill("1000");
        var success = page.waitForResponse(r -> r.url().endsWith("/api/search"), this::submit);
        assertEquals("SUCCESS", new ObjectMapper().readTree(success.text()).at("/evidence/status").asText());
        assertEquals("status ok", status.getAttribute("class"));
        assertFalse(status.textContent().contains("Suchlauf unvollständig"), status.textContent());
    }

    @Test void explicitProfilesKeepGuardsVisibleAndExportReplaysAfterReload() throws Exception {
        assertEquals("", page.locator("#runtimeProfile").inputValue());
        select("SAFE_PREPARATION_V4", "4*x^2-y^2", "ast_square_difference_factor");
        submit();
        assertTrue(page.locator("#runtimeCandidates").textContent().contains("PREPARED"));
        assertTrue(page.locator("#runtimeSummary").textContent().contains("SAFE_PREPARATION_V4"));
        var download = page.waitForDownload(() -> page.locator("#runtimeExport").click());
        Path artifact = temporary.resolve("runtime.json"); download.saveAs(artifact);
        page.reload();
        page.locator("#runtimeImport").setInputFiles(artifact);
        page.waitForFunction("document.querySelector('#runtimeSummary').textContent.includes('Gesamter Replay bestätigt')");
        assertTrue(page.locator("#runtimeCandidates").textContent().contains("PREPARED"));
        Path forged = temporary.resolve("forged.json");
        Files.writeString(forged, Files.readString(artifact).replace("SAFE_PREPARATION_V4", "DIRECT_V1"));
        page.locator("#runtimeImport").setInputFiles(forged);
        page.waitForFunction("document.querySelector('#searchStatus').textContent.includes('Prüfung fehlgeschlagen')");
        assertTrue(page.locator("#runtimeExport").isDisabled());
        for (String profile : List.of("DIRECT_V1", "SAFE_PREPARATION_V4")) {
            select(profile, "1+(a/b)*(c/d)", "rational_multiply_fractions");
            var assumptions = openAssumptionText();
            assumptions.fill("b != 0\nd != 0");
            submit();
            assertTrue(page.locator("#runtimeCandidates").textContent().contains("Annahmen: b != 0, d != 0"));
            assumptions.fill("b != 0");
            submit();
            assertTrue(page.locator("#runtimeSummary").textContent().contains("UNSUPPORTED"));
            assertEquals("", page.locator("#runtimeCandidates").textContent());
        }
    }

    @Test void unsupportedRuleShowsItsRecordedReasonWithoutClaimingCandidateVerification() throws Exception {
        select("DIRECT_V1", "1+(a/b)*(c/d)", "rational_multiply_fractions");
        var assumptions = openAssumptionText();
        assumptions.fill("z ∈ Q");
        var response = page.waitForResponse(r -> r.url().endsWith("/api/search"), this::submit);
        var mapper = new ObjectMapper();
        var evidence = mapper.readTree(response.text()).required("evidence");
        assertEquals("UNSUPPORTED", evidence.required("status").asText());
        var outcome = evidence.required("outcomes").get(0);
        assertEquals("rational_multiply_fractions", outcome.required("id").asText());
        assertEquals("REQUIRED_ASSUMPTION_UNKNOWN", outcome.required("detailCode").asText());
        assertFalse(outcome.hasNonNull("candidate"));
        var summary = page.locator("#searchResultSummary");
        page.waitForCondition(() -> summary.innerText().contains("Laufstatus: UNSUPPORTED"));
        String unsupported = summary.innerText();
        assertFalse(page.locator("#searchOutput").isVisible());
        assertTrue(unsupported.contains("Eine erforderliche Voraussetzung ist ungeklärt."), unsupported);
        assertTrue(unsupported.contains(outcome.required("detailCode").asText()), unsupported);
        assertFalse(unsupported.contains("ihre Kandidaten mit den gebundenen Ausführungsregeln geprüft"), unsupported);
        assertFalse(unsupported.contains("Kein besserer Ausdruck"), unsupported);

        var download = page.waitForDownload(() -> page.locator("#runtimeExport").click());
        Path artifact = temporary.resolve("unsupported.json");
        download.saveAs(artifact);
        page.reload();
        page.locator("#runtimeImport").setInputFiles(artifact);
        page.waitForFunction("document.querySelector('#runtimeSummary').textContent.includes('Gesamter Replay bestätigt')");
        String replay = summary.innerText();
        assertTrue(replay.contains("frisch nachgerechnet"), replay);
        assertTrue(replay.contains(outcome.required("detailCode").asText()), replay);
        assertFalse(replay.contains("ihre Kandidaten mit den gebundenen Ausführungsregeln geprüft"), replay);

        select("DIRECT_V1", "1+(a/b)*(c/d)", "rational_multiply_fractions");
        openAssumptionText().fill("b != 0\nd != 0");
        var confirmed = page.waitForResponse(r -> r.url().endsWith("/api/search"), this::submit);
        var candidate = mapper.readTree(confirmed.text()).at("/evidence/outcomes/0/candidate");
        page.waitForCondition(() -> summary.innerText().contains("Laufstatus: SUCCESS"));
        String success = summary.innerText();
        assertTrue(success.contains(candidate.required("expression").asText()), success);
        assertTrue(success.contains("ihre Kandidaten mit den gebundenen Ausführungsregeln geprüft"), success);
        assertTrue(success.contains("b != 0") && success.contains("d != 0"), success);
        assertFalse(success.contains("REQUIRED_ASSUMPTION_UNKNOWN"), success);

        select("DIRECT_V1", "x", "ast_add_zero_right");
        var unmatched = page.waitForResponse(r -> r.url().endsWith("/api/search"), this::submit);
        assertEquals("NO_MATCH", mapper.readTree(unmatched.text()).at("/evidence/status").asText());
        page.waitForCondition(() -> summary.innerText().contains("Laufstatus: NO_MATCH"));
        String noMatch = summary.innerText();
        assertTrue(noMatch.contains("Kein besserer Ausdruck"), noMatch);
        assertFalse(noMatch.contains("REQUIRED_ASSUMPTION_UNKNOWN"), noMatch);
        assertFalse(noMatch.contains("ihre Kandidaten mit den gebundenen Ausführungsregeln geprüft"), noMatch);
    }

    @Test void exhaustedRuntimeBudgetIsVisibleWithoutExpertDetailsAndAfterReplay() throws Exception {
        select("DIRECT_V1", "x+0", "ast_add_zero_right");
        page.locator("[name=runtimeWork]").fill("0");
        var response = page.waitForResponse(r -> r.url().endsWith("/api/search"), this::submit);
        var evidence = new ObjectMapper().readTree(response.text()).required("evidence");
        assertEquals("BUDGET_INCONCLUSIVE", evidence.required("status").asText());
        assertEquals("SETUP_BUDGET_EXHAUSTED", evidence.required("outcomes").get(0).required("detailCode").asText());
        var summary = page.locator("#searchResultSummary");
        page.waitForCondition(() -> summary.innerText().contains("Laufstatus: BUDGET_INCONCLUSIVE"));
        String visible = summary.innerText();
        assertTrue(visible.contains("kein mathematischer Negativnachweis"), visible);
        assertTrue(visible.contains("SETUP_BUDGET_EXHAUSTED"), visible);
        assertFalse(visible.contains("Kein besserer Ausdruck"), visible);
        assertFalse(page.locator("#searchOutput").isVisible());

        var download = page.waitForDownload(() -> page.locator("#runtimeExport").click());
        Path artifact = temporary.resolve("exhausted.json");
        download.saveAs(artifact);
        page.reload();
        page.locator("#runtimeImport").setInputFiles(artifact);
        page.waitForFunction("document.querySelector('#runtimeSummary').textContent.includes('Gesamter Replay bestätigt')");
        String replay = summary.innerText();
        assertTrue(replay.contains("frisch nachgerechnet"), replay);
        assertTrue(replay.contains("kein mathematischer Negativnachweis"), replay);
        assertTrue(replay.contains("SETUP_BUDGET_EXHAUSTED"), replay);
        assertFalse(replay.contains("Kein besserer Ausdruck"), replay);
    }

    @Test void incompleteRuntimeSummaryDistinguishesPartialCandidatesFromCompletedSearch() {
        // Controlled UI inputs: no fabricated backend failure or proof is claimed.
        for (String status : List.of("TECHNICAL_FAILURE", "BUDGET_INCONCLUSIVE")) {
            for (boolean withCandidate : List.of(false, true)) {
                var outcomes = new ArrayList<Map<String, Object>>();
                outcomes.add(Map.of("status", status, "detailCode", "CONTROLLED_LIMIT_OR_FAILURE"));
                if (withCandidate) {
                    outcomes.add(Map.of("status", "DIRECT_MATCH_AVAILABLE", "candidate",
                        Map.of("expression", "x", "retainedAssumptions", List.of())));
                }
                page.evaluate("artifact => window.RegelsucheWorkbench.renderSearchResult(artifact)",
                    Map.of("schema", "regelsuche.safe-runtime-artifact/v1", "evidence",
                        Map.of("status", status, "request", Map.of("source", "x+0"),
                            "outcomes", outcomes, "retainedAssumptions", List.of())));
                String visible = page.locator("#searchResultSummary").innerText();
                assertTrue(visible.contains("Der Lauf ist unvollständig"), visible);
                assertTrue(visible.contains("CONTROLLED_LIMIT_OR_FAILURE"), visible);
                assertTrue(visible.contains("Laufstatus: " + status), visible);
                assertFalse(visible.contains("Kein besserer Ausdruck"), visible);
                assertEquals(withCandidate, visible.contains("Bereits geprüfter Kandidat"), visible);
                assertEquals(withCandidate, visible.contains("x+0 → x"), visible);
                assertFalse(visible.contains("ihre Kandidaten mit den gebundenen Ausführungsregeln geprüft"), visible);
            }
        }
    }

    @Test void structuredAssumptionsAndDomainsRoundTripThroughTheRuntimeRequest() {
        page.setViewportSize(390, 844);
        var add = page.locator("#addRuntimeAssumption");
        assertFalse(add.isVisible());
        select("DIRECT_V1", "1+(a/b)*(c/d)", "rational_multiply_fractions");
        var rows = page.locator("#runtimeAssumptionRows li");
        for (String symbol : List.of("b", "d", "z")) {
            add.press("Enter");
            var input = rows.last().getByLabel("Ausdruck", new Locator.GetByLabelOptions().setExact(true));
            assertEquals(Boolean.TRUE, input.evaluate("element => document.activeElement === element"));
            input.fill(symbol);
            rows.last().getByLabel("Bedingung oder Zahlenbereich").selectOption(symbol.equals("z") ? " ∈ Z" : " != 0");
        }
        add.press("Enter");
        rows.last().getByLabel("Ausdruck", new Locator.GetByLabelOptions().setExact(true)).fill("custom(x, y)");
        assertEquals(Boolean.TRUE, page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));

        String structured = page.waitForRequest("**/api/search", this::submit).postData();
        var payload = new JsonReader(structured).readObject();
        assertEquals(List.of("b != 0", "d != 0", "z ∈ Z", "custom(x, y)"),
            ((Map<?, ?>) payload.get("runtimeRequest")).get("assumptions"));
        assertTrue(page.locator("#runtimeCandidates").textContent().contains("b != 0"));
        assertTrue(page.locator("#runtimeCandidates").textContent().contains("z ∈ Z"));

        var assumptions = openAssumptionText();
        assertEquals("b != 0\nd != 0\nz ∈ Z\ncustom(x, y)", assumptions.inputValue());
        assumptions.fill("  b != 0\n\nd != 0\nz ∈ Z\ncustom(x, y)  \n");
        assertEquals(structured, page.waitForRequest("**/api/search", this::submit).postData());
        assertEquals(4, rows.count());
        assertEquals(" ∈ Z", rows.nth(2).getByLabel("Bedingung oder Zahlenbereich").inputValue());
        assertEquals("custom(x, y)  ", rows.last().getByLabel("Ausdruck", new Locator.GetByLabelOptions().setExact(true)).inputValue());

        rows.nth(1).getByRole(AriaRole.BUTTON).press("Enter");
        assertEquals(Boolean.TRUE, rows.nth(1).getByLabel("Ausdruck", new Locator.GetByLabelOptions().setExact(true))
            .evaluate("element => document.activeElement === element"));
        assertFalse(assumptions.inputValue().contains("d != 0"));
        rows.nth(1).getByLabel("Bedingung oder Zahlenbereich").selectOption(" ∈ Q");
        assertTrue(assumptions.inputValue().contains("z ∈ Q"));
        submit();
        assertTrue(page.locator("#runtimeSummary").textContent().contains("UNSUPPORTED"));
    }

    @Test void systemRemainsTypedThroughTheSearchControls() {
        select("SAFE_PREPARATION_V4", "x+(2*x+y)=4; y+(x+3*y)=5", "");
        page.locator("[name=runtimeShape]").selectOption("SYSTEM");
        submit();
        String candidate = page.locator("#runtimeCandidates").textContent();
        assertTrue(candidate.contains("SOLUTION_SET_EQUIVALENCE"), candidate);
        assertTrue(candidate.contains("UNIQUE"), candidate);
        assertTrue(page.locator("#searchOutput").textContent().contains("COMPLETE_STAGED_VECTOR_REPLAY_VERIFIED"));
    }

    @Test void nestedPreparationShowsItsLocalGuardsAndRemainsAblatable() throws Exception {
        select("DIRECT_V1", "1+((a/b)+0)*(c/d)", "rational_multiply_fractions,ast_add_zero_right");
        page.locator("[name=runtimePreparationRuleIds]").fill("ast_add_zero_right");
        openAssumptionText().fill("b != 0\nd != 0");
        submit();
        assertFalse(page.locator("#runtimeCandidates").textContent().contains("PREPARED"));
        page.locator("#runtimeProfile").selectOption("SAFE_PREPARATION_V4");
        submit();
        String candidate = page.locator("#runtimeCandidates").textContent();
        assertTrue(candidate.contains("PREPARED"), candidate);
        assertTrue(candidate.contains("Annahmen: b != 0, d != 0"), candidate);
        var download = page.waitForDownload(() -> page.locator("#runtimeExport").click());
        Path artifact = temporary.resolve("nested-runtime.json"); download.saveAs(artifact);
        page.reload();
        page.locator("#runtimeImport").setInputFiles(artifact);
        page.waitForFunction("document.querySelector('#runtimeSummary').textContent.includes('Gesamter Replay bestätigt')");
        assertTrue(page.locator("#runtimeCandidates").textContent().contains("PREPARED"));
        select("SAFE_PREPARATION_V4", "1+((a/b)+0)*(c/d)", "rational_multiply_fractions,ast_add_zero_right");
        page.locator("[name=runtimePreparationRuleIds]").fill("ast_add_zero_right");
        openAssumptionText().fill("b != 0");
        submit();
        assertFalse(page.locator("#runtimeCandidates").textContent().contains("PREPARED"));
    }

    private Locator openAssumptionText() {
        var text = page.locator("[name=runtimeAssumptions]");
        if (!text.isVisible()) page.locator("#runtimeAssumptionText summary").click();
        return text;
    }

    private void select(String profile, String source, String rules) {
        page.locator("#runtimeProfile").selectOption(profile);
        page.locator("[name=expression]").fill(source);
        page.locator("[name=runtimeRuleIds]").fill(rules);
        page.locator("[name=runtimeSymPy]").uncheck();
    }
    private void submit() {
        page.locator("#searchForm button[type=submit]").click();
        page.waitForFunction("document.querySelector('#runtimeSummary').textContent.includes('Profil:') || document.querySelector('#searchStatus').textContent.includes('Fehler')");
        assertTrue(page.locator("#runtimeSummary").textContent().contains("Profil:"), page.locator("#searchStatus").textContent());
    }
}
