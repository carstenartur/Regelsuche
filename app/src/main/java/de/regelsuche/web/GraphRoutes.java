package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.application.query.TransformationQueryService;
import de.regelsuche.application.query.WorkbenchGraphQueries;
import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.explain.ExplanationService;
import de.regelsuche.export.TransformationExportService;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.json.JsonWriter;
import de.regelsuche.mining.KnownRuleRepository;
import de.regelsuche.presentation.MathLayoutJsonWriter;
import java.io.IOException;
import java.util.List;
import static de.regelsuche.web.HistoricalDemoReplayState.writeConstructionSummary;
import static de.regelsuche.web.WorkbenchHttpTransport.parseIntParam;
import static de.regelsuche.web.WorkbenchHttpTransport.parseBooleanParam;
import static de.regelsuche.web.WorkbenchHttpTransport.queryParam;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendText;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Paths, replay, graph views and identity promotion over retained results. */
final class GraphRoutes {
    private final ExpressionGraphStore graphStore;
    private final RuleInventoryRepository inventoryRepository;
    private final TransformationExportService exportService;
    private final TransformationQueryService transformationQuery;
    private final ExplanationService explanationService;
    private final WorkbenchGraphQueries graphQueries;
    private final HistoricalDemoReplayState historicalReplay;

    GraphRoutes(
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        TransformationQueryService transformationQuery,
        ExplanationService explanationService,
        WorkbenchGraphQueries graphQueries,
        HistoricalDemoReplayState historicalReplay
    ) {
        this.graphStore = graphStore;
        this.inventoryRepository = inventoryRepository;
        this.exportService = exportService;
        this.transformationQuery = transformationQuery;
        this.explanationService = explanationService;
        this.graphQueries = graphQueries;
        this.historicalReplay = historicalReplay;
    }

    void handlePaths(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/paths".length());
        if (suffix.startsWith("/")) {
            suffix = suffix.substring(1);
        }
        if (suffix.startsWith("compare")) {
            handlePathComparison(exchange);
            return;
        }
        if (suffix.isEmpty()) {
            String sortParam = queryParam(exchange, "sort", "score");
            int limit = parseIntParam(queryParam(exchange, "limit", "0"), 0);
            de.regelsuche.paths.PathSorters.Mode mode = de.regelsuche.paths.PathSorters.Mode.parse(sortParam);
            List<de.regelsuche.discovery.DiscoveredTransformation> sorted =
                new de.regelsuche.paths.PathSorters().sort(graphStore.discoveredTransformations(), mode);
            if (limit > 0 && sorted.size() > limit) {
                sorted = sorted.subList(0, limit);
            }
            List<de.regelsuche.api.TransformationPathDto> dtos = sorted.stream()
                .map(de.regelsuche.api.TransformationPathDto::from)
                .toList();
            sendJson(exchange, 200, dtoListToJson("transformations", dtos));
            return;
        }
        // /api/paths/{id} or /api/paths/{id}/replay
        if (suffix.endsWith("/replay")) {
            String pathId = suffix.substring(0, suffix.length() - "/replay".length());
            var match = graphStore.discoveredTransformations().stream()
                .filter(t -> t.id().equals(pathId))
                .findFirst();
            if (match.isEmpty()) {
                sendStatus(exchange, 404, "path not found");
                return;
            }
            var retainedPath = match.get();
            sendJson(exchange, 200, replayJson(retainedPath, de.regelsuche.api.PathReplayDto.from(
                retainedPath,
                explanationService,
                graphQueries.macroExpansionsFor(retainedPath)
            )));
            return;
        }
        final String singleId = suffix;
        transformationQuery.pathById(singleId).ifPresentOrElse(
            dto -> {
                try {
                    sendJson(exchange, 200, singleDtoJson(dto));
                } catch (IOException ex) {
                    // already logged by JDK HttpServer
                }
            },
            () -> {
                try {
                    sendStatus(exchange, 404, "path not found");
                } catch (IOException ignored) {
                }
            }
        );
    }

