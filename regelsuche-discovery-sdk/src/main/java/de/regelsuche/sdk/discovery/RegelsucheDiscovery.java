package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoveryBudget;
import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoverySeed;
import de.regelsuche.discovery.domain.DomainDiscoveryRunner;
import de.regelsuche.discovery.darboux.DarbouxAnalysisRequest;
import de.regelsuche.discovery.darboux.DarbouxAnalysisRunEvidence;
import de.regelsuche.discovery.dynamics.InverseControlDiscovery;
import de.regelsuche.discovery.scientific.ConfiguredFormulaProvider;
import de.regelsuche.discovery.scientific.ExactSequenceSpectrum;
import de.regelsuche.discovery.scientific.ScientificEquationDiscovery;
import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.discovery.scientific.ConfiguredEquationValidation;
import de.regelsuche.discovery.scientific.ScientificLawArchiveCodec;
import de.regelsuche.discovery.scientific.ScientificLearningCodec;
import de.regelsuche.discovery.scientific.ScientificNativeProgramCodec;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.AdditiveKnotCandidates;
import de.regelsuche.math.algorithms.scientific.KnotInteractionCandidates;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.ProjectedResponseCandidates;
import de.regelsuche.math.algorithms.scientific.PolynomialModulationCandidates;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.NoiseAwareParticleDynamics;
import de.regelsuche.math.algorithms.scientific.ParticleDynamics;
import de.regelsuche.math.algorithms.scientific.WeakErrorsInVariables;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.LogIntegralEquationCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificAntiderivatives;
import de.regelsuche.math.algorithms.scientific.ScientificDerivatives;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentArchive;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentSearch;
import de.regelsuche.math.algorithms.scientific.ScientificSearchMemory;
import de.regelsuche.math.algorithms.scientific.ScientificConstraintSelection;
import de.regelsuche.math.algorithms.scientific.ScientificFormulaConstraints;
import de.regelsuche.math.algorithms.scientific.RobustEquationFit;
import de.regelsuche.math.algorithms.scientific.TransientEquationFit;
import de.regelsuche.math.algorithms.scientific.SensorLag;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificSearch;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.EquationSearchRun;
import de.regelsuche.math.algorithms.scientific.RepeatedEquationValidation;
import de.regelsuche.math.algorithms.scientific.ConditionedWaveform;
import de.regelsuche.math.algorithms.scientific.FrequencyLawResult;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackRefinement;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackSelection;
import de.regelsuche.math.algorithms.scientific.StableSecondOrderDynamics;
import de.regelsuche.math.algorithms.scientific.OscillatorBalance;
import de.regelsuche.math.algorithms.scientific.SinusoidalExcitation;
import de.regelsuche.math.algorithms.sequence.BinomialPowerIdentities;
import de.regelsuche.math.algorithms.sequence.BinomialPowerReplay;
import de.regelsuche.math.algorithms.sequence.ModularRecurrenceLift;
import de.regelsuche.math.algorithms.sequence.RecurrenceFactorization;
import de.regelsuche.math.algorithms.sequence.PolynomialContinuedFraction;
import de.regelsuche.math.algorithms.sequence.ShiftedStripTableaux;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.sdk.discovery.reference.RecurrenceReferences;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Headless entry point for one bounded discovery run.
 *
 * <p>The facade owns no mathematical authority. It delegates execution to the
 * deterministic {@link DomainDiscoveryRunner} and returns the original
 * canonical evidence together with typed candidate and certificate objects.</p>
 */
public final class RegelsucheDiscovery {
    /** Numerical discovery configuration/result contract; independent of the generic domain SPI revision. */
    public static final int SCIENTIFIC_API_REVISION = 2;

    private RegelsucheDiscovery() {
    }

    /** Profile-based numerical discovery, including the shared activation and deadline controls. */
    public static ScientificSearch.Builder equations() {
        return ScientificSearch.builder();
    }

    /** Bounded scalar integration with one or two independent integration constants. */
    public static ScientificAntiderivatives.Result integrateEquation(ScientificFormula formula, int order) {
        return ScientificAntiderivatives.integrate(formula, order);
    }

    /** Bounded scalar integration with explicit symbolic resource limits. */
    public static ScientificAntiderivatives.Result integrateEquation(ScientificFormula formula, int order,
            ScientificAntiderivatives.Limits limits) {
        return ScientificAntiderivatives.integrate(formula, order, limits);
    }

    /**
     * Prepares first and second derivatives of one portable analytic formula on a declared
     * smooth interval. It uses the shared symbolic differentiator and does not infer derivatives
     * from noisy observations. The returned status distinguishes unsupported and unresolved cases.
     */
    public static ScientificDerivatives.Result differentiateEquation(ScientificFormula formula,
            double lowerTime, double upperTime, IterationLimits limits) {
        return ScientificDerivatives.differentiate(formula, lowerTime, upperTime, limits);
    }

    public static ScientificDerivatives.Result differentiateEquation(ScientificFormula formula,
            double lowerTime, double upperTime, IterationLimits limits, BooleanSupplier cancellation) {
        return ScientificDerivatives.differentiate(formula, lowerTime, upperTime, limits, cancellation);
    }

    /**
     * Runs bounded exact cofactor interpolation, first-integral synthesis, or their composition.
     * Completeness is relative to the request's declared rational support and ansatz; retained
     * transport evidence can be independently replayed through {@link DarbouxDiscovery}.
     */
    public static DarbouxAnalysisRunEvidence analyzeDarboux(DarbouxAnalysisRequest request,
            BooleanSupplier cancellation) {
        return DarbouxDiscovery.analyze(request, cancellation);
    }

