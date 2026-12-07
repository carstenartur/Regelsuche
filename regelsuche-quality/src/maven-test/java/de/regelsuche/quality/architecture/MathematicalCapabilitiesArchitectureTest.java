package de.regelsuche.quality.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** Checks the Maven product graph, independently of optional Gradle tooling. */
class MathematicalCapabilitiesArchitectureTest {
    private static final String GROUP = "io.github.carstenartur:";
    private static final Set<String> SDKS = Set.of("regelsuche-discovery-sdk", "regelsuche-optimization-sdk");
    private static final Set<String> INNER = Set.of("regelsuche-core", "regelsuche-egraph", "regelsuche-search",
            "regelsuche-validation", "regelsuche-measurement-core", "regelsuche-math-algorithms",
            "regelsuche-solver-ir", "regelsuche-solver-portfolio", "regelsuche-discovery", "regelsuche-learning");
    private static final Pattern SDK_IMPORT = Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?de\\.regelsuche\\.sdk\\.");
    private static final Path ROOT = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();

    @Test
    void innerMavenModulesCannotReachEitherSdk() throws Exception {
        var graph = projectGraph();
        assertTrue(INNER.stream().allMatch(module -> graph.containsKey(GROUP + module)), "all inner modules must participate in the Maven product graph");
        for (String module : INNER) {
            var reachable = reachable(GROUP + module, graph);
            assertTrue(SDKS.stream().noneMatch(sdk -> reachable.contains(GROUP + sdk)), () -> module + " reaches an outer SDK: " + reachable);
        }
        assertEquals(Set.of(), graph.get(GROUP + "regelsuche-core"));
        assertEquals(Set.of(), graph.get(GROUP + "regelsuche-measurement-core"));
        assertEquals(Set.of(GROUP + "regelsuche-core", GROUP + "regelsuche-egraph"), graph.get(GROUP + "regelsuche-search"));
    }

    @Test
    void publicSdkMavenEdgesRemainInward() throws Exception {
        var graph = projectGraph();
        assertEquals(Set.of(GROUP + "regelsuche-discovery", GROUP + "regelsuche-extension-api"), graph.get(GROUP + "regelsuche-discovery-sdk"));
        assertEquals(Set.of(GROUP + "regelsuche-search", GROUP + "regelsuche-math-algorithms", GROUP + "regelsuche-measurement-core"),
                graph.get(GROUP + "regelsuche-optimization-sdk"));
        for (String module : graph.keySet()) {
            assertFalse(reachable(module, graph).contains(module), () -> "cyclic Maven runtime dependency from " + module);
        }
    }

