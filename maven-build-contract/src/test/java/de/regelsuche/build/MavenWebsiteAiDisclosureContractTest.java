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

/** Source-level disclosure contract for the two current public HTML entry points. */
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

    private static void verify(String html, String paragraphId, List<String> requiredText)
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
        assertTrue(parser.links.contains(POLICY_LINK), paragraphId + " missing policy link");
    }
}