    /**
     * Opt-in logarithmic-integral proposals for one scalar graph with consistent nonzero sign.
     * The provider owns separate bounded preprocessing work; the ordinary equation pipeline
     * refits its proposals and validates them against the original observations.
     */
    public static LogIntegralEquationCandidates logIntegralCandidateProvider() {
        return new LogIntegralEquationCandidates();
    }

    /** The same single-graph provider with explicit inner-search limits. */
    public static LogIntegralEquationCandidates logIntegralCandidateProvider(LogIntegralEquationCandidates.Limits limits) {
        return new LogIntegralEquationCandidates(limits);
    }

    /** Discover a bounded mass-aware particle law from whole observed trajectories. */
    public static Optional<de.regelsuche.math.algorithms.scientific.ParticleDynamics.Fit> discoverParticleDynamics(
            List<de.regelsuche.math.algorithms.scientific.ParticleDynamics.Trajectory> trajectories,
            de.regelsuche.math.algorithms.scientific.ParticleDynamics.Options options) {
        return de.regelsuche.math.algorithms.scientific.ParticleDynamics.fit(trajectories, options);
    }

    /** Choose a finite particle experiment by disagreement among supplied fitted laws. */
    public static java.util.OptionalInt selectParticleExperiment(
            List<de.regelsuche.math.algorithms.scientific.ParticleDynamics.Law> hypotheses,
            List<de.regelsuche.math.algorithms.scientific.ParticleDynamics.State> offers) {
        return de.regelsuche.math.algorithms.scientific.ParticleDynamics.selectDisagreeing(hypotheses, offers);
    }

    /** Exact minimal order over rational functions of the width, for any positive tableau height. */
    public static BigInteger minimumShiftedStripWidthRecurrenceOrder(int rows) {
        return ShiftedStripTableaux.minimumWidthRecurrenceOrder(rows);
    }

    /** Exact source value for the fixed-height shifted-strip discovery experiment. */
    public static BigInteger countShiftedStripTableaux(int rows, int width) {
        return ShiftedStripTableaux.count(rows, width);
    }

    /** Counts for heights zero through maximumRows in one prime field, using winding determinants. */
    public static int[] shiftedStripTableauxResidues(int maximumRows, int width, int prime) {
        return ShiftedStripTableaux.residues(maximumRows, width, prime);
    }

    /** Count six-row fillings using the independent quadratic-work moment formula. */
    public static BigInteger countSixRowTableauxByMoments(int width) {
        return ShiftedStripTableaux.countSixViaMoments(width);
    }

    /** Exact six-row count from the linear-work-per-prime signed-shuffle source. */
    public static BigInteger countSixRowTableauxBySingleSum(int width) {
        return ShiftedStripTableaux.countSixBySingleSum(width);
    }

    /** One prime-field evaluation of the signed-shuffle source, with no CRT reconstruction. */
    public static int sixRowTableauxSingleSumResidue(int width, int prime) {
        return ShiftedStripTableaux.singleSumResidue(width, prime);
    }

    /** Exact six- or seven-row count from the signed-shuffle source. */
    public static BigInteger countShiftedStripTableauxBySingleSum(int rows, int width) {
        return ShiftedStripTableaux.countBySingleSum(rows, width);
    }

    /** Evaluate the six- or seven-row signed-shuffle source directly modulo a prime. */
    public static int shiftedStripTableauxSingleSumResidue(int rows, int width, int prime) {
        return ShiftedStripTableaux.singleSumResidue(rows, width, prime);
    }

    /** Search bounded orders and degrees, then lift and validate the candidate across prime images. */
    public static Optional<PolynomialRecurrences.Model> searchModularPolynomialRecurrence(
            int maximumOrder, int maximumDegree, int holdout, List<ModularRecurrenceLift.Image> images) {
        return ModularRecurrenceLift.search(maximumOrder, maximumDegree, holdout, images);
    }

    /**
     * Searches in increasing order for the least-degree unique interpolation direction.
     * Each field reserves its final {@code holdout} observations for validation.
     * Supports maximum order 16, maximum degree 511, and up to 128 aligned prime images
     * of 4,096 terms each. A returned model satisfies the supplied observations.
     *
     * @see ModularRecurrenceLift#searchByInterpolation(int, int, int, List)
     */
    public static Optional<PolynomialRecurrences.Model> searchModularPolynomialRecurrenceByInterpolation(
            int maximumOrder, int maximumDegree, int holdout, List<ModularRecurrenceLift.Image> images) {
        return ModularRecurrenceLift.searchByInterpolation(maximumOrder, maximumDegree, holdout, images);
    }

    /** Verify a factorization of a width recurrence as an identity at all positive widths. */
    public static boolean verifyRecurrenceFactors(List<List<BigInteger>> coefficients,
            List<RecurrenceFactorization.Factor> factors) {
        return RecurrenceFactorization.verify(coefficients, factors);
    }

    /** Lift a fixed-shape recurrence from aligned modular observations and replay the withheld windows. */
    public static Optional<PolynomialRecurrences.Model> discoverModularPolynomialRecurrence(
            int order, int degree, int holdout, List<ModularRecurrenceLift.Image> images) {
        return ModularRecurrenceLift.discover(order, degree, holdout, images);
    }

    /** Compare a polynomial recurrence and independently fitted executable integer generators. */
    public static SequenceDiscovery.Result discoverSequenceLaws(int firstIndex, List<BigInteger> terms,
            PolynomialRecurrences.Limits recurrences, SequenceGenerators.Limits generators) {
        return SequenceDiscovery.discover(firstIndex, terms, recurrences, generators);
    }

