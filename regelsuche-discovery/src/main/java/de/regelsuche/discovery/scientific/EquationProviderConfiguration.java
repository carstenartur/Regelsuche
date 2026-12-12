package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Portable opt-in provider settings. Base equation-search options are supplied separately and
 * unchanged. The versioned identity describes Regelsuche's bounded provider, not the complete
 * HybridSR portfolio. FAIR is the existing pipeline reservation policy, not a new scheduler.
 */
public record EquationProviderConfiguration(Provider provider, BidirectionalEquationCandidates.Limits limits,
                                           EquationCandidateWorkBudget budget) implements EquationProviderPlan {
    public enum Provider { NONE, BIDIRECTIONAL }
    private static final String VERSION = "equation-providers/v1";

    public EquationProviderConfiguration(Provider provider, BidirectionalEquationCandidates.Limits limits,
                                        EquationCandidateBudget budget) {
        this(provider, limits, EquationCandidateWorkBudget.from(budget));
    }

    public EquationProviderConfiguration {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(limits, "limits");
        Objects.requireNonNull(budget, "budget");
    }

    public static EquationProviderConfiguration none() { return named("none"); }
    public static EquationProviderConfiguration bidirectional() { return named("bidirectional"); }

    /** CLI names are explicit and case-sensitive; unsupported providers never fall back silently. */
    public static EquationProviderConfiguration named(String name) {
        Provider provider = switch (name) {
            case "none" -> Provider.NONE;
            case "bidirectional" -> Provider.BIDIRECTIONAL;
            default -> throw new IllegalArgumentException("Unsupported equation provider: " + name);
        };
        return new EquationProviderConfiguration(provider, BidirectionalEquationCandidates.Limits.standard(),
                EquationCandidateBudget.standard().withAllocation(EquationCandidateBudget.Allocation.FAIR));
    }

    public boolean enabled() { return provider != Provider.NONE; }
    public String name() { return provider == Provider.NONE ? "none" : "bidirectional"; }

    public List<EquationCandidateProvider> providers() {
        return enabled() ? List.of(new BidirectionalEquationCandidates(limits)) : List.of();
    }

    @Override public EquationProviderConfiguration withBudget(EquationCandidateWorkBudget allowance) {
        return new EquationProviderConfiguration(provider, limits, allowance);
    }

    /** Stable data-only identity; field order, integer spellings and version are part of the contract. */
    public String canonical() {
        var fields = new LinkedHashMap<String, String>();
        var fitting = budget.fitting();
        fields.put("provider", name());
        fields.put("rows", Integer.toString(limits.maxRows()));
        fields.put("forward", Integer.toString(limits.maxForward()));
        fields.put("backward", Integer.toString(limits.maxBackward()));
        fields.put("backwardDepth", Integer.toString(limits.backwardDepth()));
        fields.put("matches", Integer.toString(limits.maxMatches()));
        fields.put("proposals", Integer.toString(limits.maxProposals()));
        fields.put("localGeneration", Long.toString(limits.maxEvaluations()));
        fields.put("candidates", Integer.toString(fitting.maxCandidates()));
        fields.put("nodes", Integer.toString(fitting.maxNodes()));
        fields.put("depth", Integer.toString(fitting.maxDepth()));
        fields.put("parameters", Integer.toString(fitting.maxParameters()));
        fields.put("iterations", Integer.toString(fitting.maxIterations()));
        fields.put("fitting", Long.toString(fitting.maxEvaluations()));
        fields.put("population", Integer.toString(fitting.maxPopulation()));
        fields.put("generations", Integer.toString(fitting.maxGenerations()));
        fields.put("seed", Long.toString(fitting.seed()));
        fields.put("allocation", fitting.allocation().name());
        fields.put("generation", Long.toString(budget.maxGenerationEvaluations()));
        var result = new StringBuilder(VERSION);
        fields.forEach((key, value) -> result.append(';').append(key).append('=').append(value));
        return result.toString();
    }

    public static EquationProviderConfiguration parse(String canonical) {
        Objects.requireNonNull(canonical, "canonical");
        if (canonical.length() > 4096) throw new IllegalArgumentException("provider configuration too large");
        String[] parts = canonical.split(";", -1);
        if (parts.length != 20 || !parts[0].equals(VERSION)) {
            throw new IllegalArgumentException("unsupported provider configuration");
        }
        var fields = new LinkedHashMap<String, String>();
        for (int i = 1; i < parts.length; i++) {
            String[] entry = parts[i].split("=", -1);
            if (entry.length != 2 || fields.putIfAbsent(entry[0], entry[1]) != null) {
                throw new IllegalArgumentException("invalid provider configuration field");
            }
        }
        try {
            var provider = named(required(fields, "provider")).provider;
            var limits = new BidirectionalEquationCandidates.Limits(integer(fields, "rows"), integer(fields, "forward"),
                    integer(fields, "backward"), integer(fields, "backwardDepth"), integer(fields, "matches"),
                    integer(fields, "proposals"), number(fields, "localGeneration"));
            var budget = new EquationCandidateBudget(integer(fields, "candidates"), integer(fields, "nodes"),
                    integer(fields, "depth"), integer(fields, "parameters"), integer(fields, "iterations"),
                    number(fields, "fitting"), integer(fields, "population"), integer(fields, "generations"),
                    number(fields, "seed"), EquationCandidateBudget.Allocation.valueOf(required(fields, "allocation")));
            var result = new EquationProviderConfiguration(provider, limits, new EquationCandidateWorkBudget(budget, number(fields, "generation")));
            if (!result.canonical().equals(canonical)) throw new IllegalArgumentException("noncanonical provider configuration");
            return result;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("invalid provider configuration number", ex);
        }
    }

    private static String required(Map<String, String> fields, String key) {
        String value = fields.get(key);
        if (value == null) throw new IllegalArgumentException("missing provider configuration field: " + key);
        return value;
    }
    private static int integer(Map<String, String> fields, String key) { return Integer.parseInt(required(fields, key)); }
    private static long number(Map<String, String> fields, String key) { return Long.parseLong(required(fields, key)); }
}
