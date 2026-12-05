package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Optional;

/** Training-only evidence for competing empirical formulas and a potential next measurement. */
public record EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows,
                                  int edgeValidationRows, List<RankedEquation> ranked,
                                  Optional<MeasurementProposal> measurement, Optional<RankedEquation> parsimonious,
                                  List<CoefficientComparison> coefficientComparisons, List<ForwardStep> forwardPath,
                                  List<ForwardStep> forwardAlternatives) {
    public EquationSearchResult {
        ranked = List.copyOf(ranked);
        coefficientComparisons = List.copyOf(coefficientComparisons);
        forwardPath = List.copyOf(forwardPath);
        forwardAlternatives = List.copyOf(forwardAlternatives);
    }

    /** A stage with finite validation evidence; zero terms denotes the intercept alone. */
    public record ForwardStep(int terms, RankedEquation equation) {}

    /** Constructs a result with a single nested forward path. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious, List<CoefficientComparison> coefficientComparisons,
                                List<ForwardStep> forwardPath) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, forwardPath, List.of());
    }

    /** Constructs a result without a forward path. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious, List<CoefficientComparison> coefficientComparisons) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, List.of());
    }

    /** A shortest retained stage meeting the NMSE on both folds, preferring the original path at equal depth. */
    public Optional<ForwardStep> forwardAtValidationNmse(double maxNmse) {
        if (!Double.isFinite(maxNmse) || maxNmse < 0) {
            throw new IllegalArgumentException("maxNmse must be finite and nonnegative");
        }
        ForwardStep best = null;
        for (var stages : List.of(forwardPath, forwardAlternatives)) {
            for (var step : stages) {
                if ((best == null || step.terms() < best.terms()) && step.equation().interiorNmse() <= maxNmse
                        && step.equation().edgeNmse() <= maxNmse) best = step;
            }
        }
        return Optional.ofNullable(best);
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

    /** Finite-range signal hypotheses, in validation order, with parameters on the original input scale. */
    public List<RankedEquation> signalDiagnostics() {
        return ranked.stream().filter(r -> r.model().signalComponent().isPresent()).toList();
    }

    /** The first hypothesis with usable validation evidence, if any. */
    public Optional<RankedEquation> best() {
        return ranked.stream().findFirst();
    }
}
