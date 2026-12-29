package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Single binding between public capabilities, prerequisite rules and the equation engine. */
final class SearchRegistry {
    private SearchRegistry() {}

    private static final Map<SearchCapability, EquationSearchOptions.Structure> STRUCTURES = bindings();

    private static Map<SearchCapability, EquationSearchOptions.Structure> bindings() {
        var result = new EnumMap<SearchCapability, EquationSearchOptions.Structure>(SearchCapability.class);
        for (var structure : EquationSearchOptions.Structure.values()) {
            result.put(SearchCapability.valueOf(structure.name()), structure);
        }
        return Map.copyOf(result);
    }

    /** Each invocation gets new local state, including deliberately single-use providers. */
    private static final Map<SearchCapability, Supplier<EquationCandidateProvider>> GENERATORS = Map.ofEntries(
            Map.entry(ADAPTIVE_BRANCHES, AdaptiveBranchCandidates::new),
            Map.entry(ADAPTIVE_INVERSE, AdaptiveInverseCandidates::new),
            Map.entry(ADDITIVE_KNOTS, AdditiveKnotCandidates::new),
            Map.entry(BIDIRECTIONAL_EQUATIONS, BidirectionalEquationCandidates::new),
            Map.entry(COUPLED_SUBTREES, CoupledSubtreeCandidates::new),
            Map.entry(DYNAMIC_SPARSE, DynamicSparseEquationCandidates::new),
            Map.entry(FREQUENCY_MODULATION, FrequencyModulationCandidates::new),
            Map.entry(INVERSE_COMPOSITION, InverseCompositionCandidates::new),
            Map.entry(INVERSE_TREE, InverseTreeCandidates::new),
            Map.entry(JOINT_BLOCKS, JointBlockCandidates::new),
            Map.entry(KNOT_INTERACTIONS, KnotInteractionCandidates::new),
            Map.entry(LOG_INTEGRAL, LogIntegralEquationCandidates::new),
            Map.entry(NESTED_DECOMPOSITION, NestedDecompositionCandidates::new),
            Map.entry(PHASE_BLOCKS, PhaseBlockCandidates::new),
            Map.entry(POLYNOMIAL_MODULATION, PolynomialModulationCandidates::new),
            Map.entry(PROJECTED_RESPONSES, ProjectedResponseCandidates::new),
            Map.entry(RECURSIVE_BRANCHES, RecursiveBranchCandidates::new),
            Map.entry(RECURSIVE_DENOMINATORS, RecursiveDenominatorCandidates::new),
            Map.entry(RECURSIVE_STRUCTURE, RecursiveStructureCandidates::new),
            Map.entry(SHIFTED_FACTORS, ShiftedFactorCandidates::new),
            Map.entry(STRUCTURE_RECONSTRUCTION, StructureReconstructionCandidates::new),
            Map.entry(VALIDATION_GUIDED, ValidationGuidedSearch::new));

    static List<EquationCandidateProvider> providers(Set<SearchCapability> active) {
        var result = new ArrayList<EquationCandidateProvider>();
        for (var c : SearchCapability.values()) {
            if (c.phase() == SearchPhase.PROVIDER && active.contains(c)) {
                result.add(SearchCosts.register(c, GENERATORS.get(c).get()));
            }
        }
        return List.copyOf(result);
    }

    static Set<SearchCapability> requires(SearchCapability capability) {
        return switch (capability) {
            case SEPARABLE_CONSTRAINTS -> Set.of(SEPARABLE_FUNCTIONS);
            case DYNAMIC_SIGNAL_DIAGNOSTICS -> Set.of(SIGNAL_DIAGNOSTICS);
            case TRANSIENT_FITTING -> Set.of(ROBUST_FITTING);
            case RECURSIVE_SEARCH -> Set.of(SEARCH_DIAGNOSTICS);
            default -> Set.of();
        };
    }

