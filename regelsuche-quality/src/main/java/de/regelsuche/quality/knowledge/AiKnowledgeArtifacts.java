package de.regelsuche.quality.knowledge;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Read-only verification of generated artifacts and the separately supplied coverage contract. */
public final class AiKnowledgeArtifacts {
    private static final Set<String> LEGACY_NON_FINITE = Set.of("NaN", "Infinity", "-Infinity");
    static final List<String> REQUIRED_FILES = List.of("index.json", "modules.json", "classes.json",
        "tests.json", "docs.json", "dependencies.json", "capabilities.json", "claims.json",
        "evidence.json", "complexity.json", "review-context.md", "context-packs/index.json");
    private static final JsonMapper JSON = JsonMapper.builder(JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        // The legacy reader accepts these tokens; finite-number checks still reject them as debt.
        .enable(JsonReadFeature.ALLOW_NON_NUMERIC_NUMBERS).build())
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    private AiKnowledgeArtifacts() {}

    public record Result(List<String> errors, List<String> warnings) {
        public Result {
            errors = List.copyOf(errors);
            warnings = List.copyOf(warnings);
        }
        public boolean passed() { return errors.isEmpty(); }
    }

    public static Result verify(Path artifactRoot, Path coverageContract) {
        Objects.requireNonNull(artifactRoot, "artifactRoot");
        Objects.requireNonNull(coverageContract, "coverageContract");
        Path root = artifactRoot.toAbsolutePath().normalize();
        var errors = new ArrayList<String>();
        var warnings = new ArrayList<String>();
        if (!Files.isDirectory(root)) {
            return new Result(List.of("artifact root does not exist: " + root), List.of());
        }
        try {
            root = root.toRealPath();
        } catch (IOException failure) {
            return new Result(List.of("cannot read artifact root: " + root + ": " + failure.getMessage()), List.of());
        }
        Map<String, JsonNode> documents = readRequired(root, errors);
        checkEvidence(documents.get("evidence.json"), errors);
        checkClasses(documents.get("classes.json"), errors, warnings);
        JsonNode complexity = documents.get("complexity.json");
        if (complexity != null) ContextFootprint.verify(complexity, errors);
        JsonNode packIndex = documents.get("context-packs/index.json");
        if (packIndex != null && !packIndex.isNull()) {
            JsonNode packs = rowsOrEmpty(packIndex, "contextPacks");
            if (!packs.isArray() || packs.isEmpty()) {
                errors.add("context-packs/index.json contains no context packs");
            }
        }
        CapabilityCoverage.verify(root, coverageContract.toAbsolutePath().normalize(), documents, errors);
        return new Result(errors, warnings);
    }

    private static Map<String, JsonNode> readRequired(Path root, List<String> errors) {
        var documents = new LinkedHashMap<String, JsonNode>();
        for (String relative : REQUIRED_FILES) {
            Path path = root.resolve(relative);
            if (!Files.isRegularFile(path)) {
                errors.add("missing required artifact: " + relative);
                continue;
            }
            try {
                if (Files.size(path) == 0) {
                    errors.add("required artifact is empty: " + relative);
                } else if (relative.endsWith(".json")) {
                    JsonNode value = read(path, errors);
                    if (value != null) documents.put(relative, value);
                }
            } catch (IOException failure) {
                errors.add("cannot read " + path + ": " + failure.getMessage());
            }
        }
        return documents;
    }

    static JsonNode read(Path path, List<String> errors) {
        try {
            String source = Files.readString(path, UTF_8);
            verifyNumberTokens(source);
            JsonNode value = JSON.readTree(source);
            if (value == null || value.isMissingNode()) throw new IOException("expected a JSON value");
            return value;
        } catch (IOException failure) {
            errors.add("cannot parse " + path + ": " + failure.getMessage());
            return null;
        }
    }

    private static void verifyNumberTokens(String source) throws IOException {
        // Jackson also permits +INF, -INF and +Infinity under its non-finite
        // feature. Keep the narrower legacy token set, including nested values.
        try (var parser = JSON.createParser(source)) {
            while (parser.nextToken() != null) {
                if (parser.currentToken() != JsonToken.VALUE_NUMBER_FLOAT) continue;
                String token = parser.getText();
                int start = token.startsWith("-") ? 1 : 0;
                boolean decimal = start < token.length() && token.charAt(start) >= '0'
                    && token.charAt(start) <= '9';
                if (!decimal && !LEGACY_NON_FINITE.contains(token)) {
                    throw new IOException("unsupported numeric token " + token);
                }
            }
        }
    }

    private static void checkEvidence(JsonNode document, List<String> errors) {
        if (document == null) return;
        JsonNode evidence = document.isArray() ? document : rowsOrEmpty(document, "evidence");
        if (!evidence.isArray() || evidence.isEmpty()) {
            errors.add("evidence.json is empty; expected repository evidence artifacts");
        }
    }

    private static void checkClasses(JsonNode document, List<String> errors, List<String> warnings) {
        if (document == null || document.isNull()) return;
        JsonNode classes = rowsOrEmpty(document, "classes");
        if (!classes.isArray()) {
            errors.add("classes.json field 'classes' must be an array");
            return;
        }
        for (JsonNode candidate : classes) {
            if (candidate.isObject() && truthy(candidate.path("methodFacts"))) return;
        }
        warnings.add("classes.json contains no methodFacts; Java extraction may be too shallow");
    }

    private static boolean truthy(JsonNode value) {
        if (value.isMissingNode() || value.isNull()) return false;
        if (value.isBoolean()) return value.booleanValue();
        if (value.isNumber()) return value.doubleValue() != 0;
        if (value.isTextual()) return !value.textValue().isEmpty();
        return !value.isEmpty();
    }

    private static JsonNode rowsOrEmpty(JsonNode document, String field) {
        return document.isObject() && document.has(field) ? document.get(field) : JSON.createArrayNode();
    }
}