    /** Discover a joint exact constraint system using fitting terms and a separate reserved block. */
    public static de.regelsuche.math.algorithms.sequence.JointPolynomialSequenceRelations.Discovery discoverJointSequenceRelations(
            int firstIndex, List<BigInteger> fitting, List<BigInteger> reserved, int forecastCount,
            de.regelsuche.math.algorithms.sequence.JointPolynomialSequenceRelations.Limits limits) {
        return ExactSequenceDiscovery.discoverRelations(firstIndex, fitting, reserved, forecastCount, limits);
    }

    /** Construct a bounded complete Cartier automaton for the caller-supplied algebraic branch. */
    public static de.regelsuche.math.algorithms.sequence.AlgebraicModularSeries.Construction algebraicSeriesModuloPrimePower(
            de.regelsuche.math.algorithms.equivalence.Polynomial polynomial, BigInteger initial,
            int prime, int exponent, de.regelsuche.math.algorithms.sequence.AlgebraicModularSeries.Limits limits) {
        return ExactSequenceDiscovery.constructAlgebraicSeries(polynomial, initial, prime, exponent, limits);
    }

    /** Infers an exact finite-data relation across consecutive integer samples and independent parameter settings. */
    public static PolynomialRecurrences.Result discoverPolynomialRecurrence(
            List<PolynomialRecurrences.Sample> samples, PolynomialRecurrences.Limits limits) {
        return PolynomialRecurrences.discover(samples, limits);
    }

    /** Infers an exact relation from rational observations, using the same operator and search limits. */
    public static PolynomialRecurrences.Result discoverRationalPolynomialRecurrence(
            List<RationalRecurrences.Sample> samples, PolynomialRecurrences.Limits limits) {
        return RationalRecurrences.discover(samples, limits);
    }

    /** Enumerates distinct exact operators surviving the same input and the same validation windows. */
    public static RationalRecurrences.Alternatives discoverRationalPolynomialRecurrenceAlternatives(
            List<RationalRecurrences.Sample> samples, PolynomialRecurrences.Limits limits, int maximumModels) {
        return RationalRecurrences.alternatives(samples, limits, maximumModels);
    }

    /** Plan an exact observation among sites, indices and costs offered by the caller. */
    public static SequenceMeasurementPlanning.Result planSequenceMeasurement(List<RationalRecurrences.Sample> sites,
            SequenceMeasurementPlanning.Candidates candidates, List<SequenceMeasurementPlanning.Query> menu,
            SequenceMeasurementPlanning.Limits limits) {
        return SequenceMeasurementPlanning.choose(sites, candidates, menu, limits);
    }

    /** Checks opt-in local sources and returns the ordinary blind result with separate reference evidence. */
    public static RecurrenceReferences.Report discoverPolynomialRecurrenceWithReferences(
            List<PolynomialRecurrences.Sample> samples, PolynomialRecurrences.Limits limits,
            RecurrenceReferences.Sources sources) throws IOException {
        return RecurrenceReferences.discover(samples, limits, sources);
    }

    /** Derive a continued-fraction identity using binomial-power telescoping and the published Apéry-limit theorem. */
    public static Optional<BinomialPowerReplay.Identity> discoverBinomialPowerIdentity(
            List<BigInteger> partialDenominators, List<BigInteger> partialNumerators, BinomialPowerIdentities.Bounds bounds) {
        return BinomialPowerIdentities.discover(partialDenominators, partialNumerators, bounds);
    }

    /** Checks convergence of the supplied polynomial continued fraction when the sufficient criteria hold. */
    public static Optional<PolynomialContinuedFraction.Convergence> proveContinuedFractionConvergence(
            List<BigInteger> partialDenominators, List<BigInteger> partialNumerators) {
        return PolynomialContinuedFraction.proveConvergence(partialDenominators, partialNumerators);
    }

    /** Finds a positive rational-moment solution and proves its exact continued-fraction limit when available. */
    public static PositiveMomentIdentities.Search discoverContinuedFractionIdentity(
            List<BigInteger> partialDenominators, List<BigInteger> partialNumerators,
            PositiveMomentIdentities.Bounds bounds) {
        return PositiveMomentIdentities.discover(partialDenominators, partialNumerators, bounds);
    }

    /** Replays the mathematical certificate with the supplied coefficients and derives both symbolic anchors. */
    public static Optional<PositiveMomentIdentities.Certificate> verifyContinuedFractionIdentity(
            List<BigInteger> partialDenominators, List<BigInteger> partialNumerators,
            PositiveMomentIdentities.Witness witness) {
        return PositiveMomentIdentities.verify(partialDenominators, partialNumerators, witness);
    }

    /** Robustly fits a supplied basis plus intercept. Use -1 for a fit without a sampling axis. */
    public static Optional<RobustEquationFit.Result> fitRobustEquation(double[][] measurements, double[] targets,
            int timeColumn, List<ScientificFormula> terms) {
        return RobustEquationFit.fit(measurements, targets, timeColumn, terms);
    }

    /**
     * Robustly fits a supplied basis plus intercept and tests for localized events along the
     * given time axis. A successful fit may contain no supported events.
     */
    public static Optional<TransientEquationFit.Result> fitTransientEquation(double[][] measurements, double[] targets,
            int timeColumn, List<ScientificFormula> terms) {
        return TransientEquationFit.fit(measurements, targets, timeColumn, terms);
    }

    /** Retains only events supported by a separate fitted trace on the same clock and in the same time units. */
    public static Optional<TransientEquationFit.Result> fitConfirmedTransientEquation(double[][] measurements,
            double[] targets, int timeColumn, List<ScientificFormula> terms, TransientEquationFit.Result reference) {
        return TransientEquationFit.fitConfirmed(measurements, targets, timeColumn, terms, reference);
    }

    /** Calibrates on two traces in common time units. A positive lag means the reference is later. */
    public static Optional<SensorLag.Estimate> estimateSensorLag(double[] primaryTime, double[] primary,
            double[] referenceTime, double[] reference, double maxAbsLag) {
        return SensorLag.estimate(primaryTime, primary, referenceTime, reference, maxAbsLag);
    }

