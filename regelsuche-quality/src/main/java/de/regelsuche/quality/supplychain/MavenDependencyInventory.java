package de.regelsuche.quality.supplychain;

import static de.regelsuche.quality.supplychain.SupplyChainJson.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Projects the current Maven resolver's unfiltered per-module trees into deterministic CycloneDX. */
public final class MavenDependencyInventory {
    public static final String TREE = "target/reports/quality/supply-chain/dependency-tree.json";
    public static final Path POLICY = Path.of("config/quality/supply-chain-maven-policy.json");
    private static final Set<String> NODE_FIELDS = Set.of("groupId", "artifactId", "version", "type",
        "scope", "classifier", "optional", "children");

    private MavenDependencyInventory() {}

    public static void generate(Path root, String profile, Instant reactorStart, Path output) throws IOException {
        require(reactorStart != null && !reactorStart.isAfter(Instant.now()), "invalid reactor start");
        Path directory = checked(root, output);
        var reactor = MavenReactorInventory.read(root, profile);
        var policy = read(file(root, POLICY));
        require("regelsuche-maven-dependency-tree".equals(text(policy.required("inventory"), "generator"))
            && reactor.dependencyPluginVersion().equals(text(policy.required("inventory"), "generatorVersion")),
            "live Maven inventory policy does not bind the resolver version");
        var components = new TreeMap<String, ObjectNode>();
        var edges = new TreeMap<String, Set<String>>();
        var inputs = JSON.createObjectNode().put("schema", "regelsuche.maven-resolution-inputs/v1")
            .put("producer", "org.apache.maven.plugins:maven-dependency-plugin:tree")
            .put("producerVersion", reactor.dependencyPluginVersion()).put("profile", profile)
            .put("scopes", "ALL").put("omittedConflictNodesIncluded", false)
            .put("componentIdentity", "MAVEN_GROUP_ARTIFACT_VERSION");
        var sources = inputs.putArray("modules");
        String rootReference = null;
        for (var module : reactor.modules()) {
            Path relative = Path.of(module.directory()).resolve(TREE).normalize();
            Path source = file(root, relative);
            require(!Files.getLastModifiedTime(source).toInstant().isBefore(reactorStart),
                "dependency graph predates the current Maven reactor: " + relative);
            var tree = read(source);
            require(module.group().equals(text(tree, "groupId"))
                && module.artifact().equals(text(tree, "artifactId"))
                && module.version().equals(text(tree, "version")),
                "dependency graph belongs to different Maven coordinates: " + relative);
            String reference = collect(tree, components, edges, 0);
            if (rootReference == null) rootReference = reference;
            else edges.get(rootReference).add(reference);
            sources.addObject().put("module", module.directory())
                .put("source", relative.toString().replace('\\', '/')).put("sha256", hash(source))
                .put("pomSha256", hash(file(root, Path.of(module.directory()).resolve("pom.xml"))))
                .put("rootReference", reference);
        }
        require(components.size() > reactor.modules().size(), "resolved external dependency inventory is empty");
        var bom = JSON.createObjectNode().put("bomFormat", "CycloneDX").put("specVersion", "1.6").put("version", 1);
        var metadata = bom.putObject("metadata");
        ObjectNode application = components.remove(rootReference).deepCopy().put("type", "application");
        metadata.set("component", application);
        metadata.putObject("tools").putArray("components").addObject()
            .put("type", "application").put("group", "org.apache.maven.plugins")
            .put("name", "maven-dependency-plugin").put("version", reactor.dependencyPluginVersion());
        bom.set("components", JSON.valueToTree(components.values()));
        var dependencies = bom.putArray("dependencies");
        edges.forEach((reference, targets) -> dependencies.addObject().put("ref", reference)
            .set("dependsOn", JSON.valueToTree(targets)));
        Path raw = directory.resolve("bom.json");
        write(root, raw, canonical(bom));
        SupplyChainInventory.generate(root, raw, directory, POLICY);
        inputs.put("rawBomHash", hash(raw)).put("policyHash", hash(canonical(policy)));
        write(root, directory.resolve("resolution-inputs.json"), canonical(inputs));
    }

    private static String collect(JsonNode node, Map<String, ObjectNode> components,
                                  Map<String, Set<String>> edges, int depth) {
        require(depth <= 256, "dependency graph is excessively deep");
        fields(node, NODE_FIELDS);
        String group = text(node, "groupId"), artifact = text(node, "artifactId"), version = text(node, "version");
        require(group.matches("[A-Za-z0-9_.-]+") && artifact.matches("[A-Za-z0-9_.-]+")
            && version.length() <= 512 && version.chars().noneMatch(Character::isISOControl),
            "invalid resolved Maven coordinates");
        require(!version.contains("${") && !version.startsWith("[") && !version.startsWith("("),
            "unresolved Maven dependency version: " + version);
        text(node, "type");
        for (String field : Set.of("scope", "classifier"))
            require(node.path(field).isTextual(), "missing Maven graph field: " + field);
        String optional = node.path("optional").asText();
        require("true".equals(optional) || "false".equals(optional), "invalid optional dependency flag");
        String reference = "pkg:maven/" + encode(group) + "/" + encode(artifact) + "@" + encode(version);
        components.computeIfAbsent(reference, ignored -> JSON.createObjectNode()
            .put("type", "library").put("bom-ref", reference).put("group", group)
            .put("name", artifact).put("version", version).put("purl", reference));
        Set<String> targets = edges.computeIfAbsent(reference, ignored -> new TreeSet<>());
        if (node.has("children")) for (JsonNode child : array(node, "children")) {
            String target = collect(child, components, edges, depth + 1);
            if (!reference.equals(target)) targets.add(target);
        }
        return reference;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
