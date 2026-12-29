package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificSearch;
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

    /**
     * Import the configured portfolio for a new independent invocation. Preserve ordered
     * factories and parameter limits. For a ledger shared across successive measurements
     * keep using {@link ConfiguredEquationSearch.Session}.
     */
    public ScientificSearch.Builder toBuilder() {
        var builder = ScientificSearch.builder().options(options);
        if (providers.enabled()) {
            builder.workBudget(providers.budget());
            if (providers instanceof EquationProviderPortfolio portfolio) {
                for (var entry : portfolio.entries()) builder.providerFactory(entry::create);
            } else {
                builder.providerFactory(() -> providers.providers().getFirst());
            }
        }
        return builder;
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
