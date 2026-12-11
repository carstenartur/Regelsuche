package de.regelsuche.math.algorithms.scientific;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable evidence returned with one provider invocation, without observations or holdout scores.
 * Generation units are provider-declared operations, distinct from common-fit tree evaluations
 * and validation predictions. Structural limits also bound uncounted hashing and linear algebra;
 * this evidence is neither a CPU/time sandbox nor a proof of exhaustive search.
 */
public record EquationGenerationEvidence(String provider, String implementation, String status, String unit,
        long assignedUnits, long consumedUnits, Map<String, Long> limits, Map<String, Long> counters,
        Set<String> limitReasons) {
    public EquationGenerationEvidence {
        for (var value : new String[]{provider, implementation, status, unit}) {
            Objects.requireNonNull(value, "generation identity");
            if (!value.matches("[A-Za-z0-9][A-Za-z0-9_.:/-]{0,127}")) {
                throw new IllegalArgumentException("invalid generation identity");
            }
        }
        if (assignedUnits < 0 || consumedUnits < 0 || consumedUnits > assignedUnits) {
            throw new IllegalArgumentException("generation work exceeds its assigned allowance");
        }
        limits = checked(limits);
        counters = checked(counters);
        limitReasons = Set.copyOf(limitReasons);
        if (limitReasons.size() > 32 || limitReasons.stream().anyMatch(reason ->
                !reason.matches("[A-Z][A-Z_]{0,63}"))) throw new IllegalArgumentException("invalid limit reason");
    }

    private static Map<String, Long> checked(Map<String, Long> values) {
        var result = Map.copyOf(values);
        if (result.size() > 64 || result.entrySet().stream().anyMatch(entry ->
                !entry.getKey().matches("[A-Za-z][A-Za-z0-9_]{0,63}") || entry.getValue() < 0)) {
            throw new IllegalArgumentException("invalid generation counter or limit");
        }
        return result;
    }
}
