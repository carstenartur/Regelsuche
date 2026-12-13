package de.regelsuche.release;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Binds native receipts to retained first-read bytes and to the declared full Maven reactor. */
final class NativeQualityCollectionBindings {
    private static final String TREE = "target/reports/quality/supply-chain/dependency-tree.json";

    @FunctionalInterface interface Inputs { byte[] read(String path); }
    private NativeQualityCollectionBindings() {}

    static void aiKnowledge(Inputs inputs, String directory, String policyPath) throws IOException {
        JsonNode policy = json(inputs, policyPath);
        JsonNode receipt = json(inputs, directory + "native-maven-extraction.json");
        require("regelsuche.ai-knowledge-native-policy/v1".equals(text(policy, "schema")), "native AI policy schema differs");
        require("regelsuche.native-ai-extraction/v1".equals(text(receipt, "schema")), "native AI receipt schema differs");
        JsonNode release = policy.required("release");
        require("org.aiknowledge.core.AiKnowledgeRunner.verify".equals(text(receipt, "engine"))
            && text(release, "version").equals(text(receipt, "engineVersion"))
            && text(release, "sha256").matches("[0-9a-f]{64}")
            && text(release, "sha256").equals(text(receipt, "engineSha256")), "native AI engine identity binding differs");
        bound(inputs, policyPath, text(receipt, "policySha256"), false);
        for (String report : List.of("index", "complexity", "check"))
            bound(inputs, directory + report + ".json", text(receipt, report + "Sha256"), false);
    }

    static void mavenResolution(Inputs inputs, String manifestPath, String policyPath) throws Exception {
        JsonNode manifest = json(inputs, manifestPath);
        JsonNode policy = json(inputs, policyPath);
        require("regelsuche.maven-resolution-inputs/v1".equals(text(manifest, "schema")), "Maven resolution schema differs");
        require("org.apache.maven.plugins:maven-dependency-plugin:tree".equals(text(manifest, "producer"))
            && "full".equals(text(manifest, "profile")) && "ALL".equals(text(manifest, "scopes"))
            && manifest.path("omittedConflictNodesIncluded").isBoolean()
            && !manifest.path("omittedConflictNodesIncluded").booleanValue()
            && "MAVEN_GROUP_ARTIFACT_VERSION".equals(text(manifest, "componentIdentity")), "Maven resolution authority differs");
        Element root = pom(inputs, "pom.xml");
        String pluginVersion = value(child(root, "properties"), "maven.dependency.plugin.version");
        require(pluginVersion.equals(text(manifest, "producerVersion"))
            && "regelsuche-maven-dependency-tree".equals(text(policy.required("inventory"), "generator"))
            && pluginVersion.equals(text(policy.required("inventory"), "generatorVersion")), "Maven resolver version binding differs");
        require(text(manifest, "policyHash").equals("sha256:" + hash(canonical(policy))), "Maven inventory policy binding differs");
        String directory = Path.of(manifestPath).getParent() + "/";
        bound(inputs, directory + "bom.json", text(manifest, "rawBomHash"), true);
        Map<String, Element> expected = modules(inputs, root);
        JsonNode rows = manifest.required("modules");
        require(rows.isArray() && rows.size() == expected.size(), "Maven resolution module inventory differs");
        for (JsonNode row : rows) {
            String module = text(row, "module");
            Element sourcePom = expected.remove(module);
            require(sourcePom != null, "duplicate or undeclared Maven resolution module: " + module);
            String prefix = module.equals(".") ? "" : module + "/";
            String graphPath = prefix + TREE;
            require(graphPath.equals(text(row, "source")), "Maven resolution source path differs: " + module);
            bound(inputs, graphPath, text(row, "sha256"), true);
            bound(inputs, prefix + "pom.xml", text(row, "pomSha256"), true);
            bindCoordinates(json(inputs, graphPath), row, sourcePom, root, module);
        }
        require(expected.isEmpty(), "Maven resolution omits source modules");
    }

