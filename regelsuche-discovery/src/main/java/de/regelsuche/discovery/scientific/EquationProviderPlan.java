package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget;
import java.util.List;
import java.util.Objects;

/** Data-only provider choices. Each discovery creates fresh, fitting-only provider instances. */
public sealed interface EquationProviderPlan permits EquationProviderConfiguration, EquationProviderPortfolio {
    boolean enabled();
    String name();
    String canonical();
    EquationCandidateWorkBudget budget();
    List<EquationCandidateProvider> providers();
    EquationProviderPlan withBudget(EquationCandidateWorkBudget allowance);

    /** Legacy names retain their v1 identity; new names and comma-separated portfolios use v2. */
    static EquationProviderPlan named(String name) {
        Objects.requireNonNull(name, "name");
        return switch (name) {
            case "none", "bidirectional" -> EquationProviderConfiguration.named(name);
            default -> EquationProviderPortfolio.named(name);
        };
    }

    /** Reads either version without translating historical identities into a new representation. */
    static EquationProviderPlan parse(String canonical) {
        Objects.requireNonNull(canonical, "canonical");
        return canonical.startsWith("equation-providers/v1;")
                ? EquationProviderConfiguration.parse(canonical) : EquationProviderPortfolio.parse(canonical);
    }
}
