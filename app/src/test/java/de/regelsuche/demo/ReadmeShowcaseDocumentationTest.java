package de.regelsuche.demo;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Protects the workflow-first, evidence-backed README entry path. */
class ReadmeShowcaseDocumentationTest {
    private static final Path REPO_ROOT = locateRepoRoot();

    @Test
    void readmeLeadsToReleasedWorkflowsAndKeepsBoundEvidence() throws IOException {
        String readme = Files.readString(REPO_ROOT.resolve("README.md"), StandardCharsets.UTF_8);
        int workflows = readme.indexOf("docs/tutorials/symbolic-exploration.md");
        int research = readme.indexOf("## Research and evidence");
        assertTrue(workflows > 0 && research > workflows,
            "First use must be discoverable before research details");
        for (String target : List.of(
            "docs/start-here.md", "docs/getting-started.md", "docs/java-sdk-quickstart.md",
            "docs/tutorials/symbolic-exploration.md", "docs/tutorials/equation-discovery.md",
            "docs/tutorials/checked-java-plans.md", "docs/discovery-status.md",
            "docs/demo-gallery.md", "docs/java-discovery-sdk.md",
            "docs/generated/discovery/complete-square/evidence.json",
            "docs/generated/discovery/sophie-germain/evidence.json",
            "docs/generated/autonomous-discovery-walkthrough-exact-state-v4/representative-search.svg"
        )) {
            assertContains(readme, target);
            assertTrue(Files.isRegularFile(REPO_ROOT.resolve(target)),
                "Public entry target must exist: " + target);
        }
        assertContains(readme, "releases/tag/v0.5.5");
        assertContains(readme, "Development: 0.5.6-SNAPSHOT");
        assertContains(readme, "id=\"schnellstart\"");
        for (String step : List.of("(x+3)^2", "**Pfade**", "**Replay**", "**Exporte**", "Markdown", "LaTeX")) {
            assertContains(readme, step);
        }
        String normalized = readme.replaceAll("\\s+", " ");
        assertTrue(normalized.contains("no claim of external mathematical novelty"),
            "Retained reuse must keep its external-novelty boundary");
        assertTrue(normalized.contains("not measured speedups"),
            "Search-state counts must not become a runtime claim");
    }

    @Test
    void pagesRootOffersLanguagesDemoAndCompleteTutorials() throws IOException {
        String page = Files.readString(REPO_ROOT.resolve("docs/index.html"), StandardCharsets.UTF_8);
        assertContains(page, "<html lang=\"en\">");
        assertContains(page, "name=\"viewport\"");
        assertContains(page, "href=\"#main\"");
        assertContains(page, "href=\"#deutsch\"");
        assertContains(page, "lang=\"de\"");
        assertContains(page, "href=\"demos/recorded-discovery.html\"");
        assertTrue(Files.isRegularFile(REPO_ROOT.resolve("docs/demos/recorded-discovery.html")),
            "The demo must survive the existing docs-to-Pages-root copy");
        for (String target : List.of("start-here.md", "getting-started.md",
                "tutorials/symbolic-exploration.md", "tutorials/equation-discovery.md",
                "tutorials/checked-java-plans.md", "discovery-status.md")) {
            assertContains(page, "https://github.com/carstenartur/Regelsuche/blob/main/docs/" + target);
            assertTrue(Files.isRegularFile(REPO_ROOT.resolve("docs").resolve(target)), target);
        }
        assertTrue(!page.contains("href=\"/demos/"),
            "Pages project-relative links must retain the /Regelsuche/ prefix");
        assertTrue(!page.matches("(?s).*href=\"(?!https://)[^\"]*\\.md(?:#[^\"]*)?\".*"),
            "Static Pages must link to rendered Markdown documentation");
    }

    private static void assertContains(String readme, String needle) {
        assertTrue(readme.contains(needle), "README showcase must contain: " + needle);
    }

    private static Path locateRepoRoot() {
        Path start = Paths.get(".").toAbsolutePath().normalize();
        Path candidate = start;
        for (int i = 0; i < 6; i++) {
            if (Files.exists(candidate.resolve("README.md"))
                && Files.exists(candidate.resolve("product-version.properties"))) {
                return candidate;
            }
            Path parent = candidate.getParent();
            if (parent == null) {
                break;
            }
            candidate = parent;
        }
        throw new IllegalStateException(
            "Could not locate repository root from " + start
        );
    }
}
