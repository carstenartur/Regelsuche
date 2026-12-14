package de.regelsuche.knowledge;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.PatternRewriteRule;
import de.regelsuche.transform.RecognitionProfile;
import de.regelsuche.transform.RequiredAssumptionTemplate;
import de.regelsuche.transform.RewriteRule;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic descriptor identity for a concrete rewrite-rule inventory.
 *
 * <p>Pattern rules bind their source, target and recognition policy directly.
 * Conditional pattern rules additionally bind every required condition without
 * recursing through their applicability schema.
 * Implementation-defined rules bind their implementation class and all public
 * execution metadata. A complete experiment must additionally bind the
 * repository revision that supplies those implementation classes.</p>
 */
public final class RuleInventoryFingerprint {
    private static final String REVISION =
        "regelsuche.rule-inventory-fingerprint/v2";
    private static final String APPLICABILITY_SCHEMA_REVISION =
        "regelsuche.rewrite-applicability-schema-fingerprint/v2";
    private static final String ASSUMPTION_TEMPLATE_REVISION =
        "regelsuche.required-assumption-template/v1";

    private RuleInventoryFingerprint() {
    }

    public static String ruleContentHash(RewriteRule rule) {
        return sha256(canonicalRule(
            Objects.requireNonNull(rule, "rule")));
    }

    /**
     * Binds one typed assumption template independently of its later concrete
     * match bindings.
     */
    public static String assumptionTemplateContentHash(
        Assumption.Kind kind,
        PatternExpr expressionPattern
    ) {
        StringBuilder descriptor = new StringBuilder();
        append(descriptor, ASSUMPTION_TEMPLATE_REVISION);
        append(descriptor, Objects.requireNonNull(kind, "kind").name());
        append(descriptor, canonicalPattern(Objects.requireNonNull(
            expressionPattern, "expressionPattern")));
        return sha256(descriptor.toString());
    }

    /**
     * Binds one explicit applicability schema to its concrete executor without
     * pretending that an algorithmic rule has a declarative target pattern.
     */
    public static String applicabilitySchemaContentHash(
        String schemaId,
        RewriteRule executor,
        PatternExpr applicabilityPattern,
        RecognitionProfile recognitionProfile
    ) {
        return applicabilitySchemaContentHash(
            schemaId,
            executor,
            applicabilityPattern,
            recognitionProfile,
            List.of());
    }

    /**
     * Binds one explicit applicability schema, including every typed
     * precondition that must already be available before concrete replay.
     */
    public static String applicabilitySchemaContentHash(
        String schemaId,
        RewriteRule executor,
        PatternExpr applicabilityPattern,
        RecognitionProfile recognitionProfile,
        List<RequiredAssumptionTemplate> requiredAssumptions
    ) {
        if (schemaId == null || schemaId.isBlank()) {
            throw new IllegalArgumentException(
                "schemaId must not be blank");
        }
        RewriteRule checkedExecutor = Objects.requireNonNull(
            executor, "executor");
        StringBuilder descriptor = new StringBuilder();
        append(descriptor, APPLICABILITY_SCHEMA_REVISION);
        append(descriptor, schemaId.trim());
        append(descriptor, ruleContentHash(checkedExecutor));
        append(descriptor, checkedExecutor.getClass().getName());
        append(descriptor, canonicalPattern(Objects.requireNonNull(
            applicabilityPattern, "applicabilityPattern")));
        append(descriptor, canonicalRecognition(
            recognitionProfile == null
                ? RecognitionProfile.exact()
                : recognitionProfile));
        List<String> assumptions = List.copyOf(Objects.requireNonNull(
            requiredAssumptions, "requiredAssumptions")).stream()
            .map(template -> Objects.requireNonNull(
                template, "required assumption template").contentHash())
            .sorted()
            .toList();
        appendStrings(descriptor, assumptions);
        return sha256(descriptor.toString());
    }

    public static String contentHash(
        Collection<? extends RewriteRule> rules
    ) {
        Objects.requireNonNull(rules, "rules");
        List<String> descriptors = rules.stream()
            .map(rule -> canonicalRule(
                Objects.requireNonNull(rule, "rule")))
            .sorted()
            .toList();
        StringBuilder inventory = new StringBuilder();
        append(inventory, REVISION);
        append(inventory, Integer.toString(descriptors.size()));
        descriptors.forEach(descriptor -> append(inventory, descriptor));
        return sha256(inventory.toString());
    }

