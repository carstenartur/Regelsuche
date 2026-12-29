package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchPhase.*;

/** Stable names for selectable families. The validated mean is always available as a fallback. */
public enum SearchCapability {
    UNIVARIATE(BASE, "Fit single-column templates and low-degree polynomials"),
    POWER_PRODUCTS(BASE, "Fit products of powers"),
    SHIFTED_POWERS(BASE, "Fit shifted powers"),
    ELEMENTARY_FUNCTIONS(BASE, "Fit elementary coordinate functions"),
    SPARSE_ADDITIVE(BASE, "Fit sparse sums"),
    SPARSE_RATIONAL(BASE, "Fit sparse quotients"),
    SEPARABLE_FUNCTIONS(BASE, "Fit separable expressions"),

    OUTPUT_POWERS(GENERATION, "Fit signed powers of the response"),
    SEPARABLE_CONSTRAINTS(GENERATION, "Include constrained separable alternatives"),
    OUTER_FUNCTIONS(GENERATION, "Compose an outer function with a learned sum"),
    FORWARD_SEARCH(GENERATION, "Add terms by forward selection"),
    SIGNAL_DIAGNOSTICS(GENERATION, "Inspect growth and residual spectra"),
    DYNAMIC_SIGNAL_DIAGNOSTICS(GENERATION, "Include nonstationary spectral hypotheses"),
    RECURSIVE_SEARCH(GENERATION, "Evolve portable formula trees within the fitting budget"),
    COUPLED_TERMS(GENERATION, "Combine powers and nonlinear factors"),
    IMPLICIT_POWER_RELATIONS(GENERATION, "Fit implicit and two-term power laws"),
    FACTORED_RESPONSES(GENERATION, "Factor an observed coordinate out of a response"),
    SIMPLE_EXPONENTS(GENERATION, "Test nearby rational exponents"),
    JOINT_FREQUENCIES(GENERATION, "Fit several independent oscillations jointly"),
    CONDITION_FREQUENCY_LAWS(GENERATION, "Fit frequency as a function of grouped conditions"),
    SIMPLE_CONSTANTS(SELECTION, "Validate discrete constants against free parameters"),
    NESTED_ARGUMENTS(GENERATION, "Fit nonlinear responses to arithmetic coordinates"),
    RESIDUAL_REFINEMENT(FITTING, "Fit additional terms to fitting residuals"),
    MODULATED_HARMONICS(GENERATION, "Fit modulated harmonic components"),
    COMPOSED_COORDINATE_LAWS(GENERATION, "Screen compositions of coordinates"),
    JOINT_COORDINATE_PAIRS(GENERATION, "Fit paired coordinates jointly"),
    EXACT_OBSERVED_POLYNOMIALS(GENERATION, "Check observed univariate polynomials"),
    EXACT_MULTIVARIATE_POLYNOMIALS(GENERATION, "Check multivariate polynomials"),
    EXTRAPOLATION_SELECTION(SELECTION, "Compare predictions near the boundary"),
    RECOMBINED_RESPONSES(GENERATION, "Recombine learned responses"),
    EXPANDED_COORDINATE_LAWS(GENERATION, "Expand the coordinate dictionary"),
    PROJECTED_COORDINATE_LAWS(GENERATION, "Search projected coordinates"),
    SHORT_DECIMAL_COEFFICIENTS(SELECTION, "Validate shorter decimal coefficients"),
    SYMBOLIC_COEFFICIENT_RECOVERY(SELECTION, "Recover exact coefficient forms from fitted laws"),
    TRANSLATED_RESPONSES(GENERATION, "Fit translated responses"),
    NESTED_COORDINATE_LAWS(GENERATION, "Fit nested coordinate laws"),
    INNER_COORDINATE_COEFFICIENTS(GENERATION, "Fit coefficients of inner coordinates"),
    SHARED_SUBEXPRESSIONS(GENERATION, "Search for repeated coordinates"),
    MULTI_COORDINATE_LAWS(GENERATION, "Search coupled coordinates within an adaptive allowance"),
    SEARCH_DIAGNOSTICS(DIAGNOSTICS, "Record candidate and validation costs"),
    STABLE_FORMULA_CANDIDATES(FITTING, "Test numerically stable alternatives"),
    ROBUST_FITTING(FITTING, "Fit robust variants of existing candidates"),
    TRANSIENT_FITTING(FITTING, "Include transient variants in robust fitting"),

