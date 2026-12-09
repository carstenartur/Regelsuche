package de.regelsuche.e2e;

import static org.junit.jupiter.api.Assertions.*;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import de.regelsuche.discovery.representation.TargetFreeRepresentationDiscoveryRun;
import de.regelsuche.discovery.representation.TargetFreeSearchExecution;
import de.regelsuche.discovery.representation.TargetFreeSearchExecution.RunResult;
import de.regelsuche.discovery.representation.TargetFreeSearchExecution.State;
import de.regelsuche.discovery.representation.TargetFreeSearchExecution.Transition;
import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.web.WebSecurityConfig;
import de.regelsuche.web.WebWorkbenchServer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Real retained traces and HTTP responses; selection never creates mathematical evidence. */
class NativeReplaySelectionBrowserTest {
    private static final String REVISION = "0123456789abcdef0123456789abcdef01234567";
    private static final SearchHeuristic BUDGET = new SearchHeuristic(3, 12, 1, 1, 8, 8);
    @TempDir Path temporary;
    private RunResult run;
    private WebWorkbenchServer server;
    private Playwright playwright;
    private Browser browser;
    private Page page;
    private String previousDirectory;
    private final List<String> errors = new ArrayList<>();
    private final Map<Path, byte[]> originals = new LinkedHashMap<>();

    @BeforeEach void start() throws Exception {
        run = retain("(x + 0) * (x + 0)");
        previousDirectory = System.getProperty("regelsuche.discovery.runs.directory");
        System.setProperty("regelsuche.discovery.runs.directory", temporary.resolve("runs").toString());
        server = new WebWorkbenchServer("127.0.0.1", 0, new InMemoryExpressionGraphStore(),
            new InMemoryRuleInventoryRepository(), new DefaultTransformationExportService(), WebSecurityConfig.none());
        server.start();
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        assertEquals(VisualRegressionContractTest.expectedChromiumVersion(), browser.version(),
            "requires the checkout-pinned Chromium");
        System.out.println("nativeReplaySelectionBrowser=" + browser.version());
        System.out.println("nativeReplaySelectionPlaywright=" + Playwright.class.getProtectionDomain().getCodeSource().getLocation());
        page = browser.newPage(new Browser.NewPageOptions().setViewportSize(1360, 1000));
        page.setDefaultTimeout(10_000);
        page.onPageError(errors::add);
    }

    @AfterEach void stop() throws Exception {
        try {
            assertTrue(errors.isEmpty(), errors.toString());
            for (var entry : originals.entrySet()) assertArrayEquals(entry.getValue(), Files.readAllBytes(entry.getKey()),
                "UI selection changed original retained bytes: " + entry.getKey().getFileName());
        } finally {
            if (browser != null) browser.close();
            if (playwright != null) playwright.close();
            if (server != null) server.stop();
            if (previousDirectory == null) System.clearProperty("regelsuche.discovery.runs.directory");
            else System.setProperty("regelsuche.discovery.runs.directory", previousDirectory);
        }
    }

    @ParameterizedTest @ValueSource(strings = {"/", "/index.html", "/static/index.html"})
    void zeroGenerationDeepLinksRoundTripWithoutChangingTheCandidate(String entry) throws Exception {
        var zero = retain("x + 0");
        var candidate = zero.artifact().content().states().stream().filter(s -> s.generationSequences().equals(List.of(0)))
            .findFirst().orElseThrow(() -> new AssertionError("public fixture must visit generation zero"));
        open(entry, zero, candidate, "&generation=0&artifact=PATH_REPLAY");
        assertEquals("0", parameter("generation"), "the current controller silently drops the requested generation");
        assertSelection(zero, candidate, 0);
        assertEquals("UNKNOWN", page.locator("#nativeOriginalGuard [data-guard-evidence-source='NOT_RETAINED']").getAttribute("data-guard-evidence-status"));
        page.reload();
        ready(candidate);
        assertSelection(zero, candidate, 0);
        assertEquals("PATH_REPLAY", parameter("artifact"));
        page.locator("[data-artifact-role='PROOF_OBLIGATIONS'] button").click();
        assertSelection(zero, candidate, 0);
        assertTrue(page.locator("#candidateDossierDetail").textContent().contains("NOT_PRODUCED"));
    }

