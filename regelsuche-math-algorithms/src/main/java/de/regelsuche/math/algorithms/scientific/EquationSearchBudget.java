package de.regelsuche.math.algorithms.scientific;

/**
 * Bounds optional work after the ordinary equation portfolio has been generated.
 * The deadline counts from search entry, including the time spent generating that portfolio;
 * the ordinary portfolio still completes when it exceeds a very small allowance.
 * Time checks are cooperative; a running numerical operation finishes before the next check.
 * Refits count candidate refinement starts and priority regressions across all progressive levels,
 * not individual linear solves inside screening or refinement. Zero time or refits disables additional work.
 * Use {@link EquationSearchDeadline} separately to stop before starting further ordinary candidate families.
 */
public record EquationSearchBudget(long maxMillis, int maxRefits, int maxCoordinates, int maxLevels) {
    public EquationSearchBudget {
        if (maxMillis < 0 || maxMillis > 3_600_000) {
            throw new IllegalArgumentException("maxMillis must be 0 to 3600000");
        }
        if (maxRefits < 0 || maxRefits > 100_000) {
            throw new IllegalArgumentException("maxRefits must be 0 to 100000");
        }
        if (maxCoordinates < 2 || maxCoordinates > 512) {
            throw new IllegalArgumentException("maxCoordinates must be 2 to 512");
        }
        if (maxLevels < 1 || maxLevels > 3) {
            throw new IllegalArgumentException("maxLevels must be 1 to 3");
        }
    }

    /** A bounded starting profile, not a claim that the values are optimal for every dataset. */
    public static EquationSearchBudget standard() {
        return new EquationSearchBudget(2_000, 128, 192, 3);
    }
}
