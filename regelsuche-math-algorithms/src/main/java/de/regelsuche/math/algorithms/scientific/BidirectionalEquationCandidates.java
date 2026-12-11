package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Optional meet-in-the-middle proposals inspired by HybridSR. A bounded forward grammar
 * and fitting-only archive seeds meet invertible paths starting at the observed response.
 * Every meeting is reconstructed on the original response scale before being proposed to
 * the ordinary common fitter. These numerical proposals are not identity certificates.
 * Source: Voigt, Wenig, Habeck and Giesen, HybridSR (2026), arXiv:2612.12051v1,
 * https://arxiv.org/abs/2612.12051v1, sections 3.1–3.2. This bounded provider is an
 * adaptation of bidirectional search, not a reproduction of the complete HybridSR portfolio.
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

    /** Legacy last-call summary; use {@link #generate(EquationCandidateContext)} for invocation-bound evidence. */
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
    public Limits limits() { return limits; }
    public Diagnostics diagnostics() { return diagnostics; }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        return generate(context).proposals();
    }

    @Override public Generation generate(EquationCandidateContext context) {
        return generate(context, Objects.requireNonNull(context, "context").budget().maxEvaluations());
    }

    @Override public Generation generate(EquationCandidateContext context, long assignedGeneration) {
        new EquationCandidateWorkBudget(Objects.requireNonNull(context, "context").budget(), assignedGeneration);
        var run = new BidirectionalEquationRun(context, limits, assignedGeneration);
        var result = run.propose();
        diagnostics = run.diagnostics(result.size());
        return new Generation(result, Optional.of(run.evidence(result.size())));
    }
}
