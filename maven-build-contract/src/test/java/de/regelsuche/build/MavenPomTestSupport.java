package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/** Shared secure POM parsing and exact workflow helpers for build contracts. */
final class MavenPomTestSupport {
    static final String RESOURCE_TIMER_INVOCATION = "\"${verification_timer[@]}\" ";
    static final String RESOURCE_TELEMETRY_PREAMBLE = """
        set -euo pipefail
        verification_timer=()
        if command -v /usr/bin/time >/dev/null 2>&1; then
          verification_timer=(/usr/bin/time -v)
        else
          echo 'GNU time unavailable; recording resource snapshots only.'
        fi
        java -XshowSettings:vm -version 2>&1 || true
        free -h || true
        df -h "${GITHUB_WORKSPACE:-$PWD}" || true
        trap 'verification_status=$?; free -h || true; df -h "${GITHUB_WORKSPACE:-$PWD}" || true; exit "$verification_status"' EXIT
        """;

    private MavenPomTestSupport() {
    }

    static String withoutResourceTelemetry(String script) {
        if (!script.contains("verification_timer")) {
            return script.strip();
        }
        assertTrue(script.startsWith(RESOURCE_TELEMETRY_PREAMBLE),
            "only the exact resource diagnostic preamble may wrap a lifecycle");
        String body = script.substring(RESOURCE_TELEMETRY_PREAMBLE.length());
        int invocation = body.indexOf(RESOURCE_TIMER_INVOCATION);
        assertTrue(invocation >= 0
                && invocation == body.lastIndexOf(RESOURCE_TIMER_INVOCATION)
                && body.startsWith(RESOURCE_TIMER_INVOCATION + "mvn ", invocation),
            "the resource timer must wrap exactly one Maven command");
        body = body.replace(RESOURCE_TIMER_INVOCATION, "");
        assertFalse(body.contains("verification_timer"),
            "the lifecycle body must not change the validated resource timer");
        return body.strip();
    }

    static Path repositoryRoot() {
        String configured = System.getProperty("regelsuche.repositoryRoot");
        assertNotNull(
            configured,
            "Maven must expose maven.multiModuleProjectDirectory to tests"
        );
        Path root = Path.of(configured).toAbsolutePath().normalize();
        assertTrue(
            Files.isRegularFile(root.resolve("pom.xml")),
            () -> "no root pom.xml below " + root
        );
        return root;
    }

    static Document parse(Path path)
            throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature(
            "http://apache.org/xml/features/disallow-doctype-decl",
            true
        );
        factory.setFeature(
            "http://xml.org/sax/features/external-general-entities",
            false
        );
        factory.setFeature(
            "http://xml.org/sax/features/external-parameter-entities",
            false
        );
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        try (InputStream input = Files.newInputStream(path)) {
            return factory.newDocumentBuilder().parse(input);
        }
    }

    static Element directChild(Element parent, String localName) {
        if (parent == null) {
            return null;
        }
        for (Node child = parent.getFirstChild();
                child != null;
                child = child.getNextSibling()) {
            if (child instanceof Element element
                    && localName.equals(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    static String directChildText(Element parent, String localName) {
        Element child = directChild(parent, localName);
        return child == null ? null : child.getTextContent().trim();
    }

    static List<String> directChildTexts(
            Element parent,
            String localName) {
        assertNotNull(parent);
        List<String> values = new ArrayList<>();
        for (Node child = parent.getFirstChild();
                child != null;
                child = child.getNextSibling()) {
            if (child instanceof Element element
                    && localName.equals(element.getLocalName())) {
                values.add(element.getTextContent().trim());
            }
        }
        return List.copyOf(values);
    }
}