    @Test void originalConditionalGuardWitnessesStayBoundThroughGraphReplayAndReload() throws Exception {
        var contexts = List.of(List.of("x != 0"), List.of("x = 0"), List.of("z != 0"), List.of("x != 0", "x = 0"));
        var statuses = List.of("TRUE", "FALSE", "UNKNOWN", "CONFLICT");
        page.setViewportSize(390, 844);
        for (int i = 0; i < contexts.size(); i++) {
            var conditioned = TargetFreeRepresentationDiscoveryRun.runTargetFree("(a * x) / x + (b * y) / y",
                new SearchHeuristic(1, 24, 1, 1, 16, 16), DocumentationScreenshots.sourceRevisionOr(REVISION),
                contexts.get(i), event -> { });
            conditioned.retain(temporary.resolve("runs"));
            try (var paths = Files.walk(temporary.resolve("runs"))) {
                for (var path : paths.filter(Files::isRegularFile).toList()) originals.putIfAbsent(path, Files.readAllBytes(path));
            }
            var content = conditioned.artifact().content();
            var receipt = content.originalGuardReceipts().stream()
                .filter(r -> content.generations().get(r.generationSequence()).ruleId().equals("ast_cancel_division_factor"))
                .filter(r -> r.witnesses().stream().anyMatch(w -> w.requirement().equals("x != 0")))
                .findFirst().orElseThrow();
            var transition = content.transitions().stream().filter(t -> t.generationSequence() == receipt.generationSequence())
                .findFirst().orElseThrow();
            var candidate = content.states().stream().filter(s -> s.stateId().equals(transition.toStateId())).findFirst().orElseThrow();
            open("/", conditioned, candidate, "&generation=" + receipt.generationSequence() + "&artifact=PATH_REPLAY");
            assertSelection(conditioned, candidate, receipt.generationSequence());
            var panel = page.locator("#nativeOriginalGuard");
            var witness = panel.locator("[data-original-guard-requirement='x != 0']");
            assertEquals(statuses.get(i), witness.getAttribute("data-guard-evidence-status"));
            assertEquals(0, panel.locator("[data-original-guard-requirement='y != 0']").count(),
                "another occurrence must not be attributed to the selected edge");
            assertEquals(String.valueOf(transition.sequence()), panel.getAttribute("data-edge-sequence"));
            assertEquals(String.valueOf(receipt.generationSequence()), panel.getAttribute("data-generation-sequence"));
            assertTrue(panel.textContent().contains(receipt.parentExecutionHash()));
            assertTrue(panel.textContent().contains(receipt.generationExecutionHash()));
            witness.locator("summary").click();
            assertTrue(witness.locator("pre").isVisible());
            String evidence = witness.locator("pre").textContent();
            page.locator("#nativeReplayGraph").click();
            assertEquals("SEARCH_GRAPH", parameter("artifact"));
            assertEquals(candidate.stateId(), page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
            assertEquals(statuses.get(i), witness.getAttribute("data-guard-evidence-status"));
            page.reload();
            ready(candidate);
            assertEquals(String.valueOf(transition.sequence()), panel.getAttribute("data-edge-sequence"));
            assertEquals(evidence, witness.locator("pre").textContent());
            page.locator("#nativeGraphReplay").click();
            assertSelection(conditioned, candidate, receipt.generationSequence());
            assertEquals(statuses.get(i), witness.getAttribute("data-guard-evidence-status"));
            assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
            var other = content.originalGuardReceipts().stream()
                .filter(r -> content.generations().get(r.generationSequence()).ruleId().equals("ast_cancel_division_factor"))
                .filter(r -> r.witnesses().stream().anyMatch(w -> w.requirement().equals("y != 0")))
                .findFirst().orElseThrow();
            var otherEdge = content.transitions().stream().filter(t -> t.generationSequence() == other.generationSequence())
                .findFirst().orElseThrow();
            var otherCandidate = content.states().stream().filter(s -> s.stateId().equals(otherEdge.toStateId())).findFirst().orElseThrow();
            open("/", conditioned, otherCandidate, "&generation=" + other.generationSequence() + "&artifact=PATH_REPLAY");
            assertSelection(conditioned, otherCandidate, other.generationSequence());
            assertEquals("UNKNOWN", panel.locator("[data-original-guard-requirement='y != 0']").getAttribute("data-guard-evidence-status"));
            assertEquals(0, panel.locator("[data-original-guard-requirement='x != 0']").count());
        }
    }

    @Test void earlierStepAndGraphKeepTheEndCandidateThroughKeyboardReloadAndNarrowViewport() throws Exception {
        var candidate = multiStep(run);
        int first = candidate.generationSequences().getFirst(), next = candidate.generationSequences().get(1);
        open("/", run, candidate, "&generation=" + first + "&artifact=PATH_REPLAY");
        assertEquals(String.valueOf(first), parameter("generation"));
        assertSelection(run, candidate, first);
        var states = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Gespeicherte Suchzustände"));
        var replay = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Gespeicherte Replay-Schritte"));
        var graph = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Gespeicherte Graphkanten"));
        assertEquals(run.artifact().content().states().size(), states.getByRole(AriaRole.BUTTON).count());
        assertEquals(candidate.generationSequences().size(), replay.getByRole(AriaRole.BUTTON).count());
        assertEquals(candidate.generationSequences().size(), graph.getByRole(AriaRole.BUTTON).count());
        var navigation = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Replay-Navigation"));
        assertEquals(3, navigation.getByRole(AriaRole.BUTTON).count());
        assertEquals(1, page.locator("#nativeExecutionReplay > details").count());
        assertEquals(1, states.locator("[aria-pressed='true']").count());
        assertEquals(candidate.stateId(), states.locator("[aria-pressed='true']").getAttribute("data-candidate-id"));
        assertEquals("underline", states.locator("[aria-pressed='true']").evaluate("node => getComputedStyle(node).textDecorationLine"));
        assertEquals(1, replay.locator("[aria-current='step']").count());
        assertEquals("underline", replay.locator("[aria-current='step']").evaluate("node => getComputedStyle(node).textDecorationLine"));
        var button = replay.locator("button[data-replay-generation='" + next + "']");
        button.focus(); page.keyboard().press("Enter");
        assertSelection(run, candidate, next);
        assertEquals(String.valueOf(next), page.evaluate("document.activeElement.dataset.replayGeneration"));
        page.locator("#nativeReplayPrevious").click();
        assertSelection(run, candidate, first);
        page.locator("#nativeReplayGraph").click();
        assertEquals("SEARCH_GRAPH", parameter("artifact"));
        assertEquals(String.valueOf(edge(run, candidate, first).sequence()), parameter("edge"));
        assertEquals(1, graph.locator("[aria-current='true']").count());
        assertEquals(parameter("edge"), graph.locator("[aria-current='true']").getAttribute("data-dossier-edge"));
        assertEquals("underline", graph.locator("[aria-current='true']").evaluate("node => getComputedStyle(node).textDecorationLine"));
        assertEquals("none", graph.locator("[aria-current='false']").first().evaluate("node => getComputedStyle(node).textDecorationLine"));
        assertEquals(candidate.stateId(), page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        var graphEvidence = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Exakte gespeicherte Graphkante"));
        assertEquals("candidateGraphEvidence", graphEvidence.getAttribute("id"));
        assertTrue(Boolean.TRUE.equals(graphEvidence.evaluate("node => document.activeElement === node")));
        assertTrue(graphEvidence.textContent().contains(edge(run, candidate, first).toStateId()));
        page.locator("#nativeGraphReplay").click();
        assertEquals("PATH_REPLAY", parameter("artifact"));
        assertEquals(String.valueOf(first), page.evaluate("document.activeElement.dataset.replayGeneration"));
        page.reload(); ready(candidate); assertSelection(run, candidate, first);
        Path evidence = Path.of("build/reports/native-replay-selection"); Files.createDirectories(evidence);
        page.locator("#nativeReplaySelection").evaluate("node => node.scrollIntoView({block: 'start'})");
        page.screenshot(new Page.ScreenshotOptions().setPath(evidence.resolve("earlier-step-desktop.png")));
        DocumentationScreenshots.capture(page, page.locator("#nativeReplaySelection"),
            "candidate-replay.png", "Native retained search: select an earlier primitive step",
            run.workspace().input().displayText() + "; generation " + first);
        page.setViewportSize(390, 844);
        page.locator("#nativeReplaySelection").evaluate("node => node.scrollIntoView({block: 'start'})");
        assertTrue((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"));
        page.screenshot(new Page.ScreenshotOptions().setPath(evidence.resolve("earlier-step-390.png")));
        DocumentationScreenshots.capture(page, page.locator("#nativeReplaySelection"),
            "candidate-replay-mobile.png", "Native retained search replay on a narrow screen",
            run.workspace().input().displayText() + "; generation " + first);
        var other = run.artifact().content().states().stream().filter(s -> !s.generationSequences().isEmpty()
            && !s.stateId().equals(candidate.stateId())).findFirst().orElseThrow();
        page.locator("button[data-candidate-id='" + other.stateId() + "']").click();
        assertNull(parameter("generation"), "a candidate change must clear the old generation");
        assertNull(parameter("edge"), "a candidate change must clear the old context edge");
    }

    @Test void exactEarlierOccurrenceSurvivesRadarProofAndRejectsAnAlteredReceipt() throws Exception {
        var candidate = multiStep(run);
        int generation = candidate.generationSequences().getFirst();
        var expected = run.artifact().content().generations().get(generation);
        var transition = edge(run, candidate, generation);
        open("/", run, candidate, "&generation=" + generation + "&artifact=PATH_REPLAY");
        // A generation-only deep link selects a replay step, not an explicit review edge.
        // The review receipt is requested only after selecting a bound navigation destination.
        page.locator("#candidateOccurrenceReview [data-review-role='RULE_RADAR']").waitFor();
        assertNull(parameter("edge"));
        assertEquals(0, page.locator("#candidateOccurrenceReview [role=status]").count());
        for (String role : List.of("RULE_RADAR", "PROOF_OBLIGATIONS", "SEARCH_GRAPH", "PATH_REPLAY")) {
            var control = page.locator("#candidateOccurrenceReview [data-review-role='" + role + "']");
            control.focus();
            page.keyboard().press("Enter");
            assertEquals(role, parameter("artifact"));
            assertSelection(run, candidate, generation);
            assertEquals(String.valueOf(transition.sequence()), parameter("edge"));
            assertEquals(role, page.evaluate("document.activeElement.dataset.reviewRole"));
            var review = page.getByRole(AriaRole.REGION,
                new Page.GetByRoleOptions().setName("Ausgewähltes Vorkommen prüfen"));
            var navigation = review.getByRole(AriaRole.GROUP,
                new Locator.GetByRoleOptions().setName("Ansicht des ausgewählten Vorkommens"));
            assertEquals(5, navigation.getByRole(AriaRole.BUTTON).count());
            var selectedControl = navigation.locator("[data-review-role='" + role + "']");
            assertEquals("true", selectedControl.getAttribute("aria-pressed"));
            assertEquals(1, navigation.locator("[aria-pressed='true']").count());
            assertEquals("underline", selectedControl.evaluate("node => getComputedStyle(node).textDecorationLine"),
                "the selected destination must be distinguishable without colour");
            assertEquals("none", navigation.locator("[aria-pressed='false']").first()
                .evaluate("node => getComputedStyle(node).textDecorationLine"));
            page.waitForFunction("document.querySelector('#candidateOccurrenceReviewResult')?.getAttribute('aria-busy') === 'false'");
            assertEquals("true", review.getByRole(AriaRole.STATUS).getAttribute("aria-atomic"));
            page.waitForFunction("document.querySelector('#candidateOccurrenceReview pre') !== null");
            var receipt = new com.fasterxml.jackson.databind.json.JsonMapper().readTree(review.locator("pre").textContent());
            assertEquals(run.workspace().runId(), receipt.path("runId").asText());
            assertEquals(candidate.stateId(), receipt.path("candidateId").asText());
            assertEquals(transition.sequence(), receipt.path("edgeSequence").asInt());
            var actualOccurrence = new ArrayList<Integer>();
            receipt.path("occurrence").forEach(n -> actualOccurrence.add(n.asInt()));
            assertEquals(expected.occurrencePath(), actualOccurrence);
            assertEquals(expected.sourceOccurrenceExpression(), receipt.path("subtreeBefore").asText());
            assertEquals(expected.transformedOccurrenceExpression(), receipt.path("subtreeAfter").asText());
            String announced = review.getByRole(AriaRole.STATUS).textContent();
            if ("RULE_RADAR".equals(role)) {
                assertEquals("REPRODUCED_EXACT_OCCURRENCE", receipt.path("radarStatus").asText());
                assertEquals("Regelradar · REPRODUCED_EXACT_OCCURRENCE", announced);
                var supplemental = review.locator(":scope > details > summary");
                supplemental.focus();
                page.keyboard().press("Enter");
                assertVisibleKeyboardOutline(supplemental);
                page.keyboard().press("Tab");
                assertVisibleKeyboardOutline(review.locator("form input"));
                page.keyboard().press("Tab");
                assertVisibleKeyboardOutline(review.locator("form textarea"));
            } else if ("PROOF_OBLIGATIONS".equals(role)) {
                assertEquals("CONFIRMED", receipt.path("verificationStatus").asText());
                assertTrue(receipt.path("obligation").isObject());
                assertEquals("Gleichheitsprüfung · CONFIRMED", announced);
            } else {
                assertEquals("Quellgebundener Prüfbeleg geladen", announced);
            }
            assertTrue(review.locator("#candidateOccurrenceReviewResult").textContent().contains(receipt.path("contentHash").asText()));
        }

        // Change just the occurrence in a real backend response, keeping the outer receipt IDs.
        page.evaluate("""
            () => {
                const original = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (!String(args[0]).endsWith('/candidate-evidence') || !response.ok) return response;
                    const receipt = await response.json();
                    receipt.occurrence = [...receipt.occurrence, 99];
                    return new Response(JSON.stringify(receipt), {status: response.status, headers: response.headers});
                };
            }
            """);
        page.locator("#candidateOccurrenceReview [data-review-role='RULE_RADAR']").click();
        page.waitForFunction("document.querySelector('#candidateOccurrenceReview [role=status]')?.textContent.includes('Prüfbeleg gehört nicht zum ausgewählten Vorkommen')");
        assertEquals(0, page.locator("#candidateOccurrenceReview pre").count());
        assertEquals("false", page.locator("#candidateOccurrenceReviewResult").getAttribute("aria-busy"));
        assertSelection(run, candidate, generation);
        page.reload();
        ready(candidate);
        page.waitForFunction("document.querySelector('#candidateOccurrenceReview pre') !== null");
        assertSelection(run, candidate, generation);
        assertEquals("RULE_RADAR", parameter("artifact"));
    }

    @Test void initialStateRemainsSelectableWithoutInventingTransformationEvidence() {
        var candidate = multiStep(run);
        var initial = run.artifact().content().states().stream()
            .filter(state -> state.generationSequences().isEmpty()).findFirst().orElseThrow();
        int generation = candidate.generationSequences().getFirst();
        open("/", run, candidate, "&generation=" + generation + "&artifact=PATH_REPLAY");
        assertSelection(run, candidate, generation);
        var sourceButton = page.locator("button[data-candidate-id='" + initial.stateId() + "']");
        assertTrue(sourceButton.textContent().startsWith("Startzustand · "));
        sourceButton.focus();
        page.keyboard().press("Enter");
        ready(initial);
        assertEquals("true", sourceButton.getAttribute("aria-pressed"));
        assertTrue(Boolean.TRUE.equals(sourceButton.evaluate("node => document.activeElement === node")));
        assertNull(parameter("generation"));
        assertNull(parameter("edge"));
        assertEquals(0, page.locator("#nativeReplaySelection").count());
        assertEquals(0, page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Gespeicherte Replay-Schritte")).count());
        assertEquals(0, page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Gespeicherte Graphkanten")).count());
        assertEquals(0, page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Replay-Navigation")).count());
        assertEquals(0, page.locator("#nativeExecutionReplay > details").count());
        assertEquals(0, page.locator("#candidateOccurrenceReview").count());
        assertTrue(page.locator("#nativeExecutionReplay").textContent().contains("Startzustand: keine Transformation im Pfad."));
        var provenance = page.locator("#nativeRunProvenance");
        assertTrue(provenance.isVisible());
        assertTrue(provenance.textContent().contains(run.workspace().plan().informationBoundaryHash()));
        assertTrue(provenance.textContent().contains(run.workspace().plan().ruleInventoryHash()));
        page.reload();
        ready(initial);
        assertEquals("true", sourceButton.getAttribute("aria-pressed"));
        assertEquals(run.workspace().runId(), page.locator("#retainedRunId").textContent());
        assertEquals(0, page.locator("#candidateOccurrenceReview").count());
        page.locator("button[data-candidate-id='" + candidate.stateId() + "']").click();
        ready(candidate);
        assertEquals("false", sourceButton.getAttribute("aria-pressed"));
        assertTrue(provenance.textContent().contains(run.workspace().plan().informationBoundaryHash()));
    }

    @Test void openToolMenuTracksTheCurrentOccurrenceWithoutNeedingFocusAgain() {
        State candidate = multiStep(run);
        State initial = run.artifact().content().states().stream()
            .filter(state -> state.generationSequences().isEmpty()).findFirst().orElseThrow();
        open("/", run, candidate, "&generation=" + candidate.generationSequences().getFirst() + "&artifact=PATH_REPLAY");
        var menu = page.locator("#workbenchToolGroups");
        menu.locator("summary").click();
        var actions = menu.locator("option[value^='review/']");
        List<String> expected = List.of("Gespeicherte Graphkante", "Gespeicherter Schritt", "Kandidatendossier",
            "Regel am gespeicherten Vorkommen", "Gebundene Gleichheitsprüfung");
        page.waitForCondition(() -> actions.count() == expected.size());
        assertEquals(expected, actions.allTextContents());

        page.locator("button[data-candidate-id='" + initial.stateId() + "']").click();
        ready(initial);
        assertEquals(0, page.locator("#candidateOccurrenceReview [data-review-role]").count());
        assertEquals(List.of(), actions.allTextContents());
        assertTrue((Boolean) menu.evaluate("node => node.open"));

        page.locator("button[data-candidate-id='" + candidate.stateId() + "']").click();
        ready(candidate);
        assertEquals(5, page.locator("#candidateOccurrenceReview [data-review-role]").count());
        assertEquals(expected, actions.allTextContents());
        page.locator("#leaveRetainedRun").click();
        page.waitForSelector("body:not(.retained-run)");
        assertEquals(List.of(), actions.allTextContents());
        assertEquals(1, menu.locator("option[value='workbench']").count());
    }

    @Test void openToolMenuWaitsForTheBoundDossierAndKeepsFocusWhenItArrives() {
        State candidate = multiStep(run);
        int generation = candidate.generationSequences().getFirst();
        var pending = new AtomicReference<Route>();
        page.route("**/api/discovery-runs/*/dossier", pending::set);
        page.navigate(url("/" + fragment(run, candidate) + "&generation=" + generation + "&artifact=PATH_REPLAY"));
        page.waitForCondition(() -> pending.get() != null);
        page.locator("#workbenchToolGroups summary").click();
        var choice = page.locator("#workbenchToolChoice");
        choice.focus();
        var actions = choice.locator("option[value^='review/']");
        assertEquals(0, actions.count());
        assertEquals(0, page.locator("#candidateOccurrenceReview").count());

        Route held = pending.get();
        held.fulfill(new Route.FulfillOptions().setResponse(held.fetch()));
        ready(candidate);
        assertEquals(5, actions.count());
        assertTrue((Boolean) choice.evaluate("node => node === document.activeElement"));
        choice.selectOption("review/RULE_RADAR");
        page.waitForSelector("#candidateOccurrenceReviewResult[aria-busy='false']");
        assertEquals("RULE_RADAR", parameter("artifact"));
        assertEquals(candidate.stateId(), parameter("candidate"));
    }

    @Test void repeatedSubtermsKeepTheirDifferentActualOccurrences() {
        var generations = run.artifact().content().generations();
        // The retained path rewrites the right duplicate and then the remaining left occurrence.
        // A generated left rewrite at the root need not itself become a visited state.
        var candidate = run.artifact().content().states().stream().filter(s -> s.generationSequences().size() >= 2)
            .filter(s -> generations.get(s.generationSequences().getFirst()).occurrencePath().equals(List.of(1))
                && generations.get(s.generationSequences().get(1)).occurrencePath().equals(List.of(0)))
            .findFirst().orElseThrow(() -> new AssertionError("public fixture must retain right-then-left occurrence rewrites"));
        var first = generations.get(candidate.generationSequences().getFirst());
        var second = generations.get(candidate.generationSequences().get(1));
        assertEquals(run.workspace().input().displayText(), first.sourceExpression());
        assertEquals(first.sourceOccurrenceExpression(), second.sourceOccurrenceExpression());
        var positions = new ArrayList<List<Integer>>();
        for (int generation : candidate.generationSequences().subList(0, 2)) {
            open("/", run, candidate, "&generation=" + generation);
            assertEquals(String.valueOf(generation), parameter("generation"));
            assertSelection(run, candidate, generation);
            positions.add(generations.get(generation).occurrencePath());
        }
        assertEquals(List.of(List.of(1), List.of(0)), positions);
    }

    @Test void foreignGenerationsAndConflictingEdgesNeverRenderASubstituteSelection() {
        var candidate = multiStep(run);
        int first = candidate.generationSequences().getFirst();
        int foreign = run.artifact().content().generations().stream().mapToInt(TargetFreeSearchExecution.Generation::sequence)
            .filter(i -> !candidate.generationSequences().contains(i)).findFirst().orElseThrow();
        int lastEdge = edge(run, candidate, candidate.generationSequences().getLast()).sequence();
        for (String query : List.of("&generation=" + foreign, "&generation=" + first + "&edge=" + lastEdge,
                "&generation=999999", "&generation=-1", "&generation=00")) {
            page.navigate(url("/" + fragment(run, candidate) + query));
            page.waitForFunction("document.querySelector('#candidateDossierDetail') || document.querySelector('#candidateDossierStatus.run-error') || document.querySelector('#retainedRunStatus.run-error')");
            assertEquals(0, page.locator("#candidateDossierDetail").count(), "invalid generation was silently ignored: " + query);
            assertFalse(page.locator("#retainedRunDetail").textContent().contains("Ausgewählter Replay-Schritt"));
        }
        // Old links without generation preserve their incoming-edge-only interpretation.
        open("/", run, candidate, "&edge=" + lastEdge + "&artifact=SEARCH_GRAPH");
        assertEquals(String.valueOf(lastEdge), parameter("edge"));
        assertTrue(page.locator("#candidateGraphEvidence").textContent().contains(candidate.stateId()));
    }

    @Test void nativeGraphGuardAndOccurrenceUseOneBoundStepWithoutSubstitution() {
        var candidate = multiStep(run);
        int first = candidate.generationSequences().getFirst();
        int lastEdge = edge(run, candidate, candidate.generationSequences().getLast()).sequence();
        open("/", run, candidate, "&generation=" + first);
        assertEquals(Boolean.TRUE, page.evaluate("""
            async ({digest, candidate, first, lastEdge}) => {
                const response = await fetch('/api/discovery-runs/' + digest + '/dossier');
                if (!response.ok) throw new Error('Dossier HTTP ' + response.status);
                const artifact = window.RegelsucheRunWorkspace.parseExactJson(await response.text());
                const api = window.RegelsucheCandidateDossierState;
                const earlier = api.selection(artifact, candidate, '', String(first));
                const legacy = api.selection(artifact, candidate, String(lastEdge));
                const current = api.selection(artifact, candidate);
                if (earlier.reviewStep !== earlier.selectedReplay
                        || earlier.reviewStep.generation.sequence !== first
                        || api.occurrenceSelection(earlier).edge !== earlier.reviewStep.edge.sequence
                        || legacy.reviewStep.edge !== legacy.selectedEdge
                        || current.reviewStep.edge.sequence !== lastEdge
                        || earlier.reviewStep.sourceState.stateId !== earlier.reviewStep.edge.fromStateId) return false;
                const forged = structuredClone(artifact);
                forged.content.transitions.push({...legacy.selectedEdge, sequence: 999999,
                    fromStateId: artifact.content.states[0].stateId});
                try {
                    api.selection(forged, candidate, '999999');
                    return false;
                } catch (error) {
                    return error.message.includes('Replay-Pfad');
                }
            }
            """, Map.of("digest", digest(run), "candidate", candidate.stateId(), "first", first, "lastEdge", lastEdge)));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void lateHistoricalDossierSuccessOrErrorCannotReplaceNewerRunStepOrFocus(boolean failed) throws Exception {
        var later = retain("(y + 0) * (y + 0)");
        var initialCandidate = multiStep(run);
        var laterCandidate = multiStep(later);
        var pending = new AtomicReference<Route>();
        String suffix = "/api/discovery-runs/" + digest(run) + "/dossier";
        page.navigate(url("/")); markResponseRead(suffix);
        page.route("**" + suffix, pending::set);
        page.evaluate("hash => { location.hash = hash; }", fragment(run, initialCandidate) + "&generation=" + initialCandidate.generationSequences().getFirst());
        page.waitForCondition(() -> pending.get() != null);
        page.evaluate("hash => { location.hash = hash; }", fragment(later, laterCandidate) + "&generation=" + laterCandidate.generationSequences().getFirst());
        ready(laterCandidate);
        int selected = laterCandidate.generationSequences().getLast();
        page.locator("button[data-replay-generation='" + selected + "']").focus(); page.keyboard().press("Enter");
        var before = uiSnapshot();
        var response = pending.get().fetch(); assertEquals(200, response.status());
        if (failed) pending.get().fulfill(new Route.FulfillOptions().setStatus(503).setContentType("application/json")
            .setBody("{\"code\":\"UNAVAILABLE\",\"message\":\"delayed failure\"}"));
        else pending.get().fulfill(new Route.FulfillOptions().setResponse(response));
        page.waitForFunction("suffix => window.__replaySelectionReads[suffix] === true", suffix);
        assertEquals(before, uiSnapshot(), "late response changed current run, selection or keyboard focus");
        assertSelection(later, laterCandidate, selected);
    }

    @Test void lateDuplicateCannotReplaceANewerStepWithinTheSameCandidate() {
        var candidate = multiStep(run);
        int first = candidate.generationSequences().getFirst(), next = candidate.generationSequences().get(1);
        open("/", run, candidate, "&generation=" + first);
        assertEquals(String.valueOf(first), parameter("generation"));
        String suffix = "/api/discovery-runs/" + digest(run) + "/duplicate";
        markResponseRead(suffix);
        var pending = new AtomicReference<Route>(); page.route("**" + suffix, pending::set);
        page.locator("#duplicateRunSeed").fill("9"); page.locator("#duplicateRetainedRun button").click();
        page.waitForCondition(() -> pending.get() != null);
        page.locator("button[data-replay-generation='" + next + "']").focus(); page.keyboard().press("Enter");
        var before = uiSnapshot();
        var response = pending.get().fetch(); assertEquals(201, response.status());
        pending.get().fulfill(new Route.FulfillOptions().setResponse(response));
        page.waitForFunction("suffix => window.__replaySelectionReads[suffix] === true", suffix);
        assertEquals(before, uiSnapshot());
        assertSelection(run, candidate, next);
    }

    private RunResult retain(String expression) throws Exception {
        var result = TargetFreeRepresentationDiscoveryRun.writeTargetFree(temporary.resolve("runs"), expression, BUDGET,
            DocumentationScreenshots.sourceRevisionOr(REVISION));
        try (var paths = Files.walk(temporary)) {
            for (var path : paths.filter(Files::isRegularFile).toList()) originals.putIfAbsent(path, Files.readAllBytes(path));
        }
        return result;
    }
    private static State multiStep(RunResult run) {
        return run.artifact().content().states().stream().filter(s -> s.generationSequences().size() >= 2).findFirst()
            .orElseThrow(() -> new AssertionError("public fixture must retain a real multi-step path"));
    }
    private static Transition edge(RunResult run, State candidate, int generation) {
        var prefix = candidate.generationSequences().subList(0, candidate.generationSequences().indexOf(generation) + 1);
        var target = run.artifact().content().states().stream().filter(s -> s.generationSequences().equals(prefix)).findFirst().orElseThrow();
        return run.artifact().content().transitions().stream().filter(t -> t.toStateId().equals(target.stateId())).findFirst().orElseThrow();
    }
    private static void assertVisibleKeyboardOutline(Locator control) {
        assertTrue(Boolean.TRUE.equals(control.evaluate("node => document.activeElement === node && node.matches(':focus-visible')")));
        assertEquals("3px", control.evaluate("node => getComputedStyle(node).outlineWidth"));
        assertEquals("solid", control.evaluate("node => getComputedStyle(node).outlineStyle"));
    }

    private void assertSelection(RunResult selectedRun, State candidate, int generation) {
        assertEquals(selectedRun.workspace().runId(), page.locator("#retainedRunId").textContent());
        assertEquals(candidate.stateId(), page.locator("#candidateDossierDetail").getAttribute("data-candidate-id"));
        assertEquals(String.valueOf(generation), parameter("generation"));
        var selected = page.locator("#nativeReplaySelection");
        assertEquals(String.valueOf(generation), selected.getAttribute("data-generation-sequence"));
        var observed = selectedRun.artifact().content().generations().get(generation);
        var before = selected.locator("[data-replay-expression='before']");
        var after = selected.locator("[data-replay-expression='after']");
        assertTrue(before.isVisible(), "the selected step must show its original complete expression");
        assertTrue(after.isVisible(), "the selected step must show its resulting complete expression");
        assertEquals(observed.sourceExpression(), before.textContent());
        assertEquals(observed.transformedExpression(), after.textContent());
        assertTrue(selected.textContent().contains(observed.executionHash()));
        assertTrue(selected.textContent().contains(observed.sourceOccurrenceExpression()));
        assertEquals(observed.occurrencePath().isEmpty() ? "root" : observed.occurrencePath().stream().map(String::valueOf)
            .collect(java.util.stream.Collectors.joining(".")), selected.locator("[data-replay-occurrence]").textContent());
    }
    private void open(String entry, RunResult selectedRun, State candidate, String query) {
        page.navigate(url(entry + fragment(selectedRun, candidate) + query)); ready(candidate);
    }
    private void ready(State candidate) {
        page.waitForFunction("id => document.querySelector('#candidateDossierDetail')?.dataset.candidateId === id", candidate.stateId());
    }
    private static String fragment(RunResult selectedRun, State candidate) {
        return "#run=" + digest(selectedRun) + "&candidate=" + candidate.stateId();
    }
    private static String digest(RunResult selectedRun) { return selectedRun.workspace().runId().substring(7); }
    private String url(String path) { return "http://127.0.0.1:" + server.boundPort() + path; }
    private Object parameter(String name) { return page.evaluate("name => new URLSearchParams(location.hash.slice(1)).get(name)", name); }
    private Object uiSnapshot() {
        return page.evaluate("({url: location.hash, run: document.querySelector('#retainedRunId').textContent, candidate: document.querySelector('#candidateDossierDetail').dataset.candidateId, generation: document.querySelector('#nativeReplaySelection').dataset.generationSequence, focus: document.activeElement.dataset.replayGeneration})");
    }
    private void markResponseRead(String suffix) {
        page.evaluate("""
            suffix => {
                window.__replaySelectionReads = {};
                const original = window.fetch;
                window.fetch = async (...args) => {
                    const response = await original(...args);
                    if (String(args[0]).endsWith(suffix)) {
                        const read = response.text.bind(response);
                        response.text = async () => {
                            const raw = await read();
                            queueMicrotask(() => { window.__replaySelectionReads[suffix] = true; });
                            return raw;
                        };
                    }
                    return response;
                };
            }
            """, suffix);
    }
}
