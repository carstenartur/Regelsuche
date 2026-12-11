package de.regelsuche.quality.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Checks actual extracted and assigned membership independently of nonzero selector counts. */
final class CapabilityCoverage {
    private static final String SCHEMA = "regelsuche.ai-knowledge-capability-coverage/v1";
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9-]*");

    private CapabilityCoverage() {}

    static void verify(Path root, Path policy, Map<String, JsonNode> documents, List<String> errors) {
        JsonNode contract = AiKnowledgeArtifacts.read(policy, errors);
        if (contract == null) return;
        if (!contract.isObject() || !SCHEMA.equals(contract.path("schema").textValue())) {
            errors.add("invalid AI knowledge capability coverage contract");
            return;
        }
        var required = indexed(contract, "capabilities", "coverage contract", errors);
        var capabilities = indexed(documents.get("capabilities.json"), "capabilities", "capabilities.json", errors);
        var packs = indexed(documents.get("context-packs/index.json"), "contextPacks", "context-pack index", errors);
        Set<String> types = names(documents.get("classes.json"), "classes", "class", errors);
        Set<String> tests = names(documents.get("tests.json"), "tests", "testClass", errors);
        for (var entry : required.entrySet()) {
            String id = entry.getKey();
            JsonNode pack = pack(root, id, packs.get(id), errors);
            if (pack == null) continue;
            JsonNode capability = capabilities.getOrDefault(id, MissingNode.getInstance());
            members(id, entry.getValue(), capability, pack, "requiredTypes", "matchedTypes", "types", types, errors);
            members(id, entry.getValue(), capability, pack, "requiredTests", "matchedTests", "tests", tests, errors);
        }
    }

    private static Map<String, JsonNode> indexed(JsonNode document, String field, String label, List<String> errors) {
        JsonNode rows = document == null ? MissingNode.getInstance() : document.path(field);
        var result = new LinkedHashMap<String, JsonNode>();
        if (!rows.isArray() || rows.isEmpty()) {
            errors.add(label + ": expected nonempty " + field + " array");
            return result;
        }
        for (JsonNode row : rows) {
            JsonNode identity = row.path("id");
            if (!identity.isTextual() || !ID.matcher(identity.textValue()).matches()) {
                errors.add(label + ": invalid capability identity " + ContextFootprint.pythonValue(identity));
            } else if (result.putIfAbsent(identity.textValue(), row) != null) {
                errors.add(label + ": duplicate capability " + identity.textValue());
            }
        }
        return result;
    }

    private static Set<String> names(JsonNode document, String field, String name, List<String> errors) {
        JsonNode rows = document == null ? MissingNode.getInstance() : document.path(field);
        var result = new HashSet<String>();
        if (!rows.isArray()) {
            errors.add(field + " inventory must contain an array");
            return result;
        }
        for (JsonNode row : rows) if (row.path(name).isTextual()) result.add(row.path(name).textValue());
        return result;
    }

    private static JsonNode pack(Path root, String id, JsonNode entry, List<String> errors) {
        String expected = "context-packs/" + id + ".json";
        if (entry == null || !expected.equals(entry.path("file").textValue())) {
            errors.add("CONTEXT_IDENTITY_INVALID: " + id + ": expected " + expected);
            return null;
        }
        JsonNode pack = AiKnowledgeArtifacts.read(root.resolve(expected), errors);
        if (pack == null) return null;
        if (!pack.isObject() || !id.equals(pack.path("id").textValue())) {
            errors.add("CONTEXT_IDENTITY_INVALID: " + id);
            return null;
        }
        return pack;
    }

    private static void members(String id, JsonNode boundary, JsonNode capability, JsonNode pack,
            String requiredField, String matchedField, String packField, Set<String> extracted, List<String> errors) {
        JsonNode expected = boundary.path(requiredField);
        if (!validRequirements(expected)) {
            errors.add("coverage contract: invalid " + id + "." + requiredField);
            return;
        }
        JsonNode matched = capability.path(matchedField);
        JsonNode context = pack.path(packField);
        if (!matched.isArray()) errors.add(id + "." + matchedField + " must be an array");
        if (!context.isArray()) errors.add(id + " context " + packField + " must be an array");
        for (JsonNode name : expected) {
            String value = name.textValue();
            if (!extracted.contains(value)) errors.add("BOUNDARY_NOT_EXTRACTED: " + id + ": " + value);
            if (!contains(matched, value)) errors.add("CAPABILITY_MEMBERSHIP_MISSING: " + id + ": " + value);
            if (!contains(context, value)) errors.add("CONTEXT_MEMBERSHIP_MISSING: " + id + ": " + value);
        }
    }

    private static boolean validRequirements(JsonNode values) {
        if (!values.isArray() || values.isEmpty()) return false;
        var unique = new HashSet<String>();
        for (JsonNode value : values) {
            if (!value.isTextual() || value.textValue().isEmpty() || !unique.add(value.textValue())) return false;
        }
        return true;
    }

    private static boolean contains(JsonNode values, String expected) {
        if (!values.isArray()) return false;
        for (JsonNode value : values) if (value.isTextual() && value.textValue().equals(expected)) return true;
        return false;
    }
}
