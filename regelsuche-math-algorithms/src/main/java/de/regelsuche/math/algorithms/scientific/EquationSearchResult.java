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

    /** The first hypothesis with usable validation evidence, if any. */
    public Optional<RankedEquation> best() {
        return ranked.stream().findFirst();
    }
}
