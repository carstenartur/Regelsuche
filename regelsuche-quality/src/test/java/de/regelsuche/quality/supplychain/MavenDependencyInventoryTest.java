package de.regelsuche.quality.supplychain;

import static de.regelsuche.quality.supplychain.SupplyChainJson.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenDependencyInventoryTest {
    @TempDir Path root;
    private Instant start;

    @BeforeEach void reactor() throws Exception {
        start = Instant.now().minusSeconds(1);
        Files.writeString(root.resolve("pom.xml"), """
            <project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
              <groupId>example</groupId><artifactId>parent</artifactId><version>1.2-SNAPSHOT</version>
              <properties><maven.dependency.plugin.version>3.11.0</maven.dependency.plugin.version></properties>
              <modules><module>base</module></modules>
              <profiles><profile><id>full</id><modules><module>application</module></modules></profile></profiles>
            </project>
            """);
        for (String module : new String[]{"base", "application"}) {
            Files.createDirectories(root.resolve(module));
            Files.writeString(root.resolve(module + "/pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
                  <parent><groupId>example</groupId><artifactId>parent</artifactId><version>1.2-SNAPSHOT</version></parent>
                  <artifactId>%s</artifactId>
                </project>
                """.formatted(module));
        }
        Files.createDirectories(root.resolve(MavenDependencyInventory.POLICY).getParent());
        Files.copy(Path.of(System.getProperty("regelsuche.repositoryRoot")).resolve(MavenDependencyInventory.POLICY),
            root.resolve(MavenDependencyInventory.POLICY));
        graph(".", node("parent", "1.2-SNAPSHOT"));
        var base = node("base", "1.2-SNAPSHOT");
        base.putArray("children").add(node("library", "4.0").put("scope", "compile"));
        graph("base", base);
        var application = node("application", "1.2-SNAPSHOT");
        var lib = node("library", "4.0").put("scope", "test");
        lib.putArray("children").add(node("transitive", "2.0"));
        application.putArray("children").add(lib).add(node("library", "5.0"));
        graph("application", application);
    }

    @Test void joinsActualGraphCoordinatesAndEdgesDeterministicallyWithoutPromotingSecurityClaims() throws Exception {
        generate();
        Path bom = root.resolve("output/bom.json");
        String first = hash(bom);
        var document = read(bom);
        assertEquals(5, document.required("components").size());
        assertFalse(document.has("serialNumber"));
        assertEquals("maven-dependency-plugin", document.at("/metadata/tools/components/0/name").asText());
        assertTrue(document.required("dependencies").valueStream().anyMatch(edge ->
            edge.path("ref").asText().equals("pkg:maven/example/library@4.0")
                && edge.path("dependsOn").toString().contains("transitive@2.0")));
        var receipt = read(root.resolve("output/resolution-inputs.json"));
        assertEquals(3, receipt.required("modules").size());
        assertEquals(hash(root.resolve("base/" + MavenDependencyInventory.TREE)),
            receipt.at("/modules/1/sha256").asText());
        assertEquals("NOT_EVALUATED", read(root.resolve("output/supply-chain-evidence.json"))
            .required("vulnerabilityScanStatus").asText());
        generate();
        assertEquals(first, hash(bom));
        var changed = read(root.resolve("base/" + MavenDependencyInventory.TREE));
        ((ObjectNode) changed.required("children").get(0)).put("version", "4.1");
        graph("base", changed);
        generate();
        assertNotEquals(first, hash(bom), "fresh resolver changes must change the generated inventory");
    }

    @Test void rejectsMissingStaleAndForeignReactorGraphs() throws Exception {
        Path graph = root.resolve("application/" + MavenDependencyInventory.TREE);
        byte[] original = Files.readAllBytes(graph);
        Files.delete(graph);
        assertThrows(IllegalArgumentException.class, this::generate);
        Files.write(graph, original);
        Files.setLastModifiedTime(graph, FileTime.from(start.minusSeconds(1)));
        assertThrows(IllegalArgumentException.class, this::generate);
        Files.write(graph, original);
        var foreign = read(graph).put("version", "1.1-SNAPSHOT");
        graph("application", foreign);
        assertThrows(IllegalArgumentException.class, this::generate);
    }

    @Test void refusesUnresolvedVersionsDuplicateJsonAndLinkedGraphs() throws Exception {
        Path source = root.resolve("base/" + MavenDependencyInventory.TREE);
        byte[] original = Files.readAllBytes(source);
        var unresolved = read(source);
        ((ObjectNode) unresolved.required("children").get(0)).put("version", "${notResolved}");
        graph("base", unresolved);
        assertThrows(IllegalArgumentException.class, this::generate);
        Files.writeString(source, "{\"groupId\":\"one\",\"groupId\":\"two\"}");
        assertThrows(Exception.class, this::generate);
        Files.delete(source);
        Path retained = Files.write(root.resolve("retained-tree.json"), original);
        Files.createSymbolicLink(source, retained);
        assertThrows(IllegalArgumentException.class, this::generate);
    }

    @Test void refusesUnknownProfilesAndAChangedResolverPolicy() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> MavenDependencyInventory.generate(root,
            "not-a-real-profile", start, root.resolve("output")));
        var policy = read(root.resolve(MavenDependencyInventory.POLICY));
        ((ObjectNode) policy.required("inventory")).put("generatorVersion", "unbound");
        write(root, MavenDependencyInventory.POLICY, canonical(policy));
        assertThrows(IllegalArgumentException.class, this::generate);
    }

    @Test void aMissingLiveScanPolicyPublishesANewErrorInsteadOfKeepingAnOldPass() throws Exception {
        generate();
        Path scans = root.resolve("output/vulnerability");
        Files.createDirectories(scans);
        Files.writeString(scans.resolve("latest.json"), "{\"decision\":\"PASS\",\"run\":\"old\"}");
        var result = VulnerabilityGate.runLatest(root, root.resolve("output"), scans, null,
            Path.of("config/quality/missing-current-policy.json"));
        assertEquals("ERROR", result.required("decision").asText());
        assertTrue(result.required("errors").toString().contains("missing-current-policy.json"));
        var latest = read(scans.resolve("latest.json"));
        assertEquals("ERROR", latest.required("decision").asText());
        assertEquals(hash(root.resolve(latest.required("run").asText()).resolve("vulnerability-evidence.json")),
            latest.required("evidenceHash").asText());
    }

    private void generate() throws Exception {
        MavenDependencyInventory.generate(root, "full", start, root.resolve("output"));
    }

    private void graph(String module, ObjectNode graph) throws Exception {
        write(root, Path.of(module).resolve(MavenDependencyInventory.TREE), canonical(graph));
    }

    private static ObjectNode node(String artifact, String version) {
        return JSON.createObjectNode().put("groupId", "example").put("artifactId", artifact)
            .put("version", version).put("type", "jar").put("scope", "")
            .put("classifier", "").put("optional", "false");
    }
}
