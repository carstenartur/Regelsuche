package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Link;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.junit.jupiter.api.Test;

/** Protect the central disclosure, not the attribution of individual artifacts. */
class MavenAiDisclosureContractTest {
    private static final String POLICY = "docs/ai-use.md";
    private static final String AI_EN = "Generative AI contributed substantially";
    private static final String REVIEW_DE = "Eine unabhängige fachliche Begutachtung steht aus";

    @Test
    void currentEntryPointsRetainDisclosureAndPolicyLinks() throws IOException {
        Path root = repositoryRoot();
        verifyFile(root, "README.md", POLICY, List.of(
            AI_EN, "review of the mathematical manuscripts is pending",
            "automated checks are not a substitute", REVIEW_DE));
        verifyFile(root, "docs/start-here.md", "ai-use.md", List.of(
            AI_EN, "expert review of its mathematical manuscripts is pending"));
        verifyFile(root, "docs/getting-started.md", "ai-use.md", List.of(
            "Generative KI war an diesem Projekt erheblich beteiligt",
            "fachliche Begutachtung steht aus"));
        verifyFile(root, "docs/README.md", "ai-use.md", List.of());
        verifyFile(root, "docs/documentation-conventions.md", "ai-use.md", List.of());
        verifyFile(root, "docs/forschungsnotizen/README.md", "../ai-use.md", List.of(
            "mit erheblicher KI-Unterstützung entstanden", REVIEW_DE));
    }

    @Test
    void centralPolicyDistinguishesAttributionExecutionAndReview() throws IOException {
        verifyFile(repositoryRoot(), POLICY,
            "https://github.com/carstenartur/Regelsuche/pull/1747", List.of(
                "Generative AI tools contributed substantially",
                "Independent expert review of the mathematical manuscripts is pending",
                "Where no record exists, the provenance is undocumented",
                "AI-assisted development", "AI-assisted derivation or writing",
                "Autonomous Regelsuche execution", "Automated verification",
                "Independent review", "not an expert review",
                "Historical releases and archived DOIs keep their original text"));
    }

    @Test
    void silverboxEntryLinksDatedProvenanceWithoutChangingHistoricalClaims() throws IOException {
        Path root = repositoryRoot();
        String directory = "docs/research/silverbox/";
        String addendum = "ai-provenance-addendum-20261220.md";
        verify(Files.readString(root.resolve(directory + "README.md")),
            directory + "README.md", addendum, List.of("KI-Herkunft:"));
        verifyFile(root, directory + addendum, "../../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "This is a statement about execution, not about development or manuscript authorship",
            "Automated verification is not independent human review",
            "not peer reviewed", "does not change any published DOI metadata"));
        String markdown = Files.readString(root.resolve(directory + addendum));
        for (String report : List.of("technical-report-v1.md", "technical-report-v2.md",
                "technical-report-v2.1.md")) {
            verify(markdown, addendum, report, List.of());
            assertTrue(Files.isRegularFile(root.resolve(directory + report)),
                () -> "Missing historical report " + report);
        }
    }

    @Test
    void paperCatalogueLinksVersionBoundProvenanceAddendum() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/paper-ai-provenance-20261220.md";
        verify(Files.readString(root.resolve("docs/README.md")), "docs/README.md",
            addendum, List.of("Datierter KI-Herkunftsnachtrag"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "Automated verification is not independent human review",
            "Automated assistance was used to prepare parts of the software, tests and manuscript",
            "This addendum does not revise the historical manuscripts or their archives"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/5379c1da308affc20d358e0359ad9b7117258eec/paper/manuscript.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/e9288da967555d47bb7c80bc1d4eb5b33578d6f3/paper/software-paper.md",
            List.of());
    }

    @Test
    void erbenchCatalogueLinksVersionBoundProvenanceAddendum() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/erbench-ai-provenance-20261220.md";
        verify(Files.readString(root.resolve("docs/README.md")), "docs/README.md",
            addendum, List.of("Datierter KI-Herkunftsnachtrag zu ERBench"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "Automated verification is not independent human review",
            "This addendum does not revise the historical reports or their archives"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/bb005c8d061faf69517d5833b7296f6aede75303/docs/research/adaptive-erbench/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/bb005c8d061faf69517d5833b7296f6aede75303/docs/research/adaptive-erbench/scorer-correction.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/d6187057d41058ffcc3994156e245424524ca775/docs/research/hybridsr/erbench-prequalification/PUBLICATION.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/50409b989743f96c45f5f7bc5b2cb770e3283345/docs/research/erbench/native-author-followup-20261212/RESULTS.md",
            List.of());
    }

    @Test
    void recentSearchReportsLinkVersionBoundProvenanceAddendum() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/erbench-search-ai-provenance-20261221.md";
        verify(Files.readString(root.resolve("docs/README.md")), "docs/README.md",
            addendum, List.of("Datierter KI-Herkunftsnachtrag zu den neuen Suchverfahren"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "The specific contributions to the derivations and text",
            "Automated verification is not independent human review",
            "No independent human expert review of these reports",
            "No frozen data, archived result, original report or DOI metadata is modified"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/structure-reconstruction-20261220/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/joint-grammar-20261221/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/phase-blocks-20261221/README.md",
            List.of());
    }

    @Test
    void rejectsDeletedDisclosureAndMissingOrWrongLink() {
        String text = AI_EN + ". [Policy](docs/ai-use.md)";
        verify(text, "fixture", POLICY, List.of(AI_EN));
        assertThrows(AssertionError.class, () ->
            verify("[Policy](docs/ai-use.md)", "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(AI_EN, "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(text.replace("docs/ai-use.md", "docs/README.md"),
                "fixture", POLICY, List.of(AI_EN)));
    }

    @Test
    void codeFencesAndUnlinkedTextDoNotSatisfyTheContract() {
        String link = "[Policy](docs/ai-use.md)";
        String fence = "\u0060\u0060\u0060\n";
        assertThrows(AssertionError.class, () ->
            verify(AI_EN + "\n\n" + fence + link + "\n" + fence,
                "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(link + "\n\n" + fence + AI_EN + "\n" + fence,
                "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(AI_EN + " docs/ai-use.md", "fixture", POLICY, List.of(AI_EN)));
    }

    private static void verifyFile(Path root, String file, String link,
            List<String> requiredText) throws IOException {
        verify(Files.readString(root.resolve(file)), file, link, requiredText);
        if (!link.startsWith("https://")) {
            Path target = root.resolve(file).getParent().resolve(link).normalize();
            assertTrue(target.equals(root.resolve(POLICY)),
                () -> file + " does not link to the central policy");
            assertTrue(Files.isRegularFile(target), () -> "Missing " + target);
        }
    }

    private static void verify(String markdown, String file, String link,
            List<String> requiredText) {
        StringBuilder prose = new StringBuilder();
        List<String> destinations = new ArrayList<>();
        Parser.builder().build().parse(markdown).accept(new AbstractVisitor() {
            @Override
            public void visit(Text text) {
                prose.append(text.getLiteral()).append(' ');
            }

            @Override
            public void visit(Link node) {
                destinations.add(node.getDestination());
                visitChildren(node);
            }
        });
        String normalized = prose.toString().replaceAll("\\s+", " ");
        for (String required : requiredText) {
            assertTrue(normalized.contains(required),
                () -> file + " missing disclosure: " + required);
        }
        assertTrue(destinations.contains(link),
            () -> file + " missing policy or provenance link: " + link);
    }
}
