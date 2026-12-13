package de.regelsuche.quality.knowledge;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Executes the unmodified public release engine; fixtures prove real generation and policy rejection. */
class NativeAiKnowledgeProducerIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static Path root, policy, jar;
    @TempDir Path temporary;

    @BeforeAll static void release() throws Exception {
        root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        policy = root.resolve("config/quality/ai-knowledge-maven-policy.json");
        Path repository = Path.of(System.getProperty("regelsuche.maven.localRepository",
            Path.of(System.getProperty("user.home"), ".m2", "repository").toString()));
        jar = ReleasedAiKnowledgeJar.obtain(JSON.readTree(policy.toFile()).required("release"), repository,
            Boolean.getBoolean("regelsuche.maven.offline")
                || "offline=true".equals(System.getProperty("regelsuche.maven.offline")));
    }

    @Test void createsTheCurrentCheckoutSnapshotWithTheOriginalFrozenThresholds() throws Exception {
        Path output = root.resolve("target/ai-knowledge");
        Path log = root.resolve("regelsuche-quality/target/reports/ai-knowledge/native-extractor.log");
        Files.createDirectories(log.getParent());
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
            "-Xmx1024m"));
        String trustStore = System.getProperty("javax.net.ssl.trustStore");
        if (trustStore != null) command.add("-Djavax.net.ssl.trustStore=" + trustStore);
        command.addAll(List.of("-cp", classpath, ReleasedAiKnowledgeExtractor.class.getName(),
            root.toString(), output.toString(), jar.toString(), policy.toString()));
        var process = new ProcessBuilder(command)
            .directory(root.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(300, TimeUnit.SECONDS), "native extraction exceeded five minutes: " + log);
            assertEquals(0, process.exitValue(), () -> "original native AI extraction failed; inspect " + log);
        } finally {
            if (process.isAlive()) { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); }
        }
        assertTrue(JSON.readTree(output.resolve("check.json").toFile()).required("passed").booleanValue());
        assertEquals(ReleasedAiKnowledgeJar.sha256(jar), JSON.readTree(output.resolve("native-maven-extraction.json").toFile())
            .required("engineSha256").asText());
    }

    @Test void publicReleaseReactsToFreshJavaSourceInsteadOfReplayingRetainedArtifacts() throws Exception {
        Path fixture = fixture();
        Path output = fixture.resolve("target/ai-knowledge");
        ReleasedAiKnowledgeExtractor.run(fixture, output, jar, policy);
        String before = Files.readString(output.resolve("classes.json"));
        JsonNode prior = JSON.readTree(output.resolve("complexity.json").toFile());
        Files.writeString(fixture.resolve("src/main/java/example/SearchService.java"), """
            package example;
            public final class SearchService {
              public int search(boolean a, boolean b) { if (a) { if (b) return 2; return 1; } return 0; }
            }
            """);
        ReleasedAiKnowledgeExtractor.run(fixture, output, jar, policy);
        assertNotEquals(before, Files.readString(output.resolve("classes.json")));
        JsonNode after = JSON.readTree(output.resolve("complexity.json").toFile());
        assertTrue(after.at("/codeComplexity/maxMethodCyclomaticComplexity").asInt()
            > prior.at("/codeComplexity/maxMethodCyclomaticComplexity").asInt());
        for (String file : new String[]{"optimization.json", "benchmark.json", "metrics-snapshot.json", "trend.json", "check.json"})
            assertTrue(Files.size(output.resolve(file)) > 0, file);
    }

    @Test void originalEngineRejectsARealPolicyViolationAndHashMismatch() throws Exception {
        Path fixture = fixture();
        var negative = (ObjectNode) JSON.readTree(policy.toFile());
        negative.put("maxMethodCyclomaticComplexity", 0);
        Path negativePolicy = temporary.resolve("negative-policy.json");
        Files.writeString(negativePolicy, JSON.writeValueAsString(negative));
        Path output = fixture.resolve("target/ai-knowledge");
        assertThrows(IOException.class, () -> ReleasedAiKnowledgeExtractor.run(fixture, output, jar, negativePolicy));
        assertFalse(JSON.readTree(output.resolve("check.json").toFile()).required("passed").booleanValue());
        assertFalse(Files.exists(output.resolve("native-maven-extraction.json")));
        Path corrupt = Files.writeString(temporary.resolve("corrupt.jar"), "not the released engine");
        assertThrows(IllegalArgumentException.class, () -> ReleasedAiKnowledgeExtractor.run(fixture, output, corrupt, policy));
    }

    private Path fixture() throws Exception {
        Path fixture = Files.createDirectory(temporary.resolve("fixture"));
        Files.createDirectories(fixture.resolve("src/main/java/example"));
        Files.createDirectories(fixture.resolve("src/test/java/example"));
        Files.createDirectories(fixture.resolve("docs"));
        Files.createDirectories(fixture.resolve("ai-knowledge"));
        Files.writeString(fixture.resolve("pom.xml"), """
            <project><modelVersion>4.0.0</modelVersion><groupId>example</groupId>
              <artifactId>fixture</artifactId><version>1.0.0</version></project>
            """);
        Files.writeString(fixture.resolve("src/main/java/example/SearchService.java"),
            "package example; public final class SearchService { public int search() { return 1; } }\n");
        Files.writeString(fixture.resolve("src/test/java/example/SearchServiceTest.java"),
            "package example; class SearchServiceTest { void search() {} }\n");
        Files.writeString(fixture.resolve("docs/search.md"), "# Search\n");
        Files.writeString(fixture.resolve("ai-knowledge/capabilities.seed.yaml"), """
            - id: search
              label: Search
              packages: [example]
              typePatterns: ['*Search*']
              testPatterns: ['*Search*Test']
              docPatterns: ['docs/search.md']
            """);
        return fixture;
    }
}
