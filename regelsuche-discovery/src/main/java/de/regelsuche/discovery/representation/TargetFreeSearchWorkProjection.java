package de.regelsuche.discovery.representation;

import static de.regelsuche.discovery.representation.RepresentationDiscoveryRunContractSupport.sha256;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.regelsuche.work.DeclaredWorkBudget.Coverage;
import de.regelsuche.work.DeclaredWorkBudget.Measurement;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

/** Derived observations from a bound v1 execution; neither a new search nor a total-work qualification. */
public final class TargetFreeSearchWorkProjection {
    public static final String SCHEMA = "regelsuche.target-free-search-work-projection/v1";
    public static final String MODEL = "regelsuche.target-free-returned-candidate-observation/v1";
    public static final int MAX_BYTES = 16_384;
    public static final String CLAIM_BOUNDARY = "Derived from the bound native execution observation. Engine calls, returned "
        + "candidates and mathematical candidate-path work have distinct units and are not added together. Missing producer "
        + "measurements preclude a total-work, budget-parity, replay, completeness or performance qualification.";

    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    private static final List<Measurement> MISSING = List.of(
        missing("sourcePreparation", "Parsing and normalizing the source and initial assumptions are not measured."),
        missing("rewriteEnumeration", "Rewrite attempts, including unsuccessful and truncated candidates, are not measured."),
        missing("candidateFiltering", "Formatting, AST growth checks and duplicate filtering are not measured."),
        missing("stateScoring", "Search-state scoring and comparison work are not measured."),
        missing("frontierManagement", "Frontier scheduling, pruning and retention work are not measured."),
        missing("assumptionChecking", "Rule guard checks and original premise-witness construction are not measured."),
        missing("occurrenceRecording", "Occurrence and telemetry observation are not measured."),
        missing("artifactAssembly", "Execution, result and workspace assembly are not measured."),
        missing("serialization", "Execution and projection encoding or decoding are not measured."),
        missing("persistence", "Artifact storage is not measured or inferred from the supplied bytes."),
        missing("runtimeDiagnostics", "Elapsed time, allocation, VM instructions and arithmetic bit costs are not measured."));

    private final Content content;
    private final String contentHash;
    private final String canonicalJson;

    private TargetFreeSearchWorkProjection(RepresentationDiscoveryRunWorkspace workspace,
            TargetFreeSearchExecution.Artifact execution) {
        var observed = execution.content();
        content = new Content(SCHEMA, MODEL, workspace.runId(), execution.contentHash(),
            observed.input().contentHash(), observed.plan().contentHash(), observed.plan().budgetHash(),
            (long) observed.heuristic().maxVisitedExpressions() * observed.heuristic().maxCandidatesPerState(),
            observed.work(), MISSING, null, CLAIM_BOUNDARY);
        contentHash = sha256(canonical(content));
        canonicalJson = canonical(new Document(content, contentHash));
    }

    /** Keeps the originating run and its existing execution/workspace encodings unchanged. */
    public static TargetFreeSearchWorkProjection fromExecution(TargetFreeSearchExecution.RunResult execution) {
        Objects.requireNonNull(execution, "execution");
        return fromExecution(execution.workspace(), execution.artifact().toCanonicalJson().getBytes(StandardCharsets.UTF_8));
    }

    /** Projects validated retained observations; reading never replays or instruments the original search. */
    public static TargetFreeSearchWorkProjection fromExecution(RepresentationDiscoveryRunWorkspace workspace,
            byte[] executionBytes) {
        Objects.requireNonNull(workspace, "workspace");
        var execution = TargetFreeSearchExecution.fromCanonicalBytes(workspace,
            Objects.requireNonNull(executionBytes, "executionBytes"));
        return new TargetFreeSearchWorkProjection(workspace, execution);
    }

    /** Reconstructs every field from the bound original, rejecting even consistently rehashed false projections. */
    public static TargetFreeSearchWorkProjection fromCanonicalBytes(RepresentationDiscoveryRunWorkspace workspace,
            byte[] executionBytes, byte[] projectionBytes) {
        Objects.requireNonNull(projectionBytes, "projectionBytes");
        if (projectionBytes.length > MAX_BYTES) throw new IllegalArgumentException("work projection exceeds 16 KiB");
        var expected = fromExecution(workspace, executionBytes);
        if (!Arrays.equals(projectionBytes, expected.toCanonicalBytes())
                && !Arrays.equals(projectionBytes, (expected.canonicalJson + "\n").getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("work projection differs from its bound native execution or model");
        }
        return expected;
    }

    public Content content() { return content; }
    public String contentHash() { return contentHash; }
    public String toCanonicalJson() { return canonicalJson; }
    public byte[] toCanonicalBytes() { return canonicalJson.getBytes(StandardCharsets.UTF_8); }

    /** No whole-execution total can be reconstructed from the historical candidate counters. */
    public OptionalLong totalExecutionWorkUnits() { return OptionalLong.empty(); }

    /**
     * The existing Work vector retains its own units: engine invocations, returned candidate count and
     * mathematical candidate-path work. configuredCandidateLimit is a count ceiling, not an execution allowance.
     * Measurement is reused only for absent phase observations; no budget, receipt or mutable ledger is created.
     */
    public record Content(String schema, String modelRevision, String runId, String executionContentHash,
            String inputContentHash, String planContentHash, String heuristicBudgetHash, long configuredCandidateLimit,
            TargetFreeSearchExecution.Work measured, List<Measurement> unmeasuredPhases,
            Long totalExecutionWorkUnits, String claimBoundary) {
        public Content { unmeasuredPhases = List.copyOf(unmeasuredPhases); }
    }

    private record Document(Content content, String contentHash) { }

    private static Measurement missing(String phase, String reason) {
        return new Measurement(phase, Coverage.NOT_MEASURED, null, reason);
    }

    private static String canonical(Object value) {
        try { return JSON.writeValueAsString(value); }
        catch (JsonProcessingException failure) { throw new IllegalArgumentException("cannot encode work projection", failure); }
    }
}