    ADAPTIVE_BRANCHES(PROVIDER, "Explore adaptive branches"),
    ADAPTIVE_INVERSE(PROVIDER, "Explore adaptive inverse transforms"),
    ADDITIVE_KNOTS(PROVIDER, "Fit additive breakpoints"),
    BIDIRECTIONAL_EQUATIONS(PROVIDER, "Search equations in both directions"),
    COUPLED_SUBTREES(PROVIDER, "Fit coupled subtrees"),
    DYNAMIC_SPARSE(PROVIDER, "Grow sparse sums and log-space products"),
    FREQUENCY_MODULATION(PROVIDER, "Recover frequency modulation"),
    INVERSE_COMPOSITION(PROVIDER, "Invert composed transformations"),
    INVERSE_TREE(PROVIDER, "Search inverse expression trees"),
    JOINT_BLOCKS(PROVIDER, "Search reusable joint blocks"),
    KNOT_INTERACTIONS(PROVIDER, "Combine breakpoint interactions"),
    LOG_INTEGRAL(PROVIDER, "Inspect integral relations in log space"),
    NESTED_DECOMPOSITION(PROVIDER, "Decompose nested expressions"),
    PHASE_BLOCKS(PROVIDER, "Recover reusable phase terms"),
    POLYNOMIAL_MODULATION(PROVIDER, "Fit polynomial modulation"),
    PROJECTED_RESPONSES(PROVIDER, "Project response candidates"),
    RECURSIVE_BRANCHES(PROVIDER, "Search recursive branches"),
    RECURSIVE_DENOMINATORS(PROVIDER, "Search multiple dependent denominators"),
    RECURSIVE_STRUCTURE(PROVIDER, "Combine recursive structures"),
    SHIFTED_FACTORS(PROVIDER, "Recover shifted factors"),
    STRUCTURE_RECONSTRUCTION(PROVIDER, "Reconstruct formula structure"),
    VALIDATION_GUIDED(PROVIDER, "Rank alternatives on a subfold of fitting observations"),

    SYMBOLIC_CONSTANTS(REFINEMENT, "Recover short constants and validate exact rewrites"),
    COMMON_FACTORS(REFINEMENT, "Inspect common factors below roots"),
    INTEGER_RELATIONS(REFINEMENT, "Inspect small integer relations between constants"),
    JOINT_SCALE(REFINEMENT, "Recover shared quadratic and cubic scales"),
    RECIPROCAL_LOGS(REFINEMENT, "Remove reciprocal logarithm arguments on a declared positive real domain"),
    MISSING_VARIABLES(REFINEMENT, "Inspect residual dependence on omitted inputs"),
    RATIONAL_REFINEMENT(REFINEMENT, "Recover exact observed polynomials and compact rational coefficients"),
    REAL_NORMALIZATION(REFINEMENT, "Normalize real roots and odd logarithm powers on the common finite domain"),
    INVERSE_RESIDUALS(REFINEMENT, "Recover a missing input by inverting a resolved additive residual"),
    COMPOSITE_CONSTANTS(REFINEMENT, "Test compact combinations of real constants against both splits"),
    HIGH_PRECISION(REFINEMENT, "Diagnose supplied exponential terms at higher precision");

    private final SearchPhase phase;
    private final String description;

    SearchCapability(SearchPhase phase, String description) {
        this.phase = phase;
        this.description = description;
    }

    public SearchPhase phase() { return phase; }
    public String description() { return description; }
}
