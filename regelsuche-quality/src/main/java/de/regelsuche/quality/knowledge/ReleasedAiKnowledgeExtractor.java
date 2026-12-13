package de.regelsuche.quality.knowledge;

import static de.regelsuche.quality.knowledge.ReleasedAiKnowledgeJar.*;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Thin Java adapter to the exact public API called by the upstream Maven check goal. */
public final class ReleasedAiKnowledgeExtractor {
    private static final ObjectMapper JSON = new ObjectMapper()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private ReleasedAiKnowledgeExtractor() {}

    public static void main(String[] args) throws Exception {
        require(args.length == 4, "expected <repository> <output> <released core.jar> <policy.json>");
        run(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]), Path.of(args[3]));
    }

    public static void run(Path root, Path output, Path jar, Path policyFile) throws Exception {
        JsonNode policy = JSON.readTree(policyFile.toFile());
        require("regelsuche.ai-knowledge-native-policy/v1".equals(text(policy, "schema")), "unknown native AI policy");
        verify(policy.required("release"), jar);
        require("basic".equals(text(policy, "javaProvider")), "native AI provider differs from the frozen baseline");
        System.setProperty("aiknowledge.javaProvider", "basic");
        root = root.toAbsolutePath().normalize();
        output = output.toAbsolutePath().normalize();
        require(output.startsWith(root.resolve("target")), "native AI output must be under the checkout target directory");
        Files.deleteIfExists(output.resolve("native-maven-extraction.json"));
        try (var loader = new URLClassLoader(new java.net.URL[]{jar.toUri().toURL()},
                ReleasedAiKnowledgeExtractor.class.getClassLoader())) {
            Class<?> optionType = Class.forName("org.aiknowledge.core.ExtractionOptions", true, loader);
            Class<?> runnerType = Class.forName("org.aiknowledge.core.AiKnowledgeRunner", true, loader);
            require(optionType.getClassLoader() == loader && runnerType.getClassLoader() == loader,
                "the released AI engine was shadowed by a different classpath entry");
            Object options = options(optionType, root, output, policy);
            try {
                runnerType.getMethod("verify", optionType).invoke(runnerType.getConstructor().newInstance(), options);
            } catch (InvocationTargetException failure) {
                throw new IOException("Original AI extractor rejected the current checkout", failure.getCause());
            }
        }
        // A receipt describes this actual invocation; it never replaces upstream check.json.
        var receipt = JSON.createObjectNode().put("schema", "regelsuche.native-ai-extraction/v1")
            .put("engine", "org.aiknowledge.core.AiKnowledgeRunner.verify")
            .put("engineVersion", text(policy.required("release"), "version"))
            .put("engineSha256", sha256(jar)).put("policySha256", sha256(policyFile))
            .put("indexSha256", sha256(output.resolve("index.json")))
            .put("complexitySha256", sha256(output.resolve("complexity.json")))
            .put("checkSha256", sha256(output.resolve("check.json")));
        Files.writeString(output.resolve("native-maven-extraction.json"), JSON.writeValueAsString(receipt) + "\n");
    }

    private static Object options(Class<?> type, Path root, Path output, JsonNode policy) throws ReflectiveOperationException {
        var parts = type.getRecordComponents();
        require(parts != null && parts.length == 22, "unsupported released extractor options API");
        var signature = new Class<?>[parts.length];
        var values = new Object[parts.length];
        for (int index = 0; index < parts.length; index++) {
            signature[index] = parts[index].getType();
            String name = parts[index].getName();
            values[index] = switch (name) {
                case "repositoryRoot" -> root;
                case "outputDirectory" -> output;
                case "seedDirectory", "modelProfileDirectory" -> root.resolve("ai-knowledge");
                case "empiricalBenchmarkFixtureFile" -> root.resolve("ai-knowledge/benchmark-fixtures.yaml");
                case "failOnWarnings" -> {
                    require(policy.path(name).isBoolean(), "missing boolean policy: " + name);
                    yield policy.path(name).booleanValue();
                }
                case "empiricalBenchmarkEnabled", "requireCapabilityEvidence", "requireClaimVerification" -> false;
                case "minContextPackCount" -> 0;
                case "maxContextPackTokens", "maxMethodsAboveCognitiveThreshold", "maxMethodsAboveCyclomaticThreshold" -> Integer.MAX_VALUE;
                case "classpathEntries" -> List.of();
                default -> number(policy, name, signature[index]);
            };
        }
        return type.getConstructor(signature).newInstance(values);
    }

    private static Object number(JsonNode policy, String name, Class<?> type) {
        JsonNode value = policy.path(name);
        require(value.isNumber() && Double.isFinite(value.doubleValue()) && value.doubleValue() >= 0,
            "missing or non-finite AI policy threshold: " + name);
        if (type == int.class) {
            require(value.isIntegralNumber() && value.canConvertToInt(), "invalid integer AI threshold: " + name);
            return value.intValue();
        }
        require(type == double.class, "unsupported extractor option: " + name);
        return value.doubleValue();
    }
}
