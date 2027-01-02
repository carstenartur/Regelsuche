package de.regelsuche.math.algorithms.scientific;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Training-only evidence for competing empirical formulas and a potential next measurement. */
public record EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows,
                                  int edgeValidationRows, List<RankedEquation> ranked,
                                  Optional<MeasurementProposal> measurement, Optional<RankedEquation> parsimonious,
                                  List<CoefficientComparison> coefficientComparisons, List<ForwardStep> forwardPath,
                                  List<ForwardStep> forwardAlternatives, Optional<RankedEquation> validatedSimpleConstants,
                                  List<RankedEquation> observedPolynomials, Optional<RankedEquation> extrapolationPrediction,
                                  EquationSearchDiagnostics diagnostics, FormulaLeaders leaders) {
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows,
                                  int edgeValidationRows, List<RankedEquation> ranked,
                                  Optional<MeasurementProposal> measurement, Optional<RankedEquation> parsimonious,
                                  List<CoefficientComparison> coefficientComparisons, List<ForwardStep> forwardPath,
                                  List<ForwardStep> forwardAlternatives, Optional<RankedEquation> validatedSimpleConstants,
                                  List<RankedEquation> observedPolynomials, Optional<RankedEquation> extrapolationPrediction,
                                  EquationSearchDiagnostics diagnostics) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, forwardPath, forwardAlternatives, validatedSimpleConstants,
                observedPolynomials, extrapolationPrediction, diagnostics, new FormulaLeaders(List.of()));
    }

    public EquationSearchResult {
        Objects.requireNonNull(leaders);
        Objects.requireNonNull(diagnostics, "diagnostics");
        ranked = List.copyOf(ranked);
        coefficientComparisons = List.copyOf(coefficientComparisons);
        forwardPath = List.copyOf(forwardPath);
        forwardAlternatives = List.copyOf(forwardAlternatives);
        observedPolynomials = List.copyOf(observedPolynomials);
        Objects.requireNonNull(extrapolationPrediction, "extrapolationPrediction");
        if (extrapolationPrediction.isPresent() && !ranked.contains(extrapolationPrediction.get())) {
            throw new IllegalArgumentException("extrapolation prediction must be ranked");
        }
        if (!ranked.containsAll(observedPolynomials)) throw new IllegalArgumentException("an observed polynomial must be ranked");
        Objects.requireNonNull(validatedSimpleConstants, "validatedSimpleConstants");
        if (validatedSimpleConstants.isPresent() && !ranked.contains(validatedSimpleConstants.get())) {
            throw new IllegalArgumentException("the validated constant variant must be ranked");
        }
    }

    /** Preserves results constructed before optional search instrumentation. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious, List<CoefficientComparison> coefficientComparisons,
                                List<ForwardStep> forwardPath, List<ForwardStep> forwardAlternatives,
                                Optional<RankedEquation> validatedSimpleConstants, List<RankedEquation> observedPolynomials,
                                Optional<RankedEquation> extrapolationPrediction) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, forwardPath, forwardAlternatives, validatedSimpleConstants,
                observedPolynomials, extrapolationPrediction, EquationSearchDiagnostics.empty());
    }

    /** Preserves the constructor for searches without an extrapolation selection. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious, List<CoefficientComparison> coefficientComparisons,
                                List<ForwardStep> forwardPath, List<ForwardStep> forwardAlternatives,
                                Optional<RankedEquation> validatedSimpleConstants, List<RankedEquation> observedPolynomials) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, forwardPath, forwardAlternatives, validatedSimpleConstants,
                observedPolynomials, Optional.empty());
    }

    /**
     * Screens up to 32 distinct expressions over an entire closed input box, including its
     * boundary. Requires a typed evaluator and a conservative interval enclosure of all
     * intermediates and the requested finite response bounds. An empty result can also
     * mean that the enclosure was inconclusive. This does not measure predictive accuracy.
     */
    public Optional<RankedEquation> selectForBox(double[] lower, double[] upper,
                                                  double minimumResponse, double maximumResponse) {
        return ExtrapolationSelection.onBox(featureCount, ranked, parsimonious, lower, upper,
                minimumResponse, maximumResponse);
    }

    /**
     * Opt-in heuristic when the physical domain is unknown. Supply only observed training
     * rows. Checks growth on the usual half-span expansion and numerical feasibility up to
     * a full observed span beyond either end, preserving the observed sign of each axis.
     * Falls back to finite probes and a bounded interval-guided search for undefined
     * predictions when an interval check is inconclusive. Missing a counterexample is
     * not a domain certificate. The extra range
     * is advisory. Retains the inner choice for near-exact validation or an alternative
     * with over ten times the normalized squared error on either fold. For a known
     * rectangular domain use {@link #selectForBox} instead.
     */
    public Optional<RankedEquation> selectForExtrapolation(double[][] observedInputs, double[] observedTargets) {
        return ExtrapolationSelection.extended(featureCount, ranked, parsimonious, observedInputs, observedTargets);
    }

    /**
     * Checks the parsimonious hypothesis, then validation-ranked alternatives, on the given feasible
     * probe inputs. All predictions must be finite and in the caller's inclusive response interval.
     * Checks at most 32 distinct expressions. Empty means none passed. This finite numerical check
     * does not establish a bound between probes or mathematical identity.
     */
    public Optional<RankedEquation> selectForDomain(double[][] probes, double minimumResponse, double maximumResponse) {
        return ExtrapolationSelection.onDomain(featureCount, ranked, parsimonious, probes,
                minimumResponse, maximumResponse);
    }

    /** Retains the previous result constructor for callers without rational replay evidence. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious, List<CoefficientComparison> coefficientComparisons,
                                List<ForwardStep> forwardPath, List<ForwardStep> forwardAlternatives,
                                Optional<RankedEquation> validatedSimpleConstants) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, forwardPath, forwardAlternatives, validatedSimpleConstants, List.of());
    }

    /**
     * First ranked polynomial whose rational coefficients replayed this search's sampled fitting
     * rows and both validation folds. Empty when neither exact family supplied a ranked model.
     * Multiple laws can agree on the sampled data; observedPolynomials exposes every alternative.
     */
    public Optional<RankedEquation> observedPolynomialLaw() {
        return observedPolynomials.stream().findFirst();
    }

    /** A rational hypothesis reproduced in two fit subsets and compatible with all sampled target intervals.
     * Multiple distinct compatible expressions leave the empirical choice ambiguous. */
    public Optional<RankedEquation> roundedRationalLaw() {
        RankedEquation choice = null;
        for (var candidate : ranked) {
            if (!candidate.model().family().equals(RoundedRationalLaws.FAMILY)) continue;
            if (choice != null) return Optional.empty();
            choice = candidate;
        }
        return Optional.ofNullable(choice);
    }

    /** Constructs a result without a separately validated discrete parameter variant. */
    public EquationSearchResult(int featureCount, int fitRows, int interiorValidationRows, int edgeValidationRows,
                                List<RankedEquation> ranked, Optional<MeasurementProposal> measurement,
                                Optional<RankedEquation> parsimonious, List<CoefficientComparison> coefficientComparisons,
                                List<ForwardStep> forwardPath, List<ForwardStep> forwardAlternatives) {
        this(featureCount, fitRows, interiorValidationRows, edgeValidationRows, ranked, measurement, parsimonious,
                coefficientComparisons, forwardPath, forwardAlternatives, Optional.empty());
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
     * Selects by the worse validation NMSE with a caller-chosen finite nonnegative error floor:
     * {@code max(errorFloor, interiorNmse, edgeNmse) * (1 + 0.01 * complexity)}.
     * The floor is dimensionless, in squared target-variation units, and expresses the caller's
     * resolution rather than an estimate of measurement noise. The standard floor is {@code 1e-15};
     * a smaller floor distinguishes more nearly exact fits, including numerical rounding differences.
     * Ties prefer lower complexity, then expression order.
     * Only candidates with finite nonnegative NMSEs on both folds participate.
     * Returns an existing entry without changing its stored standard {@code selectionScore},
     * the ranked list, or the other selections. No new fitting or predictions are performed.
     */
    public Optional<RankedEquation> nmseSelection(double errorFloor) {
        if (!Double.isFinite(errorFloor) || errorFloor < 0) {
            throw new IllegalArgumentException("errorFloor must be finite and nonnegative");
        }
        double floor = errorFloor == 0 ? 0 : errorFloor;
        Comparator<RankedEquation> order = (left, right) -> compareNmseScores(left, right, floor);
        return ranked.stream()
                .filter(candidate -> candidate.interiorNmse() >= 0 && candidate.edgeNmse() >= 0
                        && Double.isFinite(candidate.interiorNmse()) && Double.isFinite(candidate.edgeNmse()))
                .min(order.thenComparingInt(candidate -> candidate.model().complexity())
                        .thenComparing(candidate -> candidate.model().expression()));
    }

    private static int compareNmseScores(RankedEquation left, RankedEquation right, double floor) {
        double a = Math.max(floor, Math.max(left.interiorNmse(), left.edgeNmse()));
        double b = Math.max(floor, Math.max(right.interiorNmse(), right.edgeNmse()));
        double leftPenalty = 1 + 0.01 * left.model().complexity();
        double rightPenalty = 1 + 0.01 * right.model().complexity();
        double leftScore = a * leftPenalty;
        double rightScore = b * rightPenalty;
        if (Double.isInfinite(leftScore) && Double.isInfinite(rightScore)) {
            // A legal large floor must not hide a resolved difference through product overflow.
            double scale = Math.max(a, b);
            leftScore = (a / scale) * leftPenalty;
            rightScore = (b / scale) * rightPenalty;
        }
        return Double.compare(leftScore, rightScore);
    }

    /**
     * Chooses a hypothesis for measurements where proportional error, including small responses,
     * matters. Minimizes the worse of the two relative tail errors on held-out training rows.
     * Scores below 32 ulps of one count as numerical ties. Ties retain the existing rank.
     * With simple constants enabled, the winner's discrete parameter variant is preferred if
     * its worst pointwise proportional error remains compatible on each holdout separately.
     * An empty result means no candidate supplied both relative errors.
     */
    public Optional<RankedEquation> relativeErrorSelection() {
        return validatedSimpleConstants.or(() -> lowestRelativeTail(ranked));
    }

    static Optional<RankedEquation> lowestRelativeTail(List<RankedEquation> ranked) {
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

    /**
     * Chooses one of the caller's feasible points to distinguish the leading, adequately validated
     * predictors. The bound includes permitted model error and measurement uncertainty in target units.
     * A candidate must meet maxValidationNmse on both training holdouts. At most maxCandidates
     * distinct predictors are retained in training rank order (at least two must be requested).
     * Equal canonical native programs count once, preserving operation order, guards and literal bits.
     * Opaque predictors are shared only when their evaluator is the same object; display labels do not
     * establish identity. Equal predictions at the offered points do not establish model equivalence.
     * Empty means no offered point separates two of these predictions at the stated resolution.
     */
    public Optional<DiscriminatingMeasurement> designMeasurement(double[][] feasibleInputs, double absoluteError,
                                                                 double maxValidationNmse, int maxCandidates) {
        CoefficientMeasurement.checkError(absoluteError);
        return DiscriminatingMeasurement.choose(this, feasibleInputs, ignored -> absoluteError,
                maxValidationNmse, maxCandidates);
    }

    /** Designs the same comparison with a separate absolute error bound for each feasible point. */
    public Optional<DiscriminatingMeasurement> designMeasurement(double[][] feasibleInputs, double[] absoluteErrors,
                                                                 double maxValidationNmse, int maxCandidates) {
        Objects.requireNonNull(feasibleInputs, "feasibleInputs");
        Objects.requireNonNull(absoluteErrors, "absoluteErrors");
        if (feasibleInputs.length != absoluteErrors.length) {
            throw new IllegalArgumentException("one absolute error bound is required per feasible point");
        }
        return DiscriminatingMeasurement.choose(this, feasibleInputs, i -> absoluteErrors[i],
                maxValidationNmse, maxCandidates);
    }

    /**
     * Prepares candidate-specific maximum residuals on caller-supplied observations withheld from fitting.
     * Preparation is performed once for this fitted result and may be reused across offered points.
     * Subsequent refits require new preparation. The residuals are empirical, not a coverage guarantee;
     * the caller owns the separation of calibration, fitting, paid observations and final evaluation.
     */
    public CalibratedMeasurementDesign calibrateMeasurementDesign(ResidualCalibration calibration,
                                                                  double maxValidationNmse, int maxCandidates) {
        return new CalibratedMeasurementDesign(this, calibration, maxValidationNmse, maxCandidates);
    }

    /**
     * Ranks frozen models on an additional validation set, using their worst relative tail error
     * across the caller's blocks. A block may be a new measurement series or a future time interval.
     * Supply only observations set aside from discovery. An independent final test can then assess
     * the newly selected model. Candidates with undefined predictions in any block are excluded.
     */
    public List<BlockValidation> validateOnBlocks(double[][] inputs, double[] targets, long[] blockIds) {
        return BlockValidation.rank(this, inputs, targets, blockIds);
    }

    /** Finite-range signal hypotheses, in validation order, with parameters on the original input scale. */
    public List<RankedEquation> signalDiagnostics() {
        return ranked.stream().filter(r -> r.model().signalComponent().isPresent()).toList();
    }

    /** The regular prediction and the simplest compatible law, including a measurement for that exact pair. */
    public record PredictionAndLaw(Optional<RankedEquation> prediction, Optional<RankedEquation> law,
                                   Optional<DiscriminatingMeasurement> measurement) {
        public PredictionAndLaw {
            Objects.requireNonNull(prediction, "prediction");
            Objects.requireNonNull(law, "law");
            Objects.requireNonNull(measurement, "measurement");
        }
    }

    /**
     * Compares the regular validation winner with the parsimonious hypothesis from the paired
     * validation folds. A proposed measurement distinguishes these two models at the caller's
     * absolute error bound. For identical predictions, undefined values or insufficient
     * resolution the two models remain visible even if no offered setting separates them.
     */
    public PredictionAndLaw comparePredictionAndLaw(double[][] feasibleInputs, double absoluteError) {
        CoefficientMeasurement.checkError(absoluteError);
        var prediction = best();
        List<RankedEquation> pair = prediction.isPresent() && parsimonious.isPresent()
                && !prediction.equals(parsimonious) ? List.of(prediction.get(), parsimonious.get()) : List.of();
        var next = DiscriminatingMeasurement.choose(featureCount, pair, feasibleInputs, ignored -> absoluteError);
        return new PredictionAndLaw(prediction, parsimonious, next);
    }

    /** The first hypothesis with usable validation evidence, if any. */
    public Optional<RankedEquation> best() {
        return ranked.stream().findFirst();
    }
}
