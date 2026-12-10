package de.regelsuche.sdk.discovery.computation;

import de.regelsuche.discovery.domain.DiscoveryDomain.CanonicalCodec;
import de.regelsuche.retention.RetainedGraph;
import de.regelsuche.retention.RetainedOperation;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import de.regelsuche.sdk.optimization.*;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.LongSupplier;

/** One run owns search, typed transport and independent replay; no phase receives a fresh allowance. */
final class JavaComputationSession {
    static final class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Stopped(String reason) { super(reason); }
    }
    final JavaComputationInput source;
    final String sourceCanonical;
    final String sourceHash;
    private final long started;
    private final LongSupplier clock;
    private long used;
    private OptimizationRequest request;
    private OptimizationResult.Candidate candidate;
    private JavaComputationInput replacement;
    private String candidateCanonical = "";
    private String status = "ORIGINAL_RETAINED";
    private long searchWork;
    private long replayWork;

    JavaComputationSession(String payload) {
        this(payload, System::nanoTime);
    }
    JavaComputationSession(String payload, LongSupplier clock) {
        this.clock = clock; started = clock.getAsLong();
        source = JavaComputationJson.decode(payload);
        sourceCanonical = JavaComputationJson.encode(source);
        // The fixed-size JSON boundary precedes knowledge of the seed's own work limit.
        // Account both passes and hashing, even when that already exhausts the request.
        used = payload.length() + 2L * sourceCanonical.length();
        sourceHash = new CanonicalCodec<String>() {
            @Override public String id() { return "computation-source/v1"; }
            @Override public String canonicalForm(String value) { return value; }
        }.contentHash(sourceCanonical);
        try { boundary(); discover(); }
        catch (Stopped stop) { candidate = null; status = stop.getMessage(); }
        catch (IllegalArgumentException invalid) { candidate = null; status = "UNSUPPORTED:" + invalid.getMessage(); }
    }
    private void discover() {
        var plan = observed(source::toPlan);
        var trace = SourceEvaluationTrace.fromPlan(plan, this::charge);
        if (remaining() < 2) throw new Stopped("SHARED_WORK_EXHAUSTED");
        long allowance = Math.max(1, remaining() / 2);
        var limits = source.budget();
        request = new OptimizationRequest(plan, trace, source.selectedKinds(), ComputationOptimizer.SEMANTICS_REVISION,
            Set.copyOf(source.assumptions()), SafetyProfile.PRESERVE_JAVA, source.goal(),
            new OptimizationBudget(allowance, limits.maximumStates(), limits.maximumCandidates(), limits.timeoutMillis()), CheckedPolicy.NONE);
        var outcome = new ComputationOptimizer().optimize(request, this::stopped);
        searchWork = debit(outcome, allowance);
        completed(searchWork); // Child work is retained even if cancellation arrives after its return.
        status = diagnostic(outcome);
        if (!(outcome instanceof OptimizationResult.Candidate found)) return;
        var expression = found.plan().searchExpression(this::charge);
        String encoded = observed(() -> new CompiledAstReplayCodec().encodeExpression(expression.expression()));
        replacement = source.withExpression(encoded);
        String target = JavaComputationJson.encode(replacement);
        candidateCanonical = JavaComputationJson.canonical(Map.of("source", sourceCanonical, "replacement", target,
            "originalScore", found.cost().sourceScore(), "candidateScore", found.cost().candidateScore()));
        completed(target.length() + (long) candidateCanonical.length());
        candidate = found;
    }
    ComputationExplanations.Result replay() {
        boundary();
        if (candidate == null) throw new IllegalStateException("NO_COMPUTATION_CANDIDATE");
        var result = ComputationExplanations.describe(request, candidate, remaining(), this::stopped);
        replayWork = result.work() < 0 ? remaining() : result.work();
        completed(replayWork);
        return result;
    }
    String boundaryReason() {
        try { boundary(); return ""; } catch (Stopped stop) { return stop.getMessage(); }
    }
    boolean hasCandidate() { return candidate != null; }
    OptimizationResult.Candidate candidate() { return candidate; }
    JavaComputationInput replacement() { return replacement; }
    String candidateCanonical() { return candidateCanonical; }
    String status() { return status; }
    long used() { return used; }
    long searchWork() { return searchWork; }
    long replayWork() { return replayWork; }
    private long remaining() { return Math.max(0, source.budget().maximumWork() - used); }
    private boolean stopped() {
        return Thread.currentThread().isInterrupted() || clock.getAsLong() - started >= source.budget().timeoutMillis() * 1_000_000L;
    }
    private void boundary() {
        if (Thread.currentThread().isInterrupted()) throw new Stopped("CANCELLED");
        if (clock.getAsLong() - started >= source.budget().timeoutMillis() * 1_000_000L) throw new Stopped("DEADLINE_EXCEEDED");
        if (used > source.budget().maximumWork()) throw new Stopped("SHARED_WORK_EXHAUSTED");
    }
    private void charge(long amount) {
        boundary();
        if (amount < 0 || amount > remaining()) throw new Stopped("SHARED_WORK_EXHAUSTED");
        used += amount;
    }
    private void completed(long amount) {
        if (amount < 0) throw new IllegalArgumentException("NEGATIVE_COMPLETED_WORK");
        used = amount > Long.MAX_VALUE - used ? Long.MAX_VALUE : used + amount;
        boundary();
    }
    private <T> T observed(Supplier<T> operation) {
        var sink = new RetainedOperation.Sink() {
            @Override public void executionWork(long units) { completed(units); }
            @Override public void validationWork(long units) { completed(units); }
            @Override public void checkpoint() { boundary(); }
            @Override public long observedWork() { return used; }
            @Override public void retainedReferences(RetainedGraph.Visitor visitor) { visitor.reference(source); }
        };
        var scope = RetainedOperation.open(sink);
        try (scope) { return operation.get(); }
    }
    private static long debit(OptimizationResult outcome, long allocation) {
        return switch (outcome) {
            case OptimizationResult.Candidate value -> value.work();
            case OptimizationResult.NoImprovement value -> value.work();
            case OptimizationResult.Inconclusive value -> value.work() < 0 ? allocation : value.work();
            case OptimizationResult.Unsupported value -> value.work() < 0 ? allocation : value.work();
            case OptimizationResult.BudgetExceeded value -> Math.max(allocation, value.work());
            case OptimizationResult.Cancelled ignored -> allocation;
            case OptimizationResult.Refuted ignored -> allocation;
        };
    }
    private static String diagnostic(OptimizationResult outcome) {
        return switch (outcome) {
            case OptimizationResult.Candidate ignored -> "CANDIDATE_PREPARED";
            case OptimizationResult.NoImprovement ignored -> "ORIGINAL_RETAINED";
            case OptimizationResult.Inconclusive value -> value.diagnostic();
            case OptimizationResult.Unsupported value -> "UNSUPPORTED:" + value.diagnostic();
            case OptimizationResult.BudgetExceeded value -> value.diagnostic();
            case OptimizationResult.Cancelled value -> value.diagnostic();
            case OptimizationResult.Refuted value -> value.diagnostic();
        };
    }
}
