package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import static de.regelsuche.math.algorithms.scientific.SearchCosts.generate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Bounded, deterministic equation discovery from feature columns and numeric observations. */
public final class ScientificEquationSearch {
    public static final int MAX_SAMPLED_ROWS = 1_024;
    private static final Set<SearchCapability> BASE_FAMILIES = java.util.Arrays.stream(SearchCapability.values())
            .filter(c -> c.phase() == SearchPhase.BASE).collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final long SAMPLE_SEED = 41_871L;

    private ScientificEquationSearch() {}

    /**
     * Fits hypotheses and selects them using two disjoint holdouts taken from the supplied training data.
     * At least eight finite, rectangular observations are required. Targets have the same row order.
     * For larger datasets, deterministic reservoir sampling bounds the fitting and validation cost.
     */
    public static EquationSearchResult discover(double[][] measurements, double[] targets) {
        return discoverInternal(measurements, targets, null, EquationSearchOptions.standard());
    }

    /** Keeps complete measurement series on one side of each validation boundary. */
    public static EquationSearchResult discover(double[][] measurements, double[] targets, long[] seriesIds) {
        Objects.requireNonNull(seriesIds, "seriesIds");
        return discoverInternal(measurements, targets, seriesIds, EquationSearchOptions.standard());
    }

    /**
     * Also searches signed square roots and squares of sparse additive functions when all nonzero
     * fit-fold targets share a sign. Both families compete in the original target units.
     */
    public static EquationSearchResult discoverWithOutputPowers(double[][] measurements, double[] targets) {
        return discoverInternal(measurements, targets, null, EquationSearchOptions.standard().withOutputPowers());
    }

    /** Searches the additional output powers with complete series held together in each fold. */
    public static EquationSearchResult discoverWithOutputPowers(double[][] measurements, double[] targets,
                                                                long[] seriesIds) {
        Objects.requireNonNull(seriesIds, "seriesIds");
        return discoverInternal(measurements, targets, seriesIds, EquationSearchOptions.standard().withOutputPowers());
    }