    @Test
    void innerProductionSourcesDoNotImportSdkTypes() throws IOException {
        for (String module : INNER) {
            Path source = ROOT.resolve(module).resolve("src/main/java");
            assertTrue(Files.isDirectory(source), () -> "missing source root " + source);
            try (var files = Files.walk(source)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    assertFalse(SDK_IMPORT.matcher(Files.readString(file)).find(), () -> "outer SDK import in " + file);
                }
            }
        }
    }

    @Test
    void scannerTraversesReactorCoordinatesAndIgnoresForeignCollisions() throws Exception {
        var root = xml("<project><groupId>local</groupId><artifactId>parent</artifactId></project>");
        var inner = module("inner", """
                <dependencies>
                  <dependency><groupId>${project.groupId}</groupId><artifactId>maven-build-contract</artifactId><scope>provided</scope></dependency>
                  <dependency><groupId>foreign</groupId><artifactId>regelsuche-discovery-sdk</artifactId></dependency>
                  <dependency><groupId>local</groupId><artifactId>rules</artifactId><scope>test</scope></dependency>
                </dependencies>
                <dependencyManagement><dependencies>
                  <dependency><groupId>local</groupId><artifactId>rules</artifactId></dependency>
                </dependencies></dependencyManagement>
                <build><plugins><plugin><dependencies>
                  <dependency><groupId>local</groupId><artifactId>rules</artifactId></dependency>
                </dependencies></plugin></plugins></build>
                """);
        var helper = module("maven-build-contract", """
                <profiles><profile><dependencies><dependency><groupId>${project.parent.groupId}</groupId>
                  <artifactId>regelsuche-discovery-sdk</artifactId><scope>runtime</scope>
                </dependency></dependencies></profile></profiles>
                """);
        var graph = projectGraph(root, List.of(inner, helper, module("rules", ""), module("regelsuche-discovery-sdk", "")));
        assertEquals(Set.of("local:maven-build-contract"), graph.get("local:inner"));
        assertEquals(Set.of("local:maven-build-contract", "local:regelsuche-discovery-sdk"), reachable("local:inner", graph));
    }

    @Test
    void dependencyTraversalDetectsIndirectSdkEdgesAndCycles() {
        var graph = Map.of("math", Set.of("helper"), "helper", Set.of("sdk"), "sdk", Set.of("math"));
        assertEquals(Set.of("helper", "sdk", "math"), reachable("math", graph));
        assertEquals(Set.of(), reachable("leaf", graph));
    }

    private static Element module(String artifact, String body) throws Exception {
        return xml("<project><parent><groupId>local</groupId></parent><artifactId>" + artifact + "</artifactId>" + body + "</project>");
    }

    private static Map<String, Set<String>> projectGraph() throws Exception {
        var root = xml(Files.readString(ROOT.resolve("pom.xml")));
        var modules = new LinkedHashSet<String>();
        collectModules(root, modules);
        for (Element profiles : children(root, "profiles")) {
            for (Element profile : children(profiles, "profile")) collectModules(profile, modules);
        }
        var models = new ArrayList<Element>();
        for (String module : modules) models.add(xml(Files.readString(ROOT.resolve(module).resolve("pom.xml"))));
        return projectGraph(root, models);
    }

    private static Map<String, Set<String>> projectGraph(Element root, List<Element> modules) {
        var reactor = new LinkedHashMap<String, Element>();
        reactor.put(coordinate(root, group(root), text(root, "artifactId")), root);
        for (Element module : modules) {
            var id = coordinate(module, group(module), text(module, "artifactId"));
            assertFalse(reactor.containsKey(id), () -> "duplicate Maven coordinate " + id);
            reactor.put(id, module);
        }
        assertTrue(productDependencies(root, reactor.keySet()).isEmpty(), "parent must not inject runtime project dependencies");
        var graph = new LinkedHashMap<String, Set<String>>();
        reactor.forEach((id, model) -> graph.put(id, productDependencies(model, reactor.keySet())));
        return graph;
    }

    private static String group(Element model) {
        String group = text(model, "groupId");
        return group.isEmpty() ? parentGroup(model) : group;
    }

    private static String parentGroup(Element model) {
        return children(model, "parent").stream().findFirst().map(parent -> text(parent, "groupId")).orElse("");
    }

    private static String coordinate(Element model, String group, String artifact) {
        String resolved = group.replace("${project.groupId}", group(model)).replace("${project.parent.groupId}", parentGroup(model));
        String name = artifact.replace("${project.artifactId}", text(model, "artifactId"));
        assertFalse(resolved.isBlank() || name.isBlank() || resolved.contains("${") || name.contains("${"),
                () -> "missing or unsupported Maven coordinate " + resolved + ":" + name);
        return resolved + ":" + name;
    }

    private static void collectModules(Element model, Set<String> result) {
        for (Element modules : children(model, "modules")) {
            for (Element module : children(modules, "module")) result.add(module.getTextContent().strip());
        }
    }

    private static Set<String> productDependencies(Element model, Set<String> reactor) {
        var dependencies = new LinkedHashSet<String>();
        collectDependencies(model, model, reactor, dependencies);
        for (Element profiles : children(model, "profiles")) {
            for (Element profile : children(profiles, "profile")) collectDependencies(model, profile, reactor, dependencies);
        }
        return Set.copyOf(dependencies);
    }

    private static void collectDependencies(Element model, Element container, Set<String> reactor, Set<String> result) {
        for (Element dependencies : children(container, "dependencies")) {
            for (Element dependency : children(dependencies, "dependency")) {
                String artifact = text(dependency, "artifactId");
                String scope = text(dependency, "scope");
                if (scope.equals("test") || scope.equals("import")) continue;
                String id = coordinate(model, text(dependency, "groupId"), artifact);
                if (reactor.contains(id)) result.add(id);
            }
        }
    }

    private static Set<String> reachable(String start, Map<String, Set<String>> graph) {
        var found = new HashSet<String>();
        var pending = new ArrayList<>(graph.getOrDefault(start, Set.of()));
        while (!pending.isEmpty()) {
            String next = pending.removeLast();
            if (found.add(next)) pending.addAll(graph.getOrDefault(next, Set.of()));
        }
        return Set.copyOf(found);
    }

    private static String text(Element parent, String name) {
        return children(parent, name).stream().findFirst().map(Element::getTextContent).orElse("").strip();
    }

    private static List<Element> children(Element parent, String name) {
        var result = new ArrayList<Element>();
        for (var child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && name.equals(element.getLocalName())) result.add(element);
        }
        return result;
    }

    private static Element xml(String source) throws ParserConfigurationException, SAXException, IOException {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(source))).getDocumentElement();
    }
}