    /** Uses a lag from an independent calibration interval to compare event times in two traces. */
    public static Optional<TransientEquationFit.Result> fitConfirmedTransientEquation(double[][] measurements,
            double[] targets, int timeColumn, List<ScientificFormula> terms, TransientEquationFit.Result reference,
            SensorLag.Estimate alignment) {
        return TransientEquationFit.fitConfirmed(measurements, targets, timeColumn, terms, reference, alignment);
    }

    /** Searches for a cheaper executable representation of a fitted model once for repeated prediction. */
    public static PreparedEquation prepareEquation(EquationModel model) {
        return PreparedEquation.from(model);
    }

    /** Encodes the actual bounded native predictor, retaining ordered arithmetic and runtime guards. */
    public static byte[] encodeNativeProgram(ScientificNativeProgram program, int columns) {
        return ScientificNativeProgramCodec.encode(program, columns);
    }

    /** Restores typed predictor data with its column schema; no displayed expression or executable source is parsed. */
    public static ScientificNativeProgramCodec.Decoded decodeNativeProgram(byte[] bytes) {
        return ScientificNativeProgramCodec.decode(bytes);
    }

    /**
     * Infers a minimal constant-coefficient recurrence up to the given order from consecutive
     * integer samples, then factors its characteristic polynomial over the rationals.
     * A result describes that finite-data hypothesis. The factorization carries its own verification report.
     */
    public static Optional<ExactSequenceSpectrum> discoverSequenceSpectrum(List<Long> prefix, int maximumOrder) {
        return ExactSequenceSpectrum.infer(prefix, maximumOrder);
    }

    /**
     * Finds empirical formulas using numeric feature columns and a separate target vector.
     * Test data and known equations belong outside this training-only entry point.
     */
    public static EquationSearchResult discoverEquations(double[][] measurements, double[] targets) {
        return ScientificEquationDiscovery.discover(measurements, targets);
    }

    /** Selects an input/output feedback equation using a chronological training-only validation block. */
    public static Optional<PolynomialFeedback.Selection> discoverFeedbackLaw(double[] inputs, double[] outputs,
            int split, int warmup, List<PolynomialFeedback.Shape> candidates, double relativeTolerance) {
        return PolynomialFeedback.select(inputs, outputs, split, warmup, candidates, relativeTolerance);
    }

    /**
     * Optional bounded free-run refinement using fitting observations only.
     * Select any returned improvement on independent validation trajectories;
     * a local fitting improvement is not a stability or generalization guarantee.
     */
    public static PolynomialFeedbackRefinement.Result refineFeedbackLaw(PolynomialFeedback.Model seed,
            double[] inputs, double[] outputs, int warmup, PolynomialFeedbackRefinement.Options options) {
        return PolynomialFeedbackRefinement.refine(seed, inputs, outputs, warmup, options);
    }

    /**
     * Selects the existing QR feedback structure, compares one optional refinement
     * on the chronological training-only validation tail, then refits the chosen
     * arm on all supplied training data. Each refinement has its own full allowance.
     * The result retains validation choice, final-refit status and any QR fallback.
     */
    public static Optional<PolynomialFeedbackSelection.Result> discoverRefinedFeedbackLaw(
            double[] inputs, double[] outputs, int split, int warmup,
            List<PolynomialFeedback.Shape> candidates, double relativeTolerance,
            PolynomialFeedbackRefinement.Options options) {
        return PolynomialFeedbackSelection.select(
                inputs, outputs, split, warmup, candidates, relativeTolerance, options);
    }

    /**
     * Fits a bounded stable two-pole filter driven by a symbolic input expansion, using fitting
     * samples only. Initialize its typed state from past observations before forecasting an
     * independent trajectory. Linear pole stability does not validate the input expression's domain.
     */
    public static StableSecondOrderDynamics.Fit fitStableInputDynamics(double[] inputs, double[] outputs,
            StableSecondOrderDynamics.Configuration configuration) {
        return StableSecondOrderDynamics.fit(inputs, outputs, configuration);
    }

    /** Fits an implicit harmonic balance from whole measured periods without numerical differentiation. */
    public static Optional<OscillatorBalance.Law> discoverOscillatorLaw(List<OscillatorBalance.Period> periods,
            boolean cubic, boolean includeThird) {
        return OscillatorBalance.fit(periods, cubic, includeThird);
    }

    /** Predicts the next experiment from an explicit state with no measured output feedback. */
    public static Optional<SinusoidalExcitation.Response> predictOscillator(OscillatorBalance.Law law,
            SinusoidalExcitation.Drive drive, SinusoidalExcitation.State initial) {
        return SinusoidalExcitation.predict(law, drive, initial);
    }

    /** Selects one attainable drive whose final-period amplitudes separate two proposed oscillators. */
    public static Optional<SinusoidalExcitation.Choice> planOscillatorMeasurement(OscillatorBalance.Law first,
            OscillatorBalance.Law second, List<SinusoidalExcitation.Drive> menu, SinusoidalExcitation.State initial,
            double absoluteError) {
        return SinusoidalExcitation.distinguish(first, second, menu, initial, absoluteError);
    }

    /** Searches with whole-series training holdouts. At least three distinct series are required. */
    public static EquationSearchResult discoverEquations(double[][] measurements, double[] targets, long[] seriesIds) {
        return ScientificEquationDiscovery.discover(measurements, targets, seriesIds);
    }

    /**
     * Estimates angular frequency as a function of experiment settings. Each series varies
     * time along one coordinate and holds the other coordinates fixed. Independent settings
     * validate the law. The predicted frequency is in radians per input time unit.
     */
    public static Optional<FrequencyLawResult> discoverFrequencyLaw(double[][] measurements, double[] targets,
            long[] seriesIds) {
        return ScientificEquationDiscovery.discoverFrequencyLaw(measurements, targets, seriesIds);
    }

