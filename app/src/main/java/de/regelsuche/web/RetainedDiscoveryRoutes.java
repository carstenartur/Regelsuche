package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.discovery.representation.RepresentationDiscoveryRunWorkspace;
import de.regelsuche.http.BoundedRequestBody;
import de.regelsuche.json.JsonWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Locale;
import static de.regelsuche.web.WorkbenchHttpTransport.queryParam;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;

/** Retained discovery run, evidence and asynchronous native-search routes. */
final class RetainedDiscoveryRoutes {
    private final WebSecurityConfig securityConfig;
    private final de.regelsuche.radar.RuleRadarHttpHandler ruleRadarHandler;
    private final Path representationRunDirectory;
    private final LiteratureWorkbenchActions literatureActions;
    private final NativeSearchOperations nativeSearchOperations;
    static final String REPRESENTATION_RUN_CONTEXT =
        "/api/discovery-runs";
    private static final String REPRESENTATION_RUN_INDEX_SCHEMA =
        "regelsuche.representation-discovery-run-index/v1";
    private static final int DEFAULT_REPRESENTATION_RUN_LIST_LIMIT = 100;
    private static final int MAX_REPRESENTATION_RUN_LIST_LIMIT = 500;

    RetainedDiscoveryRoutes(
        WebSecurityConfig securityConfig,
        de.regelsuche.radar.RuleRadarHttpHandler ruleRadarHandler,
        Path representationRunDirectory,
        LiteratureWorkbenchActions literatureActions,
        NativeSearchOperations nativeSearchOperations
    ) {
        this.securityConfig = securityConfig;
        this.ruleRadarHandler = ruleRadarHandler;
        this.representationRunDirectory = representationRunDirectory;
        this.literatureActions = literatureActions;
        this.nativeSearchOperations = nativeSearchOperations;
    }

    void handleRepresentationDiscoveryRuns(
        HttpExchange exchange
    ) throws IOException {
        try {
            String suffix = representationRunSuffix(exchange);
            if (suffix.equals("operations") || suffix.startsWith("operations/")) {
                RetainedRunActions.handleOperation(exchange, nativeSearchOperations, suffix, securityConfig.maxRequestBytes());
            } else if (suffix.contains("/candidate-evidence")) {
                CandidateEvidenceRoute.handle(exchange, representationRunDirectory, suffix, ruleRadarHandler.service(), securityConfig.maxRequestBytes());
            } else if (suffix.contains("/literature/")) {
                literatureActions.handle(exchange, suffix);
            } else if (suffix.contains("/")) {
                RetainedRunActions.handle(exchange, representationRunDirectory,
                    suffix, securityConfig.maxRequestBytes());
            } else if (!suffix.isEmpty()) {
                loadRepresentationRun(exchange, suffix);
            } else if ("GET".equals(exchange.getRequestMethod())) {
                listRepresentationRuns(exchange);
            } else {
                retainRepresentationRun(exchange);
            }
        } catch (InvalidRepresentationRunDigestException exception) {
            sendRepresentationRunError(
                exchange,
                400,
                "INVALID_RUN_DIGEST",
                representationRunErrorMessage(exception)
            );
        } catch (IllegalArgumentException exception) {
            sendRepresentationRunError(
                exchange,
                400,
                "INVALID_RUN_WORKSPACE",
                representationRunErrorMessage(exception)
            );
        } catch (RepresentationDiscoveryRunWorkspace
                .ImmutableRunConflictException exception) {
            sendRepresentationRunError(
                exchange,
                409,
                "IMMUTABLE_RUN_CONFLICT",
                representationRunErrorMessage(exception)
            );
        } catch (IllegalStateException exception) {
            sendRepresentationRunError(
                exchange,
                500,
                "RUN_REPOSITORY_FAILURE",
                representationRunErrorMessage(exception)
            );
        }
    }