    static EnumMap<SearchCapability, ActivationMode> from(EquationSearchOptions options) {
        var modes = new EnumMap<>(SearchProfile.STANDARD.modes());
        // Explicit legacy options never inherit new profile defaults.
        modes.replaceAll((key, mode) -> key.phase() == SearchPhase.BASE ? ActivationMode.ENABLED : ActivationMode.DISABLED);
        for (var key : options.structures()) modes.put(SearchCapability.valueOf(key.name()), ActivationMode.ENABLED);
        if (options.outputPowers()) modes.put(OUTPUT_POWERS, ActivationMode.ENABLED);
        if (options.separableConstraints()) modes.put(SEPARABLE_CONSTRAINTS, ActivationMode.ENABLED);
        if (options.outerFunctions()) modes.put(OUTER_FUNCTIONS, ActivationMode.ENABLED);
        if (options.signalDiagnostics()) modes.put(SIGNAL_DIAGNOSTICS, ActivationMode.ENABLED);
        if (options.dynamicSignalDiagnostics()) modes.put(DYNAMIC_SIGNAL_DIAGNOSTICS, ActivationMode.ENABLED);
        if (options.forwardSearch().isPresent()) modes.put(FORWARD_SEARCH, ActivationMode.ENABLED);
        if (options.recursiveSearch().isPresent()) modes.put(RECURSIVE_SEARCH, ActivationMode.ENABLED);
        return modes;
    }

    static EquationSearchOptions options(Set<SearchCapability> active, EquationSearchOptions template,
                                         EquationCandidateWorkBudget work) {
        var structures = EnumSet.noneOf(EquationSearchOptions.Structure.class);
        for (var c : active) {
            var structure = STRUCTURES.get(c);
            if (structure != null) structures.add(structure);
        }
        var forward = active.contains(FORWARD_SEARCH) ? template.forwardSearch()
                .or(() -> EquationSearchOptions.standard().withForwardSearch().forwardSearch())
                : Optional.<EquationSearchOptions.ForwardSearch>empty();
        return new EquationSearchOptions(active.contains(OUTPUT_POWERS), active.contains(SEPARABLE_CONSTRAINTS),
                template.prior(), forward, active.contains(OUTER_FUNCTIONS), active.contains(SIGNAL_DIAGNOSTICS),
                active.contains(DYNAMIC_SIGNAL_DIAGNOSTICS), structures, template.transferSources(),
                template.targetRoundingRadius(), template.archiveQuery(),
                template.adaptiveSearch().filter(b -> active.contains(MULTI_COORDINATE_LAWS)),
                active.contains(RECURSIVE_SEARCH) ? Optional.of(work.fitting()) : Optional.empty());
    }

    /** Training observations only. No ranking, benchmark name, holdout or reference is available here. */
    private record Data(int rows, int columns, int varying, boolean constant, int turns, boolean grouped) {
        static Data inspect(double[][] x, double[] y, boolean grouped) {
            int varying = 0;
            for (int j = 0; j < x[0].length; j++) {
                for (int i = 1; i < x.length; i++) {
                    if (x[i][j] != x[0][j]) { varying++; break; }
                }
            }
            int turns = 0, last = 0;
            for (int i = 1; i < y.length; i++) {
                int sign = Double.compare(y[i], y[i - 1]);
                if (sign != 0) {
                    if (last == -sign) turns++;
                    last = sign;
                }
            }
            return new Data(x.length, x[0].length, varying, last == 0, turns, grouped);
        }

        String skipReason(SearchCapability c, ActivationMode mode, boolean replay,
                          boolean experiment, boolean positive, boolean terms) {
            if (mode == ActivationMode.DISABLED) return "disabled";
            if (replay && c.phase() != SearchPhase.REFINEMENT) return "refinement only";
            if (c == CONDITION_FREQUENCY_LAWS && grouped && !experiment) return "no grouped frequency design";
            String reason = skip(c, positive, terms);
            return reason == null && mode == ActivationMode.AUTO ? autoSkip(c) : reason;
        }

        String skip(SearchCapability c, boolean positive, boolean terms) {
            if (c == RECIPROCAL_LOGS && !positive) return "positive real reciprocals not guaranteed";
            if (c == HIGH_PRECISION && !terms) return "no exponential terms supplied";
            if (c == CONDITION_FREQUENCY_LAWS && !grouped) return "requires grouped measurements";
            if (c.phase() == SearchPhase.PROVIDER && grouped && GENERATORS.get(c).get().requiresSingleSeries())
                return "requires a single series";
            if ((c == JOINT_FREQUENCIES || c == DYNAMIC_SIGNAL_DIAGNOSTICS) && (rows < 48 || columns > 4))
                return "requires at least 48 fitting rows and at most four columns";
            if (c == FREQUENCY_MODULATION && rows < 48) return "requires at least 48 fitting rows";
            if (c == TRANSIENT_FITTING && (grouped || columns != 1)) return "requires one ungrouped axis";
            if (c.phase() == SearchPhase.REFINEMENT && rows < 10) return "requires ten fitting rows";
            if ((c.phase() == SearchPhase.REFINEMENT || c == RECURSIVE_SEARCH || c.phase() == SearchPhase.PROVIDER)
                    && columns > ScientificFormula.MAX_INPUTS) return "portable tree width exceeded";
            return null;
        }