    /**
     * Condition a stationary wave on the first observations of a new run. Supply the angular
     * frequency predicted by a learned frequency law at that setting (or another fixed
     * frequency), in radians per time unit. The returned tone uses the first timestamp as
     * its phase reference. The frequency is frozen during calibration and forecasting.
     */
    public static Optional<ConditionedWaveform> conditionWaveform(double angularFrequency, double[] times,
            double[] observations, boolean fitOffset) {
        return ConditionedWaveform.fit(angularFrequency, times, observations, fitOffset);
    }

    /** Fits a single run's stationary tone with its frequency in the caller's specified search band. */
    public static Optional<ConditionedWaveform> fitWaveform(double[] times, double[] observations, boolean fitOffset,
            double minimumOmega, double maximumOmega, int gridIntervals) {
        return ConditionedWaveform.fitFrequencyBand(times, observations, fitOffset, minimumOmega, maximumOmega, gridIntervals);
    }

    /** Re-estimates the frequency of a new run using a prior and its angular-frequency uncertainty. */
    public static Optional<ConditionedWaveform> fitWaveformWithPrior(double[] times, double[] observations,
            boolean fitOffset, double minimumOmega, double maximumOmega, int gridIntervals,
            double priorOmega, double priorDeviation, double observationResolution) {
        return ConditionedWaveform.fitWithPrior(times, observations, fitOffset, minimumOmega, maximumOmega,
                gridIntervals, priorOmega, priorDeviation, observationResolution);
    }

    /**
     * Uses a fitted model directly as a competing baseline and searches its signed residuals
     * on fresh measurements with the same ordered features and units. Both correction fitting
     * and the subsequent validation in original target units use separate parts of the new data.
     */
    public static EquationSearchResult refineEquation(EquationModel source, double[][] measurements, double[] targets) {
        return ScientificEquationDiscovery.refineEquation(source, measurements, targets, null);
    }

    /** As above, keeping complete measurement series together in each training or validation fold. */
    public static EquationSearchResult refineEquation(EquationModel source, double[][] measurements,
            double[] targets, long[] seriesIds) {
        return ScientificEquationDiscovery.refineEquation(source, measurements, targets,
                Objects.requireNonNull(seriesIds, "seriesIds"));
    }

    /** Saves structured scalar winners and their input units for reuse in another process. */
    public static byte[] encodeLawArchive(ScientificLawArchive archive) {
        return ScientificLawArchiveCodec.encode(archive);
    }

    /** Rebuilds the typed predictors from a data-only archive snapshot. */
    public static ScientificLawArchive decodeLawArchive(byte[] bytes) {
        return ScientificLawArchiveCodec.decode(bytes);
    }

    /** Optional correlated-noise dynamics fitted on one group of trajectories and selected on another. */
    public static NoiseAwareParticleDynamics.Result fitNoiseAwareParticles(List<ParticleDynamics.Trajectory> fitting,
            List<ParticleDynamics.Trajectory> selection, NoiseAwareParticleDynamics.Options options) {
        return DynamicsDiscovery.fitParticles(fitting, selection, options);
    }

    public static WeakErrorsInVariables.Result fitWeakEquations(WeakErrorsInVariables.Problem problem,
            WeakErrorsInVariables.Options options) {
        return DynamicsDiscovery.fitWeakEquations(problem, options);
    }

    /** Fits caller-defined state-space dynamics through the shared, bounded multiple-shooting implementation. */
    public static MultipleShooting.Result fitStateSpace(MultipleShooting.Problem problem, MultipleShooting.Options options) {
        return DynamicsDiscovery.fitStateSpace(problem, options);
    }

    /**
     * Constructs a bounded control schedule and validates it by an independent finite-grid
     * rollout. Explicit request rate constraints couple all construction knots. Acceptance
     * is numerical trajectory evidence, not a continuous-time or physical-device certificate.
     */
    public static InverseControlDiscovery.Result designAndValidateOscillator(InverseControlDiscovery.Request request) {
        return DynamicsDiscovery.designAndValidateOscillator(request);
    }

    public static InverseControlDiscovery.Result designAndValidateOscillator(InverseControlDiscovery.Request request,
            BooleanSupplier cancellation) {
        return DynamicsDiscovery.designAndValidateOscillator(request, cancellation);
    }

    public static NoiseAwareParticleDynamics.RolloutSelection selectParticleRollouts(List<ParticleDynamics.Law> hypotheses,
            List<ParticleDynamics.Trajectory> selection, NoiseAwareParticleDynamics.RolloutOptions options) {
        return DynamicsDiscovery.selectRollouts(hypotheses, selection, options);
    }

    /** Extracts reusable, parameterized subexpressions from independently supplied prior laws. */
    public static ScientificFragmentArchive.Learning learnEquationFragments(ScientificLawArchive sources,
            ScientificFragmentArchive.Limits limits) {
        return ScientificFragmentArchive.learn(sources, limits);
    }

    /** Creates a sequential fitting-only fragment learner, or a frozen provider for evaluation. */
    public static ScientificFragmentSearch fragmentCandidateProvider(ScientificFragmentArchive fragments,
            List<ScientificLawArchive.Unit> units, ScientificSearchMemory memory, boolean learning) {
        return new ScientificFragmentSearch(fragments, units, memory, learning);
    }

    /** Stores only formula structure, source provenance and aggregate fitting-action statistics. */
    public static byte[] encodeScientificLearning(ScientificLearningCodec.Snapshot snapshot) {
        return ScientificLearningCodec.encode(snapshot);
    }