    private void retainRepresentationRun(HttpExchange exchange)
            throws IOException {
        requireRepresentationRunJson(exchange);
        byte[] body;
        try (InputStream input = BoundedRequestBody.open(
                exchange,
                securityConfig.maxRequestBytes())) {
            body = input.readAllBytes();
        }
        RepresentationDiscoveryRunWorkspace workspace =
            RepresentationDiscoveryRunWorkspace.fromCanonicalBytes(body);
        RepresentationDiscoveryRunWorkspace retained =
            RepresentationDiscoveryRunWorkspace.retain(
                representationRunDirectory,
                workspace
            );
        String digest = representationRunDigest(retained.runId());
        exchange.getResponseHeaders().set(
            "Location",
            REPRESENTATION_RUN_CONTEXT + "/" + digest
        );
        exchange.getResponseHeaders().set(
            "ETag",
            representationRunEtag(retained.runId())
        );
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, 201, retained.toCanonicalJson());
    }

    private void listRepresentationRuns(HttpExchange exchange)
            throws IOException {
        int offset = representationRunQueryInt(
            exchange,
            "offset",
            0,
            0,
            Integer.MAX_VALUE
        );
        int limit = representationRunQueryInt(
            exchange,
            "limit",
            DEFAULT_REPRESENTATION_RUN_LIST_LIMIT,
            1,
            MAX_REPRESENTATION_RUN_LIST_LIMIT
        );
        RepresentationDiscoveryRunWorkspace.RetainedPage page =
            RepresentationDiscoveryRunWorkspace.listRetainedPage(
                representationRunDirectory,
                offset,
                limit
            );

        JsonWriter writer = new JsonWriter().beginObject()
            .property("schema", REPRESENTATION_RUN_INDEX_SCHEMA)
            .property("total", page.total())
            .property("offset", page.offset())
            .property("limit", page.limit())
            .array("runs", array -> page.runs().forEach(run ->
                array.objectValue(object ->
                    writeRepresentationRunSummary(object, run))))
            .endObject();
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, 200, writer.toString());
    }

    private void loadRepresentationRun(
        HttpExchange exchange,
        String digest
    ) throws IOException {
        if (!digest.matches("[0-9a-f]{64}")) {
            throw new InvalidRepresentationRunDigestException(
                "run path must contain a lowercase SHA-256 digest"
            );
        }
        String runId = "sha256:" + digest;
        var workspace =
            RepresentationDiscoveryRunWorkspace.findRetained(
                representationRunDirectory,
                runId
            );
        if (workspace.isEmpty()) {
            sendRepresentationRunError(
                exchange,
                404,
                "RUN_NOT_FOUND",
                "representation-discovery run not found"
            );
            return;
        }
        exchange.getResponseHeaders().set(
            "ETag",
            representationRunEtag(runId)
        );
        exchange.getResponseHeaders().set(
            "Cache-Control",
            "private, max-age=0, must-revalidate"
        );
        sendJson(exchange, 200, workspace.get().toCanonicalJson());
    }

    private static void writeRepresentationRunSummary(
        JsonWriter writer,
        RepresentationDiscoveryRunWorkspace run
    ) {
        writer.property("runId", run.runId())
            .property("relation", run.relation().name())
            .property("parentRunId", run.parentRunId())
            .property("domainId", run.input().domainId())
            .property("inputSchema", run.input().inputSchema())
            .property("displayText", run.input().displayText())
            .property(
                "informationTrack",
                run.plan().informationTrack().name()
            )
            .property(
                "searchStrategyId",
                run.plan().searchStrategyId()
            )
            .property("searchProfileId", run.plan().searchProfileId())
            .property("objectiveId", run.plan().objectiveId())
            .property("state", run.outcome().state().name())
            .property("reason", run.outcome().terminalReason())
            .property(
                "configuredWork",
                run.outcome().configuredWork()
            )
            .property("consumedWork", run.outcome().consumedWork())
            .property(
                "repositoryCommit",
                run.revisions().repositoryCommit()
            )
            .property(
                "applicationRevision",
                run.revisions().applicationRevision()
            )
            .array(
                "artifacts",
                artifacts -> run.artifacts().forEach(reference ->
                    artifacts.objectValue(artifact -> artifact
                        .property("role", reference.role().name())
                        .property(
                            "status",
                            reference.status().name()
                        )
                        .property(
                            "artifactSchema",
                            reference.artifactSchema()
                        )
                        .property(
                            "contentHash",
                            reference.targetContentHash()
                        )
                        .property("detail", reference.detail())))
            );
    }

    private static String representationRunSuffix(
        HttpExchange exchange
    ) {
        String path = exchange.getRequestURI().getPath();
        if (!path.equals(REPRESENTATION_RUN_CONTEXT)
                && !path.startsWith(REPRESENTATION_RUN_CONTEXT + "/")) {
            throw new IllegalArgumentException(
                "request path is outside the discovery-run context"
            );
        }
        String suffix = path.substring(REPRESENTATION_RUN_CONTEXT.length());
        if (suffix.startsWith("/")) {
            suffix = suffix.substring(1);
        }
        if (suffix.endsWith("/")) {
            suffix = suffix.substring(0, suffix.length() - 1);
        }
        return suffix;
    }

    private int representationRunQueryInt(
        HttpExchange exchange,
        String name,
        int fallback,
        int minimum,
        int maximum
    ) {
        String value = queryParam(
            exchange,
            name,
            Integer.toString(fallback)
        );
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < minimum || parsed > maximum) {
                throw new IllegalArgumentException(
                    "query parameter '" + name + "' must be between "
                        + minimum + " and " + maximum
                );
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                "query parameter '" + name + "' must be an integer",
                exception
            );
        }
    }

    private static void requireRepresentationRunJson(
        HttpExchange exchange
    ) {
        String contentType = exchange.getRequestHeaders().getFirst(
            "Content-Type"
        );
        if (contentType == null
                || !contentType.toLowerCase(Locale.ROOT)
                    .startsWith("application/json")) {
            throw new IllegalArgumentException(
                "Content-Type must be application/json"
            );
        }
    }

    private static String representationRunDigest(String runId) {
        return runId.substring("sha256:".length());
    }

    private static String representationRunEtag(String runId) {
        return "\"" + representationRunDigest(runId) + "\"";
    }

    private static String representationRunErrorMessage(
        RuntimeException exception
    ) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
            ? exception.getClass().getSimpleName()
            : message;
    }

    private void sendRepresentationRunError(
        HttpExchange exchange,
        int status,
        String code,
        String message
    ) throws IOException {
        JsonWriter writer = new JsonWriter().beginObject()
            .property("error", true)
            .property("code", code)
            .property("message", message)
            .endObject();
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, status, writer.toString());
    }
    private static final class InvalidRepresentationRunDigestException extends IllegalArgumentException {
        private InvalidRepresentationRunDigestException(String message) {
            super(message);
        }
    }

}
