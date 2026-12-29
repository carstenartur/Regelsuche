package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Source-level disclosure contracts for public HTML entry points and audited research notes. */
class MavenWebsiteAiDisclosureContractTest {
    private static final String POLICY_LINK =
        "https://github.com/carstenartur/Regelsuche/blob/main/docs/ai-use.md";
    private static final List<String> EN = List.of(
        "Generative AI contributed substantially",
        "Independent expert review of the mathematical manuscripts is pending",
        "automated verification is not independent human review");
    private static final List<String> DE = List.of(
        "Generative KI war erheblich",
        "Eine unabhängige fachliche Begutachtung der mathematischen Manuskripte steht aus",
        "Automatisierte Prüfungen ersetzen keine unabhängige menschliche Begutachtung");
    private static final List<String> RESEARCH = List.of(
        "Generative KI war an Herleitungen, Prüfprogrammen und Texten erheblich beteiligt",
        "Eine unabhängige fachliche Begutachtung steht aus");

    @Test
    void websiteEntryPointsLinkThePolicyInTheirDisclosureParagraphs() throws IOException {
        Path root = repositoryRoot();
        String home = Files.readString(root.resolve("docs/index.html"));
        verify(home, "ai-disclosure-en", EN);
        verify(home, "ai-disclosure-de", DE);
        verify(Files.readString(root.resolve("docs/forschungsnotizen/index.html")),
            "research-ai-disclosure", RESEARCH);
        assertTrue(Files.isRegularFile(root.resolve("docs/ai-use.md")));
    }

    @Test
    void missingWrongDuplicateAndCommentedDisclosuresAreRejected() throws IOException {
        String id = "ai-disclosure-en";
        String paragraph = "<p id=\"" + id + "\">" + String.join(". ", EN)
            + ". <a href=\"" + POLICY_LINK + "\">Policy</a></p>";
        verify(paragraph, id, EN);
        assertThrows(AssertionError.class, () -> verify("<!--" + paragraph + "-->", id, EN));
        assertThrows(AssertionError.class, () ->
            verify(paragraph.replace(POLICY_LINK, "https://example.com"), id, EN));
        assertThrows(AssertionError.class, () ->
            verify(paragraph.replace(EN.getFirst(), "Project development"), id, EN));
        assertThrows(AssertionError.class, () -> verify(paragraph + paragraph, id, EN));
        assertThrows(AssertionError.class, () ->
            verify(paragraph.replace("<a href=", "</p><p><a href="), id, EN));
    }

    private static final String SILVERBOX_ADDENDUM =
        "docs/research/silverbox/ai-provenance-addendum-20261220.md";
    private static final String SILVERBOX_LINK =
        "https://github.com/carstenartur/Regelsuche/blob/main/" + SILVERBOX_ADDENDUM;
    private static final String SILVERBOX_ID = "silverbox-ai-provenance";
    private static final List<String> SILVERBOX = List.of(
        "Datierter Herkunftsnachtrag (20. Dezember 2026)",
        "Die individuelle KI-Zuschreibung für Entwicklung, Herleitung und Berichtstext ist nicht dokumentiert",
        "Automatisierte Verifikation ersetzt keine unabhängige menschliche Begutachtung",
        "Die archivierten Fassungen bleiben unverändert");

    @Test
    void silverboxCatalogueLinksDatedProvenance() throws IOException {
        Path root = repositoryRoot();
        verify(Files.readString(root.resolve("docs/forschungsnotizen/index.html")),
            SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK);
        assertTrue(Files.isRegularFile(root.resolve(SILVERBOX_ADDENDUM)));
    }

    @Test
    void silverboxCatalogueRejectsMissingWrongSplitAndCommentedAddendum() throws IOException {
        String paragraph = "<p id=\"" + SILVERBOX_ID + "\"><a href=\"" + SILVERBOX_LINK + "\">"
            + SILVERBOX.getFirst() + "</a>. " + String.join(". ", SILVERBOX.subList(1, SILVERBOX.size())) + "</p>";
        verify(paragraph, SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK);
        assertThrows(AssertionError.class, () -> verify(
            paragraph.replace(SILVERBOX_LINK, POLICY_LINK), SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK));
        assertThrows(AssertionError.class, () -> verify(
            paragraph.replace(SILVERBOX.get(1), "Provenance"), SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK));
        assertThrows(AssertionError.class, () -> verify(
            "<!--" + paragraph + "-->", SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK));
        assertThrows(AssertionError.class, () -> verify(
            paragraph + paragraph, SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK));
        assertThrows(AssertionError.class, () -> verify(
            paragraph.replace("<a href=", "</p><p><a href="), SILVERBOX_ID, SILVERBOX, SILVERBOX_LINK));
    }