    public static ScientificLearningCodec.Snapshot decodeScientificLearning(byte[] document) {
        return ScientificLearningCodec.decode(document);
    }

    /** Checks exact real-domain properties, with binary64 literals interpreted as exact rationals. */
    public static ScientificFormulaConstraints.Result certifyEquation(ScientificFormula formula,
            ScientificConstraintSelection.Policy policy) {
        return ScientificFormulaConstraints.check(formula, policy.box(), policy.requirements(),
                policy.maximumDepth(), policy.limits());
    }

    /** Applies requirements to final fitted models and exposes only certified candidates as constrained predictions. */
    public static ScientificConstraintSelection.Result selectConstrainedEquations(EquationSearchResult search,
            ScientificConstraintSelection.Policy policy) {
        return ScientificConstraintSelection.select(search, policy);
    }

    /** Runs the ordinary fitting/validation pipeline and then applies an independent exact acceptance policy. */
    public static ScientificConstraintSelection.Result discoverConstrainedEquations(double[][] measurements,
            double[] targets, EquationSearchOptions options, List<EquationCandidateProvider> providers,
            EquationCandidateBudget budget, ScientificConstraintSelection.Policy policy) {
        return selectConstrainedEquations(discoverEquationsWithOptions(measurements, targets, options, providers, budget), policy);
    }

    /** As above, keeping complete experimental series together during fitting and validation. */
    public static ScientificConstraintSelection.Result discoverConstrainedEquations(double[][] measurements,
            double[] targets, long[] seriesIds, EquationSearchOptions options, List<EquationCandidateProvider> providers,
            EquationCandidateBudget budget, ScientificConstraintSelection.Policy policy) {
        return selectConstrainedEquations(discoverEquationsWithOptions(measurements, targets, seriesIds,
                options, providers, budget), policy);
    }

    /** Creates an explicit OpenAI-compatible endpoint provider; construction performs no request. */
    public static ConfiguredFormulaProvider configuredFormulaProvider(URI endpoint, String model,
            Supplier<String> authorization, ConfiguredFormulaProvider.Limits limits) {
        return ConfiguredFormulaProposals.create(endpoint, model, authorization, limits);
    }

    /** Creates optional fitting-only proposals for continuous additive kinks. */
    public static AdditiveKnotCandidates additiveKnotCandidateProvider() {
        return new AdditiveKnotCandidates();
    }

    /** Bounds knot generation separately from the common formula fitting allowance. */
    public static AdditiveKnotCandidates additiveKnotCandidateProvider(AdditiveKnotCandidates.Limits limits) {
        return new AdditiveKnotCandidates(limits);
    }

    /** Creates optional two-axis products of fitting-only knot features. */
    public static KnotInteractionCandidates knotInteractionCandidateProvider() {
        return new KnotInteractionCandidates();
    }

    /** Bounds interaction screening separately from common formula fitting. */
    public static KnotInteractionCandidates knotInteractionCandidateProvider(KnotInteractionCandidates.Limits limits) {
        return new KnotInteractionCandidates(limits);
    }

    /** Creates optional elementary responses of a projection learned from fitting rows. */
    public static ProjectedResponseCandidates projectedResponseCandidateProvider() {
        return new ProjectedResponseCandidates();
    }

    /** Bounds projection estimation and screening independently of common parameter fitting. */
    public static ProjectedResponseCandidates projectedResponseCandidateProvider(ProjectedResponseCandidates.Limits limits) {
        return new ProjectedResponseCandidates(limits);
    }

    /** Optional bounded input/response meet-in-the-middle search in the mathematical core. */
    public static BidirectionalEquationCandidates bidirectionalEquationCandidateProvider() {
        return new BidirectionalEquationCandidates();
    }

    /** The same fitting-only provider with explicit frontier and preprocessing limits. */
    public static BidirectionalEquationCandidates bidirectionalEquationCandidateProvider(BidirectionalEquationCandidates.Limits limits) {
        return new BidirectionalEquationCandidates(limits);
    }

    /** Creates optional polynomial phase/envelope proposals for one scalar measurement graph. */
    public static PolynomialModulationCandidates polynomialModulationCandidateProvider() {
        return new PolynomialModulationCandidates();
    }

    /**
     * Bounds modulation preprocessing separately from common fitting. Grouped series are rejected;
     * larger formulas require an explicit common node/parameter allowance as well.
     */
    public static PolynomialModulationCandidates polynomialModulationCandidateProvider(PolynomialModulationCandidates.Limits limits) {
        return new PolynomialModulationCandidates(limits);
    }

    /** Uses a distinct caller-supplied ID when combining multiple configured endpoints. */
    public static ConfiguredFormulaProvider configuredFormulaProvider(String id, URI endpoint, String model,
            Supplier<String> authorization, ConfiguredFormulaProvider.Limits limits) {
        return ConfiguredFormulaProposals.create(id, endpoint, model, authorization, limits);
    }

    /** Adds the candidate sources selected by the caller and validates them on target measurements. */
    public static EquationSearchResult discoverEquationsWithOptions(double[][] measurements, double[] targets,
            EquationSearchOptions options) {
        return ScientificEquationDiscovery.discoverWithOptions(measurements, targets, options);
    }

    /** Declarative provider selection, sharing the CLI and active-experiment pipeline. */
    public static EquationSearchRun discoverConfiguredEquations(double[][] measurements, double[] targets,
            EquationSearchConfiguration configuration) {
        return ScientificEquationDiscovery.discoverConfigured(measurements, targets, configuration);
    }

    /** Optional invocation deadline, independent of deterministic configuration and work allowances. */
    public static EquationSearchRun discoverConfiguredEquations(double[][] measurements, double[] targets,
            EquationSearchConfiguration configuration, EquationSearchDeadline deadline) {
        return ScientificEquationDiscovery.discoverConfigured(measurements, targets, configuration, deadline);
    }