    /** Uses additional candidate sources and the same two target-data holdouts. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets,
                                                           EquationSearchOptions options) {
        return discoverInternal(measurements, targets, null, options);
    }

    /** Uses additional candidate sources and holds out complete target measurement series. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets,
                                                           long[] seriesIds, EquationSearchOptions options) {
        return discoverInternal(measurements, targets, Objects.requireNonNull(seriesIds, "seriesIds"), options);
    }

    /**
     * Adds caller-supplied typed proposals. Providers receive only the fitting fold. The explicit
     * budget bounds all new core fits together and, when enabled, recursive evolution; it takes
     * precedence over the option's recursive budget. Existing candidates and holdouts are retained.
     */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateBudget budget) {
        return discoverInternal(measurements, targets, null, options, null, List.copyOf(providers),
                Objects.requireNonNull(budget, "budget"));
    }

    /** Uses the same fitting-only provider boundary while keeping complete measurement series together. */
    public static EquationSearchResult discoverWithOptions(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateBudget budget) {
        return discoverInternal(measurements, targets, Objects.requireNonNull(seriesIds, "seriesIds"), options, null,
                List.copyOf(providers), Objects.requireNonNull(budget, "budget"));
    }

    /** Adds immutable invocation evidence without changing the existing result or diagnostics record shapes. */
    public static EquationSearchRun discoverWithEvidence(double[][] measurements, double[] targets,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateWorkBudget budget) {
        return discoverRun(measurements, targets, null, options, null, List.copyOf(providers),
                Objects.requireNonNull(budget, "budget"));
    }

    /** The same explicit work/evidence contract with complete-series holdouts. */
    public static EquationSearchRun discoverWithEvidence(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateWorkBudget budget) {
        return discoverRun(measurements, targets, Objects.requireNonNull(seriesIds, "seriesIds"), options, null,
                List.copyOf(providers), Objects.requireNonNull(budget, "budget"));
    }

    /** Optional invocation deadline; completed candidates retain the ordinary two holdout checks. */
    public static EquationSearchRun discoverWithEvidence(double[][] measurements, double[] targets,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateWorkBudget budget,
            EquationSearchDeadline deadline) {
        return discoverRun(measurements, targets, null, options, null, List.copyOf(providers),
                Objects.requireNonNull(budget, "budget"), Objects.requireNonNull(deadline, "deadline"));
    }

    /** The same invocation allowance with complete-series holdouts. */
    public static EquationSearchRun discoverWithEvidence(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, List<EquationCandidateProvider> providers, EquationCandidateWorkBudget budget,
            EquationSearchDeadline deadline) {
        return discoverRun(measurements, targets, Objects.requireNonNull(seriesIds, "seriesIds"), options, null,
                List.copyOf(providers), Objects.requireNonNull(budget, "budget"), Objects.requireNonNull(deadline, "deadline"));
    }

    /**
     * Learns a nonnegative angular-frequency law for grouped experiments even when their
     * amplitudes and phases differ. The held-out unit is a distinct setting of all controls.
     */
    public static Optional<FrequencyLawResult> discoverFrequencyLaw(double[][] measurements,
            double[] targets, long[] seriesIds) {
        Objects.requireNonNull(measurements, "measurements");
        Objects.requireNonNull(targets, "targets");
        Objects.requireNonNull(seriesIds, "seriesIds");
        if (measurements.length < 8 || targets.length != measurements.length || seriesIds.length != targets.length
                || measurements[0] == null || measurements[0].length == 0) {
            throw new IllegalArgumentException("at least eight rows with measurements, targets and series IDs are required");
        }
        int width = measurements[0].length;
        for (int i = 0; i < targets.length; i++) validateRow(measurements[i], targets[i], width, i);
        var design = ConditionFrequencySearch.design(measurements, seriesIds);
        return design == null ? Optional.empty()
                : ConditionFrequencySearch.frequencyLaw(measurements, targets, seriesIds, design);
    }

    private static EquationSearchResult discoverInternal(double[][] measurements, double[] targets, long[] seriesIds,
                                                         EquationSearchOptions options) {
        return discoverInternal(measurements, targets, seriesIds, options, null);
    }

    /** Tests a frozen source model and its residual corrections on fresh measurements in the same column order. */
    public static EquationSearchResult refineEquation(EquationModel source, double[][] measurements, double[] targets,
                                                       long[] seriesIds) {
        return discoverInternal(measurements, targets, seriesIds, EquationSearchOptions.broadSearch(),
                Objects.requireNonNull(source, "source"));
    }

    private static EquationSearchResult discoverInternal(double[][] measurements, double[] targets, long[] seriesIds,
                                                         EquationSearchOptions options, EquationModel source) {
        return discoverInternal(measurements, targets, seriesIds, options, source, List.of(), null);
    }

    private static EquationSearchResult discoverInternal(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, EquationModel source, List<EquationCandidateProvider> providers,
            EquationCandidateBudget providerBudget) {
        return discoverRun(measurements, targets, seriesIds, options, source, providers,
                providerBudget == null ? null : EquationCandidateWorkBudget.from(providerBudget)).result();
    }

    private static EquationSearchRun discoverRun(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, EquationModel source, List<EquationCandidateProvider> providers,
            EquationCandidateWorkBudget providerBudget) {
        return discoverRun(measurements, targets, seriesIds, options, source, providers, providerBudget,
                EquationSearchDeadline.unlimited());
    }

    private static EquationSearchRun discoverRun(double[][] measurements, double[] targets, long[] seriesIds,
            EquationSearchOptions options, EquationModel source, List<EquationCandidateProvider> providers,
            EquationCandidateWorkBudget providerBudget, EquationSearchDeadline deadline) {
        int features = validateMeasurements(measurements, targets, seriesIds, options);
        validateProviders(features, providers, options, seriesIds != null);
        var diagnostics = new SearchDiagnostics(deadline.limited() || !providers.isEmpty()
                || options.structures().contains(EquationSearchOptions.Structure.SEARCH_DIAGNOSTICS));
        var control = options.structures().contains(EquationSearchOptions.Structure.MULTI_COORDINATE_LAWS)
                ? new SearchControl(options.adaptiveSearch().orElseGet(EquationSearchBudget::standard), deadline) : null;
        var sample = sampledObservations(measurements, targets, seriesIds, features, options);
        return fitSample(measurements, targets, seriesIds, options, source, providers, providerBudget, deadline,
                diagnostics, control, sample, BASE_FAMILIES, null);
    }

    /** Resolve optional work after splitting. Group design depends on inputs and series IDs only. */
    static ScientificSearch.Result discoverPlanned(double[][] measurements, double[] targets, long[] seriesIds,
            ScientificSearch config, List<EquationCandidateProvider> providers, EquationSearchDeadline deadline,
            boolean fitAll) {
        var requested = java.util.EnumSet.noneOf(SearchCapability.class);
        config.modes().forEach((key, mode) -> { if (mode != ActivationMode.DISABLED) requested.add(key); });
        var initial = config.options(requested);
        int features = validateMeasurements(measurements, targets, seriesIds, initial);
        // In descriptive mode the partitions are internal diagnostics. No response is held out of fitting.
        var sample = fitAll ? new SampledObservations(java.util.stream.IntStream.range(0, targets.length).toArray(),
                measurements, targets, ValidationDesign.split(measurements), seriesIds, null, measurements, targets)
                : sampledObservations(measurements, targets, seriesIds, features, initial);
        var plan = config.plan(sample.fitX(), sample.fitY(), seriesIds != null, sample.experiment() != null, false);
        var combined = new ArrayList<>(providers);
        combined.addAll(SearchRegistry.providers(plan.enabled()));
        providers = List.copyOf(combined);
        boolean pipeline = !providers.isEmpty() || plan.enabled().contains(SearchCapability.RECURSIVE_SEARCH);
        var work = DiscoveryWork.split(config, pipeline, sample.fitY().length);
        var options = work.pipeline().options(plan.enabled());
        validateProviders(features, providers, options, seriesIds != null);
        var diagnostics = new SearchDiagnostics(deadline.limited() || !providers.isEmpty()
                || plan.enabled().contains(SearchCapability.SEARCH_DIAGNOSTICS));
        var control = plan.enabled().contains(SearchCapability.MULTI_COORDINATE_LAWS)
                ? new SearchControl(options.adaptiveSearch().orElseGet(EquationSearchBudget::standard), deadline) : null;
        var archive = new RefinementArchive(config, plan, work);
        var run = fitSample(measurements, targets, seriesIds, options, null, providers, work.pipeline().budget().work(),
                deadline, diagnostics, control, sample, plan.enabled(), archive);
        run.result().best().ifPresent(SearchCosts::winner);
        return config.finish(run, plan, archive, sample.x(), sample.y(), sample.folds(), deadline);
    }

    private static EquationSearchRun fitSample(double[][] measurements, double[] targets, long[] seriesIds, EquationSearchOptions options,
            EquationModel source, List<EquationCandidateProvider> providers, EquationCandidateWorkBudget providerBudget,
            EquationSearchDeadline deadline, SearchDiagnostics diagnostics, SearchControl control,
            SampledObservations sample, Set<SearchCapability> enabled, RefinementArchive archive) {
        var fit = new SampleFit(sample, options, deadline, diagnostics, archive);
        var ordinary = fit.generateOrdinary(seriesIds, source, enabled);
        var history = new FormulaHistory(measurements, targets, sample.x(), sample.y(), sample.folds());
        ordinary.candidates.forEach(m -> history.model("ordinary", m));
        ordinary.earlyGraph.forEach(m -> history.model("graph", m));
        var initial = validateOrdinaryCandidates(ordinary.candidates, options.structures(), sample, diagnostics, deadline);
        var additions = fit.expand(ordinary, providers, providerBudget, control, history);
        var combined = validateAdditionalCandidates(additions.models, initial.ranked(), initial.relative(),
                sample.x(), sample.y(), sample.folds(), diagnostics);
        return fit.finish(measurements, ordinary, combined, history, additions.termination);
    }

    /** Only generationEvidence may seed the adaptive and recursive searches. */
    private record Ordinary(List<EquationModel> candidates, List<EquationModel> generationEvidence,
            List<EquationModel> earlyGraph, ForwardEquationSearch.Fit forward, List<EquationModel> observed,
            IdentityHashMap<EquationModel, EquationModel> unrestricted, List<EquationModel> validatedRational,
            BiConsumer<EquationModel, EquationModel> acceptRational) {}

    private record Additions(List<EquationModel> models, EquationSearchDiagnostics.Termination termination) {}

    private record SampleFit(SampledObservations sample, EquationSearchOptions options,
            EquationSearchDeadline deadline, SearchDiagnostics diagnostics, RefinementArchive archive) {
        Ordinary generateOrdinary(long[] seriesIds, EquationModel source, Set<SearchCapability> enabled) {
            var x = sample.x();
            var y = sample.y();
            var folds = sample.folds();
            var fitX = sample.fitX();
            var fitY = sample.fitY();
            var unrestricted = new IdentityHashMap<EquationModel, EquationModel>();
            BiConsumer<EquationModel, EquationModel> recordPair = (free, restricted) -> unrestricted.put(restricted, free);
            var candidates = initialCandidates(fitX, fitY, options, recordPair, deadline, enabled);
            SearchGrammar.filter(candidates);
            var earlyGraph = archive == null ? List.<EquationModel>of() : archive.earlyGraph(fitX, fitY, deadline);
            var forward = addForwardCandidates(fitX, fitY, options, candidates, deadline);
            addSignalCandidates(sample, seriesIds, options, candidates, deadline);
            var structures = options.structures();
            addStructuralCandidates(fitX, fitY, structures, candidates, deadline);
            boolean transients = seriesIds == null && structures.contains(EquationSearchOptions.Structure.TRANSIENT_FITTING);
            var robust = structures.contains(EquationSearchOptions.Structure.ROBUST_FITTING) && !deadline.stopRequested()
                    ? generate(transients ? ROBUST_FITTING + "+" + TRANSIENT_FITTING : ROBUST_FITTING.name(),
                            () -> RobustCandidates.fit(fitX, fitY, candidates, transients))
                    : List.<EquationModel>of();
            var validatedRational = new ArrayList<EquationModel>();
            var acceptRational = rationalAlternatives(x, y, folds, validatedRational, recordPair);
            if (structures.contains(EquationSearchOptions.Structure.JOINT_COORDINATE_PAIRS) && !deadline.stopRequested()) {
                candidates.addAll(generate(JOINT_COORDINATE_PAIRS, () ->
                        ComposedCoordinateSearch.fit(fitX, fitY, CoordinateDictionary.Mode.JOINT, acceptRational)));
                SearchCosts.emitted(JOINT_COORDINATE_PAIRS.name(), validatedRational);
            }
            if (!deadline.stopRequested()) addResidualCandidates(source, options, fitX, fitY, candidates);
            candidates.addAll(robust);
            SearchGrammar.filter(candidates);
            // Holdout decisions must not seed another round of hypothesis generation.
            var generationEvidence = new ArrayList<>(candidates);
            candidates.addAll(validatedRational);
            var observed = deadline.stopRequested() ? List.<EquationModel>of() : observedCandidates(structures, x, y, folds);
            candidates.addAll(observed);
            if (!deadline.stopRequested()) options.targetRoundingRadius().ifPresent(radius ->
                    candidates.addAll(generate("rounded_rational", () -> RoundedRationalLaws.fit(x, y, folds, radius))));
            SearchGrammar.filter(candidates);
            return new Ordinary(candidates, generationEvidence, earlyGraph, forward, observed,
                    unrestricted, validatedRational, acceptRational);
        }

        Additions expand(Ordinary ordinary, List<EquationCandidateProvider> providers,
                EquationCandidateWorkBudget providerBudget, SearchControl control, FormulaHistory history) {
            var fitX = sample.fitX();
            var fitY = sample.fitY();
            var structures = options.structures();
            var generationEvidence = ordinary.generationEvidence;
            var extra = coordinateAdditions(structures, fitX, fitY,
                    ordinary.validatedRational, ordinary.acceptRational, diagnostics, deadline);
            SearchGrammar.filter(extra);
            // Rational alternatives have already inspected validation folds. They cannot decide
            // whether another generator runs or seed its numerical parameters.
            extra.stream().filter(model -> !ordinary.unrestricted.containsKey(model)).forEach(generationEvidence::add);
            var termination = deadline.stopRequested() ? deadline.termination()
                    : addAdaptiveCandidates(extra, generationEvidence, fitX, fitY, options, control, diagnostics);
            SearchGrammar.filter(generationEvidence);
            extra.forEach(m -> history.model("adaptive", m));
            var formulaCandidates = ScopedValue.where(FormulaHistory.CURRENT, history).call(() ->
                    EquationCandidatePipeline.fitWithWork(generationEvidence, fitX, fitY,
                    options.recursiveSearch(), providers, providerBudget, diagnostics, deadline));
            if (archive != null) {
                archive.collect(generationEvidence, formulaCandidates.models(), fitX, fitY, deadline);
            }
            extra.addAll(formulaCandidates.models());
            if (formulaCandidates.termination() != EquationSearchDiagnostics.Termination.COMPLETED) {
                termination = formulaCandidates.termination();
            }
            if (!deadline.stopRequested()) addStableCandidates(ordinary.candidates, extra, fitX, fitY, structures, diagnostics);
            extra.addAll(ordinary.earlyGraph);
            // A separate late proposal cannot displace provider seeds or affect earlier routing.
            // Do not feed validation folds or their rankings back into the composition search.
            if (archive != null) extra.addAll(archive.compositions(generationEvidence, formulaCandidates.models(),
                    fitX, fitY, deadline));
            SearchGrammar.filter(extra);
            extra.forEach(m -> history.model("additional", m));
            if (archive != null) {
                for (var refinement : archive.snapshot()) {
                    history.record("original", refinement.original());
                    refinement.archive().forEach(c -> history.record("refinement", c.formula()));
                }
            }
            return new Additions(extra, termination);
        }

        EquationSearchRun finish(double[][] measurements, Ordinary ordinary, ValidatedAdditions combined,
                FormulaHistory history, EquationSearchDiagnostics.Termination termination) {
            var x = sample.x();
            var y = sample.y();
            var folds = sample.folds();
            var structures = options.structures();
            var ranked = combined.ranked();
            ranked.forEach(r -> history.model("validated", r.model()));
            var simple = combined.relative();
            var choices = deadline.stopRequested()
                    ? new CoefficientChoices(ranked, ModelValidation.parsimonious(ranked, x, y, folds[1], folds[2], deadline), simple)
                    : refineCoefficientChoices(structures, ranked, simple, x, y, folds, ordinary.unrestricted, deadline, history);
            ranked = choices.ranked();
            ranked.forEach(r -> history.model("final", r.model()));
            var parsimonious = choices.parsimonious();
            simple = choices.relative();
            var evidence = collectEvidence(ranked, ordinary.forward, ordinary.observed);
            var extrapolation = structures.contains(EquationSearchOptions.Structure.EXTRAPOLATION_SELECTION) && !deadline.stopRequested()
                    ? SearchCosts.measure(EXTRAPOLATION_SELECTION, () ->
                            ExtrapolationSelection.onTrainingBox(choices.ranked(), parsimonious, x, y))
                    : Optional.<RankedEquation>empty();
            var proposal = ModelValidation.propose(ranked, x, y, measurements, deadline);
            var comparisons = ModelValidation.compareCoefficients(ranked, ordinary.unrestricted, x, y, folds[1], folds[2], deadline);
            var leaders = history.snapshot(deadline);
            if (deadline.stopRequested()) termination = deadline.termination();
            var invocationEvidence = diagnostics.evidence(termination);
            var result = new EquationSearchResult(measurements[0].length, sample.fitX().length, folds[1].length, folds[2].length,
                    ranked, proposal, parsimonious, comparisons,
                    evidence.path(), evidence.alternatives(), simple, evidence.observed(), extrapolation,
                    invocationEvidence.diagnostics(), leaders);
            return new EquationSearchRun(result, invocationEvidence);
        }
    }

    private record SampledObservations(int[] rows, double[][] x, double[] y, int[][] folds,
                                       long[] groups, ConditionFrequencySearch.Design experiment,
                                       double[][] fitX, double[] fitY) {}

    /** Prepares the same sampled observations and disjoint validation folds before any fitting. */
    private static SampledObservations sampledObservations(double[][] measurements, double[] targets,
            long[] seriesIds, int features, EquationSearchOptions options) {
        int[] sampled = sampleRows(measurements, targets, seriesIds, features);
        int sampleSize = sampled.length;
        ConditionFrequencySearch.Design experiment = null;
        if (seriesIds != null && options.structures().contains(EquationSearchOptions.Structure.CONDITION_FREQUENCY_LAWS)) {
            experiment = ConditionFrequencySearch.design(measurements, seriesIds);
        }
        long[] groups = experiment == null ? seriesIds : experiment.conditions();
        if (experiment != null && sampleSize < targets.length) preserveThreeSeries(sampled, groups);
        double[][] x = new double[sampleSize][];
        double[] y = new double[sampleSize];
        for (int i = 0; i < sampleSize; i++) {
            x[i] = measurements[sampled[i]].clone();
            y[i] = targets[sampled[i]];
        }
        int[][] folds = groups == null ? ValidationDesign.split(x)
                : ValidationDesign.split(x, Arrays.stream(sampled).mapToLong(i -> groups[i]).toArray());
        double[][] fitX = Arrays.stream(folds[0]).mapToObj(i -> x[i]).toArray(double[][]::new);
        double[] fitY = Arrays.stream(folds[0]).mapToDouble(i -> y[i]).toArray();
        return new SampledObservations(sampled, x, y, folds, groups, experiment, fitX, fitY);
    }

    private static void validateProviders(int features, List<EquationCandidateProvider> providers,
            EquationSearchOptions options, boolean grouped) {
        EquationCandidatePipeline.validateProviders(providers);
        if (grouped && providers.stream().anyMatch(EquationCandidateProvider::requiresSingleSeries)) {
            throw new IllegalArgumentException("single-series candidate providers cannot consume grouped measurements");
        }
        if (features > ScientificFormula.MAX_INPUTS && (!providers.isEmpty() || options.recursiveSearch().isPresent())) {
            throw new IllegalArgumentException("portable formula proposals support one to sixteen feature columns");
        }
    }

    private static BiConsumer<EquationModel, EquationModel> rationalAlternatives(double[][] x, double[] y, int[][] folds,
            List<EquationModel> validated, BiConsumer<EquationModel, EquationModel> recordPair) {
        return (free, fixed) -> {
            if (RationalCoordinateFit.compatible(free, fixed, x, y, folds[1])
                    && RationalCoordinateFit.compatible(free, fixed, x, y, folds[2])) {
                validated.add(fixed);
                recordPair.accept(free, fixed);
            }
        };
    }

    private static void addSignalCandidates(SampledObservations sample, long[] seriesIds, EquationSearchOptions options,
            List<EquationModel> candidates, EquationSearchDeadline deadline) {
        double[][] fitX = sample.fitX();
        double[] fitY = sample.fitY();
        if (options.signalDiagnostics() && !deadline.stopRequested()) {
            candidates.addAll(generate(SIGNAL_DIAGNOSTICS, () -> GrowthProfileSearch.fit(fitX, fitY)));
            if (!deadline.stopRequested()) {
                var stage = options.dynamicSignalDiagnostics()
                        ? SIGNAL_DIAGNOSTICS + "+" + DYNAMIC_SIGNAL_DIAGNOSTICS : SIGNAL_DIAGNOSTICS.name();
                candidates.addAll(generate(stage, () -> ResidualSpectrumSearch.fit(fitX, fitY, options.dynamicSignalDiagnostics())));
            }
        }
        var experiment = sample.experiment();
        if (experiment != null && options.structures().contains(EquationSearchOptions.Structure.CONDITION_FREQUENCY_LAWS)
                && !deadline.stopRequested()) {
            int[] sampled = sample.rows();
            long[] groups = sample.groups();
            int[][] folds = sample.folds();
            candidates.addAll(generate(CONDITION_FREQUENCY_LAWS, () ->
                    ConditionFrequencySearch.fit(fitX, fitY, Arrays.stream(folds[0])
                    .mapToLong(i -> seriesIds[sampled[i]]).toArray(), new ConditionFrequencySearch.Design(experiment.axis(),
                            Arrays.stream(folds[0]).mapToLong(i -> groups[sampled[i]]).toArray()))));
        }
    }

    private static List<EquationModel> observedCandidates(Set<EquationSearchOptions.Structure> structures,
            double[][] x, double[] y, int[][] folds) {
        var observed = new ArrayList<EquationModel>();
        if (structures.contains(EquationSearchOptions.Structure.EXACT_OBSERVED_POLYNOMIALS)) {
            observed.addAll(generate(EXACT_OBSERVED_POLYNOMIALS, () -> ExactObservedPolynomial.fit(x, y, folds)));
        }
        if (structures.contains(EquationSearchOptions.Structure.EXACT_MULTIVARIATE_POLYNOMIALS)) {
            observed.addAll(generate(EXACT_MULTIVARIATE_POLYNOMIALS, () -> ExactMultivariateSearch.fit(x, y, folds)));
        }
        return observed;
    }

    private record ValidatedAdditions(List<RankedEquation> ranked, Optional<RankedEquation> relative) {}

    private static ValidatedAdditions validateOrdinaryCandidates(List<EquationModel> candidates,
            Set<EquationSearchOptions.Structure> structures, SampledObservations sample,
            SearchDiagnostics diagnostics, EquationSearchDeadline deadline) {
        double[][] x = sample.x();
        double[] y = sample.y();
        int[][] folds = sample.folds();
        var ordinary = rankWithDiagnostics(candidates, x, y, folds, diagnostics, "ordinary_validation");
        var simple = structures.contains(EquationSearchOptions.Structure.SIMPLE_CONSTANTS) && !deadline.stopRequested()
                ? SearchCosts.measure(SIMPLE_CONSTANTS, () -> SimpleConstantSearch.validate(ordinary, x, y, folds[1], folds[2]))
                : Optional.<RankedEquation>empty();
        simple = simple.filter(r -> SearchGrammar.accepts(r.model()));
        if (simple.isPresent()) {
            SearchCosts.ranked(SIMPLE_CONSTANTS, simple.get());
            var expanded = new ArrayList<>(ordinary);
            expanded.add(simple.get());
            expanded.sort(ModelValidation.ORDER);
            return new ValidatedAdditions(expanded, simple);
        }
        return new ValidatedAdditions(ordinary, simple);
    }

    private static ValidatedAdditions validateAdditionalCandidates(List<EquationModel> extra, List<RankedEquation> ranked,
            Optional<RankedEquation> simple, double[][] x, double[] y, int[][] folds, SearchDiagnostics diagnostics) {
        if (extra.isEmpty()) return new ValidatedAdditions(ranked, simple);
        var additions = rankWithDiagnostics(extra, x, y, folds, diagnostics, "additional_validation");
        var combined = new ArrayList<>(ranked);
        combined.addAll(additions);
        combined.sort(ModelValidation.ORDER);
        // Keep the earlier discrete alternative available, but its relative-error preference
        // only applies while the earlier portfolio still supplies the relative winner.
        if (simple.isPresent() && EquationSearchResult.lowestRelativeTail(combined).filter(additions::contains).isPresent()) {
            simple = Optional.empty();
        }
        return new ValidatedAdditions(combined, simple);
    }

    private record CoefficientChoices(List<RankedEquation> ranked, Optional<RankedEquation> parsimonious,
                                      Optional<RankedEquation> relative) {}

    /** Refines already selected coefficients after hypothesis generation and validation have finished. */
    private static CoefficientChoices refineCoefficientChoices(Set<EquationSearchOptions.Structure> structures,
            List<RankedEquation> ranked, Optional<RankedEquation> simple, double[][] x, double[] y, int[][] folds,
            IdentityHashMap<EquationModel, EquationModel> unrestricted, EquationSearchDeadline deadline,
            FormulaHistory history) {
        var parsimonious = ModelValidation.parsimonious(ranked, x, y, folds[1], folds[2], deadline);
        if (structures.contains(EquationSearchOptions.Structure.SHORT_DECIMAL_COEFFICIENTS) && !deadline.stopRequested()) {
            var input = ranked;
            var choice = parsimonious;
            var refined = SearchCosts.measure(SHORT_DECIMAL_COEFFICIENTS, () ->
                    decimalVariants(input, choice, x, y, folds, unrestricted));
            ranked = refined.ranked();
            ranked.forEach(r -> history.model("decimal", r.model()));
            parsimonious = refined.choice();
        }
        if (structures.contains(EquationSearchOptions.Structure.SYMBOLIC_COEFFICIENT_RECOVERY) && !deadline.stopRequested()) {
            var relative = simple.isPresent() ? simple : EquationSearchResult.lowestRelativeTail(ranked);
            var input = ranked;
            var choice = parsimonious;
            var recovered = SearchCosts.measure(SYMBOLIC_COEFFICIENT_RECOVERY, () ->
                    SymbolicCoefficientRecovery.apply(input, choice, relative, x, y, folds, unrestricted));
            SearchCosts.additions(SYMBOLIC_COEFFICIENT_RECOVERY, input, recovered.ranked());
            ranked = recovered.ranked();
            parsimonious = recovered.choice();
            if (recovered.relative().isPresent()) simple = recovered.relative();
        }
        if (SearchGrammar.current().restricted()) {
            ranked = ranked.stream().filter(r -> SearchGrammar.accepts(r.model())).toList();
            simple = simple.filter(r -> SearchGrammar.accepts(r.model()));
            parsimonious = parsimonious.filter(r -> SearchGrammar.accepts(r.model()));
            if (parsimonious.isEmpty()) parsimonious = ranked.stream().findFirst();
        }
        return new CoefficientChoices(ranked, parsimonious, simple);
    }

    /** Appends the adaptive candidates and retains the shared controller's termination status. */
    private static EquationSearchDiagnostics.Termination addAdaptiveCandidates(
            List<EquationModel> extra, List<EquationModel> generationEvidence,
            double[][] fitX, double[] fitY, EquationSearchOptions options,
            SearchControl control, SearchDiagnostics diagnostics) {
        var termination = EquationSearchDiagnostics.Termination.COMPLETED;
        if (control != null) {
            var adaptive = SearchCosts.measure(MULTI_COORDINATE_LAWS, () -> AdaptiveCoordinateSearch.fit(
                    generationEvidence, fitX, fitY, options.adaptiveSearch().isPresent(), control, diagnostics));
            SearchCosts.emitted(MULTI_COORDINATE_LAWS.name(), adaptive.models());
            extra.addAll(adaptive.models());
            termination = adaptive.termination();
        }
        return termination;
    }

    /** Appends stable alternatives after the preceding candidate generators have completed. */
    private static void addStableCandidates(List<EquationModel> candidates, List<EquationModel> extra,
            double[][] fitX, double[] fitY, Set<EquationSearchOptions.Structure> structures,
            SearchDiagnostics diagnostics) {
        if (structures.contains(EquationSearchOptions.Structure.STABLE_FORMULA_CANDIDATES)) {
            var stage = diagnostics.stage("stable_formula", 0);
            var sources = new ArrayList<>(candidates);
            sources.addAll(extra);
            for (var ignored : sources) stage.proposed();
            var stable = generate(STABLE_FORMULA_CANDIDATES, () -> StableFormulaCandidates.fit(sources, fitX, fitY));
            for (var ignored : stable) stage.accepted();
            extra.addAll(stable);
            stage.finish();
        }
    }

    private static List<RankedEquation> rankWithDiagnostics(List<EquationModel> candidates,
            double[][] x, double[] y, int[][] folds, SearchDiagnostics diagnostics, String name) {
        var stage = diagnostics.stage(name, 0);
        for (var ignored : candidates) stage.proposed();
        var ranked = SearchCosts.measure(name, () ->
                ModelValidation.rank(candidates, x, y, folds[1], folds[2], stage::validationPrediction));
        SearchCosts.validation(candidates, ranked);
        for (var ignored : ranked) stage.accepted();
        for (int i = ranked.size(); i < candidates.size(); i++) stage.validationRejected();
        stage.finish();
        return ranked;
    }

    /** New generators share the validation policy and run after the original search has finished. */
    private static List<EquationModel> coordinateAdditions(Set<EquationSearchOptions.Structure> structures,
            double[][] x, double[] y, List<EquationModel> validatedRational,
            BiConsumer<EquationModel, EquationModel> acceptRational, SearchDiagnostics diagnostics, EquationSearchDeadline deadline) {
        var extra = new ArrayList<EquationModel>();
        if (structures.contains(EquationSearchOptions.Structure.EXPANDED_COORDINATE_LAWS) && !deadline.stopRequested()) {
            validatedRational.clear();
            extra.addAll(generate(EXPANDED_COORDINATE_LAWS, () ->
                    ComposedCoordinateSearch.fit(x, y, CoordinateDictionary.Mode.EXPANDED, acceptRational)));
            SearchCosts.emitted(EXPANDED_COORDINATE_LAWS.name(), validatedRational);
            extra.addAll(validatedRational);
        }
        if (structures.contains(EquationSearchOptions.Structure.PROJECTED_COORDINATE_LAWS) && !deadline.stopRequested()) {
            var stage = diagnostics.stage("projected_coordinate", 0);
            extra.addAll(generate(PROJECTED_COORDINATE_LAWS, () -> ProjectedCoordinateSearch.fit(x, y, stage)));
            stage.finish();
        }
        if (structures.contains(EquationSearchOptions.Structure.NESTED_COORDINATE_LAWS) && !deadline.stopRequested()) {
            var stage = diagnostics.stage("nested_coordinate", 0);
            extra.addAll(generate(NESTED_COORDINATE_LAWS, () -> NestedCoordinateSearch.fit(x, y, stage)));
            stage.finish();
        }
        if (structures.contains(EquationSearchOptions.Structure.INNER_COORDINATE_COEFFICIENTS) && !deadline.stopRequested()) {
            var stage = diagnostics.stage("inner_coordinate", 0);
            extra.addAll(generate(INNER_COORDINATE_COEFFICIENTS, () -> InnerCoordinateSearch.fit(x, y, stage)));
            stage.finish();
        }
        if (structures.contains(EquationSearchOptions.Structure.TRANSLATED_RESPONSES) && !deadline.stopRequested()) {
            var stage = diagnostics.stage("translated_response", 0);
            var translated = generate(TRANSLATED_RESPONSES, () -> TranslatedResponseSearch.fit(x, y));
            for (var model : translated) { stage.proposed(); stage.accepted(); }
            extra.addAll(translated);
            stage.finish();
        }
        if (structures.contains(EquationSearchOptions.Structure.SHARED_SUBEXPRESSIONS) && !deadline.stopRequested()) {
            var stage = diagnostics.stage("shared_coordinate", 0);
            extra.addAll(generate(SHARED_SUBEXPRESSIONS, () -> SharedCoordinateSearch.fit(x, y, stage)));
            stage.finish();
        }
        return extra;
    }

    private record DecimalVariants(List<RankedEquation> ranked, Optional<RankedEquation> choice) {}

    /** Test every eligible typed fit independently. Only its own validated variant may replace the choice. */
    private static DecimalVariants decimalVariants(List<RankedEquation> ranked, Optional<RankedEquation> choice,
            double[][] x, double[] y, int[][] folds, IdentityHashMap<EquationModel, EquationModel> unrestricted) {
        var proposals = new ArrayList<EquationModel>();
        for (var candidate : ranked) {
            var raw = candidate.model();
            var variant = ShortDecimalCoefficients.variant(raw);
            if (variant == null) continue;
            if (Arrays.stream(folds).allMatch(rows -> ShortDecimalCoefficients.compatible(raw, variant, x, y, rows))) {
                proposals.add(variant);
                unrestricted.put(variant, raw);
            }
        }
        if (proposals.isEmpty()) return new DecimalVariants(ranked, choice);
        SearchCosts.emitted(SHORT_DECIMAL_COEFFICIENTS.name(), proposals);
        var additions = ModelValidation.rank(proposals, x, y, folds[1], folds[2]);
        SearchCosts.validation(proposals, additions);
        var combined = new ArrayList<>(ranked);
        combined.addAll(additions);
        combined.sort(ModelValidation.ORDER);
        var preferred = choice.flatMap(selected -> additions.stream()
                .filter(peer -> unrestricted.get(peer.model()) == selected.model()).findFirst());
        return new DecimalVariants(combined, preferred.or(() -> choice));
    }

    private record SearchEvidence(List<EquationSearchResult.ForwardStep> path,
                                  List<EquationSearchResult.ForwardStep> alternatives,
                                  List<RankedEquation> observed) {}

    private static SearchEvidence collectEvidence(List<RankedEquation> ranked, ForwardEquationSearch.Fit forward,
                                                  List<EquationModel> observed) {
        var byModel = new IdentityHashMap<EquationModel, RankedEquation>();
        if (!forward.path().isEmpty() || !observed.isEmpty()) {
            for (var candidate : ranked) byModel.put(candidate.model(), candidate);
        }
        var path = new ArrayList<EquationSearchResult.ForwardStep>();
        for (int terms = 0; terms < forward.path().size(); terms++) {
            addStep(path, terms, byModel.get(forward.path().get(terms)));
        }
        var alternatives = new ArrayList<EquationSearchResult.ForwardStep>();
        for (var stage : forward.alternatives()) addStep(alternatives, stage.terms(), byModel.get(stage.model()));
        return new SearchEvidence(path, alternatives, observed.stream().map(byModel::get).filter(Objects::nonNull)
                .sorted(ModelValidation.ORDER).toList());
    }

    private static void addResidualCandidates(EquationModel source, EquationSearchOptions options,
            double[][] fitX, double[] fitY, List<EquationModel> candidates) {
        if (source != null) {
            try {
                source.predict(fitX[0]);
            } catch (IndexOutOfBoundsException e) {
                throw new IllegalArgumentException("frozen model cannot evaluate the supplied " + fitX[0].length + " feature columns", e);
            }
            candidates.add(source);
        }
        if (options.structures().contains(EquationSearchOptions.Structure.RESIDUAL_REFINEMENT)) {
            // A previously learned shape can explain a new response after a correction,
            // even when its uncorrected fit ranks behind freshly fitted target models.
            EquationModel residualSource = source != null ? source
                    : options.prior().flatMap(EquationSearchResult::best).map(RankedEquation::model).orElse(null);
            candidates.addAll(generate(RESIDUAL_REFINEMENT, () -> ResidualEquationSearch.fit(fitX, fitY, candidates, residualSource)));
        }
    }

    private static void addStructuralCandidates(double[][] fitX, double[] fitY,
            Set<EquationSearchOptions.Structure> structures, List<EquationModel> candidates, EquationSearchDeadline deadline) {
        if (structures.contains(EquationSearchOptions.Structure.RECOMBINED_RESPONSES) && !deadline.stopRequested()) {
            candidates.addAll(generate(RECOMBINED_RESPONSES, () -> RecombinedResponseSearch.fit(fitX, fitY)));
        }
        if (structures.contains(EquationSearchOptions.Structure.COMPOSED_COORDINATE_LAWS) && !deadline.stopRequested()) {
            candidates.addAll(generate(COMPOSED_COORDINATE_LAWS, () -> ComposedCoordinateSearch.fit(fitX, fitY)));
        }
        if (structures.contains(EquationSearchOptions.Structure.JOINT_FREQUENCIES) && !deadline.stopRequested()) {
            candidates.addAll(generate(JOINT_FREQUENCIES, () -> JointFrequencySearch.fit(fitX, fitY)));
        }
        if (structures.contains(EquationSearchOptions.Structure.COUPLED_TERMS) && !deadline.stopRequested()) {
            candidates.addAll(generate(COUPLED_TERMS, () -> CoupledTermSearch.fit(fitX, fitY)));
        }
        if (structures.contains(EquationSearchOptions.Structure.IMPLICIT_POWER_RELATIONS) && !deadline.stopRequested()) {
            candidates.addAll(generate(IMPLICIT_POWER_RELATIONS, () -> ImplicitPowerSearch.fit(fitX, fitY)));
            append(candidates, deadline, IMPLICIT_POWER_RELATIONS, () -> TwoPowerProductSearch.fit(fitX, fitY));
        }
        if (structures.contains(EquationSearchOptions.Structure.FACTORED_RESPONSES) && !deadline.stopRequested()) {
            candidates.addAll(generate(FACTORED_RESPONSES, () -> FactoredResponseSearch.fit(fitX, fitY)));
        }
        boolean nested = structures.contains(EquationSearchOptions.Structure.NESTED_ARGUMENTS);
        boolean modulated = structures.contains(EquationSearchOptions.Structure.MODULATED_HARMONICS);
        if ((nested || modulated) && !deadline.stopRequested()) {
            var stage = nested && modulated ? NESTED_ARGUMENTS + "+" + MODULATED_HARMONICS
                    : (nested ? NESTED_ARGUMENTS : MODULATED_HARMONICS).name();
            candidates.addAll(generate(stage, () -> NestedArgumentSearch.fit(fitX, fitY, nested, modulated)));
        }
        if (structures.contains(EquationSearchOptions.Structure.SIMPLE_EXPONENTS) && !deadline.stopRequested()) {
            candidates.addAll(generate(SIMPLE_EXPONENTS, () -> PowerProductSearch.fitSimplePowers(fitX, fitY)));
        }
    }

    private static int validateMeasurements(double[][] measurements, double[] targets, long[] seriesIds,
                                            EquationSearchOptions options) {
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(measurements, "measurements");
        Objects.requireNonNull(targets, "targets");
        if (measurements.length != targets.length || targets.length < 8) {
            throw new IllegalArgumentException("at least eight measurements with one target per row are required");
        }
        if (seriesIds != null && seriesIds.length != targets.length) {
            throw new IllegalArgumentException("one series ID per observation is required");
        }
        if (measurements[0] == null || measurements[0].length == 0) {
            throw new IllegalArgumentException("each measurement must have at least one feature");
        }
        int features = measurements[0].length;
        if (options.prior().isPresent() && options.prior().get().featureCount() != features) {
            throw new IllegalArgumentException("prior and new measurements need the same feature columns");
        }
        for (var source : options.transferSources()) {
            if (source.featureCount() != features) throw new IllegalArgumentException("transfer source has different feature columns");
        }
        return features;
    }

    private static ArrayList<EquationModel> initialCandidates(double[][] fitX, double[] fitY,
            EquationSearchOptions options, BiConsumer<EquationModel, EquationModel> recordPair, EquationSearchDeadline deadline,
            Set<SearchCapability> enabled) {
        boolean stopped = deadline.stopRequested();
        var candidates = new ArrayList<EquationModel>();
        if (!stopped && enabled.contains(UNIVARIATE)) {
            candidates.addAll(generate(UNIVARIATE, () -> UnivariateEquationSearch.fit(fitX, fitY)));
        } else {
            candidates.addAll(generate("fitting_mean", () -> List.of(fittingMean(fitY))));
            if (stopped) return candidates;
        }
        var language = SearchGrammar.current();
        if (enabled.contains(ELEMENTARY_FUNCTIONS) && !language.equals(FormulaLanguage.unrestricted()))
            append(candidates, deadline, ELEMENTARY_FUNCTIONS, () -> LanguageCandidates.generate(fitX, fitY, deadline));
        // Even without POWER, these fitters can synthesise products and quotients.
        boolean products = language.allows(FormulaOperator.POWER) || language.allows(FormulaOperator.MULTIPLY);
        if (enabled.contains(SearchCapability.POWER_PRODUCTS) && products)
            append(candidates, deadline, POWER_PRODUCTS, () -> PowerProductSearch.fit(fitX, fitY));
        if (enabled.contains(SearchCapability.SHIFTED_POWERS) && products)
            append(candidates, deadline, SHIFTED_POWERS, () -> ShiftedPowerSearch.fit(fitX, fitY));
        if (enabled.contains(SearchCapability.ELEMENTARY_FUNCTIONS) && products)
            append(candidates, deadline, ELEMENTARY_FUNCTIONS, () -> PowerProductSearch.fitElementary(fitX, fitY));
        if (enabled.contains(SearchCapability.SPARSE_ADDITIVE))
            append(candidates, deadline, SPARSE_ADDITIVE, () -> SparseAdditiveSearch.fit(fitX, fitY, recordPair));
        if (enabled.contains(SearchCapability.SPARSE_RATIONAL) && language.allows(FormulaOperator.DIVIDE))
            append(candidates, deadline, SPARSE_RATIONAL, () -> SparseRationalSearch.fit(fitX, fitY, recordPair));
        if (enabled.contains(SEPARABLE_FUNCTIONS) && !deadline.stopRequested()) {
            var stage = options.separableConstraints()
                    ? SEPARABLE_FUNCTIONS + "+" + SEPARABLE_CONSTRAINTS : SEPARABLE_FUNCTIONS.name();
            candidates.addAll(generate(stage, () -> options.separableConstraints()
                    ? SeparableEquationSearch.fit(fitX, fitY, recordPair) : SeparableEquationSearch.fit(fitX, fitY)));
        }
        if (options.outputPowers()) append(candidates, deadline, OUTPUT_POWERS, () -> OutputPowerSearch.fit(fitX, fitY, recordPair));
        if (!deadline.stopRequested()) options.prior().flatMap(EquationSearchResult::best).ifPresent(previous ->
                candidates.addAll(generate("transferred_equation", () ->
                        TransferredEquation.fit(previous.model(), fitX, fitY))));
        if (!options.transferSources().isEmpty() && !deadline.stopRequested()) {
            candidates.addAll(generate("source_laws", () ->
                    SourceLawPortfolio.fit(options.transferSources(), fitX, fitY)));
        }
        if (!deadline.stopRequested()) options.archiveQuery().ifPresent(query ->
                candidates.addAll(generate("archive_query", () -> query.fit(fitX, fitY))));
        return candidates;
    }

    private static EquationModel fittingMean(double[] y) {
        double scale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        double mean = scale == 0 ? 0 : Arrays.stream(y).map(v -> v / scale).average().orElseThrow();
        double constant = mean * scale;
        return new EquationModel("mean", Double.toString(constant), 1, 1, ScientificFormula.literal(constant));
    }

    private static void append(List<EquationModel> candidates, EquationSearchDeadline deadline,
                               SearchCapability capability, Supplier<List<EquationModel>> generation) {
        if (!deadline.stopRequested()) candidates.addAll(generate(capability, generation));
    }

    private static int[] sampleRows(double[][] measurements, double[] targets, long[] seriesIds, int features) {
        int sampleSize = Math.min(MAX_SAMPLED_ROWS, targets.length);
        int[] sampled = new int[sampleSize];
        Random random = new Random(SAMPLE_SEED);
        for (int i = 0; i < targets.length; i++) {
            validateRow(measurements[i], targets[i], features, i);
            int slot = i < sampleSize ? i : random.nextInt(i + 1);
            if (slot < sampleSize) {
                sampled[slot] = i;
            }
        }
        if (seriesIds != null && sampleSize < targets.length) {
            preserveThreeSeries(sampled, seriesIds);
        }
        return sampled;
    }

    static void validateRow(double[] row, double target, int features, int index) {
        if (row == null || row.length != features || !Double.isFinite(target)) {
            throw new IllegalArgumentException("inconsistent or nonfinite observation at row " + index);
        }
        for (double value : row) {
            if (!Double.isFinite(value)) throw new IllegalArgumentException("nonfinite feature at row " + index);
        }
    }

    private static ForwardEquationSearch.Fit addForwardCandidates(double[][] fitX, double[] fitY,
            EquationSearchOptions options, List<EquationModel> candidates, EquationSearchDeadline deadline) {
        if (deadline.stopRequested()) return new ForwardEquationSearch.Fit(List.of(), List.of());
        var forward = options.forwardSearch().map(config -> SearchCosts.measure(FORWARD_SEARCH, () ->
                ForwardEquationSearch.fit(fitX, fitY, config.targetNmse(), config.maxTerms(), config.beamWidth())))
                .orElseGet(() -> new ForwardEquationSearch.Fit(List.of(), List.of()));
        int start = candidates.size();
        candidates.addAll(forward.path());
        for (var stage : forward.alternatives()) candidates.add(stage.model());
        SearchCosts.emitted(FORWARD_SEARCH.name(), candidates.subList(start, candidates.size()));
        if (options.outerFunctions() && !deadline.stopRequested()) {
            var config = options.forwardSearch().orElseGet(() -> new EquationSearchOptions.ForwardSearch(
                    ForwardEquationSearch.MAX_TERMS, ForwardEquationSearch.DEFAULT_TARGET_NMSE));
            candidates.addAll(generate(OUTER_FUNCTIONS, () -> OuterFunctionSearch.fit(fitX, fitY, config)));
        }
        return forward;
    }

    private static void addStep(List<EquationSearchResult.ForwardStep> stages, int terms, RankedEquation evidence) {
        if (evidence != null) stages.add(new EquationSearchResult.ForwardStep(terms, evidence));
    }

    // Include rare trajectories when a plain reservoir missed a complete validation group.
    private static void preserveThreeSeries(int[] sample, long[] seriesIds) {
        var counts = new HashMap<Long, Integer>();
        for (int row : sample) {
            counts.merge(seriesIds[row], 1, Integer::sum);
            if (counts.size() >= 3) return;
        }
        int slot = 0;
        for (int i = 0; i < seriesIds.length && counts.size() < 3; i++) {
            if (!counts.containsKey(seriesIds[i])) {
                while (counts.get(seriesIds[sample[slot]]) == 1) slot++;
                counts.merge(seriesIds[sample[slot]], -1, Integer::sum);
                sample[slot++] = i;
                counts.put(seriesIds[i], 1);
            }
        }
    }

}