    private static void bindCoordinates(JsonNode graph, JsonNode row, Element pom, Element root, String module) {
        String group = inherited(pom, "groupId"), version = inherited(pom, "version"), artifact = value(pom, "artifactId");
        require(group.equals(value(root, "groupId")) && version.equals(value(root, "version")),
            "Maven module source version differs: " + module);
        require(group.equals(text(graph, "groupId")) && version.equals(text(graph, "version"))
            && artifact.equals(text(graph, "artifactId")), "Maven graph source coordinates differ: " + module);
        String reference = "pkg:maven/" + encode(group) + "/" + encode(artifact) + "@" + encode(version);
        require(reference.equals(text(row, "rootReference")), "Maven graph root reference differs: " + module);
    }

    private static Map<String, Element> modules(Inputs inputs, Element root) throws Exception {
        var result = new LinkedHashMap<String, Element>();
        result.put(".", root);
        addModules(inputs, root, result);
        var full = children(child(root, "profiles"), "profile").stream()
            .filter(profile -> "full".equals(value(profile, "id"))).toList();
        require(full.size() == 1, "missing or duplicate full Maven profile");
        addModules(inputs, full.getFirst(), result);
        return result;
    }

    private static void addModules(Inputs inputs, Element declaration, Map<String, Element> modules) throws Exception {
        for (Element module : children(child(declaration, "modules"), "module")) {
            String name = module.getTextContent().strip();
            Path relative = Path.of(name);
            require(!name.isBlank() && !name.equals(".") && !relative.isAbsolute()
                && relative.normalize().equals(relative) && !relative.startsWith(".."), "invalid Maven source module path");
            require(modules.putIfAbsent(name, pom(inputs, name + "/pom.xml")) == null, "duplicate Maven source module");
        }
    }

    private static byte[] bytes(Inputs inputs, String path) {
        byte[] result = inputs.read(path);
        require(result != null, "native evidence unavailable: " + path);
        return result;
    }

    private static JsonNode json(Inputs inputs, String path) throws IOException {
        JsonNode result = QualityAcceptanceCollection.JSON.readTree(bytes(inputs, path));
        require(result != null && result.isObject(), "native evidence must be a JSON object: " + path);
        return result;
    }

    private static void bound(Inputs inputs, String path, String expected, boolean prefixed) {
        String actual = (prefixed ? "sha256:" : "") + hash(bytes(inputs, path));
        require(actual.equals(expected), "native byte hash binding differs: " + path);
    }

    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static byte[] canonical(JsonNode value) throws IOException {
        return (QualityAcceptanceCollection.JSON.writeValueAsString(ordered(value)) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static Object ordered(JsonNode value) {
        if (value.isObject()) {
            var result = new TreeMap<String, Object>();
            value.properties().forEach(entry -> result.put(entry.getKey(), ordered(entry.getValue())));
            return result;
        }
        if (value.isArray()) return value.valueStream().map(NativeQualityCollectionBindings::ordered).toList();
        return value;
    }

    private static Element pom(Inputs inputs, String path) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes(inputs, path))).getDocumentElement();
    }

    private static String inherited(Element pom, String name) {
        return value(child(pom, name) == null ? child(pom, "parent") : pom, name);
    }

    private static String value(Element pom, String name) {
        Element found = child(pom, name);
        require(found != null && !found.getTextContent().isBlank(), "missing Maven source value: " + name);
        String result = found.getTextContent().strip();
        require(!result.contains("${"), "unresolved Maven source value: " + name);
        return result;
    }

    private static Element child(Element parent, String name) {
        List<Element> values = children(parent, name);
        require(values.size() <= 1, "duplicate Maven source element: " + name);
        return values.isEmpty() ? null : values.getFirst();
    }

    private static List<Element> children(Element parent, String name) {
        var result = new ArrayList<Element>();
        if (parent != null) for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element element && name.equals(element.getLocalName())) result.add(element);
        return result;
    }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"); }
    private static String text(JsonNode node, String name) {
        JsonNode result = node.required(name);
        require(result.isTextual() && !result.textValue().isBlank(), "missing native evidence text: " + name);
        return result.textValue();
    }
    private static void require(boolean valid, String reason) { if (!valid) throw new IllegalArgumentException(reason); }
}
