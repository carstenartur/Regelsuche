package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;

/** Exact Maven bindings shared by the dependency and runtime-version contracts. */
final class MavenVersionTestSupport {
    private MavenVersionTestSupport() { }

    static Element model(Path path) throws Exception {
        return MavenPomTestSupport.parse(path).getDocumentElement();
    }

    static String property(Element model, String name) {
        var properties = MavenPomTestSupport.directChild(model, "properties");
        assertNotNull(properties, "missing Maven properties");
        var values = MavenPomTestSupport.directChildTexts(properties, name);
        assertEquals(1, values.size(), name + " must have exactly one Maven authority");
        String value = values.getFirst();
        assertTrue(value.matches("[A-Za-z0-9][A-Za-z0-9._+-]*"), name + " must be a fixed version: " + value);
        assertFalse(value.equals("LATEST") || value.equals("RELEASE"), name + " must not use a moving Maven selector");
        return value;
    }

    static Element managedDependency(Element model, String coordinate, String property) {
        var management = MavenPomTestSupport.directChild(model, "dependencyManagement");
        var dependency = unique(coordinates(MavenPomTestSupport.directChild(management, "dependencies"),
            "dependency", coordinate), "managed dependency " + coordinate);
        assertEquals("${" + property + "}", MavenPomTestSupport.directChildText(dependency, "version"), coordinate);
        property(model, property);
        return dependency;
    }

    static Element managedPlugin(Element model, String coordinate, String property) {
        var build = MavenPomTestSupport.directChild(model, "build");
        var management = MavenPomTestSupport.directChild(build, "pluginManagement");
        var plugin = unique(coordinates(MavenPomTestSupport.directChild(management, "plugins"),
            "plugin", coordinate), "managed plugin " + coordinate);
        assertEquals("${" + property + "}", MavenPomTestSupport.directChildText(plugin, "version"), coordinate);
        property(model, property);
        return plugin;
    }

    static Element dependency(Element model, String coordinate) {
        var dependency = unique(coordinates(MavenPomTestSupport.directChild(model, "dependencies"),
            "dependency", coordinate), "dependency " + coordinate);
        assertNull(MavenPomTestSupport.directChild(dependency, "version"), coordinate + " must inherit its managed version");
        return dependency;
    }

    static Element plugin(Element model, String coordinate) {
        var build = MavenPomTestSupport.directChild(model, "build");
        var plugin = unique(coordinates(MavenPomTestSupport.directChild(build, "plugins"),
            "plugin", coordinate), "plugin " + coordinate);
        assertNull(MavenPomTestSupport.directChild(plugin, "version"), coordinate + " must inherit its managed version");
        return plugin;
    }

    static List<Element> elements(Element parent, String localName) {
        var result = new ArrayList<Element>();
        if (parent == null) return List.of();
        var nodes = parent.getElementsByTagNameNS("*", localName);
        for (int i = 0; i < nodes.getLength(); i++) result.add((Element) nodes.item(i));
        return List.copyOf(result);
    }

    static List<Element> coordinates(Element parent, String kind, String coordinate) {
        return elements(parent, kind).stream().filter(element -> coordinate.equals(coordinate(element, kind))).toList();
    }

    private static String coordinate(Element element, String kind) {
        String group = MavenPomTestSupport.directChildText(element, "groupId");
        if (group == null && kind.equals("plugin")) group = "org.apache.maven.plugins";
        return group + ":" + MavenPomTestSupport.directChildText(element, "artifactId");
    }

    static Element unique(List<Element> elements, String label) {
        assertEquals(1, elements.size(), label + " must be declared exactly once");
        return elements.getFirst();
    }
}
