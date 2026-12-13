package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.json.JsonWriter;
import de.regelsuche.mining.RuleCandidate;
import de.regelsuche.validation.CandidateProofStatus;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;
import static de.regelsuche.web.WorkbenchHttpTransport.send;

/** Proof bridge and asynchronous proof-job HTTP adapters. */
final class ProofRoutes {
    private final WorkbenchRequestBodies requestBodies;
    private final de.regelsuche.proof.ProofBridgeService leanProofBridgeService;
    private final de.regelsuche.proof.ProofBridgeService smtProofBridgeService;
    private final de.regelsuche.proof.ProofWorkbenchService proofWorkbenchService;

    ProofRoutes(
        WorkbenchRequestBodies requestBodies,
        de.regelsuche.proof.ProofBridgeService leanProofBridgeService,
        de.regelsuche.proof.ProofBridgeService smtProofBridgeService,
        de.regelsuche.proof.ProofWorkbenchService proofWorkbenchService
    ) {
        this.requestBodies = requestBodies;
        this.leanProofBridgeService = leanProofBridgeService;
        this.smtProofBridgeService = smtProofBridgeService;
        this.proofWorkbenchService = proofWorkbenchService;
    }

    void handleProofStatus(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.array("statuses", arr ->
            de.regelsuche.proof.ProofStatusDescription.all().values().forEach(d ->
                arr.objectValue(inner -> {
                    inner.property("status", d.status().name());
                    inner.property("ordinal", d.status().ordinal());
                    inner.property("label", d.label());
                    inner.property("descriptionDe", d.summaryDe());
                    inner.property("descriptionEn", d.summaryEn());
                })));
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    void handleProofBridge(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        WorkbenchRequestBodies.ProofBridgeRequest body =
            requestBodies.readProofBridge(exchange);
        String left = body.leftPattern();
        String right = body.rightPattern();
        if (left.isBlank() || right.isBlank()) {
            sendStatus(exchange, 400, "leftPattern and rightPattern are required");
            return;
        }
        String tool = body.tool().toLowerCase(java.util.Locale.ROOT);
        de.regelsuche.proof.ProofBridgeService service =
            "smt".equals(tool) ? smtProofBridgeService : leanProofBridgeService;
        List<de.regelsuche.assumption.Assumption> assumptions = body.assumptions();
        de.regelsuche.mining.RuleCandidate candidate = new de.regelsuche.mining.RuleCandidate(
            left, right, 1, 1.0, 1, true, true, false,
            List.of(),
            de.regelsuche.mining.RuleStatus.NEW,
            de.regelsuche.validation.CandidateProofStatus.SYMBOLICALLY_VERIFIED,
            Integer.toHexString((left + "->" + right).hashCode()),
            List.of()
        );
        de.regelsuche.proof.ProofBridgeService.ProofAttemptOutcome outcome =
            service.attemptWithDetails(candidate, assumptions);

        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("leftPattern", left);
        writer.property("rightPattern", right);
        writer.property("tool", tool);
        writer.property("proofStatus", outcome.candidate().proofStatus().name());
        if (outcome.execution() != null) {
            writer.property("proverStatus", outcome.execution().status().name());
            writer.property("exitCode", outcome.execution().exitCode());
            writer.property("stdout", outcome.execution().stdout());
            writer.property("stderr", outcome.execution().stderr());
            writer.property("elapsedMillis", outcome.execution().durationMillis());
        } else {
            // No executor configured — be explicit so the UI can show the
            // "script generated only" state instead of leaving the field
            // absent.
            writer.property("proverStatus",
                de.regelsuche.proof.ProverExecutionResult.Status.SCRIPT_GENERATED.name());
            writer.property("exitCode", -1);
            writer.property("stdout", "");
            writer.property("stderr", "");
            writer.property("elapsedMillis", 0L);
        }
        if (outcome.attempt() != null) {
            writer.property("artifact", outcome.attempt().artifact());
            writer.property("artifactTool", outcome.attempt().tool());
        }
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    void handleProofJobs(HttpExchange exchange) throws IOException {
        if (proofWorkbenchService == null) {
            sendStatus(exchange, 503, "proof workbench disabled "
                + "(set REGELSUCHE_PROOF_ENABLED=true)");
            return;
        }
        String path = exchange.getRequestURI().getPath();
        // Strip "/api/proof/jobs" prefix and split.
        String suffix = path.substring("/api/proof/jobs".length());
        String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);

        if (suffix.isEmpty() || "/".equals(suffix)) {
            if ("GET".equals(method)) {
                handleProofJobList(exchange);
            } else if ("POST".equals(method)) {
                handleProofJobCreate(exchange);
            } else {
                sendStatus(exchange, 405, "method not allowed");
            }
            return;
        }

        String[] parts = suffix.substring(1).split("/", -1);
        String jobId = parts[0];
        if (parts.length == 1) {
            if ("GET".equals(method)) {
                handleProofJobGet(exchange, jobId);
            } else {
                sendStatus(exchange, 405, "method not allowed");
            }
            return;
        }
        if (parts.length == 2 && "cancel".equals(parts[1])) {
            if ("POST".equals(method)) {
                handleProofJobCancel(exchange, jobId);
            } else {
                sendStatus(exchange, 405, "method not allowed");
            }
            return;
        }
        if (parts.length == 2 && "artifacts".equals(parts[1])) {
            if ("GET".equals(method)) {
                handleProofJobArtifactList(exchange, jobId);
            } else {
                sendStatus(exchange, 405, "method not allowed");
            }
            return;
        }
        if (parts.length == 3 && "artifacts".equals(parts[1])) {
            if ("GET".equals(method)) {
                handleProofJobArtifactRead(exchange, jobId, parts[2]);
            } else {
                sendStatus(exchange, 405, "method not allowed");
            }
            return;
        }
        sendStatus(exchange, 404, "unknown proof endpoint: " + path);
    }

    private void handleProofJobList(HttpExchange exchange) throws IOException {
        var jobs = proofWorkbenchService.listJobs();
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.array("jobs", arr -> jobs.forEach(job ->
            arr.objectValue(o -> writeProofJobJson(o, job))));
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    private void handleProofJobCreate(HttpExchange exchange) throws IOException {
        WorkbenchRequestBodies.ProofJobCreateRequest body =
            requestBodies.readProofJobCreate(exchange);
        String left = body.leftPattern().trim();
        String right = body.rightPattern().trim();
        if (left.isBlank() || right.isBlank()) {
            sendStatus(exchange, 400, "leftPattern and rightPattern are required");
            return;
        }
        int priority = body.priority();
        if (priority < 0) {
            sendStatus(exchange, 400, "priority must be >= 0");
            return;
        }
        String worker = body.worker().trim();
        if (!worker.isEmpty()) {
            sendStatus(exchange, 400, "worker selection is not supported");
            return;
        }
        List<de.regelsuche.assumption.Assumption> assumptions = body.assumptions();
        String jobId = proofWorkbenchService.submit(left, right, assumptions, priority);
        var job = proofWorkbenchService.getJob(jobId).orElse(null);
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("jobId", jobId);
        if (job != null) {
            writer.property("status", job.status().name());
            writer.property("workerId", job.workerType());
        }
        writer.endObject();
        sendJson(exchange, 201, writer.toString());
    }

    private void handleProofJobGet(HttpExchange exchange, String jobId) throws IOException {
        var job = proofWorkbenchService.getJob(jobId);
        if (job.isEmpty()) {
            sendStatus(exchange, 404, "job not found: " + jobId);
            return;
        }
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writeProofJobJson(writer, job.get());
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    private void handleProofJobCancel(HttpExchange exchange, String jobId) throws IOException {
        var cancelled = proofWorkbenchService.cancel(jobId);
        if (cancelled.isEmpty()) {
            sendStatus(exchange, 404, "job not found: " + jobId);
            return;
        }
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writeProofJobJson(writer, cancelled.get());
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    private void handleProofJobArtifactList(HttpExchange exchange, String jobId) throws IOException {
        if (proofWorkbenchService.getJob(jobId).isEmpty()) {
            sendStatus(exchange, 404, "job not found: " + jobId);
            return;
        }
        var names = proofWorkbenchService.listArtifacts(jobId);
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("jobId", jobId);
        writer.array("artifacts", arr -> names.forEach(arr::value));
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    private void handleProofJobArtifactRead(HttpExchange exchange, String jobId, String name) throws IOException {
        // Defence-in-depth: refuse traversal even though the artifact repo
        // already validates ids.
        if (name.contains("..") || name.contains("/") || name.contains("\\")) {
            sendStatus(exchange, 400, "invalid artifact name");
            return;
        }
        var body = proofWorkbenchService.readArtifact(jobId, name);
        if (body.isEmpty()) {
            sendStatus(exchange, 404, "artifact not found: " + jobId + "/" + name);
            return;
        }
        String contentType = "text/plain; charset=utf-8";
        if (name.endsWith(".json")) {
            contentType = "application/json; charset=utf-8";
        }
        send(exchange, 200, contentType, body.get());
    }

    private void writeProofJobJson(JsonWriter writer, de.regelsuche.proof.ProofJob job) {
        writer.property("id", job.id());
        writer.property("leftPattern", job.leftPattern());
        writer.property("rightPattern", job.rightPattern());
        writer.property("status", job.status().name());
        writer.property("priority", job.priority());
        writer.property("retryCount", job.retryCount());
        writer.property("maxRetries", job.maxRetries());
        writer.property("workerId", job.workerType());
        writer.property("createdAt", job.createdAt().toString());
        writer.property("updatedAt", job.updatedAt().toString());
        writer.property("proofStatus", job.resultStatus() == null ? "" : job.resultStatus().name());
        writer.property("errorMessage", job.errorMessage());
        if (job.attemptsStarted() != null) writer.property("attemptsStarted", job.attemptsStarted().intValue());
        if (job.attemptTimeoutMillis() != null) writer.property("attemptTimeoutMillis", job.attemptTimeoutMillis().longValue());
        if (job.cancellationRequestedAt() != null) {
            writer.property("cancellationRequestedAt", job.cancellationRequestedAt().toString());
            writer.property("stopReason", job.stopReason());
        }
        writer.array("assumptions", arr -> job.assumptions().forEach(a ->
            arr.objectValue(o -> {
                o.property("kind", a.kind().name());
                o.property("expression", a.expression());
                o.stringArray("symbols", a.symbols());
            })));
    }
}
