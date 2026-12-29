package de.regelsuche.math.algorithms.scientific;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import de.regelsuche.math.algorithms.scientific.RecoveryAlternatives.TinyTerm;
import de.regelsuche.math.algorithms.scientific.RecoveryDiagnostics.Resolution;

/**
 * Opt-in postprocessing of a fitted formula. Each family works on the same original
 * tree. Only training data participate in validation. No external reference or
 * task-specific information is available to selection.
 */
public final class FormulaRefinement {
    private FormulaRefinement() {}

    /**
     * A distinct, validated alternative. The two errors are maximum absolute
     * deviations divided by the per-row tolerance on fit and confirmation rows.
     * Details describe rewrites and are never parsed to choose a candidate.
     */
    public record Candidate(ScientificFormula formula, SearchCapability reason, List<String> details,
                            double fit, double check) {
        public Candidate {
            Objects.requireNonNull(formula);
            Objects.requireNonNull(reason);
            details = List.copyOf(details);
        }
    }

    /**
     * Immutable snapshot. The archive excludes the original and includes a selected
     * replacement, if any. A validated choice committed before a later timeout survives.
     * Cancellation and a timeout before the first completed choice retain the original.
     */
    public static final class Result {
        private final ScientificFormula original;
        private final List<Candidate> archive;
        private final List<Resolution> diagnostics;
        private final boolean expired;
        private final Optional<Candidate> selection;
        private final List<SearchCosts.Entry> costs;
        private final Map<SearchCapability, String> skipped;

        Result(ScientificFormula original, List<Candidate> archive,
               List<Resolution> diagnostics, boolean expired) {
            this(original, archive, diagnostics, expired, List.of(), Map.of(),
                    expired ? Optional.empty() : choose(archive));
        }

        private Result(ScientificFormula original, List<Candidate> archive, List<Resolution> diagnostics,
                       boolean expired, List<SearchCosts.Entry> costs, Map<SearchCapability, String> skipped,
                       Optional<Candidate> committed) {
            this.costs = List.copyOf(costs);
            this.skipped = Map.copyOf(skipped);
            this.original = original;
            this.archive = List.copyOf(archive);
            this.diagnostics = List.copyOf(diagnostics);
            this.expired = expired;
            this.selection = committed;
        }

        static Result completed(ScientificFormula original, List<Candidate> archive,
                                List<Resolution> diagnostics, EquationSearchDeadline deadline) {
            boolean expired = deadline.stopRequested();
            var committed = deadline.termination() == EquationSearchDiagnostics.Termination.CANCELLED
                    ? Optional.<Candidate>empty() : choose(archive);
            return new Result(original, archive, diagnostics, expired, List.of(), Map.of(), committed);
        }

        /** Real-domain identities and empirical hypotheses are deliberately separate. */
        public List<FormulaFamily> families() {
            return FormulaFamily.group(original, archive, selected());
        }

        Result measured(List<SearchCosts.Entry> entries) {
            return new Result(original, archive, diagnostics, expired, entries, skipped, selection);
        }

        Result routed(Map<SearchCapability, String> reasons) {
            return reasons.isEmpty() ? this : new Result(original, archive, diagnostics, expired, costs, reasons, selection);
        }

        /** For a live discovery use ScientificSearch.Result.costs() for the entire call. */
        public List<SearchCosts.Entry> costs() { return costs; }
        /** AUTO stages pruned after inspecting this expression. */
        public Map<SearchCapability, String> skipped() { return skipped; }

        public ScientificFormula original() { return original; }
        public List<Candidate> archive() { return archive; }
        public List<Resolution> diagnostics() { return diagnostics; }
        public boolean expired() { return expired; }
        public Optional<Candidate> selection() { return selection; }
        public ScientificFormula selected() { return selection.map(Candidate::formula).orElse(original); }
        public List<String> reasons() { return selection.map(Candidate::details).orElseGet(List::of); }
        public List<ScientificFormula> alternatives() { return archive.stream().map(Candidate::formula).toList(); }

        // Stable priority, independent of generator order. Other families remain diagnostic.
        private static Optional<Candidate> choose(List<Candidate> archive) {
            for (var reason : List.of(SearchCapability.JOINT_SCALE, SearchCapability.RECIPROCAL_LOGS,
                                      SearchCapability.SYMBOLIC_CONSTANTS, SearchCapability.RATIONAL_REFINEMENT,
                                      SearchCapability.COMPOSITE_CONSTANTS, SearchCapability.INVERSE_RESIDUALS,
                                      SearchCapability.REAL_NORMALIZATION)) {
                for (var candidate : archive)
                    if (candidate.reason() == reason) return Optional.of(candidate);
            }
            return Optional.empty();
        }
    }

    /**
     * Use the search's existing deadline, including cancellation. The positive-real
     * option is an explicit caller guarantee that every rewritten log(1/z) has
     * finite, strictly positive z and 1/z throughout the intended domain. A matching
     * sample alone cannot justify it. Only reciprocal removal is allowed. Pass
     * false to disable this family completely. Tiny terms, when enabled, originate
     * from the caller's fitted model and affect diagnostics only.
     */
    public static Result apply(ScientificFormula original, double[][] x, double[] y,
                               Set<SearchCapability> enabled, boolean positiveRealReciprocals,
                               List<TinyTerm> tiny, EquationSearchDeadline deadline) {
        return apply(original, x, y, enabled, positiveRealReciprocals, tiny, deadline, Map.of());
    }

    static Result apply(ScientificFormula original, double[][] x, double[] y, Set<SearchCapability> enabled,
                        boolean positiveRealReciprocals, List<TinyTerm> tiny, EquationSearchDeadline deadline,
                        Map<SearchCapability, ActivationMode> modes) {
        Objects.requireNonNull(original);
        Objects.requireNonNull(deadline);
        var stages = EnumSet.noneOf(SearchCapability.class);
        stages.addAll(enabled);
        stages.removeIf(stage -> stage.phase() != SearchPhase.REFINEMENT);
        if (!positiveRealReciprocals) stages.remove(SearchCapability.RECIPROCAL_LOGS);
        if (stages.isEmpty() || x.length < 10 || deadline.stopRequested())
            return new Result(original, List.of(), List.of(), deadline.stopRequested());
        // Adapt the shared stop signal to the existing monotone clock API.
        return RecoveryAlternatives.generate(original, x, y, stages, tiny, deadline, modes);
    }
}
