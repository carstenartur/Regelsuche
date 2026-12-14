package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.application.query.WorkbenchGraphQueries;
import de.regelsuche.explain.ExplanationService;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.json.JsonWriter;
import java.io.IOException;
import java.util.Locale;
import static de.regelsuche.web.WorkbenchHttpTransport.queryParam;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendText;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Explanation, move analysis and local rule inspection HTTP adapters. */
final class InspectionRoutes {
    private final ExpressionGraphStore graphStore;
    private final WorkbenchRequestBodies requestBodies;
    private final ExplanationService explanationService;
    private final WorkbenchGraphQueries graphQueries;

    InspectionRoutes(
        ExpressionGraphStore graphStore,
        WorkbenchRequestBodies requestBodies,
        ExplanationService explanationService,
        WorkbenchGraphQueries graphQueries
    ) {
        this.graphStore = graphStore;
        this.requestBodies = requestBodies;
        this.explanationService = explanationService;
        this.graphQueries = graphQueries;
    }

    void handleExplain(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/explain".length()).replaceFirst("^/", "");
        if (suffix.isEmpty()) {
            sendStatus(exchange, 400, "expected /api/explain/{pathId}");
            return;
        }
        String form = queryParam(exchange, "form", "SCHOOL").toUpperCase(Locale.ROOT);
        ExplanationService.Form formEnum;
        try {
            formEnum = ExplanationService.Form.valueOf(form);
        } catch (IllegalArgumentException ex) {
            sendStatus(exchange, 400, "invalid form: " + form);
            return;
        }
        var match = graphStore.discoveredTransformations().stream()
            .filter(t -> t.id().equals(suffix))
            .findFirst();
        if (match.isEmpty()) {
            sendStatus(exchange, 404, "path not found");
            return;
        }
        if (formEnum == ExplanationService.Form.JSON) {
            sendJson(exchange, 200, explanationService.renderPath(match.get(), formEnum));
        } else {
            sendText(exchange, 200, explanationService.renderPath(match.get(), formEnum));
        }
    }

    void handleAnalyze(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/analyze".length()).replaceFirst("^/", "");
        if (!"move".equals(suffix)) {
            sendStatus(exchange, 404, "expected /api/analyze/move?expression=...");
            return;
        }
        String expression = queryParam(exchange, "expression", "");
        if (expression.isBlank()) {
            sendStatus(exchange, 400, "expression query parameter is required");
            return;
        }
        de.regelsuche.api.searchgraph.SearchGraphDto graph = graphQueries.buildSearchGraph();
        de.regelsuche.analyze.MoveAnalysisDto analysis =
            new de.regelsuche.analyze.MoveAnalysisService().analyze(graph, expression);
        sendJson(exchange, 200, moveAnalysisToJson(analysis));
    }