    // Preserve the existing, artifact-specific statements; do not infer new authorship.
    private static final List<ResearchDisclosure> RESEARCH_NOTES = List.of(
        new ResearchDisclosure(
            "a135311/index.html",
            "OpenAI Codex hat diese Fassung, die Darstellung des Arguments und das Prüfskript ausgearbeitet",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "chronologie/index.html",
            "OpenAI Codex hat an der Beweisentwicklung mitgewirkt",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "endliche-siebe/index.html",
            "Herleitung, Prüfprogramme und Text entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "endliche-siebe/papers/diameters-de.html",
            "Suche, Berechnungen, Formalisierung und Text entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "endliche-siebe/papers/diameters.html",
            "involved substantial AI assistance",
            "Independent mathematical review is pending"),
        new ResearchDisclosure(
            "endliche-siebe/papers/ordinary-de.html",
            "Suche, Berechnungen, Formalisierung und Text entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "endliche-siebe/papers/ordinary.html",
            "involved substantial AI assistance",
            "Independent mathematical review is pending"),
        new ResearchDisclosure(
            "endliche-siebe/papers/paired-de.html",
            "Suche, Berechnungen, Formalisierung und Text entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "endliche-siebe/papers/paired.html",
            "involved substantial AI assistance",
            "Independent mathematical review is pending"),
        new ResearchDisclosure(
            "jacobsthal/index.html",
            "Herleitung, Literaturabgleich und Ausarbeitung erfolgten mit erheblicher KI-Unterstützung",
            "stehen eine unabhängige fachliche Begutachtung und eine eigene formale Verifikation aus"),
        new ResearchDisclosure(
            "primachsenrekord/index.html",
            "Der Projektentwurf und die Prüfprogramme entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung und eine abschließende Prüfung der Literaturpriorität stehen aus"),
        new ResearchDisclosure(
            "primquadrate/kofaktoren.html",
            "Die Notiz und die Nachrechnung entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "verschiebung-drei/index.html",
            "Die Beweisentwicklung, diese Fassung und die Prüfprogramme entstanden mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "wachstum/index.html",
            "KI war an der mathematischen Herleitung und an der Ausarbeitung des Textes wesentlich beteiligt",
            "Eine unabhängige fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "verschobene-streifen/index.html",
            "Generative KI war an Herleitung, Implementierung und Text erheblich beteiligt",
            "Eine externe fachliche Begutachtung steht aus"),
        new ResearchDisclosure(
            "primzahlluecken/index.html",
            "Die neuen Folgerungen und das Prüfprogramm entstanden mit erheblicher KI-Unterstützung",
            "Unabhängige fachliche Begutachtung und Klärung der Literaturpriorität stehen aus"),
        new ResearchDisclosure(
            "primzahlluecken/english.html",
            "The new deductions and the verifier were developed with substantial AI assistance",
            "Independent mathematical review and assessment of priority remain outstanding"),
        new ResearchDisclosure(
            "thompson-rangfolge/index.html",
            "Herleitung, Text und Prüfprogramm entstanden mit erheblicher KI-Unterstützung",
            "Unabhängige fachliche Begutachtung und eine umfassende Prüfung der Priorität stehen aus"),
        new ResearchDisclosure(
            "thompson-rangfolge/english.html",
            "The derivation, writing and verifier used substantial AI assistance",
            "Independent mathematical review and a comprehensive priority check remain open"),
        new ResearchDisclosure(
            "jacobsthal/english.html",
            "This note's derivation and writing used substantial AI assistance",
            "Independent mathematical review is pending. The formal theorem above covers the December corollary. The November derivation remains a written proof"),
        new ResearchDisclosure(
            "jacobsthal/applications.html",
            "Forschungsentwurf mit erheblicher KI-Unterstützung",
            "Externe Begutachtung offen"),
        new ResearchDisclosure(
            "primquadrate/kofaktoren-en.html",
            "Substantial AI assistance was used in the project",
            "Independent mathematical review is pending"),
        new ResearchDisclosure(
            "primquadrate/index.html",
            "KI-Systeme in erheblichem Umfang zum Einsatz",
            "Die Arbeitsfassung hat kein unabhängiges fachliches Peer-Review durchlaufen"),
        new ResearchDisclosure(
            "primachsenrekord/teilbasen.html",
            "Mathematischer Projektentwurf mit KI-Unterstützung",
            "Eine externe Begutachtung steht aus"),
        new ResearchDisclosure(
            "anwendungen/index.html",
            "Quellenprüfung, Herleitungen, Programme, interne Gegenprüfungen und Redaktion entstanden mit erheblicher KI-Unterstützung",
            "Die analytischen Entwürfe sind nicht durch diesen Prüflauf extern begutachtet"),
        new ResearchDisclosure(
            "anwendungen/english.html",
            "Source checks, derivations, code, internal verification and writing used substantial AI assistance",
            "External peer review is pending"),
        new ResearchDisclosure(
            "einordnung/index.html",
            "Die Herleitungen, Quellenprüfung, Programmierung und Redaktion erfolgten mit erheblicher KI-Unterstützung",
            "Eine unabhängige fachliche Begutachtung steht aus")
    );