        String autoSkip(SearchCapability c) {
            if (c.phase() == SearchPhase.REFINEMENT || c == SEARCH_DIAGNOSTICS) return null;
            if (constant || varying == 0) return "constant target or no varying column";
            if (c.phase() == SearchPhase.PROVIDER && rows < 24) return "too few rows for optional providers";
            return switch (c) {
                case COUPLED_TERMS, EXACT_MULTIVARIATE_POLYNOMIALS, MULTI_COORDINATE_LAWS, JOINT_COORDINATE_PAIRS,
                     PROJECTED_COORDINATE_LAWS, SHARED_SUBEXPRESSIONS, NESTED_ARGUMENTS, FACTORED_RESPONSES ->
                        varying < 2 ? "requires two varying coordinates" : null;
                case DYNAMIC_SIGNAL_DIAGNOSTICS, MODULATED_HARMONICS, JOINT_FREQUENCIES, FREQUENCY_MODULATION, PHASE_BLOCKS, POLYNOMIAL_MODULATION ->
                        rows < 16 || turns < 2 ? "insufficient samples or response reversals" : null;
                case TRANSIENT_FITTING, ROBUST_FITTING -> rows < 12 ? "too few rows for robust refits" : null;
                case RECURSIVE_SEARCH -> rows < 24 ? "too few rows for recursive search" : null;
                default -> null;
            };
        }
    }

    /** Replays never schedule providers. Avoid building decisions for unrelated fitting
     * stages and inspecting reserved rows for properties that cannot affect a replay. */
    static Set<SearchCapability> refinements(Map<SearchCapability, ActivationMode> modes,
                                               int rows, int columns, boolean positive, boolean terms) {
        var shape = new Data(rows, columns, 0, false, 0, false);
        var selected = EnumSet.noneOf(SearchCapability.class);
        for (var c : REFINEMENTS) {
            if (modes.get(c) != ActivationMode.DISABLED && shape.skip(c, positive, terms) == null)
                selected.add(c);
        }
        return selected;
    }

    private static final List<SearchCapability> REFINEMENTS = java.util.Arrays.stream(SearchCapability.values())
            .filter(c -> c.phase() == SearchPhase.REFINEMENT).toList();

    private static int availableProviderSlots(Set<SearchCapability> enabled,
            Map<SearchCapability, ActivationMode> modes, int supplied) {
        // Preserve the pipeline ceiling. Explicit registrations reserve slots before automatic providers.
        int free = EquationCandidatePipeline.MAX_PROVIDERS - supplied;
        for (var c : enabled) {
            if (c.phase() == SearchPhase.PROVIDER && modes.get(c) == ActivationMode.ENABLED) free--;
        }
        if (free < 0) throw new IllegalArgumentException("more than sixteen explicitly requested providers");
        return free;
    }

    static SearchPlan resolve(Map<SearchCapability, ActivationMode> modes, double[][] x, double[] y,
                              boolean grouped, boolean experiment, boolean positive, boolean terms, boolean replay, int supplied) {
        var data = Data.inspect(x, y, grouped);
        var enabled = EnumSet.noneOf(SearchCapability.class);
        var skipped = new EnumMap<SearchCapability, String>(SearchCapability.class);
        for (var c : SearchCapability.values()) {
            String why = data.skipReason(c, modes.get(c), replay, experiment, positive, terms);
            if (why == null) enabled.add(c);
            else skipped.put(c, why);
        }
        int free = availableProviderSlots(enabled, modes, supplied);
        var decisions = new ArrayList<SearchPlan.Decision>();
        for (var c : SearchCapability.values()) {
            if (enabled.contains(c) && c.phase() == SearchPhase.PROVIDER && modes.get(c) == ActivationMode.AUTO) {
                if (free > 0) free--;
                else {
                    enabled.remove(c);
                    skipped.put(c, "provider capacity reserved by higher-priority requests");
                }
            }
            if (enabled.contains(c) && !enabled.containsAll(requires(c))) {
                enabled.remove(c);
                skipped.put(c, "missing prerequisite " + requires(c));
            }
            var mode = modes.get(c);
            String reason = mode == ActivationMode.AUTO
                    ? "eligible on " + data.rows + " fitting rows, " + data.varying + " varying inputs, "
                        + data.turns + " response reversals" : "requested";
            decisions.add(new SearchPlan.Decision(c, mode, enabled.contains(c), skipped.getOrDefault(c, reason)));
        }
        return new SearchPlan(enabled, decisions);
    }
}