    void handleSearchGraph(HttpExchange exchange) throws IOException {
        var graph = filteredGraph(exchange, graphQueries);
        sendJson(exchange, 200, de.regelsuche.api.searchgraph.SearchGraphJsonSerializer.toJson(graph));
    }

    void handleSemanticSearchGraph(HttpExchange exchange) throws IOException {
        var graph = semanticGraph(exchange, graphQueries);
        sendJson(exchange, 200, de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphJsonSerializer.toJson(graph));
    }

    static de.regelsuche.api.searchgraph.SearchGraphDto filteredGraph(
        HttpExchange exchange, WorkbenchGraphQueries graphQueries
    ) {
        de.regelsuche.api.searchgraph.SearchGraphDto graph = graphQueries.buildSearchGraph();
        String filterExpr = queryParam(exchange, "filter", "");
        if (!filterExpr.isBlank()) {
            graph = de.regelsuche.api.searchgraph.SearchGraphFilter.parse(filterExpr).apply(graph);
        }
        return graph;
    }

    static de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphDto semanticGraph(
        HttpExchange exchange, WorkbenchGraphQueries graphQueries
    ) {
        de.regelsuche.api.searchgraph.semantic.SemanticGraphViewMode mode =
            de.regelsuche.api.searchgraph.semantic.SemanticGraphViewMode.parse(
                queryParam(exchange, "mode", "semantic"));
        de.regelsuche.api.searchgraph.semantic.SemanticMacroStepDisplay showMacroSteps =
            de.regelsuche.api.searchgraph.semantic.SemanticMacroStepDisplay.parse(
                queryParam(exchange, "showMacroSteps", "compact"));
        boolean showLowSignal = parseBooleanParam(queryParam(exchange, "showLowSignal", "false"));
        boolean showAlternatives = parseBooleanParam(queryParam(exchange, "showAlternatives", "true"));
        boolean showVariants = parseBooleanParam(queryParam(exchange, "showVariants", "false"));
        int maxAlternatives = parseIntParam(queryParam(exchange, "maxAlternatives", "12"), 12);
        int maxVariantsPerCluster = parseIntParam(queryParam(exchange, "maxVariantsPerCluster", "8"), 8);
        String pathId = queryParam(exchange, "pathId", "");
        return graphQueries.buildSemanticSearchGraph(
            mode,
            showMacroSteps,
            showLowSignal,
            showAlternatives,
            showVariants,
            maxAlternatives,
            maxVariantsPerCluster,
            pathId
        );
    }

    private void handlePathComparison(HttpExchange exchange) throws IOException {
        String leftId = queryParam(exchange, "left", "");
        String rightId = queryParam(exchange, "right", "");
        if (leftId.isBlank() || rightId.isBlank()) {
            sendStatus(exchange, 400, "left and right query parameters are required");
            return;
        }
        var transformations = graphStore.discoveredTransformations();
        var leftMatch = transformations.stream().filter(t -> t.id().equals(leftId)).findFirst();
        var rightMatch = transformations.stream().filter(t -> t.id().equals(rightId)).findFirst();
        if (leftMatch.isEmpty() || rightMatch.isEmpty()) {
            sendStatus(exchange, 404, "left or right path not found");
            return;
        }
        de.regelsuche.paths.PathComparisonDto dto =
            new de.regelsuche.paths.PathComparisonService().compare(leftMatch.get(), rightMatch.get());
        sendJson(exchange, 200, pathComparisonToJson(dto));
    }