    @Test
    void allResearchReadingPagesHaveAnExplicitDisclosureContract() throws IOException {
        Path directory = repositoryRoot().resolve("docs/forschungsnotizen");
        verifyResearchInventory(directory, disclosures(directory));
    }

    @Test
    void researchInventoryRejectsUnclassifiedMissingAndDuplicatePages(@TempDir Path directory)
            throws IOException {
        Files.writeString(directory.resolve("index.html"), "<p>Catalogue</p>");
        Files.createDirectory(directory.resolve("example"));
        Path note = directory.resolve("example/index.html");
        Files.writeString(note, "<p>Example</p>");
        ResearchDisclosure disclosure = new ResearchDisclosure(
            "example/index.html", "AI helped", "Review pending");
        verifyResearchInventory(directory, List.of(disclosure));

        Path newNote = directory.resolve("example/english.html");
        Files.writeString(newNote, "<p>New reading page</p>");
        assertThrows(AssertionError.class, () -> verifyResearchInventory(directory,
            List.of(disclosure)));
        Files.delete(newNote);

        assertThrows(AssertionError.class, () -> verifyResearchInventory(directory,
            List.of(disclosure, disclosure)));
        Files.delete(note);
        assertThrows(AssertionError.class, () -> verifyResearchInventory(directory,
            List.of(disclosure)));
    }