    /** Optional invocation deadline with complete-series holdouts. */
    public static EquationSearchRun discoverConfiguredEquations(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchConfiguration configuration, EquationSearchDeadline deadline) {
        return ScientificEquationDiscovery.discoverConfigured(measurements, targets, seriesIds, configuration, deadline);
    }

    /** Declarative provider selection with complete-series holdouts. */
    public static EquationSearchRun discoverConfiguredEquations(double[][] measurements, double[] targets,
            long[] seriesIds, EquationSearchConfiguration configuration) {
        return ScientificEquationDiscovery.discoverConfigured(measurements, targets, seriesIds, configuration);
    }

    /** Fresh configured folds and a final refit, retaining all final candidates and invocation evidence. */
    public static ConfiguredEquationValidation.Run validateConfiguredEquations(double[][] measurements, double[] targets,
            EquationSearchConfiguration configuration, RepeatedEquationValidation.Mode mode) {
        return ConfiguredEquationValidation.fit(measurements, targets, configuration, mode);
    }

    /** One shared wall-clock allowance covers all validation folds and the final configured search. */
    public static ConfiguredEquationValidation.Run validateConfiguredEquations(double[][] measurements, double[] targets,
            EquationSearchConfiguration configuration, RepeatedEquationValidation.Mode mode, EquationSearchDeadline deadline) {
        return ConfiguredEquationValidation.fit(measurements, targets, configuration, mode, deadline);
    }

    /** Acquires observations with one cumulative provider allowance across the initial search and refits. */
    public static ActiveEquationExperiments.Result runEquationExperiment(double[][] measurements, double[] targets,
            List<ActiveEquationExperiments.Offer> offers, long observationBudget,
            ActiveEquationExperiments.Options options,
            java.util.function.ToDoubleFunction<ActiveEquationExperiments.Offer> observe) {
        return ActiveEquationExperiments.run(measurements, targets, offers, observationBudget, options, observe);
    }

    /** Shares one cooperative runtime allowance across searches and observation acquisition boundaries. */
    public static ActiveEquationExperiments.Result runEquationExperiment(double[][] measurements, double[] targets,
            List<ActiveEquationExperiments.Offer> offers, long observationBudget,
            ActiveEquationExperiments.Options options,
            java.util.function.ToDoubleFunction<ActiveEquationExperiments.Offer> observe, EquationSearchDeadline deadline) {
        return ActiveEquationExperiments.run(measurements, targets, offers, observationBudget, options, observe, deadline);
    }

    /** Stops after an observation confirms a frozen forecast; the returned model precedes that observation. */
    public static ActiveEquationExperiments.ConfirmationResult runEquationExperimentUntilConfirmed(
            double[][] measurements, double[] targets, List<ActiveEquationExperiments.Offer> offers,
            long observationBudget, ActiveEquationExperiments.Options options,
            java.util.function.ToDoubleFunction<ActiveEquationExperiments.Offer> observe, double tolerance) {
        return ActiveEquationExperiments.runUntilConfirmed(measurements, targets, offers,
                observationBudget, options, observe, tolerance);
    }

    /** Uses the same runtime allowance before each paid confirmation reading and for every refit. */
    public static ActiveEquationExperiments.ConfirmationResult runEquationExperimentUntilConfirmed(
            double[][] measurements, double[] targets, List<ActiveEquationExperiments.Offer> offers,
            long observationBudget, ActiveEquationExperiments.Options options,
            java.util.function.ToDoubleFunction<ActiveEquationExperiments.Offer> observe, double tolerance,
            EquationSearchDeadline deadline) {
        return ActiveEquationExperiments.runUntilConfirmed(measurements, targets, offers,
                observationBudget, options, observe, tolerance, deadline);
    }

    /** Uses the selected candidate sources and holds out complete target measurement series. */
    public static EquationSearchResult discoverEquationsWithOptions(double[][] measurements, double[] targets,
            long[] seriesIds, EquationSearchOptions options) {
        return ScientificEquationDiscovery.discoverWithOptions(measurements, targets, seriesIds, options);
    }

    /**
     * Fits optional typed proposals using fitting observations only. All proposals share the supplied
     * deterministic work allowance and ordinary validation policy. If recursive search is also enabled,
     * this explicit budget bounds that extension as well. Providers are cooperative caller-owned code.
     */
    public static EquationSearchResult discoverEquationsWithOptions(double[][] measurements, double[] targets,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateBudget budget) {
        return ScientificEquationDiscovery.discoverWithOptions(measurements, targets, options, providers, budget);
    }

    /** Keeps complete measurement series on one side of the provider/validation boundary. */
    public static EquationSearchResult discoverEquationsWithOptions(double[][] measurements, double[] targets,
            long[] seriesIds, EquationSearchOptions options, List<EquationCandidateProvider> providers,
            EquationCandidateBudget budget) {
        return ScientificEquationDiscovery.discoverWithOptions(measurements, targets, seriesIds, options, providers, budget);
    }

    /**
     * Adds competing hypotheses of the form ±sqrt(f) and ±f² for sparse additive f. The nonzero
     * fit targets must share a sign. At most two additional additive searches are performed.
     * The same validation folds compare all hypotheses in the original target units.
     * @deprecated Use {@link #equations()} with {@code enable(SearchCapability.OUTPUT_POWERS)}
     * and {@code build().discover(measurements, targets).run().result()}.
     */
    @Deprecated(since = "0.5.6", forRemoval = false)
    public static EquationSearchResult discoverEquationsWithOutputPowers(double[][] measurements, double[] targets) {
        return ScientificEquationDiscovery.discoverWithOutputPowers(measurements, targets);
    }

