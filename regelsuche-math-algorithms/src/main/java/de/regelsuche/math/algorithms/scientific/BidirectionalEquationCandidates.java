package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;

/**
 * Optional meet-in-the-middle proposals inspired by HybridSR. A bounded forward grammar
 * and fitting-only archive seeds meet invertible paths starting at the observed response.
 * Every meeting is reconstructed on the original response scale before being proposed to
 * the ordinary common fitter. These numerical proposals are not identity certificates.
 */
public final class BidirectionalEquationCandidates implements EquationCandidateProvider {
    /**
     * Evaluation units count visited forward/reconstructed formula nodes and scalar backward
     * transformations. Normalization, hashing and QR are additionally bounded by rows,
     * frontier sizes and matches; these deterministic limits are not elapsed-time limits.
     * A zero backward depth is an explicit forward-only ablation with the same grammar.
     */
    public record Limits(int maxRows, int maxForward, int maxBackward, int backwardDepth,
                         int maxMatches, int maxProposals, long maxEvaluations) {
        public Limits {
            if (maxRows < 8 || maxRows > 256 || maxForward < 1 || maxForward > 4096
                    || maxBackward < 1 || maxBackward > 4096 || backwardDepth < 0 || backwardDepth > 4
                    || maxMatches < 0 || maxMatches > 100_000 || maxProposals < 0 || maxProposals > 256
                    || maxEvaluations < 0 || maxEvaluations > 100_000_000L) {
                throw new IllegalArgumentException("invalid bidirectional limits");
            }
        }

        public static Limits standard() { return new Limits(96, 512, 512, 3, 4096, 32, 5_000_000); }
    }

    public enum Status { NOT_RUN, DISABLED, INSUFFICIENT_DATA, DEGENERATE, PROPOSED, WORK_LIMIT, CANCELLED }

    /** Last completed call; contains no fitting observations or external evaluation labels. */
    public record Diagnostics(Status status, int sampledRows, int forwardTerms, int backwardTerms,
                              int matches, long evaluationUnits, int proposals) {
        public Diagnostics {
            Objects.requireNonNull(status, "status");
            if (sampledRows < 0 || forwardTerms < 0 || backwardTerms < 0 || matches < 0
                    || evaluationUnits < 0 || proposals < 0) {
                throw new IllegalArgumentException("negative bidirectional counter");
            }
        }
    }

    private final Limits limits;
    private volatile Diagnostics diagnostics = new Diagnostics(Status.NOT_RUN, 0, 0, 0, 0, 0, 0);

    public BidirectionalEquationCandidates() { this(Limits.standard()); }
    public BidirectionalEquationCandidates(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }
    @Override public String id() { return "bidirectional_equation"; }
    public Diagnostics diagnostics() { return diagnostics; }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        var run = new BidirectionalEquationRun(Objects.requireNonNull(context, "context"), limits);
        var result = run.propose();
        diagnostics = run.diagnostics(result.size());
        return result;
    }
}
