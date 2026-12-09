package de.regelsuche.proof;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.validation.CandidateProofStatus;
import de.regelsuche.mining.RuleCandidate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Async-capable facade over a proof strategy (Lean, SMT, composite, ...).
 *
 * <p>Unlike the lower-level {@link ProofBridge} / {@link ProofBridgeService}
 * pair—which only handle a single synchronous artifact-generation + execution
 * step—{@code ProofWorker} is the unit that the {@link ProofJobScheduler}
 * dispatches to. Its display identity is {@link #workerId()}, while the
 * versioned {@link #cacheIdentity()} binds reusable non-proof results to the
 * configured prover. A status-only cache cannot establish a formal proof.</p>
 */
public interface ProofWorker {

    /**
     * Synchronously attempt to prove {@code candidate} under {@code assumptions}.
     *
     * <p>Implementations must not throw; errors are captured in the returned
     * {@link Result} ({@link CandidateProofStatus#FORMALLY_PROVABLE} when the
     * prover is unavailable, {@link CandidateProofStatus#OBSERVED} on hard
     * failure).</p>
     */
    Result prove(RuleCandidate candidate, List<Assumption> assumptions);

    /**
     * Asynchronous variant — default wraps {@link #prove} in a
     * {@link CompletableFuture} executed on the common fork-join pool.
     */
    default CompletableFuture<Result> proveAsync(RuleCandidate candidate, List<Assumption> assumptions) {
        return CompletableFuture.supplyAsync(() -> prove(candidate, assumptions));
    }

    /**
     * Stable display identifier used for job tracking
     * (e.g. {@code "lean4"}, {@code "smtlib2"}, {@code "composite(lean4,smtlib2)"}).
     */
    String workerId();

    /** Versioned cache scope; display/worker IDs are not proof configuration identities. */
    default String cacheIdentity() {
        return "proof-cache/v2/" + workerId();
    }

    /**
     * Whether a previous candidate status alone can satisfy this worker's request.
     * Workers that must run a prover need fresh execution even when an earlier
     * attempt generated a script for the same configuration.
     */
    default boolean canReuseStatusCache() {
        return true;
    }

    /** Full outcome of a single proof attempt. */
    record Result(
        RuleCandidate updatedCandidate,
        CandidateProofStatus status,
        String artifact,
        String tool,
        long durationMillis,
        ProverExecutionResult.Status executionStatus
    ) {
        public Result(RuleCandidate updatedCandidate, CandidateProofStatus status, String artifact, String tool,
                      long durationMillis) {
            this(updatedCandidate, status, artifact, tool, durationMillis, null);
        }

        /** Existing worker implementations may omit the separate transport observation. */
        public boolean hasTechnicalFailure() {
            return executionStatus != null && executionStatus.isTechnicalFailure();
        }

        static Result fromAttempt(ProofBridgeService.ProofAttemptOutcome outcome, long durationMillis) {
            var execution = outcome.execution();
            return new Result(outcome.candidate(), outcome.candidate().proofStatus(), outcome.attempt().artifact(),
                outcome.attempt().tool(), durationMillis,
                execution == null ? ProverExecutionResult.Status.SCRIPT_GENERATED : execution.status());
        }

        public Result {
            if (updatedCandidate == null) {
                throw new IllegalArgumentException("updatedCandidate must not be null");
            }
            if (status == null) {
                throw new IllegalArgumentException("status must not be null");
            }
            artifact = artifact == null ? "" : artifact;
            tool = tool == null ? "unknown" : tool;
        }
    }
}
