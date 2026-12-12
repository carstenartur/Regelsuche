package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchRun;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Discovery composition for a single search or a sequence of active-experiment refits. */
public final class ConfiguredEquationSearch {
    private ConfiguredEquationSearch() {}

    /** Invocation-local cooperative ledger; retains immutable evidence, never measurement arrays. */
    public static final class Session {
        private final EquationProviderPlan configuration;
        private final List<EquationSearchEvidence> history = new ArrayList<>();
        private EquationCandidateWorkBudget remaining;

        public Session(EquationProviderConfiguration configuration) {
            this((EquationProviderPlan) configuration);
        }

        public Session(EquationProviderPlan configuration) {
            this.configuration = Objects.requireNonNull(configuration, "configuration");
            remaining = configuration.budget();
        }

        public List<EquationSearchEvidence> history() { return List.copyOf(history); }
        public EquationCandidateWorkBudget remaining() { return remaining; }

        public EquationSearchRun discover(double[][] inputs, double[] targets, EquationSearchOptions options) {
            return discover(inputs, targets, null, options);
        }

        public EquationSearchRun discover(double[][] inputs, double[] targets, long[] seriesIds,
                                          EquationSearchOptions options) {
            var assignment = configuration.enabled() ? remaining
                    : EquationCandidateWorkBudget.from(options.recursiveSearch().orElse(remaining.fitting()));
            var search = seriesIds == null
                    ? ScientificEquationSearch.discoverWithEvidence(inputs, targets, options, configuration.providers(), assignment)
                    : ScientificEquationSearch.discoverWithEvidence(inputs, targets, seriesIds, options, configuration.providers(), assignment);
            if (configuration.enabled()) search.evidence().optionalWork().ifPresent(this::charge);
            var evidence = configuration.enabled() ? search.evidence().withConfiguration(configuration.canonical()) : search.evidence();
            history.add(evidence);
            return new EquationSearchRun(search.result(), evidence);
        }

        private void charge(EquationSearchEvidence.Work work) {
            var fitting = remaining.fitting();
            remaining = new EquationCandidateWorkBudget(new EquationCandidateBudget(
                    fitting.maxCandidates() - work.candidates(), fitting.maxNodes(), fitting.maxDepth(),
                    fitting.maxParameters(), fitting.maxIterations(), fitting.maxEvaluations() - work.fittingEvaluations(),
                    fitting.maxPopulation(), fitting.maxGenerations(), fitting.seed(), fitting.allocation()),
                    remaining.maxGenerationEvaluations() - work.generationEvaluations());
        }
    }
}
