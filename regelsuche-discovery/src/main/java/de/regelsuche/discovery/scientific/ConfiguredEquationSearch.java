package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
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
        private final EquationSearchConfiguration configuration;
        private final EquationSearchDeadline deadline;
        private final List<EquationSearchEvidence> history = new ArrayList<>();
        private EquationCandidateWorkBudget remaining;

        public Session(EquationSearchConfiguration configuration) {
            this(configuration, EquationSearchDeadline.unlimited());
        }

        /** Shares a runtime allowance across this session's sequential searches. */
        public Session(EquationSearchConfiguration configuration, EquationSearchDeadline deadline) {
            this.deadline = Objects.requireNonNull(deadline, "deadline");
            this.configuration = Objects.requireNonNull(configuration, "configuration");
            remaining = configuration.providers().budget();
        }

        public List<EquationSearchEvidence> history() { return List.copyOf(history); }
        public EquationCandidateWorkBudget remaining() { return remaining; }

        /** Requests cooperative cancellation; this method may be called by another thread. */
        public void cancel() { deadline.cancel(); }

        public EquationSearchRun discover(double[][] inputs, double[] targets) {
            return discover(inputs, targets, null);
        }

        public EquationSearchRun discover(double[][] inputs, double[] targets, long[] seriesIds) {
            var providers = configuration.providers();
            var options = configuration.options();
            var assignment = providers.enabled() ? remaining
                    : EquationCandidateWorkBudget.from(options.recursiveSearch().orElse(remaining.fitting()));
            var search = seriesIds == null
                    ? ScientificEquationSearch.discoverWithEvidence(inputs, targets, options, providers.providers(), assignment, deadline)
                    : ScientificEquationSearch.discoverWithEvidence(inputs, targets, seriesIds, options, providers.providers(), assignment, deadline);
            if (providers.enabled()) search.evidence().optionalWork().ifPresent(this::charge);
            var evidence = providers.enabled() ? search.evidence().withConfiguration(providers.canonical()) : search.evidence();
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
