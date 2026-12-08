package de.regelsuche.mining;

import java.util.List;
import java.util.Map;

public record GeneralizedPattern(
    String leftPattern,
    String rightPattern,
    Map<String, List<Integer>> placeholderValues,
    List<String> parameterRelations,
    Map<String, List<String>> expressionPlaceholderValues
) {
    public GeneralizedPattern {
        placeholderValues = Map.copyOf(placeholderValues);
        parameterRelations = List.copyOf(parameterRelations);
        expressionPlaceholderValues = expressionPlaceholderValues == null
            ? Map.of()
            : Map.copyOf(expressionPlaceholderValues);
    }

    static String observedBindings(String placeholder, List<String> values) {
        return placeholder + " \u2208 {" + String.join(", ", values) + "}";
    }

    /** Observations describe source examples. Every other relation can restrict the quantified schema. */
    boolean hasUnresolvedPremises() {
        if (parameterRelations.isEmpty()) return false;
        List<String> observations = expressionPlaceholderValues.entrySet().stream()
            .map(entry -> observedBindings(entry.getKey(), entry.getValue()))
            .toList();
        return !observations.containsAll(parameterRelations);
    }

    /** Backwards-compatible constructor for callers that don't need expression placeholders. */
    public GeneralizedPattern(
        String leftPattern,
        String rightPattern,
        Map<String, List<Integer>> placeholderValues,
        List<String> parameterRelations
    ) {
        this(leftPattern, rightPattern, placeholderValues, parameterRelations, Map.of());
    }
}
