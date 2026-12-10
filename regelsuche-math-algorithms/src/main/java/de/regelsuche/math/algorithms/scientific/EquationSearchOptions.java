package de.regelsuche.math.algorithms.scientific;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Optional;
import java.util.Set;

/** Independent optional hypothesis sources for one scientific search. */
public record EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                    Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                    boolean outerFunctions, boolean signalDiagnostics, boolean dynamicSignalDiagnostics,
                                    Set<Structure> structures, List<EquationSearchResult> transferSources,
                                    OptionalDouble targetRoundingRadius, Optional<ScientificLawArchive.Query> archiveQuery,
                                    Optional<EquationSearchBudget> adaptiveSearch, Optional<EquationCandidateBudget> recursiveSearch) {
    private static final EquationSearchOptions STANDARD = new EquationSearchOptions(false, false, Optional.empty(), Optional.empty());

    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch) {
        this(outputPowers, separableConstraints, prior, forwardSearch, false);
    }

    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, false);
    }

    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions, boolean signalDiagnostics) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics, false);
    }

    /** Additional multivariable structures explored on the same fitting fold as the other candidates. */
    public enum Structure { COUPLED_TERMS, IMPLICIT_POWER_RELATIONS, FACTORED_RESPONSES, SIMPLE_EXPONENTS, JOINT_FREQUENCIES, CONDITION_FREQUENCY_LAWS, SIMPLE_CONSTANTS, NESTED_ARGUMENTS, RESIDUAL_REFINEMENT, MODULATED_HARMONICS, COMPOSED_COORDINATE_LAWS, JOINT_COORDINATE_PAIRS, EXACT_OBSERVED_POLYNOMIALS, EXACT_MULTIVARIATE_POLYNOMIALS, EXTRAPOLATION_SELECTION, RECOMBINED_RESPONSES, EXPANDED_COORDINATE_LAWS, PROJECTED_COORDINATE_LAWS, SHORT_DECIMAL_COEFFICIENTS, SYMBOLIC_COEFFICIENT_RECOVERY, TRANSLATED_RESPONSES, NESTED_COORDINATE_LAWS, INNER_COORDINATE_COEFFICIENTS, SHARED_SUBEXPRESSIONS, MULTI_COORDINATE_LAWS, SEARCH_DIAGNOSTICS, STABLE_FORMULA_CANDIDATES, ROBUST_FITTING, TRANSIENT_FITTING }

    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions, boolean signalDiagnostics, boolean dynamicSignalDiagnostics) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics,
                dynamicSignalDiagnostics, Set.of());
    }

    /** Preserves the original constructor for profiles without numerical intervals or a source portfolio. */
    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions, boolean signalDiagnostics, boolean dynamicSignalDiagnostics,
                                 Set<Structure> structures) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics,
                dynamicSignalDiagnostics, structures, List.of(), OptionalDouble.empty());
    }

    /** Preserves the constructor for existing profiles with an ordered source list. */
    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions, boolean signalDiagnostics, boolean dynamicSignalDiagnostics,
                                 Set<Structure> structures, List<EquationSearchResult> transferSources,
                                 OptionalDouble targetRoundingRadius) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics,
                dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, Optional.empty());
    }

    /** Preserves existing profiles without an adaptive extension budget. */
    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions, boolean signalDiagnostics, boolean dynamicSignalDiagnostics,
                                 Set<Structure> structures, List<EquationSearchResult> transferSources,
                                 OptionalDouble targetRoundingRadius, Optional<ScientificLawArchive.Query> archiveQuery) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics,
                dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, Optional.empty());
    }

    /** Preserves the constructor preceding optional recursive formula evolution. */
    public EquationSearchOptions(boolean outputPowers, boolean separableConstraints,
                                 Optional<EquationSearchResult> prior, Optional<ForwardSearch> forwardSearch,
                                 boolean outerFunctions, boolean signalDiagnostics, boolean dynamicSignalDiagnostics,
                                 Set<Structure> structures, List<EquationSearchResult> transferSources,
                                 OptionalDouble targetRoundingRadius, Optional<ScientificLawArchive.Query> archiveQuery,
                                 Optional<EquationSearchBudget> adaptiveSearch) {
        this(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics,
                dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery,
                adaptiveSearch, Optional.empty());
    }

    /** Evolves arbitrary bounded portable subtrees using fitting observations only. Diagnostics are included. */
    public EquationSearchOptions withRecursiveFormulaSearch(EquationCandidateBudget budget) {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions,
                signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius,
                archiveQuery, adaptiveSearch, Optional.of(Objects.requireNonNull(budget, "budget")));
    }

    public EquationSearchOptions withRecursiveFormulaSearch() {
        return withRecursiveFormulaSearch(EquationCandidateBudget.standard());
    }

    /** Records executed candidate stages without changing their decisions or ranking. */
    public EquationSearchOptions withSearchDiagnostics() {
        return withStructure(Structure.SEARCH_DIAGNOSTICS);
    }

    /** Adds bounded search for two coupled intermediate expressions. */
    public EquationSearchOptions withMultiCoordinateLaws() {
        return withStructure(Structure.MULTI_COORDINATE_LAWS);
    }

    /**
     * Preserves the ordinary portfolio and progressively searches coupled coordinates when
     * fitting observations leave no accurate, mutually agreeing candidate. Validation data
     * never trigger another generation round. The deadline is cooperative and the ordinary
     * portfolio completes even if it exceeds the allowance. Diagnostics are included.
     */
    public EquationSearchOptions withAdaptiveSearch(EquationSearchBudget budget) {
        var enabled = EnumSet.of(Structure.MULTI_COORDINATE_LAWS, Structure.SEARCH_DIAGNOSTICS);
        enabled.addAll(structures);
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions,
                signalDiagnostics, dynamicSignalDiagnostics, enabled, transferSources, targetRoundingRadius,
                archiveQuery, Optional.of(Objects.requireNonNull(budget, "budget")), recursiveSearch);
    }

    /** Adds mathematically equivalent, training-validated forms with safer intermediate values. */
    public EquationSearchOptions withStableFormulaCandidates() {
        return withStructure(Structure.STABLE_FORMULA_CANDIDATES);
    }

    /** Retrieves and aligns prior laws automatically on the fitting fold of a new experiment. */
    public EquationSearchOptions withTransferArchive(ScientificLawArchive.Query query) {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions,
                signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius,
                Optional.of(query), adaptiveSearch, recursiveSearch);
    }

    /** Compares the winners from up to sixteen independent source datasets in the same units and column order. */
    public EquationSearchOptions withTransferSources(List<EquationSearchResult> sources) {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions,
                signalDiagnostics, dynamicSignalDiagnostics, structures, sources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Tests small rational laws against measured targets with a known absolute rounding radius (in target units). */
    public EquationSearchOptions withRoundedRationalLaws(double radius) {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions,
                signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, OptionalDouble.of(radius), archiveQuery, adaptiveSearch, recursiveSearch);
    }

    public EquationSearchOptions {
        Objects.requireNonNull(archiveQuery, "archiveQuery");
        Objects.requireNonNull(adaptiveSearch, "adaptiveSearch");
        Objects.requireNonNull(recursiveSearch, "recursiveSearch");
        if (recursiveSearch.isPresent()) {
            var enabled = EnumSet.of(Structure.SEARCH_DIAGNOSTICS);
            enabled.addAll(structures);
            structures = enabled;
        }
        if (adaptiveSearch.isPresent()) {
            var enabled = EnumSet.of(Structure.MULTI_COORDINATE_LAWS, Structure.SEARCH_DIAGNOSTICS);
            enabled.addAll(structures);
            structures = enabled;
        }
        if (structures.contains(Structure.TRANSIENT_FITTING) && !structures.contains(Structure.ROBUST_FITTING)) {
            var enabled = EnumSet.copyOf(structures);
            enabled.add(Structure.ROBUST_FITTING);
            structures = enabled;
        }
        structures = Set.copyOf(structures);
        if (transferSources.size() > 16) throw new IllegalArgumentException("at most sixteen transfer sources");
        transferSources = List.copyOf(transferSources);
        if (targetRoundingRadius.isPresent()) {
            double radius = targetRoundingRadius.getAsDouble();
            if (!Double.isFinite(radius) || radius < 0) throw new IllegalArgumentException("invalid target rounding radius");
        }
        Objects.requireNonNull(prior, "prior");
        Objects.requireNonNull(forwardSearch, "forwardSearch");
        signalDiagnostics = signalDiagnostics || dynamicSignalDiagnostics;
    }

    public static EquationSearchOptions standard() {
        return STANDARD;
    }

    /** Broad numerical portfolio with competing forward paths, signal diagnostics and structural candidates. */
    public static EquationSearchOptions broadSearch() {
        return standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions()
                .withDynamicSignalDiagnostics().withCoupledTerms().withImplicitPowerRelations()
                .withFactoredResponses().withSimpleExponentHypotheses().withSimpleConstants().withJointFrequencies()
                .withConditionFrequencyLaws().withNestedArguments().withResidualRefinement().withModulatedHarmonics();
    }

    /** Fits sparse linear combinations of powers and products of a coordinate with a nonlinear factor. */
    public EquationSearchOptions withCoupledTerms() {
        return withStructure(Structure.COUPLED_TERMS);
    }

    /** Tests sparse squared-response laws, sums of two power products and their reciprocals. */
    public EquationSearchOptions withImplicitPowerRelations() {
        return withStructure(Structure.IMPLICIT_POWER_RELATIONS);
    }

    /** Tests whether a measured coordinate multiplies a response with an unknown rate or frequency. */
    public EquationSearchOptions withFactoredResponses() {
        return withStructure(Structure.FACTORED_RESPONSES);
    }

    /** Also tests simple rational exponents close to free estimates on rounded measurements. */
    public EquationSearchOptions withSimpleExponentHypotheses() {
        return withStructure(Structure.SIMPLE_EXPONENTS);
    }

    /** Compares a discrete parameter variant of the relative winner with its freely fitted model. */
    public EquationSearchOptions withSimpleConstants() {
        return withStructure(Structure.SIMPLE_CONSTANTS);
    }

    /** Searches groups of independent oscillations together, including two modes under one spectral peak. */
    public EquationSearchOptions withJointFrequencies() {
        return withStructure(Structure.JOINT_FREQUENCIES);
    }

    /**
     * With series IDs, searches for a shared oscillation whose frequency depends on the
     * coordinates held constant within each experiment. Repeats at identical settings are
     * validated together when one varying coordinate and enough conditions can be identified.
     */
    public EquationSearchOptions withConditionFrequencyLaws() {
        return withStructure(Structure.CONDITION_FREQUENCY_LAWS);
    }

    /** Builds arithmetic coordinates from multiple input columns and tests nonlinear responses to them. */
    public EquationSearchOptions withNestedArguments() {
        return withStructure(Structure.NESTED_ARGUMENTS);
    }

    /** Screens bounded compositions of measured coordinates and fits a shared outer response law. */
    public EquationSearchOptions withComposedCoordinateLaws() {
        return withStructure(Structure.COMPOSED_COORDINATE_LAWS);
    }

    /** Keeps the greedy portfolio and adds bounded joint pairs, reused coordinates and rational refits. */
    public EquationSearchOptions withJointCoordinatePairs() {
        return withComposedCoordinateLaws().withStructure(Structure.JOINT_COORDINATE_PAIRS);
    }

    /** Recombines two nonlinear input responses and jointly estimates their rates and linear coefficients. */
    public EquationSearchOptions withRecombinedResponses() {
        return withStructure(Structure.RECOMBINED_RESPONSES);
    }

    /** Adds a separate search over nested coordinates, transformed factors and inverse response links. */
    public EquationSearchOptions withExpandedCoordinateLaws() {
        return withStructure(Structure.EXPANDED_COORDINATE_LAWS);
    }

    /** Adds sparse sums and quotients by projecting out a common elementary basis on the fitting fold. */
    public EquationSearchOptions withProjectedCoordinateLaws() {
        return withStructure(Structure.PROJECTED_COORDINATE_LAWS);
    }

    /** Tests nearby short decimal literals and preserves the original fitted candidate. */
    public EquationSearchOptions withShortDecimalCoefficients() {
        return withStructure(Structure.SHORT_DECIMAL_COEFFICIENTS);
    }

    /** Tests nearby short rational coefficients after all generators, retaining every original model. */
    public EquationSearchOptions withSymbolicCoefficientRecovery() {
        return withStructure(Structure.SYMBOLIC_COEFFICIENT_RECOVERY);
    }

    /** Learns an output origin around a nonlinear response to an affine combination of all inputs. */
    public EquationSearchOptions withTranslatedResponses() {
        return withStructure(Structure.TRANSLATED_RESPONSES);
    }

    /** Matches two nested coordinate expressions by their residual directions. */
    public EquationSearchOptions withNestedCoordinateLaws() {
        return withStructure(Structure.NESTED_COORDINATE_LAWS);
    }

    /** Estimates coefficients inside composite arguments using only the fitting fold. */
    public EquationSearchOptions withInnerCoordinateCoefficients() {
        return withStructure(Structure.INNER_COORDINATE_COEFFICIENTS);
    }

    /** Searches for formulas that reuse a common subexpression across several terms. */
    public EquationSearchOptions withSharedSubexpressions() {
        return withStructure(Structure.SHARED_SUBEXPRESSIONS);
    }

    /**
     * Adds robust polynomial, linear and interaction fits on up to eight varying columns.
     * With signal diagnostics, also refits trends and amplitudes at detected frequencies.
     * Both validation folds keep their original, unweighted scoring.
     */
    public EquationSearchOptions withRobustFitting() {
        return withStructure(Structure.ROBUST_FITTING);
    }

    /**
     * Includes robust fitting and tests localized deviations from polynomial trends on
     * an ungrouped single time axis. The original fits remain available for validation.
     */
    public EquationSearchOptions withTransientFitting() {
        return withStructure(Structure.TRANSIENT_FITTING);
    }

    /** Interpolates bounded univariate polynomials from exact observations and checks both existing holdouts. */
    public EquationSearchOptions withExactObservedPolynomials() {
        return withStructure(Structure.EXACT_OBSERVED_POLYNOMIALS);
    }

    /** Tests affine and bivariate quadratic laws using bounded exact reconstruction and both validation folds. */
    public EquationSearchOptions withExactMultivariatePolynomials() {
        return withStructure(Structure.EXACT_MULTIVARIATE_POLYNOMIALS);
    }

    /** Also selects a prediction that survives a bounded stress test outside the observed input box. */
    public EquationSearchOptions withExtrapolationSelection() {
        return withStructure(Structure.EXTRAPOLATION_SELECTION);
    }

    /** Jointly fits a varying background and quadrature amplitudes on arithmetic phase coordinates. */
    public EquationSearchOptions withModulatedHarmonics() {
        return withStructure(Structure.MODULATED_HARMONICS);
    }

    /** Fits up to two correction terms to residuals of competing fit-fold predictions. */
    public EquationSearchOptions withResidualRefinement() {
        return withStructure(Structure.RESIDUAL_REFINEMENT);
    }

    private EquationSearchOptions withStructure(Structure structure) {
        var enabled = EnumSet.of(structure);
        enabled.addAll(structures);
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions,
                signalDiagnostics, dynamicSignalDiagnostics, enabled, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Includes signed square roots and squares of fitted additive functions. */
    public EquationSearchOptions withOutputPowers() {
        return new EquationSearchOptions(true, separableConstraints, prior, forwardSearch, outerFunctions, signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Fits an exponent, logarithm or reciprocal around a sum discovered on the fit rows. */
    public EquationSearchOptions withOuterFunctions() {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, true, signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Adds finite-range growth and spectral hypotheses with interpretable coordinate and parameter estimates. */
    public EquationSearchOptions withSignalDiagnostics() {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, true, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Also tests exponential damping and linear frequency drift of an oscillation on the observed coordinate. */
    public EquationSearchOptions withDynamicSignalDiagnostics() {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior, forwardSearch, outerFunctions, true, true, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Tests nested hypotheses with an absent intercept or signed unit slopes inside separable formulas. */
    public EquationSearchOptions withSeparableConstraints() {
        return new EquationSearchOptions(outputPowers, true, prior, forwardSearch, outerFunctions, signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /**
     * Transfers the winner from independent source measurements with the same ordered inputs and units.
     * The new fit can adjust output scale and offset. Training and validation of other candidates use
     * only the target dataset. An empty source ranking adds no candidate.
     */
    public EquationSearchOptions withPrior(EquationSearchResult source) {
        return new EquationSearchOptions(outputPowers, separableConstraints, Optional.of(source), forwardSearch, outerFunctions, signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }

    /** Fit-fold NMSE is residual sum of squares divided by the centered sum of squares of the target. */
    public record ForwardSearch(int maxTerms, double targetNmse, int beamWidth) {
        public ForwardSearch(int maxTerms, double targetNmse) {
            this(maxTerms, targetNmse, 1);
        }

        public ForwardSearch {
            if (beamWidth < 1 || beamWidth > 4) throw new IllegalArgumentException("beamWidth must be 1 to 4");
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
        return withForwardSearch(maxTerms, targetNmse, 1);
    }

    /** Widths two to four additionally retain competing term sets at each depth using fit rows only. */
    public EquationSearchOptions withForwardSearch(int maxTerms, double targetNmse, int beamWidth) {
        return new EquationSearchOptions(outputPowers, separableConstraints, prior,
                Optional.of(new ForwardSearch(maxTerms, targetNmse, beamWidth)), outerFunctions, signalDiagnostics, dynamicSignalDiagnostics, structures, transferSources, targetRoundingRadius, archiveQuery, adaptiveSearch, recursiveSearch);
    }
}