    void handleInspect(HttpExchange exchange) throws IOException {
        String apiPath = exchange.getRequestURI().getPath();
        String suffix = apiPath.substring("/api/inspect".length()).replaceFirst("^/", "");
        if ("formula".equals(suffix)) {
            var input = requestBodies.readSearch(exchange);
            try {
                sendJson(exchange, 200, FormulaPreview.parse(input.expression(), input.type()));
            } catch (de.regelsuche.parse.ExpressionParser.Diagnostic diagnostic) {
                sendJson(exchange, 422, new JsonWriter().beginObject()
                    .property("message", diagnostic.getMessage())
                    .property("startInclusive", diagnostic.startInclusive())
                    .property("endExclusive", diagnostic.endExclusive()).endObject().toString());
            } catch (IllegalArgumentException invalid) {
                sendStatus(exchange, 400, invalid.getMessage());
            }
            return;
        }
        if ("tree/apply".equals(suffix)) {
            handleInspectApply(exchange);
            return;
        }
        if (!"tree".equals(suffix)) {
            sendStatus(exchange, 404, "expected /api/inspect/tree?expression=...");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        String expression = queryParam(exchange, "expression", "");
        if (expression.isBlank()) {
            sendStatus(exchange, 400, "expression query parameter is required");
            return;
        }
        String selectedPathKey = queryParam(exchange, "selectedPathKey", "");
        de.regelsuche.ide.RuleInspectionDto dto =
                new de.regelsuche.ide.RuleInspectionService().inspect(
                        expression,
                        selectedPathKey.isBlank() ? null : selectedPathKey);
        sendJson(exchange, 200, ruleInspectionToJson(dto));
    }

    private void handleInspectApply(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        WorkbenchRequestBodies.InspectApplyRequest body =
            requestBodies.readInspectApply(exchange);
        String expression = body.expression();
        String pathKey = body.pathKey();
        String matchId = body.matchId();
        int matchIndex = body.matchIndex();
        if (expression.isBlank() || pathKey.isBlank() || (matchId.isBlank() && matchIndex < 0)) {
            sendStatus(exchange, 400, "expression, pathKey and matchId (or legacy matchIndex) are required");
            return;
        }

        de.regelsuche.ide.RuleInspectionService service = new de.regelsuche.ide.RuleInspectionService();
        de.regelsuche.ide.RuleInspectionDto inspection = service.inspect(expression, pathKey);
        var selectedPosition = inspection.positions().stream()
                .filter(position -> pathKey.equals(position.pathKey()))
                .findFirst();
        if (selectedPosition.isEmpty()) {
            sendStatus(exchange, 409, "selected position no longer exists");
            return;
        }
        if (matchIndex >= selectedPosition.get().matches().size()) {
            sendStatus(exchange, 409, "selected match no longer exists");
            return;
        }
        de.regelsuche.ide.RuleInspectionDto.RuleMatch match = null;
        int resolvedMatchIndex = -1;
        if (!matchId.isBlank()) {
            for (int i = 0; i < selectedPosition.get().matches().size(); i++) {
                de.regelsuche.ide.RuleInspectionDto.RuleMatch candidate = selectedPosition.get().matches().get(i);
                if (matchId.equals(candidate.matchId())) {
                    match = candidate;
                    resolvedMatchIndex = i;
                    break;
                }
            }
            if (match == null) {
                sendStatus(exchange, 409, "selected match no longer exists");
                return;
            }
        } else {
            match = selectedPosition.get().matches().get(matchIndex);
            resolvedMatchIndex = matchIndex;
        }
        if (!match.applicable() || match.expressionAfter() == null || match.expressionAfter().isBlank()) {
            sendStatus(exchange, 409, "selected match is not applicable");
            return;
        }
        de.regelsuche.ide.RuleInspectionDto refreshed = service.inspect(match.expressionAfter(), pathKey);

        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("expressionBefore", expression);
        writer.property("expressionAfter", match.expressionAfter());
        writer.property("pathKey", pathKey);
        writer.property("matchId", match.matchId());
        writer.property("matchIndex", resolvedMatchIndex);
        writer.property("kind", match.kind());
        writer.object("inspection", inspectionWriter -> writeRuleInspection(inspectionWriter, refreshed));
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    private String ruleInspectionToJson(de.regelsuche.ide.RuleInspectionDto dto) {
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writeRuleInspection(writer, dto);
        writer.endObject();
        return writer.toString();
    }

    private void writeRuleInspection(JsonWriter writer, de.regelsuche.ide.RuleInspectionDto dto) {
        writer.property("expression", dto.expression());
        writer.array("positions", pw -> dto.positions().forEach(pos ->
                pw.objectValue(pobj -> {
                    pobj.property("pathKey", pos.pathKey());
                    pobj.property("subtree", pos.subtree());
                    pobj.property("selected", pos.selected());
                    pobj.array("matches", mw -> pos.matches().forEach(match ->
                            mw.objectValue(mobj -> {
                        mobj.property("matchId", match.matchId());
                        mobj.property("enumeratorId", match.enumeratorId());
                        mobj.property("kind", match.kind());
                        mobj.property("applicable", match.applicable());
                                mobj.property("rewriteBefore", match.rewriteBefore());
                                mobj.property("rewriteAfter", match.rewriteAfter());
                                mobj.property("subtreeBefore", match.subtreeBefore());
                                mobj.property("subtreeAfter", match.subtreeAfter());
                                mobj.property("expressionAfter", match.expressionAfter());
                                mobj.array("bindings", bw -> match.bindings().forEach(binding ->
                                        bw.objectValue(bobj -> {
                                            bobj.property("name", binding.name());
                                            bobj.property("value", binding.value());
                                            bobj.property("kind", binding.kind());
                                        })));
                            })));
                })));
    }

    private String moveAnalysisToJson(de.regelsuche.analyze.MoveAnalysisDto a) {
        JsonWriter w = new JsonWriter();
        w.beginObject();
        w.property("expression", a.expression());
        w.property("reason", a.reason());
        w.property("mostUsefulRule", a.mostUsefulRule());
        if (a.bestMove() != null) {
            w.object("bestMove", inner -> writeMove(inner, a.bestMove()));
        }
        w.array("alternatives", arr -> {
            for (var m : a.alternatives()) {
                arr.objectValue(o -> writeMove(o, m));
            }
        });
        w.array("deadEnds", arr -> {
            for (var m : a.deadEnds()) {
                arr.objectValue(o -> writeMove(o, m));
            }
        });
        w.endObject();
        return w.toString();
    }

    private static void writeMove(JsonWriter w, de.regelsuche.analyze.MoveAnalysisDto.Move m) {
        w.property("ruleId", m.ruleId());
        w.property("ruleKind", m.ruleKind());
        w.property("toExpression", m.toExpression());
        w.property("toLatex", m.toLatex());
        w.property("scoreDelta", m.scoreDelta());
        w.property("deadEnd", m.deadEnd());
        w.property("isBest", m.isBest());
        w.property("equivalencePreserving", m.equivalencePreserving());
        w.stringArray("assumptions", m.assumptions());
        w.stringArray("pathIds", m.pathIds());
    }
}
