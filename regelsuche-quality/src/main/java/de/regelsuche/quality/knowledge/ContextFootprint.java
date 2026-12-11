package de.regelsuche.quality.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.math.BigInteger;
import java.util.List;

/** The existing measured schema-v3 contract; no threshold or extraction policy is inferred here. */
final class ContextFootprint {
    private static final String METHOD = "line-weighted-prioritized-capability-selector-working-set-proxy";

    private ContextFootprint() {}

    static void verify(JsonNode complexity, List<String> errors) {
        if (!complexity.isObject()) {
            errors.add("complexity.json must contain an object");
            return;
        }
        requireMember(complexity.path("codeComplexity"), "maxMethodCognitiveComplexity",
            "complexity.json lacks codeComplexity.maxMethodCognitiveComplexity", errors);
        requireMember(complexity.path("aiCostDrivers"), "tokenCostDrivers",
            "complexity.json lacks aiCostDrivers.tokenCostDrivers", errors);
        JsonNode footprint = complexity.path("contextFootprint");
        if (!footprint.isObject() && !footprint.isMissingNode()) {
            errors.add("complexity.json contextFootprint must be an object");
            footprint = MissingNode.getInstance();
        }
        checkMeasurement(footprint, errors);
        checkReferences(footprint, errors);
        checkDebt(complexity.path("aiContextDebt"), footprint.path("normalizedContextDebt"), errors);
    }

    private static void requireMember(JsonNode section, String member, String message, List<String> errors) {
        if (!section.isObject() || !section.has(member)) errors.add(message);
    }

    private static void checkMeasurement(JsonNode footprint, List<String> errors) {
        if (!equalsNumber(footprint.path("schemaVersion"), 3)) {
            errors.add("complexity.json lacks contextFootprint schema v3");
        }
        if (!METHOD.equals(footprint.path("method").textValue())) {
            errors.add("complexity.json contains an unexpected context-footprint method");
        }
        if (!"MEASURED".equals(footprint.path("measurementStatus").textValue())) {
            errors.add("context footprint is not measured from capability selectors");
        }
        if (!positiveInteger(footprint.path("capabilityCount"))) {
            errors.add("context footprint contains no capabilities");
        }
        if (!positiveInteger(footprint.path("capabilitySampleCount"))) {
            errors.add("context footprint contains no capability working-set samples");
        }
    }

    private static void checkReferences(JsonNode footprint, List<String> errors) {
        for (String field : List.of("unresolvedCapabilityTypeReferences", "unresolvedCapabilityModuleReferences",
                "unresolvedCapabilityPackageReferences")) {
            JsonNode unresolved = footprint.path(field);
            if (!equalsNumber(unresolved, 0)) {
                errors.add("context footprint has " + pythonValue(unresolved) + " in " + field);
            }
        }
        BigInteger sources = BigInteger.ZERO;
        JsonNode provenance = footprint.path("capabilityWorkingSetSources");
        if (provenance.isObject()) {
            for (JsonNode value : provenance) {
                if (value.isIntegralNumber()) sources = sources.add(value.bigIntegerValue());
            }
        }
        if (sources.signum() <= 0) errors.add("context footprint contains no working-set selector provenance");
    }

    private static void checkDebt(JsonNode debt, JsonNode normalized, List<String> errors) {
        if (!debt.isNumber() || !Double.isFinite(debt.doubleValue())
                || debt.doubleValue() < 0 || debt.doubleValue() >= 100) {
            errors.add("complexity.json aiContextDebt is not a measured normalized value below 100");
        } else if (!equalsNumber(normalized, debt.doubleValue())) {
            errors.add("top-level aiContextDebt differs from contextFootprint.normalizedContextDebt");
        }
    }

    private static boolean positiveInteger(JsonNode value) {
        return value.isIntegralNumber() && value.bigIntegerValue().signum() > 0;
    }

    private static boolean equalsNumber(JsonNode value, double expected) {
        // Preserve the legacy reader's numeric comparison, including false == 0.
        return value.isNumber() && value.doubleValue() == expected
            || value.isBoolean() && (value.booleanValue() ? 1 : 0) == expected;
    }

    static String pythonValue(JsonNode value) {
        if (value.isMissingNode() || value.isNull()) return "None";
        if (value.isBoolean()) return value.booleanValue() ? "True" : "False";
        if (value.isTextual()) return "'" + value.textValue().replace("\\", "\\\\").replace("'", "\\'") + "'";
        return value.toString();
    }
}
