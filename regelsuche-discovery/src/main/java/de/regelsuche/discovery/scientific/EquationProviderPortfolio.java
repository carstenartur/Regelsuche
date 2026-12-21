package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.AdditiveKnotCandidates;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.DynamicSparseEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget;
import de.regelsuche.math.algorithms.scientific.KnotInteractionCandidates;
import de.regelsuche.math.algorithms.scientific.LogIntegralEquationCandidates;
import de.regelsuche.math.algorithms.scientific.PolynomialModulationCandidates;
import de.regelsuche.math.algorithms.scientific.ProjectedResponseCandidates;
import de.regelsuche.math.algorithms.scientific.CoupledSubtreeCandidates;
import de.regelsuche.math.algorithms.scientific.NestedDecompositionCandidates;
import de.regelsuche.math.algorithms.scientific.AdaptiveBranchCandidates;
import de.regelsuche.math.algorithms.scientific.JointBlockCandidates;
import de.regelsuche.math.algorithms.scientific.PhaseBlockCandidates;
import de.regelsuche.math.algorithms.scientific.AdaptiveInverseCandidates;
import de.regelsuche.math.algorithms.scientific.InverseTreeCandidates;
import de.regelsuche.math.algorithms.scientific.RecursiveDenominatorCandidates;
import de.regelsuche.math.algorithms.scientific.RecursiveBranchCandidates;
import de.regelsuche.math.algorithms.scientific.RecursiveStructureCandidates;
import de.regelsuche.math.algorithms.scientific.ShiftedFactorCandidates;
import de.regelsuche.math.algorithms.scientific.StructureReconstructionCandidates;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Explicit bounded providers in caller order, separate from the unchanged native search profile.
 * The common fitting allowance is shared. Each entry also declares its own preprocessing limits;
 * unlike local work units are never added to the instrumented generation-operation ledger.
 */
