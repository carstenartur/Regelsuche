package de.regelsuche.math.algorithms.scientific;

/**
 * The two NMSEs are in units of squared target variation. The relative tail error on each
 * validation fold averages the largest ceil(sqrt(n)) symmetric pointwise discrepancies.
 * Each discrepancy is |prediction − target| / max(|prediction|, |target|), with 0/0 defined as
 * zero. It ranges from zero to two. A NaN tail error means the observation-level evidence was
 * not supplied.
 */
public record RankedEquation(EquationModel model, double interiorNmse, double edgeNmse, double selectionScore,
                             double interiorRelativeTailError, double edgeRelativeTailError) {
    /** Constructs a ranking entry for which only aggregate squared errors have been measured. */
    public RankedEquation(EquationModel model, double interiorNmse, double edgeNmse, double selectionScore) {
        this(model, interiorNmse, edgeNmse, selectionScore, Double.NaN, Double.NaN);
    }
}