    /**
     * Searches the additional output powers with whole-series holdouts. At least three series are required.
     * @deprecated Use {@link #equations()} with {@code enable(SearchCapability.OUTPUT_POWERS)}
     * and {@code build().discover(measurements, targets, seriesIds).run().result()}.
     */
    @Deprecated(since = "0.5.6", forRemoval = false)
    public static EquationSearchResult discoverEquationsWithOutputPowers(double[][] measurements, double[] targets,
                                                                        long[] seriesIds) {
        return ScientificEquationDiscovery.discoverWithOutputPowers(measurements, targets, seriesIds);
    }

    /** Starts a fluent request for the supplied domain at the serialized seed boundary. */
    public static <S, C, K> Request<S, C, K> forDomain(
            DiscoveryDomain<S, C, K> domain
    ) {
        return new Request<>(domain);
    }

    /** Starts a Java request whose input type is fixed by the selected domain. */
    public static <I, S, C, K> TypedRequest<I, S, C, K> forDomain(
            TypedDiscoveryDomain<I, S, C, K> domain
    ) {
        return new TypedRequest<>(Objects.requireNonNull(domain, "domain"));
    }

    /**
     * Starts an exact catalog registration and retains its host-observed provider artifact in evidence.
     * Manual registrations without observed artifact provenance are rejected rather than silently
     * degrading the evidence contract.
     */
    public static Request<?, ?, ?> forRegistration(DiscoveryDomainCatalog.Registration registration) {
        var checked = Objects.requireNonNull(registration, "registration");
        if (checked.artifact().isEmpty()) {
            throw new IllegalArgumentException(
                "registration must carry host-observed provider artifact provenance"
            );
        }
        return forDomain(checked.domain());
    }

    /** Loads discovery-domain providers visible to the context class loader. */
    public static DiscoveryDomainCatalog loadDomains() {
        return DiscoveryDomainCatalog.load();
    }

    /**
     * Typed Java input builder. Deliberately has no Object or serialized-seed overload:
     * input types cannot be widened by a generic seed method. Not thread-safe.
     */
    public static final class TypedRequest<I, S, C, K> {
        private final Request<S, C, K> request;
        private final DiscoveryInputCodec<I> inputCodec;

        private TypedRequest(TypedDiscoveryDomain<I, S, C, K> domain) {
            request = new Request<>(domain.domain());
            inputCodec = domain.inputCodec();
        }

        public TypedRequest<I, S, C, K> campaign(String value) {
            request.campaign(value);
            return this;
        }

        /** Snapshots the input into the existing content-addressed seed format. */
        public TypedRequest<I, S, C, K> seed(String seedId, I input, String sourceReference) {
            String payload = Objects.requireNonNull(
                inputCodec.encode(Objects.requireNonNull(input, "input")), "encoded payload");
            request.seed(seedId, payload, sourceReference);
            return this;
        }

        public TypedRequest<I, S, C, K> budget(DiscoveryBudget value) {
            request.budget(value);
            return this;
        }

        public DiscoveryRun<C, K> run() {
            return request.run();
        }
    }

    /** Mutable request builder for serialized seeds; not thread-safe. */
    public static final class Request<S, C, K> {
        private final DiscoveryDomain<S, C, K> domain;
        private String campaignId;
        private DiscoverySeed seed;
        private DiscoveryBudget budget = DiscoveryBudgets.small();

        private Request(DiscoveryDomain<S, C, K> domain) {
            this.domain = Objects.requireNonNull(domain, "domain");
        }

        /** Sets the stable run/campaign identity retained in evidence. */
        public Request<S, C, K> campaign(String value) {
            this.campaignId = requireText(value, "campaignId");
            return this;
        }

        /** Uses a fully constructed seed. */
        public Request<S, C, K> seed(DiscoverySeed value) {
            this.seed = Objects.requireNonNull(value, "seed");
            return this;
        }

        /**
         * Creates a content-addressed seed at the text import boundary.
         * Prefer the TypedDiscoveryDomain overload of forDomain for ordinary Java calls.
         */
        public Request<S, C, K> seed(
                String seedId,
                String payload,
                String sourceReference
        ) {
            this.seed = DiscoverySeed.create(
                seedId,
                domain.domainId(),
                payload,
                sourceReference
            );
            return this;
        }

        /** Replaces the documented small default budget. */
        public Request<S, C, K> budget(DiscoveryBudget value) {
            this.budget = Objects.requireNonNull(value, "budget");
            return this;
        }

        /** Executes the request synchronously. */
        public DiscoveryRun<C, K> run() {
            if (campaignId == null) {
                throw new IllegalStateException("campaignId is required");
            }
            if (seed == null) {
                throw new IllegalStateException("seed is required");
            }
            if (!domain.domainId().equals(seed.domainId())) {
                throw new IllegalStateException(
                    "seed domain does not match the selected domain"
                );
            }
            if (domain instanceof ProviderDomain<?, ?, ?> registered) registered.validateArtifact();
            DomainDiscoveryRunner.RunResult<C, K> result =
                new DomainDiscoveryRunner().run(
                    campaignId,
                    domain,
                    seed,
                    budget
                );
            String replayCampaign = campaignId;
            DiscoverySeed replaySeed = seed;
            DiscoveryBudget replayBudget = budget;
            return new DiscoveryRun<>(
                result.selectedCandidate(),
                result.selectedCertificate(),
                result.evidence(),
                domain.candidateCodec(),
                domain.certificateCodec(),
                () -> RegelsucheDiscovery.forDomain(domain).campaign(replayCampaign)
                    .seed(replaySeed).budget(replayBudget).run()
            );
        }

        private static String requireText(String value, String name) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(name + " must not be blank");
            }
            return value;
        }
    }

}