public record EquationProviderPortfolio(List<Entry> entries, EquationCandidateWorkBudget budget)
        implements EquationProviderPlan {
    private static final String VERSION = "equation-providers/v2";

    public sealed interface Entry permits Bidirectional, ProjectedResponse, PolynomialModulation, AdditiveKnots, LogIntegral, KnotInteractions, DynamicSparse, Reconstruction, RecursiveStructure, NestedDecomposition, NestedChains, GuardedDecomposition, CoupledSubtrees, RecursiveBranches, ShiftedFactors, AdaptiveBranches, JointBlock, PhaseBlock, AdaptiveInverse, InverseTree, RecursiveDenominator {
        String name();
        EquationCandidateProvider create();
    }

    /** Fixed versioned dictionary. The plan supplies the shared evaluation limits. */
    public record Reconstruction() implements Entry {
        @Override public String name() { return "structure-reconstruction"; }
        @Override public EquationCandidateProvider create() { return new StructureReconstructionCandidates(); }
    }

    public record RecursiveStructure() implements Entry {
        @Override public String name() { return "recursive-structure"; }
        @Override public EquationCandidateProvider create() { return new RecursiveStructureCandidates(); }
    }

    public record NestedDecomposition() implements Entry {
        @Override public String name() { return "nested-decomposition"; }
        @Override public EquationCandidateProvider create() { return new NestedDecompositionCandidates(); }
    }

    public record GuardedDecomposition() implements Entry {
        @Override public String name() { return "guarded-decomposition"; }
        @Override public EquationCandidateProvider create() { return NestedDecompositionCandidates.guarded(); }
    }

    public record JointBlock() implements Entry {
        @Override public String name() { return "joint-blocks"; }
        @Override public EquationCandidateProvider create() { return new JointBlockCandidates(); }
    }

    public record PhaseBlock() implements Entry {
        @Override public String name() { return "phase-blocks"; }
        @Override public EquationCandidateProvider create() { return new PhaseBlockCandidates(); }
    }

    public record AdaptiveInverse() implements Entry {
        @Override public String name() { return "adaptive-inverse"; }
        @Override public EquationCandidateProvider create() { return new AdaptiveInverseCandidates(); }
    }

    public record InverseTree() implements Entry {
        @Override public String name() { return "inverse-tree"; }
        @Override public EquationCandidateProvider create() { return new InverseTreeCandidates(); }
    }

    public record RecursiveDenominator() implements Entry {
        @Override public String name() { return "recursive-denominator"; }
        @Override public EquationCandidateProvider create() { return new RecursiveDenominatorCandidates(); }
    }

    public record AdaptiveBranches() implements Entry {
        @Override public String name() { return "adaptive-branches"; }
        @Override public EquationCandidateProvider create() { return new AdaptiveBranchCandidates(); }
    }

    public record ShiftedFactors() implements Entry {
        @Override public String name() { return "shifted-factors"; }
        @Override public EquationCandidateProvider create() { return new ShiftedFactorCandidates(); }
    }

    public record RecursiveBranches() implements Entry {
        @Override public String name() { return "recursive-branches"; }
        @Override public EquationCandidateProvider create() { return new RecursiveBranchCandidates(); }
    }

    public record CoupledSubtrees() implements Entry {
        @Override public String name() { return "coupled-subtrees"; }
        @Override public EquationCandidateProvider create() { return new CoupledSubtreeCandidates(); }
    }

    public record NestedChains() implements Entry {
        @Override public String name() { return "nested-chains"; }
        @Override public EquationCandidateProvider create() { return NestedDecompositionCandidates.chains(7); }
    }

    public record Bidirectional(BidirectionalEquationCandidates.Limits limits) implements Entry {
        public Bidirectional { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "bidirectional"; }
        @Override public EquationCandidateProvider create() { return new BidirectionalEquationCandidates(limits); }
    }
    public record ProjectedResponse(ProjectedResponseCandidates.Limits limits) implements Entry {
        public ProjectedResponse { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "projected-response"; }
        @Override public EquationCandidateProvider create() { return new ProjectedResponseCandidates(limits); }
    }
    public record PolynomialModulation(PolynomialModulationCandidates.Limits limits) implements Entry {
        public PolynomialModulation { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "polynomial-modulation"; }
        @Override public EquationCandidateProvider create() { return new PolynomialModulationCandidates(limits); }
    }
    public record AdditiveKnots(AdditiveKnotCandidates.Limits limits) implements Entry {
        public AdditiveKnots { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "additive-knots"; }
        @Override public EquationCandidateProvider create() { return new AdditiveKnotCandidates(limits); }
    }
    public record LogIntegral(LogIntegralEquationCandidates.Limits limits) implements Entry {
        public LogIntegral { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "log-integral"; }
        @Override public EquationCandidateProvider create() { return new LogIntegralEquationCandidates(limits); }
    }
    public record KnotInteractions(KnotInteractionCandidates.Limits limits) implements Entry {
        public KnotInteractions { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "knot-interactions"; }
        @Override public EquationCandidateProvider create() { return new KnotInteractionCandidates(limits); }
    }
    public record DynamicSparse(DynamicSparseEquationCandidates.Limits limits) implements Entry {
        public DynamicSparse { Objects.requireNonNull(limits, "limits"); }
        @Override public String name() { return "dynamic-sparse"; }
        @Override public EquationCandidateProvider create() { return new DynamicSparseEquationCandidates(limits); }
    }

    public EquationProviderPortfolio {
        entries = List.copyOf(entries);
        Objects.requireNonNull(budget, "budget");
        if (entries.isEmpty() || entries.size() > 15) throw new IllegalArgumentException("expected one to fifteen providers");
        var names = new HashSet<String>();
        for (var entry : entries) {
            if (!names.add(entry.name())) throw new IllegalArgumentException("duplicate equation provider: " + entry.name());
        }
    }

    /**
     * Broader, opt-in structural ceilings permit the existing modulation and integral proposals.
     * 150M common fit-node evaluations are one shared ceiling, not a per-provider allowance.
     * Local preprocessing remains separately bounded by each typed entry.
     */
    public static EquationCandidateWorkBudget standardBudget() {
        return new EquationCandidateBudget(768, 512, 24, 32, 24, 150_000_000, 64, 6, 4721,
                EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(20_000_000);
    }

    /** "portfolio" keeps its original five entries; explicit comma lists retain the supplied order. */
    public static EquationProviderPortfolio named(String names) {
        Objects.requireNonNull(names, "names");
        String selection = names.equals("portfolio")
                ? "bidirectional,projected-response,polynomial-modulation,additive-knots,log-integral" : names;
        if (selection.length() > 256) throw new IllegalArgumentException("provider selection too large");
        var entries = Arrays.stream(selection.split(",", -1))
                .map(EquationProviderPortfolio::standardEntry).toList();
        boolean seriesOnly = entries.stream().allMatch(e -> e instanceof Reconstruction
                || e instanceof RecursiveStructure || e instanceof NestedDecomposition || e instanceof NestedChains
                || e instanceof GuardedDecomposition || e instanceof CoupledSubtrees || e instanceof RecursiveBranches
                || e instanceof ShiftedFactors || e instanceof AdaptiveBranches || e instanceof JointBlock || e instanceof PhaseBlock || e instanceof AdaptiveInverse || e instanceof InverseTree || e instanceof RecursiveDenominator);
        return new EquationProviderPortfolio(entries, seriesOnly
                ? EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()) : standardBudget());
    }

    private static Entry standardEntry(String name) {
        return switch (name) {
            case "structure-reconstruction" -> new Reconstruction();
            case "recursive-structure" -> new RecursiveStructure();
            case "nested-decomposition" -> new NestedDecomposition();
            case "guarded-decomposition" -> new GuardedDecomposition();
            case "phase-blocks" -> new PhaseBlock();
            case "joint-blocks" -> new JointBlock();
            case "adaptive-inverse" -> new AdaptiveInverse();
            case "inverse-tree" -> new InverseTree();
            case "recursive-denominator" -> new RecursiveDenominator();
            case "adaptive-branches" -> new AdaptiveBranches();
            case "shifted-factors" -> new ShiftedFactors();
            case "recursive-branches" -> new RecursiveBranches();
            case "coupled-subtrees" -> new CoupledSubtrees();
            case "nested-chains" -> new NestedChains();
            case "bidirectional" -> new Bidirectional(BidirectionalEquationCandidates.Limits.standard());
            case "projected-response" -> new ProjectedResponse(ProjectedResponseCandidates.Limits.standard());
            case "polynomial-modulation" -> new PolynomialModulation(PolynomialModulationCandidates.Limits.standard());
            case "additive-knots" -> new AdditiveKnots(AdditiveKnotCandidates.Limits.standard());
            case "log-integral" -> new LogIntegral(LogIntegralEquationCandidates.Limits.standard());
            case "knot-interactions" -> new KnotInteractions(KnotInteractionCandidates.Limits.standard());
            case "dynamic-sparse" -> new DynamicSparse(DynamicSparseEquationCandidates.Limits.standard());
            default -> throw new IllegalArgumentException("Unsupported equation provider: " + name);
        };
    }

    @Override public boolean enabled() { return true; }
    @Override public String name() { return entries.stream().map(Entry::name).collect(Collectors.joining(",")); }
    @Override public List<EquationCandidateProvider> providers() { return entries.stream().map(Entry::create).toList(); }
    @Override public EquationProviderPortfolio withBudget(EquationCandidateWorkBudget allowance) {
        return new EquationProviderPortfolio(entries, allowance);
    }

    /** Exact field order, provider order, integer spellings and all limits belong to this identity. */
    @Override public String canonical() {
        var fields = new LinkedHashMap<String, String>();
        fields.put("count", Integer.toString(entries.size()));
        for (int i = 0; i < entries.size(); i++) {
            String prefix = "provider" + i;
            fields.put(prefix, entries.get(i).name());
            appendLimits(fields, prefix + ".", entries.get(i));
        }
        var fit = budget.fitting();
        append(fields, "", new String[]{"candidates", "nodes", "depth", "parameters", "iterations", "fitting",
                "population", "generations", "seed"}, fit.maxCandidates(), fit.maxNodes(), fit.maxDepth(),
                fit.maxParameters(), fit.maxIterations(), fit.maxEvaluations(), fit.maxPopulation(), fit.maxGenerations(), fit.seed());
        fields.put("allocation", fit.allocation().name());
        fields.put("generation", Long.toString(budget.maxGenerationEvaluations()));
        var result = new StringBuilder(VERSION);
        fields.forEach((key, value) -> result.append(';').append(key).append('=').append(value));
        return result.toString();
    }

    private static void appendLimits(Map<String, String> fields, String prefix, Entry entry) {
        switch (entry) {
            case GuardedDecomposition() -> { /* Fixed range probe. */ }
            case PhaseBlock() -> { /* Bounded phase and rational blocks. */ }
            case JointBlock() -> { /* Two affine blocks. */ }
            case AdaptiveInverse() -> { /* Adaptive inverse grammar. */ }
            case InverseTree() -> { /* Bounded inverse grammar. */ }
            case RecursiveDenominator() -> { /* Bounded denominator grammar. */ }
            case AdaptiveBranches() -> { /* Fitting-only branch arbitration. */ }
            case ShiftedFactors() -> { /* Noise-aware standard profile. */ }
            case RecursiveBranches() -> { /* Two recursive extensions. */ }
            case CoupledSubtrees() -> { /* Fixed dictionary and sample. */ }
            case NestedChains() -> { /* Depth seven in this version. */ }
            case NestedDecomposition() -> { /* Versioned standard limits. */ }
            case RecursiveStructure() -> { /* Fixed intermediate searches. */ }
            case Reconstruction() -> { /* No provider-local settings. */ }
            case Bidirectional(var l) -> append(fields, prefix,
                    new String[]{"rows", "forward", "backward", "backwardDepth", "matches", "proposals", "localGeneration"},
                    l.maxRows(), l.maxForward(), l.maxBackward(), l.backwardDepth(), l.maxMatches(), l.maxProposals(), l.maxEvaluations());
            case ProjectedResponse(var l) -> append(fields, prefix,
                    new String[]{"rows", "neighbors", "directions", "screened", "nodeEvaluations", "proposals"},
                    l.maxRows(), l.maxNeighbors(), l.maxDirections(), l.maxScreened(), l.maxNodeEvaluations(), l.maxProposals());
            case PolynomialModulation(var l) -> append(fields, prefix,
                    new String[]{"rows", "phaseDegree", "envelopeDegree", "modes", "windows", "frequencyGrid",
                            "refinements", "iterations", "proposals", "workUnits"}, l.maxRows(), l.maxPhaseDegree(),
                    l.maxEnvelopeDegree(), l.maxModes(), l.maxWindows(), l.maxFrequencyGrid(), l.maxRefinements(),
                    l.maxIterations(), l.maxProposals(), l.maxWorkUnits());
            case AdditiveKnots(var l) -> append(fields, prefix,
                    new String[]{"knotsPerColumn", "terms", "proposals", "preprocessingWork"},
                    l.knotsPerColumn(), l.maxTerms(), l.maxProposals(), l.maxPreprocessingWork());
            case LogIntegral(var l) -> append(fields, prefix,
                    new String[]{"rows", "structures", "proposals", "preprocessingWork", "primitiveWork", "nodeEvaluations", "linearAlgebraWork"},
                    l.maxRows(), l.maxStructures(), l.maxProposals(), l.maxPreprocessingWork(), l.maxPrimitiveWork(),
                    l.maxEvaluations(), l.maxLinearAlgebraWork());
            case KnotInteractions(var l) -> append(fields, prefix,
                    new String[]{"knotsPerColumn", "terms", "shortlist", "proposals", "preprocessingWork"},
                    l.knotsPerColumn(), l.maxTerms(), l.maxShortlist(), l.maxProposals(), l.maxPreprocessingWork());
            case DynamicSparse(var l) -> {
                append(fields, prefix,
                        new String[]{"rows", "columns", "terms", "rounds", "proposals", "nodeEvaluations", "linearWork"},
                        l.maxRows(), l.maxColumns(), l.maxTerms(), l.maxRounds(), l.maxProposals(), l.maxNodeEvaluations(), l.maxLinearWork());
                if (l.beamWidth() != 1 || l.maxShortlist() != 1) {
                    append(fields, prefix, new String[]{"beamWidth", "supportShortlist"}, l.beamWidth(), l.maxShortlist());
                }
            }
        }
    }

    private static void append(Map<String, String> fields, String prefix, String[] names, long... values) {
        for (int i = 0; i < names.length; i++) fields.put(prefix + names[i], Long.toString(values[i]));
    }

    public static EquationProviderPortfolio parse(String canonical) {
        Objects.requireNonNull(canonical, "canonical");
        if (canonical.length() > 16_384) throw new IllegalArgumentException("provider configuration too large");
        String[] parts = canonical.split(";", -1);
        if (parts.length < 2 || !parts[0].equals(VERSION)) throw new IllegalArgumentException("unsupported provider configuration");
        var fields = new LinkedHashMap<String, String>();
        for (int i = 1; i < parts.length; i++) {
            String[] entry = parts[i].split("=", -1);
            if (entry.length != 2 || fields.putIfAbsent(entry[0], entry[1]) != null) {
                throw new IllegalArgumentException("invalid provider configuration field");
            }
        }
        try {
            int count = integer(fields, "count");
            if (count < 1 || count > 15) throw new IllegalArgumentException("expected one to fifteen providers");
            var entries = new ArrayList<Entry>(count);
            for (int i = 0; i < count; i++) entries.add(readEntry(fields, "provider" + i));
            var fit = new EquationCandidateBudget(integer(fields, "candidates"), integer(fields, "nodes"), integer(fields, "depth"),
                    integer(fields, "parameters"), integer(fields, "iterations"), number(fields, "fitting"),
                    integer(fields, "population"), integer(fields, "generations"), number(fields, "seed"),
                    EquationCandidateBudget.Allocation.valueOf(required(fields, "allocation")));
            var result = new EquationProviderPortfolio(entries, fit.withGenerationEvaluations(number(fields, "generation")));
            if (!result.canonical().equals(canonical)) throw new IllegalArgumentException("noncanonical provider configuration");
            return result;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("invalid provider configuration number", ex);
        }
    }

    private static Entry readEntry(Map<String, String> fields, String key) {
        String p = key + ".";
        return switch (required(fields, key)) {
            case "structure-reconstruction" -> new Reconstruction();
            case "recursive-structure" -> new RecursiveStructure();
            case "nested-decomposition" -> new NestedDecomposition();
            case "guarded-decomposition" -> new GuardedDecomposition();
            case "phase-blocks" -> new PhaseBlock();
            case "joint-blocks" -> new JointBlock();
            case "adaptive-inverse" -> new AdaptiveInverse();
            case "inverse-tree" -> new InverseTree();
            case "recursive-denominator" -> new RecursiveDenominator();
            case "adaptive-branches" -> new AdaptiveBranches();
            case "shifted-factors" -> new ShiftedFactors();
            case "recursive-branches" -> new RecursiveBranches();
            case "coupled-subtrees" -> new CoupledSubtrees();
            case "nested-chains" -> new NestedChains();
            case "bidirectional" -> new Bidirectional(new BidirectionalEquationCandidates.Limits(integer(fields, p + "rows"),
                    integer(fields, p + "forward"), integer(fields, p + "backward"), integer(fields, p + "backwardDepth"),
                    integer(fields, p + "matches"), integer(fields, p + "proposals"), number(fields, p + "localGeneration")));
            case "projected-response" -> new ProjectedResponse(new ProjectedResponseCandidates.Limits(integer(fields, p + "rows"),
                    integer(fields, p + "neighbors"), integer(fields, p + "directions"), integer(fields, p + "screened"),
                    number(fields, p + "nodeEvaluations"), integer(fields, p + "proposals")));
            case "polynomial-modulation" -> new PolynomialModulation(new PolynomialModulationCandidates.Limits(integer(fields, p + "rows"),
                    integer(fields, p + "phaseDegree"), integer(fields, p + "envelopeDegree"), integer(fields, p + "modes"),
                    integer(fields, p + "windows"), integer(fields, p + "frequencyGrid"), integer(fields, p + "refinements"),
                    integer(fields, p + "iterations"), integer(fields, p + "proposals"), number(fields, p + "workUnits")));
            case "additive-knots" -> new AdditiveKnots(new AdditiveKnotCandidates.Limits(integer(fields, p + "knotsPerColumn"),
                    integer(fields, p + "terms"), integer(fields, p + "proposals"), number(fields, p + "preprocessingWork")));
            case "log-integral" -> new LogIntegral(new LogIntegralEquationCandidates.Limits(integer(fields, p + "rows"),
                    integer(fields, p + "structures"), integer(fields, p + "proposals"), number(fields, p + "preprocessingWork"),
                    integer(fields, p + "primitiveWork"), number(fields, p + "nodeEvaluations"), number(fields, p + "linearAlgebraWork")));
            case "knot-interactions" -> new KnotInteractions(new KnotInteractionCandidates.Limits(integer(fields, p + "knotsPerColumn"),
                    integer(fields, p + "terms"), integer(fields, p + "shortlist"), integer(fields, p + "proposals"),
                    number(fields, p + "preprocessingWork")));
            case "dynamic-sparse" -> new DynamicSparse(readDynamicSparse(fields, p));
            default -> throw new IllegalArgumentException("unsupported configured equation provider");
        };
    }

    private static DynamicSparseEquationCandidates.Limits readDynamicSparse(Map<String, String> fields, String p) {
        var limits = new DynamicSparseEquationCandidates.Limits(integer(fields, p + "rows"),
                integer(fields, p + "columns"), integer(fields, p + "terms"), integer(fields, p + "rounds"),
                integer(fields, p + "proposals"), number(fields, p + "nodeEvaluations"), number(fields, p + "linearWork"));
        if (fields.containsKey(p + "beamWidth") || fields.containsKey(p + "supportShortlist")) {
            return limits.withBeam(integer(fields, p + "beamWidth"), integer(fields, p + "supportShortlist"));
        }
        return limits;
    }

    private static String required(Map<String, String> fields, String key) {
        String value = fields.get(key);
        if (value == null) throw new IllegalArgumentException("missing provider configuration field: " + key);
        return value;
    }
    private static int integer(Map<String, String> fields, String key) { return Integer.parseInt(required(fields, key)); }
    private static long number(Map<String, String> fields, String key) { return Long.parseLong(required(fields, key)); }
}
