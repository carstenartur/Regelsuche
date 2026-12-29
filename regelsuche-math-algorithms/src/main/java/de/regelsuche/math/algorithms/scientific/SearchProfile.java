package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** An initial configuration. Profiles do not assert mathematical domain assumptions. */
public enum SearchProfile {
    STANDARD, SYMBOLIC_REGRESSION, SIGNAL_ANALYSIS, SYSTEM_IDENTIFICATION, EXPERIMENTAL;

    /** Return a complete immutable catalogue, including disabled entries, in declaration order. */
    public Map<SearchCapability, ActivationMode> modes() {
        var modes = new EnumMap<SearchCapability, ActivationMode>(SearchCapability.class);
        for (var c : SearchCapability.values()) {
            modes.put(c, c.phase() == SearchPhase.BASE ? ActivationMode.ENABLED : ActivationMode.DISABLED);
        }
        switch (this) {
            case STANDARD -> automatic(modes, RATIONAL_REFINEMENT, JOINT_SCALE, SYMBOLIC_CONSTANTS);
            case SYMBOLIC_REGRESSION -> automatic(modes, SIMPLE_CONSTANTS, SYMBOLIC_COEFFICIENT_RECOVERY,
                    EXACT_OBSERVED_POLYNOMIALS, EXACT_MULTIVARIATE_POLYNOMIALS, SYMBOLIC_CONSTANTS,
                    RATIONAL_REFINEMENT, JOINT_SCALE, RECIPROCAL_LOGS, COMMON_FACTORS, INTEGER_RELATIONS, MISSING_VARIABLES,
                    COMPOSITE_CONSTANTS, INVERSE_RESIDUALS);
            case SIGNAL_ANALYSIS -> automatic(modes, SIGNAL_DIAGNOSTICS, DYNAMIC_SIGNAL_DIAGNOSTICS,
                    JOINT_FREQUENCIES, CONDITION_FREQUENCY_LAWS, MODULATED_HARMONICS, FREQUENCY_MODULATION);
            case SYSTEM_IDENTIFICATION -> automatic(modes, FORWARD_SEARCH, SIGNAL_DIAGNOSTICS, DYNAMIC_SIGNAL_DIAGNOSTICS, ROBUST_FITTING,
                    TRANSIENT_FITTING, RESIDUAL_REFINEMENT, COUPLED_TERMS, STABLE_FORMULA_CANDIDATES);
            case EXPERIMENTAL -> automatic(modes, SearchCapability.values());
        }
        if (this != STANDARD) modes.put(SEARCH_DIAGNOSTICS, ActivationMode.ENABLED);
        return Collections.unmodifiableMap(modes);
    }

    private static void automatic(Map<SearchCapability, ActivationMode> modes, SearchCapability... entries) {
        for (var c : entries) modes.put(c, ActivationMode.AUTO);
    }
}