    private String pathComparisonToJson(de.regelsuche.paths.PathComparisonDto dto) {
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("leftPathId", dto.leftPathId());
        writer.property("rightPathId", dto.rightPathId());
        writer.stringArray("sharedNodes", dto.sharedNodes());
        writer.stringArray("sharedRules", dto.sharedRules());
        writer.stringArray("leftOnlySteps", dto.leftOnlySteps());
        writer.stringArray("rightOnlySteps", dto.rightOnlySteps());
        writer.array("leftScoreSeries", w -> dto.leftScoreSeries().forEach(w::value));
        writer.array("rightScoreSeries", w -> dto.rightScoreSeries().forEach(w::value));
        writer.property("leftTeachingScore", dto.leftTeachingScore());
        writer.property("rightTeachingScore", dto.rightTeachingScore());
        writer.property("leftProofStatus", dto.leftProofStatus().name());
        writer.property("rightProofStatus", dto.rightProofStatus().name());
        writer.property("leftAssumptionSteps", dto.leftAssumptionSteps());
        writer.property("rightAssumptionSteps", dto.rightAssumptionSteps());
        writer.property("shorterPath", dto.shorterPath());
        writer.property("teachingPreferredPath", dto.teachingPreferredPath());
        writer.property("fewerAssumptionsPath", dto.fewerAssumptionsPath());
        writer.endObject();
        return writer.toString();
    }

