package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.application.SearchApplicationService;
import de.regelsuche.input.InputRequest;
import de.regelsuche.input.InputType;
import de.regelsuche.json.JsonWriter;
import de.regelsuche.plugin.PluginRuntimeConfig;
import de.regelsuche.search.SearchProfile;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** HTTP requests for expression search and candidate discovery. */
final class SearchRoutes {
    private final SearchApplicationService searchApplication;
    private final WebSecurityConfig securityConfig;
    private final WorkbenchRequestBodies requestBodies;
    private final PluginRuntimeConfig pluginRuntimeConfig;

    SearchRoutes(
        SearchApplicationService searchApplication,
        WebSecurityConfig securityConfig,
        WorkbenchRequestBodies requestBodies,
        PluginRuntimeConfig pluginRuntimeConfig
    ) {
        this.searchApplication = searchApplication;
        this.securityConfig = securityConfig;
        this.requestBodies = requestBodies;
        this.pluginRuntimeConfig = pluginRuntimeConfig;
    }

    void handleSearch(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        WorkbenchRequestBodies.SearchRequest body = requestBodies.readSearch(exchange);
        if (body.runtimeRequest() != null || body.runtimeArtifact() != null) {
            if (body.otherFields() || (body.runtimeRequest() != null && body.runtimeArtifact() != null)) {
                sendStatus(exchange, 400, "supply only runtimeRequest or runtimeArtifact");
                return;
            }
            boolean replay = body.runtimeArtifact() != null;
            try (var runtime = de.regelsuche.runtime.SafeRuntimeAdapter.open(pluginRuntimeConfig)) {
                String result = replay ? runtime.replay(body.runtimeArtifact()) : runtime.analyze(body.runtimeRequest());
                de.regelsuche.runtime.RuntimeArtifactLimits.requireReplayable(result, securityConfig.maxRequestBytes());
                if (replay) exchange.getResponseHeaders().set("X-Runtime-Replay", "VERIFIED");
                sendJson(exchange, 200, result);
            } catch (de.regelsuche.runtime.RuntimeArtifactLimits.ArtifactTooLargeException exception) {
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                sendJson(exchange, 413, new JsonWriter().beginObject().property("error", true)
                    .property("code", "RUNTIME_ARTIFACT_TOO_LARGE").property("message", exception.getMessage())
                    .property("limitBytes", exception.limitBytes()).property("actualBytes", exception.actualBytes())
                    .endObject().toString());
            } catch (IllegalArgumentException exception) {
                sendStatus(exchange, replay ? 409 : 400, exception.getMessage());
            }
            return;
        }
        String expression = body.expression();
        String typeName = body.type().toUpperCase(Locale.ROOT);
        String profileName = body.profile().toUpperCase(Locale.ROOT);
        String goalName = body.goal().toUpperCase(Locale.ROOT);
        if (expression.isBlank()) {
            sendStatus(exchange, 400, "expression must not be blank");
            return;
        }
        InputType type;
        SearchProfile profile;
        de.regelsuche.scoring.cost.TransformationGoal goal;
        try {
            type = InputType.valueOf(typeName);
            profile = SearchProfile.valueOf(profileName);
            goal = goalName.isBlank()
                ? profile.defaultGoal()
                : de.regelsuche.scoring.cost.TransformationGoal.valueOf(goalName);
        } catch (IllegalArgumentException ex) {
            sendStatus(exchange, 400, ex.getMessage());
            return;
        }
        if (profile == SearchProfile.PREPARED_QUOTIENT_DISCOVERY) {
            if (type != InputType.TERM) {
                sendStatus(exchange, 400, "prepared quotient requires TERM input");
                return;
            }
            try {
                var context = body.continuation() == null ? java.util.Map.<String, Object>of() : body.continuation();
                sendJson(exchange, 200, de.regelsuche.runtime.SafeRuntimeAdapter.analyzePreparedQuotient(expression, goal, context));
            } catch (IllegalArgumentException invalid) {
                sendStatus(exchange, 400, invalid.getMessage());
            }
            return;
        }
        if (body.continuation() != null) {
            sendStatus(exchange, 400, "continuation options require PREPARED_QUOTIENT_DISCOVERY");
            return;
        }
        var result = searchApplication.search(new InputRequest(type, expression), profile, goal);
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("profile", profile.name());
        writer.property("goal", goal.name());
        writer.property("inputType", type.name());
        writer.property("expression", expression);
        writer.property("successes", result.successes());
        result.bestSolution().ifPresentOrElse(
            best -> {
                writer.property("bestExpression", best.simplifiedExpression());
                writer.property("improvement", best.improvement());
            },
            () -> writer.nullProperty("bestExpression")
        );
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    void handleDiscover(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        WorkbenchRequestBodies.DiscoverRequest body = requestBodies.readDiscover(exchange);
        var result = searchApplication.discover(body.min(), body.max());
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("ruleCandidates", result.ruleCandidates());
        writer.property("transformations", result.transformations());
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }
}