    // Existing source-specific contracts remain fixed. New reading pages can
    // register one of the two standard disclosure pairs without editing Java.
    private static List<ResearchDisclosure> disclosures(Path directory) throws IOException {
        List<ResearchDisclosure> result = new ArrayList<>(RESEARCH_NOTES);
        for (String line : Files.readAllLines(directory.resolve("reading-pages.txt"))) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] entry = line.strip().split("\\s+", 2);
            assertEquals(2, entry.length, line);
            String path = entry[1];
            assertTrue(path.endsWith(".html") && !path.contains("..")
                && !path.contains("\\") && !Path.of(path).isAbsolute(), line);
            result.add(switch (entry[0]) {
                case "de" -> new ResearchDisclosure(path, "mit erheblicher KI-Unterstützung",
                    "Eine unabhängige fachliche Begutachtung steht aus");
                case "en" -> new ResearchDisclosure(path, "substantial AI assistance",
                    "Independent mathematical review is pending");
                default -> throw new IllegalArgumentException(line);
            });
        }
        return result;
    }

    @Test
    void newReadingPagesRequireTheRegisteredLanguageAndPairedDisclosure(@TempDir Path directory)
            throws IOException {
        Path list = directory.resolve("reading-pages.txt");
        Files.writeString(list, "de abstand.html\nen gap.html\n");
        var pages = disclosures(directory);
        var german = pages.get(RESEARCH_NOTES.size());
        var english = pages.getLast();
        String paragraph = "<p>Der Text entstand mit erheblicher KI-Unterstützung. "
            + "Eine unabhängige fachliche Begutachtung steht aus.</p>";
        verifyResearchNote(paragraph, german);
        assertThrows(AssertionError.class, () -> verifyResearchNote(paragraph, english));
        Files.writeString(list, "de ../outside.html\n");
        assertThrows(AssertionError.class, () -> disclosures(directory));
    }

    private static void verifyResearchInventory(Path directory, List<ResearchDisclosure> disclosures)
            throws IOException {
        List<String> actual;
        try (var files = Files.walk(directory)) {
            actual = files.filter(Files::isRegularFile)
                .map(directory::relativize)
                .map(path -> path.toString().replace('\\', '/'))
                .filter(path -> path.endsWith(".html") && !path.equals("index.html"))
                .sorted().toList();
        }
        List<String> declared = disclosures.stream().map(ResearchDisclosure::path)
            .sorted().toList();
        assertEquals(declared, actual,
            "Every research reading page needs one explicit, source-bound disclosure contract");
    }

    @Test
    void auditedResearchNotesRetainTheirOwnDisclosureAndReviewBoundary() throws IOException {
        Path directory = repositoryRoot().resolve("docs/forschungsnotizen");
        for (ResearchDisclosure disclosure : disclosures(directory)) {
            verifyResearchNote(Files.readString(directory.resolve(disclosure.path())), disclosure);
        }
    }

    @Test
    void researchNoteRejectsMissingSplitAndCommentedDisclosures() throws IOException {
        ResearchDisclosure disclosure = new ResearchDisclosure(
            "fixture.html", "AI helped with this derivation", "Independent review is pending");
        String paragraph = "<p>" + disclosure.ai() + ". " + disclosure.review() + ".</p>";
        verifyResearchNote(paragraph, disclosure);
        assertThrows(AssertionError.class, () -> verifyResearchNote(
            paragraph.replace(disclosure.ai(), "Project description"), disclosure));
        assertThrows(AssertionError.class, () -> verifyResearchNote(
            paragraph.replace(disclosure.review(), "Checks passed"), disclosure));
        assertThrows(AssertionError.class, () -> verifyResearchNote(
            "<!--" + paragraph + "-->", disclosure));
        assertThrows(AssertionError.class, () -> verifyResearchNote(
            "<p>" + disclosure.ai() + "</p><p>" + disclosure.review() + "</p>", disclosure));
    }

    private static void verifyResearchNote(String html, ResearchDisclosure disclosure)
            throws IOException {
        List<String> paragraphs = new ArrayList<>();
        new ParserDelegator().parse(new StringReader(html), new HTMLEditorKit.ParserCallback() {
            private StringBuilder paragraph;

            @Override
            public void handleStartTag(HTML.Tag tag, MutableAttributeSet attributes, int position) {
                if (tag == HTML.Tag.P) {
                    paragraph = new StringBuilder();
                }
            }

            @Override
            public void handleEndTag(HTML.Tag tag, int position) {
                if (tag == HTML.Tag.P && paragraph != null) {
                    paragraphs.add(paragraph.toString().replaceAll("\\s+", " "));
                    paragraph = null;
                }
            }

            @Override
            public void handleText(char[] data, int position) {
                if (paragraph != null) {
                    paragraph.append(data).append(' ');
                }
            }
        }, true);
        assertTrue(paragraphs.stream().anyMatch(paragraph ->
                paragraph.contains(disclosure.ai()) && paragraph.contains(disclosure.review())),
            () -> disclosure.path() + " missing paired AI disclosure and review boundary");
    }

    private record ResearchDisclosure(String path, String ai, String review) { }

    private static void verify(String html, String paragraphId, List<String> requiredText)
            throws IOException {
        verify(html, paragraphId, requiredText, POLICY_LINK);
    }

    private static void verify(String html, String paragraphId, List<String> requiredText, String requiredLink)
            throws IOException {
        class DisclosureParser extends HTMLEditorKit.ParserCallback {
            private final StringBuilder prose = new StringBuilder();
            private final List<String> links = new ArrayList<>();
            private int occurrences;
            private boolean active;

            @Override
            public void handleStartTag(HTML.Tag tag, MutableAttributeSet attributes, int position) {
                if (tag == HTML.Tag.P) {
                    active = paragraphId.equals(attributes.getAttribute(HTML.Attribute.ID));
                    if (active) {
                        occurrences++;
                    }
                } else if (active && tag == HTML.Tag.A
                        && attributes.getAttribute(HTML.Attribute.HREF) instanceof String destination) {
                    links.add(destination);
                }
            }

            @Override
            public void handleEndTag(HTML.Tag tag, int position) {
                if (tag == HTML.Tag.P) {
                    active = false;
                }
            }

            @Override
            public void handleText(char[] data, int position) {
                if (active) {
                    prose.append(data).append(' ');
                }
            }
        }
        DisclosureParser parser = new DisclosureParser();
        new ParserDelegator().parse(new StringReader(html), parser, true);
        assertEquals(1, parser.occurrences, "Expected one disclosure paragraph: " + paragraphId);
        String normalized = parser.prose.toString().replaceAll("\\s+", " ");
        for (String required : requiredText) {
            assertTrue(normalized.contains(required), paragraphId + " missing disclosure: " + required);
        }
        assertTrue(parser.links.contains(requiredLink), paragraphId + " missing disclosure link");
    }
}
