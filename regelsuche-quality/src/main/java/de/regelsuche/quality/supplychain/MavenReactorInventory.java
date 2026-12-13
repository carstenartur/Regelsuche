package de.regelsuche.quality.supplychain;

import static de.regelsuche.quality.supplychain.SupplyChainJson.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Expected source modules and coordinates, independent of whichever reports happen to exist. */
final class MavenReactorInventory {
    record Module(String directory, String group, String artifact, String version) {}
    record Reactor(List<Module> modules, String dependencyPluginVersion) {}

    private MavenReactorInventory() {}

    static Reactor read(Path root, String profileId) throws IOException {
        Element project = parse(file(root, Path.of("pom.xml")));
        String group = value(project, "groupId");
        String version = value(project, "version");
        var modules = new LinkedHashMap<String, Module>();
        modules.put(".", new Module(".", group, value(project, "artifactId"), version));
        add(root, project, group, version, modules);
        boolean found = false;
        for (Element profile : children(child(project, "profiles"), "profile")) {
            if (profileId.equals(value(profile, "id"))) {
                require(!found, "duplicate Maven profile: " + profileId);
                found = true;
                add(root, profile, group, version, modules);
            }
        }
        require(found, "missing Maven reactor profile: " + profileId);
        return new Reactor(List.copyOf(modules.values()),
            value(child(project, "properties"), "maven.dependency.plugin.version"));
    }

    private static void add(Path root, Element project, String group, String version,
                            Map<String, Module> modules) throws IOException {
        for (Element declaration : children(child(project, "modules"), "module")) {
            String directory = declaration.getTextContent().strip();
            require(!directory.isBlank() && !directory.equals("."), "invalid Maven module directory");
            Element pom = parse(file(root, Path.of(directory).resolve("pom.xml")));
            Element parent = child(pom, "parent");
            String moduleGroup = inherited(pom, parent, "groupId");
            String moduleVersion = inherited(pom, parent, "version");
            require(group.equals(moduleGroup) && version.equals(moduleVersion),
                "reactor module coordinate/version differs: " + directory);
            var module = new Module(directory, moduleGroup, value(pom, "artifactId"), moduleVersion);
            require(modules.putIfAbsent(directory, module) == null, "duplicate Maven module: " + directory);
        }
    }

    private static String inherited(Element project, Element parent, String name) {
        return value(child(project, name) == null ? parent : project, name);
    }

    private static String value(Element project, String name) {
        Element found = child(project, name);
        require(found != null && !found.getTextContent().isBlank(), "missing POM value: " + name);
        String value = found.getTextContent().strip();
        require(!value.contains("${"), "unresolved POM value: " + name);
        return value;
    }

    private static Element child(Element parent, String name) {
        List<Element> values = children(parent, name);
        require(values.size() <= 1, "duplicate POM element: " + name);
        return values.isEmpty() ? null : values.getFirst();
    }

    private static List<Element> children(Element parent, String name) {
        var result = new ArrayList<Element>();
        if (parent != null) for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element element && name.equals(element.getLocalName())) result.add(element);
        return result;
    }

    private static Element parse(Path path) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory.newDocumentBuilder().parse(path.toFile()).getDocumentElement();
        } catch (javax.xml.parsers.ParserConfigurationException | org.xml.sax.SAXException failure) {
            throw new IOException("invalid Maven source model: " + path, failure);
        }
    }
}
