package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.Optional;

/** Independent optional hypothesis sources for one scientific search. */
public record EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                    Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch) {
    private static final EquationSearchOptions STANDARD = new EquationSearchOptions(false, false, Optional.empty(), Optional.empty());

    public EquationSearchOptions {
        Objects.requireNonNull(prior, "prior");
        Objects.requireNonNull(forwardSearch, "forwardSearch");
    }

    public static EquationSearchOptions standard() {
        return STANDARD;
    }

    /** Includes signed square roots and squares of fitted additive functions. */
    public EquationSearchOptions withOutputPowers() {
        return new EquationSearchOptions(true, separableConstraints, prior, forwardSearch);
    }

    /** Tests nested hypotheses with an absent intercept or signed unit slopes inside separable formulas. */
    public EquationSearchOptions withSeparableConstraints() {
        return new EquationSearchOptions(outputPowers, true, prior, forwardSearch);
    }

    /**
     * Transfers the winner from independent source measurements with the same ordered inputs and units.
     * The new fit can adjust output scale and offset. Training and validation of other candidates use
     * only the target dataset. An empty source ranking adds no candidate.
     */
    public EquationSearchOptions withPrior(EquationSearchResult source) {
        return new EquationSearchOptions(outputPowers, separableConstraints, Optional.of(source), forwardSearch);
    }

    /** Fit-fold NMSE is residual sum of squares divided by the centered sum of squares of the target. */
    public record ForwardSearch(int maxTerms, double targetNmse) {
        public ForwardSearch {
            if (maxTerms < 0 || maxTerms > 10) throw new IllegalArgumentException("maxTerms must be 0 to 10");
            if (!Double.isFinite(targetNmse) || targetNmse < 0) {
                throw new IllegalArgumentException("targetNmse must be finite and nonnegative");
            }
        }
    }

    /** Starts at the mean and adds at most ten terms, aiming for a fitting NMSE of 1e-12. */
    public EquationSearchOptions withForwardSearch() {
        return withForwardSearch(10, 1e-12);
    }

    /** Competes successive stages with the existing candidates; zero terms budgets just the intercept. */
    public EquationSearchOptions withForwardSearch(int maxTerms, double targetNmse) {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior,
                Optional.of(new ForwardSearch(maxTerms, targetNmse)));
    }
}