    private static String canonicalRule(RewriteRule rule) {
        StringBuilder descriptor = new StringBuilder();
        append(descriptor, rule.id());
        append(descriptor, rule.getClass().getName());
        String corePackId = CoreRuleCatalog.packIdForRule(rule.id());
        append(descriptor, corePackId == null ? "" : corePackId);
        append(descriptor, rule.kind().name());
        append(descriptor, Boolean.toString(rule.mayIncreaseComplexity()));
        append(descriptor, Integer.toString(rule.estimatedCostDelta()));
        append(descriptor, Boolean.toString(
            rule.isEquivalencePreservingByConstruction()));
        append(descriptor, Boolean.toString(rule.mayEmitAssumptions()));
        if (rule instanceof ConditionalPatternRewriteRule conditionalRule) {
            append(descriptor, "conditional-pattern");
            append(descriptor, canonicalPattern(conditionalRule.source()));
            append(descriptor, canonicalPattern(conditionalRule.target()));
            append(descriptor, canonicalRecognition(conditionalRule.recognitionProfile()));
            appendStrings(descriptor, conditionalRule.requiredAssumptions().stream()
                .map(RequiredAssumptionTemplate::contentHash)
                .sorted()
                .toList());
        } else if (rule instanceof PatternRewriteRule patternRule) {
            append(descriptor, "pattern");
            append(descriptor, canonicalPattern(patternRule.source()));
            append(descriptor, canonicalPattern(patternRule.target()));
            append(descriptor,
                canonicalRecognition(patternRule.recognitionProfile()));
        } else {
            append(descriptor, "implementation-defined");
        }
        append(descriptor, canonicalDescriptor(rule.descriptor()));
        return descriptor.toString();
    }

    private static String canonicalPattern(PatternExpr pattern) {
        Objects.requireNonNull(pattern, "pattern");
        StringBuilder descriptor = new StringBuilder();
        if (pattern instanceof PatternExpr.Placeholder placeholder) {
            append(descriptor, "placeholder");
            append(descriptor, placeholder.name());
        } else if (pattern instanceof PatternExpr.LiteralNumber number) {
            append(descriptor, "number");
            append(descriptor, number.value().canonicalText());
        } else if (pattern instanceof PatternExpr.LiteralVariable variable) {
            append(descriptor, "variable");
            append(descriptor, variable.name());
        } else if (pattern instanceof PatternExpr.Operation operation) {
            append(descriptor, "operation");
            append(descriptor, operation.operator().name());
            append(descriptor, canonicalPattern(operation.left()));
            append(descriptor, canonicalPattern(operation.right()));
        } else if (pattern instanceof PatternExpr.Function function) {
            append(descriptor, "function");
            append(descriptor, function.name());
            append(descriptor, Integer.toString(function.arguments().size()));
            function.arguments().forEach(argument ->
                append(descriptor, canonicalPattern(argument)));
        } else {
            throw new IllegalArgumentException(
                "Unsupported pattern type: " + pattern.getClass().getName());
        }
        return descriptor.toString();
    }

    private static String canonicalRecognition(
        RecognitionProfile profile
    ) {
        Objects.requireNonNull(profile, "profile");
        StringBuilder descriptor = new StringBuilder();
        appendStrings(descriptor, profile.associativeOperators().stream()
            .map(Enum::name)
            .sorted()
            .toList());
        appendStrings(descriptor, profile.commutativeOperators().stream()
            .map(Enum::name)
            .sorted()
            .toList());
        append(descriptor, Boolean.toString(profile.inferAlgebraicBindings()));
        appendStrings(descriptor, profile.recognitionRuleIds().stream()
            .sorted()
            .toList());
        append(descriptor, Integer.toString(profile.maxEquivalenceDepth()));
        return descriptor.toString();
    }

    private static String canonicalDescriptor(RuleDescriptor rule) {
        Objects.requireNonNull(rule, "rule descriptor");
        StringBuilder descriptor = new StringBuilder();
        append(descriptor, rule.ruleId());
        append(descriptor, rule.packId());
        append(descriptor, rule.originProject());
        append(descriptor, rule.license());
        append(descriptor, rule.sourceVersion());
        append(descriptor, rule.sourceReference());
        append(descriptor, rule.derivationType().name());
        append(descriptor, rule.status().name());
        append(descriptor, rule.riskLevel());
        appendStrings(descriptor, rule.categories().stream()
            .sorted()
            .toList());
        appendStrings(descriptor, rule.searchEffects().stream()
            .map(Enum::name)
            .sorted()
            .toList());
        appendExamples(descriptor, rule.validationExamples());
        appendExamples(descriptor, rule.counterExamples());
        return descriptor.toString();
    }

    private static void appendExamples(
        StringBuilder descriptor,
        List<ValidationExample> examples
    ) {
        List<String> canonical = examples.stream()
            .map(example -> {
                StringBuilder value = new StringBuilder();
                append(value, example.from());
                append(value, example.to());
                return value.toString();
            })
            .sorted(Comparator.naturalOrder())
            .toList();
        appendStrings(descriptor, canonical);
    }

    private static void appendStrings(
        StringBuilder descriptor,
        List<String> values
    ) {
        append(descriptor, Integer.toString(values.size()));
        values.forEach(value -> append(descriptor, value));
    }

    private static void append(StringBuilder descriptor, String value) {
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(value, "value");
        descriptor.append(value.length()).append(':').append(value);
    }

    private static String sha256(String value) {
        try {
            return "sha256:" + HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
