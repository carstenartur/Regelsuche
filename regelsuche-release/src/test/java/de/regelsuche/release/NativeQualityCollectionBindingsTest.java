package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Synthetic byte-binding controls; original engine and resolver production have their own tests. */
class NativeQualityCollectionBindingsTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String AI = "target/ai-knowledge/";
    private static final String AI_POLICY = "config/quality/ai-knowledge-maven-policy.json";
    private static final String INVENTORY_POLICY = "config/quality/supply-chain-maven-policy.json";
    private static final String INVENTORY = "regelsuche-quality-aggregate/target/reports/quality/supply-chain/";
    private static final String TREE = "target/reports/quality/supply-chain/dependency-tree.json";
    @TempDir Path root;
    private int collectionNumber;

    @BeforeEach void syntheticInputs() throws Exception {
        Path checkout = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath();
        JsonNode plan;
        try (var stream = getClass().getResourceAsStream("/quality-collection/retention-map.json")) { plan = JSON.readTree(stream); }
        for (String section : List.of("complexity", "inventory")) {
            for (String group : List.of("policyFiles", "supportFiles")) {
                for (JsonNode path : plan.required("sections").required(section).required(group)) {
                    Path destination = root.resolve(path.textValue());
                    Files.createDirectories(destination.getParent());
                    if (!Files.exists(destination)) Files.copy(checkout.resolve(path.textValue()), destination);
                }
            }
            for (JsonNode report : plan.required("reports").required(section)) {
                var value = JSON.createObjectNode();
                if (!report.get(1).isNull()) value.set("schema", report.get(1));
                if (!report.get(2).isNull()) value.put(report.get(2).asText(), "PASS");
                for (JsonNode field : report.get(3)) value.putArray(field.asText());
                write(report.get(0).asText(), value);
            }
        }
        write(AI + "index.json", JSON.createObjectNode().put("fixture", "current source index"));
        write(AI + "complexity.json", JSON.createObjectNode().put("fixture", "current complexity"));
        write(AI + "check.json", JSON.createObjectNode().put("passed", true));
        JsonNode policy = read(AI_POLICY);
        var receipt = JSON.createObjectNode().put("schema", "regelsuche.native-ai-extraction/v1")
            .put("engine", "org.aiknowledge.core.AiKnowledgeRunner.verify")
            .put("engineVersion", policy.at("/release/version").textValue())
            .put("engineSha256", policy.at("/release/sha256").textValue())
            .put("policySha256", hash(AI_POLICY));
        for (String report : List.of("index", "complexity", "check")) receipt.put(report + "Sha256", hash(AI + report + ".json"));
        write(AI + "native-maven-extraction.json", receipt);
        sourceReactor();
    }

    private void sourceReactor() throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
            <project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
              <groupId>example</groupId><artifactId>parent</artifactId><version>1.2-SNAPSHOT</version>
              <properties><maven.dependency.plugin.version>3.11.0</maven.dependency.plugin.version></properties>
              <modules><module>base</module></modules>
              <profiles><profile><id>full</id><modules><module>application</module></modules></profile></profiles>
            </project>
            """);
        var manifest = JSON.createObjectNode().put("schema", "regelsuche.maven-resolution-inputs/v1")
            .put("producer", "org.apache.maven.plugins:maven-dependency-plugin:tree").put("producerVersion", "3.11.0")
            .put("profile", "full").put("scopes", "ALL").put("omittedConflictNodesIncluded", false)
            .put("componentIdentity", "MAVEN_GROUP_ARTIFACT_VERSION");
        var modules = manifest.putArray("modules");
        for (String module : List.of(".", "base", "application")) {
            String prefix = module.equals(".") ? "" : module + "/";
            String artifact = module.equals(".") ? "parent" : module;
            if (!module.equals(".")) {
                Files.createDirectories(root.resolve(module));
                Files.writeString(root.resolve(prefix + "pom.xml"), """
                    <project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
                      <parent><groupId>example</groupId><artifactId>parent</artifactId><version>1.2-SNAPSHOT</version></parent>
                      <artifactId>%s</artifactId>
                    </project>
                    """.formatted(artifact));
            }
            write(prefix + TREE, JSON.createObjectNode().put("groupId", "example").put("artifactId", artifact)
                .put("version", "1.2-SNAPSHOT").put("type", "jar").put("scope", "").put("classifier", "").put("optional", "false"));
            modules.addObject().put("module", module).put("source", prefix + TREE).put("sha256", "sha256:" + hash(prefix + TREE))
                .put("pomSha256", "sha256:" + hash(prefix + "pom.xml"))
                .put("rootReference", "pkg:maven/example/" + artifact + "@1.2-SNAPSHOT");
        }
        Object policy = JSON.convertValue(read(INVENTORY_POLICY), Object.class);
        String canonical = new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).writeValueAsString(policy) + "\n";
        manifest.put("policyHash", "sha256:" + digest(canonical.getBytes(StandardCharsets.UTF_8)))
            .put("rawBomHash", "sha256:" + hash(INVENTORY + "bom.json"));
        write(INVENTORY + "resolution-inputs.json", manifest);
    }

    @Test void retainsNativeReceiptPolicyAndEveryOriginalReactorGraphAndPom() throws Exception {
        var result = collect();
        assertRetained(result, "complexity");
        assertRetained(result, "inventory");
        Set<String> files = result.required("files").valueStream().map(row -> row.required("sourcePath").asText()).collect(Collectors.toSet());
        assertTrue(files.containsAll(Set.of(AI_POLICY, AI + "native-maven-extraction.json", AI + "index.json",
            INVENTORY + "resolution-inputs.json", TREE, "base/" + TREE, "application/" + TREE,
            "pom.xml", "base/pom.xml", "application/pom.xml")));
        for (JsonNode row : result.required("files")) {
            Path retained = root.resolve("build/reports/quality/native-" + collectionNumber).resolve(row.required("path").asText());
            assertEquals(-1, Files.mismatch(root.resolve(row.required("sourcePath").asText()), retained));
        }
    }

    @Test void missingReceiptChangedOutputPolicyAndEngineAreUnavailable() throws Exception {
        Path receipt = root.resolve(AI + "native-maven-extraction.json");
        byte[] original = Files.readAllBytes(receipt);
        Files.delete(receipt);
        assertUnavailable(collect(), "complexity", "native-maven-extraction.json");
        Files.write(receipt, original);
        rejectChange("complexity", AI + "check.json", report -> report.put("passed", false), "byte hash binding differs");
        rejectChange("complexity", AI_POLICY, policy -> policy.put("maxCognitiveDebt", 999.0), "byte hash binding differs");
        rejectChange("complexity", AI + "native-maven-extraction.json", report -> report.put("engineSha256", "0".repeat(64)),
            "engine identity binding differs");
    }

    @Test void missingChangedOrLinkedActualGraphCannotBeReplacedByTheManifest() throws Exception {
        Path graph = root.resolve("application/" + TREE);
        byte[] original = Files.readAllBytes(graph);
        Files.delete(graph);
        assertUnavailable(collect(), "inventory", "native evidence unavailable");
        Path foreign = Files.write(root.resolve("foreign-graph.json"), original);
        Files.createSymbolicLink(graph, foreign);
        assertUnavailable(collect(), "inventory", "native evidence unavailable");
        Files.delete(graph);
        Files.write(graph, original);
        rejectChange("inventory", "application/" + TREE, report -> report.put("version", "1.1-SNAPSHOT"), "byte hash binding differs");
        rejectChange("inventory", INVENTORY_POLICY, policy -> policy.put("claimBoundary", "altered"), "inventory policy binding differs");
    }

    @Test void fullReactorCompletenessAndSourcePathsAreIndependentOfTheManifestClaims() throws Exception {
        String manifest = INVENTORY + "resolution-inputs.json";
        rejectChange("inventory", manifest, report -> ((com.fasterxml.jackson.databind.node.ArrayNode) report.required("modules")).remove(2),
            "module inventory differs");
        rejectChange("inventory", manifest, report -> ((ObjectNode) report.required("modules").get(2)).put("source", "base/" + TREE),
            "source path differs");
        rejectChange("inventory", manifest, report -> report.put("scopes", "compile"), "resolution authority differs");
        rejectChange("inventory", manifest, report -> report.put("producerVersion", "3.9.9"), "resolver version binding differs");
    }

    @Test void rebindingForeignCoordinatesOrChangedPomStillFailsAgainstSourceIdentity() throws Exception {
        String graphPath = "application/" + TREE;
        ObjectNode graph = read(graphPath).put("version", "1.1-SNAPSHOT");
        write(graphPath, graph);
        ObjectNode manifest = read(INVENTORY + "resolution-inputs.json");
        ((ObjectNode) manifest.required("modules").get(2)).put("sha256", "sha256:" + hash(graphPath));
        write(INVENTORY + "resolution-inputs.json", manifest);
        assertUnavailable(collect(), "inventory", "graph source coordinates differ");
        sourceReactor();
        Path pom = root.resolve("application/pom.xml");
        Files.writeString(pom, Files.readString(pom).replace("1.2-SNAPSHOT", "1.1-SNAPSHOT"));
        assertUnavailable(collect(), "inventory", "byte hash binding differs");
    }

    private void rejectChange(String section, String path, Consumer<ObjectNode> change, String reason) throws Exception {
        byte[] original = Files.readAllBytes(root.resolve(path));
        try {
            ObjectNode altered = read(path);
            change.accept(altered);
            write(path, altered);
            assertUnavailable(collect(), section, reason);
        } finally { Files.write(root.resolve(path), original); }
    }

    private ObjectNode collect() throws Exception {
        return QualityAcceptanceCollection.collect(root, Path.of("build/reports/quality/native-" + ++collectionNumber),
            JSON.createObjectNode().put("revision", "1".repeat(40)).put("tree", "2".repeat(40)).put("trackedChangesPresent", false));
    }

    private static void assertRetained(JsonNode result, String section) {
        assertEquals("RETAINED", result.at("/sections/" + section + "/availability").asText(), result.required("problems")::toString);
    }

    private static void assertUnavailable(JsonNode result, String section, String reason) {
        assertEquals("UNAVAILABLE", result.at("/sections/" + section + "/availability").asText());
        assertTrue(result.required("problems").valueStream().anyMatch(problem -> section.equals(problem.path("section").asText())
            && (problem.path("reason").asText() + " " + problem.path("path").asText()).contains(reason)), result.required("problems")::toString);
    }

    private ObjectNode read(String path) throws Exception { return (ObjectNode) JSON.readTree(root.resolve(path).toFile()); }
    private void write(String path, JsonNode value) throws Exception {
        Path target = root.resolve(path);
        Files.createDirectories(target.getParent());
        JSON.writeValue(target.toFile(), value);
    }
    private String hash(String path) throws Exception { return digest(Files.readAllBytes(root.resolve(path))); }
    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
