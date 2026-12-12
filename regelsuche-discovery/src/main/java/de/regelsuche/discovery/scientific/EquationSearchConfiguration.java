package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Objects;

/**
 * Immutable search profile and provider plan shared by direct discovery, validation and active
 * measurements. This is configuration, not a mutable work ledger: each execution decides whether
 * to create a fresh session or reuse the remaining allowance of an active measurement sequence.
 */
public record EquationSearchConfiguration(EquationSearchOptions options, EquationProviderPlan providers) {
    public EquationSearchConfiguration {
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(providers, "providers");
    }

    public static EquationSearchConfiguration standard() {
        return withoutProviders(EquationSearchOptions.standard());
    }

    public static EquationSearchConfiguration withoutProviders(EquationSearchOptions options) {
        return new EquationSearchConfiguration(options, EquationProviderConfiguration.none());
    }

    public EquationSearchConfiguration withProviders(EquationProviderPlan plan) {
        return new EquationSearchConfiguration(options, plan);
    }
}