    void handleIdentities(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/identities".length()).replaceFirst("^/", "");
        de.regelsuche.mining.MacroRuleMiner macroMiner = new de.regelsuche.mining.MacroRuleMiner();
        de.regelsuche.mining.KnownRuleRepository known = new de.regelsuche.mining.KnownRuleRepository();
        var macros = macroMiner.mine(graphStore.discoveredTransformations());

        if (suffix.endsWith("/promote") && "POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String identityId = suffix.substring(0, suffix.length() - "/promote".length());
            var match = macros.stream().filter(m -> m.id().equals(identityId)).findFirst();
            if (match.isEmpty()) {
                sendStatus(exchange, 404, "identity not found");
                return;
            }
            var candidate = match.get();
            // Use the macro miner's own stable id rather than the truncated
            // 32-bit hashCode (which can collide and overwrite existing rules).
            String ruleId = "macro-" + candidate.id();
            de.regelsuche.inventory.ReusableRule rule = new de.regelsuche.inventory.ReusableRule(
                ruleId,
                candidate.leftPattern(),
                candidate.rightPattern(),
                List.of(),
                candidate.proofStatus(),
                known.statusFor(candidate.leftPattern(), candidate.rightPattern()),
                candidate.occurrences(),
                candidate.compressionRatio(),
                java.time.Instant.now()
            );
            inventoryRepository.save(rule);
            // Discovery+ domain tag: infer from the macro's atomic rule-id
            // sequence (equation_*/inequality_*/calculus_*/linalg_* …) and
            // store it as an inventory tag so the UI can filter by domain.
            String domain = new de.regelsuche.mining.MacroDomainInferrer()
                .inferDomain(candidate);
            inventoryRepository.addTag(ruleId, domain);
            sendJson(exchange, 200,
                "{\"promotedRuleId\":\"" + escapeJson(ruleId) + "\",\"domain\":\""
                    + escapeJson(domain) + "\"}");
            return;
        }
        if (!suffix.isEmpty() && !"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }

        // GET /api/identities -> list
        de.regelsuche.mining.MacroDomainInferrer domainInferrer =
            new de.regelsuche.mining.MacroDomainInferrer();
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.array("identities", w -> macros.forEach(macro -> {
            var dto = de.regelsuche.api.IdentityReportDto.from(
                macro, known.statusFor(macro.leftPattern(), macro.rightPattern()));
            w.objectValue(inner -> {
                inner.property("id", dto.id());
                inner.property("leftPattern", dto.leftPattern());
                inner.property("rightPattern", dto.rightPattern());
                inner.stringArray("ruleIdSequence", dto.ruleIdSequence());
                inner.property("occurrences", dto.occurrences());
                inner.property("compressionRatio", dto.compressionRatio());
                inner.property("proofStatus", dto.proofStatus().name());
                inner.property("knownRuleStatus", dto.knownRuleStatus().name());
                inner.stringArray("supportingTransformationIds", dto.supportingTransformationIds());
                inner.property("domain", domainInferrer.inferDomain(macro));
            });
        }));
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }

    private String replayJson(DiscoveredTransformation path, de.regelsuche.api.PathReplayDto dto) {
        var bibliography = exportService.literatureCatalog().numbering();
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("pathId", dto.pathId());
        var historical = historicalReplay.latest;
        if (historical != null && historical.pathId().equals(path.id())) {
            writeConstructionSummary(writer, historical.summary());
        }
        writer.property("alignedDerivationLatex", dto.alignedDerivationLatex());
        writer.property("alignedDerivationLatexWithDiff", dto.alignedDerivationLatexWithDiff());
        MathLayoutJsonWriter.write(writer, "derivationLayout", dto.derivationLayout());
        writer.array("steps", w -> {
            for (int i = 0; i < dto.steps().size(); i++) {
                var step = dto.steps().get(i);
                var retainedStep = path.steps().get(i);
                var citations = bibliography.forStep(path, retainedStep);
                w.objectValue(inner -> {
                    inner.property("stepIndex", step.stepIndex());
                    inner.property("fromExpression", step.fromExpression());
                    inner.property("fromLatex", step.fromLatex());
                    inner.property("toExpression", step.toExpression());
                    inner.property("toLatex", step.toLatex());
                    inner.property("ruleId", step.ruleId());
                    if (retainedStep.ruleRevision() != null) inner.property("ruleRevision", retainedStep.ruleRevision());
                    inner.property("literatureOccurrence", de.regelsuche.literature.RuleLiteratureCatalog.occurrence(path, retainedStep));
                    if (!citations.isEmpty()) {
                        inner.array("citations", array -> citations.forEach(citation -> array.objectValue(item -> item
                            .property("number", citation.number()).property("role", citation.role().name())
                            .property("label", citation.role().label()).property("relation", citation.relation().name())
                            .property("relationLabel", citation.relation().label())
                            .stringArray("assumptions", citation.assumptions()).property("rationale", citation.rationale()))));
                    }
                    de.regelsuche.transform.RecordedExecution.writeOptional(inner, step.execution());
                    inner.property("ruleExplanation", step.ruleExplanation());
                    inner.property("scoreDelta", step.scoreDelta());
                    inner.property("equivalencePreserving", step.equivalencePreserving());
                    inner.property("comparatorFlipped", step.comparatorFlipped());
                    writeReplaySpanArray(inner, "changedFromSpans", step.changedFromSpans());
                    writeReplaySpanArray(inner, "changedToSpans", step.changedToSpans());
                    writeReplayMacroExpansion(inner, step.macroMoveExpansion());
                    MathLayoutJsonWriter.write(inner, "layout", step.layout());
                });
            }
        });
        var sources = bibliography.bibliography();
        if (!sources.isEmpty()) {
            writer.array("sources", array -> {
                for (int i = 0; i < sources.size(); i++) {
                    var source = sources.get(i);
                    int number = i + 1;
                    array.objectValue(item -> item.property("number", number).property("id", source.id())
                        .property("description", source.description()).property("url", source.url())
                        .property("identifier", source.identifier()).property("version", source.version())
                        .property("locator", source.locator()));
                }
            });
        }
        writer.endObject();
        return writer.toString();
    }

    private static void writeReplayMacroExpansion(
        JsonWriter writer,
        de.regelsuche.graph.replay.MacroMoveExpansion expansion
    ) {
        if (expansion == null) {
            writer.nullProperty("macroMoveExpansion");
            return;
        }
        writer.object("macroMoveExpansion", macro -> {
            macro.property("macroRuleId", expansion.macroRuleId());
            macro.property("fromExpression", expansion.fromExpression());
            macro.property("toExpression", expansion.toExpression());
            macro.property("compressionRatio", expansion.compressionRatio());
            macro.property("expanded", expansion.expanded());
            macro.stringArray("supportingPathIds", expansion.supportingPathIds());
            if (!expansion.assumptions().isEmpty()) macro.stringArray("assumptions", expansion.assumptions());
            macro.object("stats", stats -> {
                stats.property("timesConsidered", expansion.stats().timesConsidered());
                stats.property("timesApplied", expansion.stats().timesApplied());
                stats.property("timesImprovedScore", expansion.stats().timesImprovedScore());
                stats.property("averageCostReduction", expansion.stats().averageCostReduction());
                stats.stringArray("usefulForGoals", expansion.stats().usefulForGoals());
            });
            macro.array("atomicSteps", steps -> expansion.atomicSteps().forEach(step ->
                steps.objectValue(inner -> {
                    inner.property("index", step.index());
                    inner.property("beforeExpression", step.beforeExpression());
                    inner.property("afterExpression", step.afterExpression());
                    inner.property("ruleId", step.ruleId());
                    inner.property("ruleKind", step.ruleKind().name());
                    inner.property("scoreBefore", step.scoreBefore());
                    inner.property("scoreAfter", step.scoreAfter());
                    inner.property("equivalencePreserving", step.equivalencePreserving());
                    inner.property("explanation", step.explanation());
                    if (!step.assumptions().isEmpty()) inner.stringArray("assumptions", step.assumptions());
                    de.regelsuche.transform.RecordedExecution.writeOptional(inner, step.execution());
                })));
        });
    }

    private static void writeReplaySpanArray(JsonWriter writer, String key, java.util.List<int[]> spans) {
        writer.array(key, w -> {
            for (int[] span : spans) {
                int start = span.length > 0 ? span[0] : 0;
                int length = span.length > 1 ? span[1] : 0;
                w.arrayValue(inner -> inner.value(start).value(length));
            }
        });
    }

    void handleGraph(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/graph".length()).replaceFirst("^/", "");
        if (suffix.isEmpty()) {
            sendText(exchange, 200, exportService.exportMermaid(graphStore.discoveredTransformations()));
        } else {
            List<DiscoveredTransformation> filtered = graphStore.discoveredTransformations().stream()
                .filter(t -> t.id().equals(suffix))
                .toList();
            sendText(exchange, 200, exportService.exportMermaid(filtered));
        }
    }

    private static String dtoListToJson(String wrapper, List<?> dtos) {
        // Reuse the existing export JSON shape for transformations.
        StringBuilder builder = new StringBuilder("{\"" + wrapper + "\":[");
        for (int i = 0; i < dtos.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(singleDtoJson(dtos.get(i)));
        }
        builder.append("]}");
        return builder.toString();
    }

    private static String singleDtoJson(Object dto) {
        if (dto instanceof de.regelsuche.api.TransformationPathDto pathDto) {
            JsonWriter writer = new JsonWriter();
            writer.beginObject();
            writer.property("id", pathDto.id());
            writer.property("originalExpression", pathDto.originalExpression());
            writer.property("improvedExpression", pathDto.improvedExpression());
            writer.property("originalScore", pathDto.originalScore());
            writer.property("improvedScore", pathDto.improvedScore());
            writer.property("totalImprovement", pathDto.totalImprovement());
            writer.property("validationStatus", pathDto.validationStatus());
            writer.property("discoveredAt", pathDto.discoveredAt() == null ? "" : pathDto.discoveredAt().toString());
            writer.array("steps", w -> pathDto.steps().forEach(step ->
                w.objectValue(inner -> {
                    inner.property("index", step.index());
                    inner.property("beforeExpression", step.beforeExpression());
                    inner.property("afterExpression", step.afterExpression());
                    inner.property("ruleId", step.ruleId());
                    inner.property("ruleKind", step.ruleKind());
                    inner.property("scoreBefore", step.scoreBefore());
                    inner.property("scoreAfter", step.scoreAfter());
                    inner.property("equivalencePreserving", step.equivalencePreserving());
                })));
            writer.endObject();
            return writer.toString();
        }
        return "{}";
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
