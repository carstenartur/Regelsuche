package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Optional;

/** Training-only evidence for competing empirical formulas and a potential next measurement. */
public record EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows,
                                  int edgeValidationRows, List<RankedEquation> ranked,
                                  Optional<MeasurementProposal> measurement, Optional<RankedEquation> parsimonious,
                                  List<CoefficientComparison> coefficientComparisons) {
    public EquationSearchResult {
        ranked = List.copyOf(ranked);
        coefficientComparisons = List.copyOf(coefficientComparisons);
    }

    /** Constructs a result without comparisons of constrained and unrestricted fits. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement,
                parsimonious, List.of());
    }

    /**
     * Chooses a hypothesis for measurements where proportional error, including small responses,
     * matters. Minimizes the worse of the two relative tail errors on held-out training rows.
     * Scores below 32 ulps of one count as numerical ties. Ties retain the existing rank.
     * An empty result means no candidate supplied both relative errors.
     */
    public Optional<RankedEquation> relativeErrorSelection() {
        RankedEquation best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (RankedEquation candidate : ranked) {
            double worst = Math.max(candidate.interiorRelativeTailError(), candidate.edgeRelativeTailError());
            double score = Math.max(32 * Math.ulp(1.0), worst);
            if (score < bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return Optional.ofNullable(best);
    }

    /** The first hypothesis with usable validation evidence, if any. */
    public Optional<RankedEquation> best() {
        return ranked.stream().findFirst();
    }
}
