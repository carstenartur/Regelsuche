package de.regelsuche.architecture;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** Reads the declarations that can add modules or production dependencies to the Maven reactor. */
final class MavenModuleModel {
    private static final String NAMESPACE = "http://maven.apache.org/POM/4.0.0";

    private MavenModuleModel() { }

    static List<String> modules(String xml) {
        return sections(project(xml), "modules").stream()
            .flatMap(section -> children(section, "module").stream())
            .map(Element::getTextContent).map(String::strip).distinct().toList();
    }

    static List<String> productionDependencies(String xml) {
        return sections(project(xml), "dependencies").stream()
            .flatMap(section -> children(section, "dependency").stream())
            .filter(dependency -> !List.of("test", "import").contains(text(dependency, "scope")))
            .map(dependency -> literalCoordinateField(dependency, "groupId") + ":"
                + literalCoordinateField(dependency, "artifactId"))
            .distinct().toList();
    }

    private static String literalCoordinateField(Element dependency, String name) {
        String value = text(dependency, name);
        if (value.isBlank() || value.contains("${")) {
            throw new IllegalArgumentException("architecture checks require a literal Maven " + name + ": " + value);
        }
        return value;
    }

    private static List<Element> sections(Element project, String name) {
        var sections = new ArrayList<>(children(project, name));
        for (var profiles : children(project, "profiles")) {
            for (var profile : children(profiles, "profile")) sections.addAll(children(profile, name));
        }
        return sections;
    }

    private static String text(Element parent, String name) {
        var values = children(parent, name);
        if (values.size() > 1) throw new IllegalArgumentException("duplicate Maven field: " + name);
        return values.isEmpty() ? "" : values.getFirst().getTextContent().strip();
    }

    private static List<Element> children(Element parent, String name) {
        var result = new ArrayList<Element>();
        for (var child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && NAMESPACE.equals(element.getNamespaceURI())
                    && name.equals(element.getLocalName())) result.add(element);
        }
        return result;
    }

    private static Element project(String xml) {
        try {
            var factory = DocumentBuilderFactory.newNSInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var root = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml))).getDocumentElement();
            if (!NAMESPACE.equals(root.getNamespaceURI()) || !"project".equals(root.getLocalName())) {
                throw new IllegalArgumentException("not a Maven project model");
            }
            return root;
        } catch (ParserConfigurationException | SAXException | IOException failure) {
            throw new IllegalArgumentException("cannot read Maven module model", failure);
        }
    }
}
