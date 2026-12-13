package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.application.export.WorkbenchExportService;
import de.regelsuche.application.query.ExportQueryService;
import de.regelsuche.application.query.WorkbenchGraphQueries;
import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.export.TransformationExportService;
import de.regelsuche.graph.ExpressionGraphStore;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;
import static de.regelsuche.web.WorkbenchHttpSupport.parseIntParam;
import static de.regelsuche.web.WorkbenchHttpSupport.parseBooleanParam;
import static de.regelsuche.web.WorkbenchHttpSupport.queryParam;
import static de.regelsuche.web.WorkbenchHttpSupport.sendJson;
import static de.regelsuche.web.WorkbenchHttpSupport.sendText;
import static de.regelsuche.web.WorkbenchHttpSupport.sendStatus;

/** Export HTTP media types and routing; report assembly belongs to the application service. */
final class ExportRoutes {
    private final ExpressionGraphStore graphStore;
    private final TransformationExportService exportService;
    private final ExportQueryService exportQuery;
    private final WorkbenchGraphQueries graphQueries;
    private final WorkbenchExportService workbenchExports;

    ExportRoutes(ExpressionGraphStore graphStore, TransformationExportService exportService,
            ExportQueryService exportQuery, WorkbenchGraphQueries graphQueries,
            WorkbenchExportService workbenchExports) {
        this.graphStore = graphStore;
        this.exportService = exportService;
        this.exportQuery = exportQuery;
        this.graphQueries = graphQueries;
        this.workbenchExports = workbenchExports;
    }

    void handleExports(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String format = path.substring("/api/exports".length()).replaceFirst("^/", "");
        if (format.isEmpty()) {
            sendJson(exchange, 200, exportService.exportBundle(exportQuery.bundle()));
            return;
        }
        // Sub-resource exports: /api/exports/cluster/{id}.md, /path/{id}.tex, /identity/{id}.md
        if (format.startsWith("cluster/") && format.endsWith(".md")) {
            String clusterId = format.substring("cluster/".length(), format.length() - ".md".length());
            sendText(exchange, 200, workbenchExports.renderClusterMarkdown(clusterId));
            return;
        }
        if (format.startsWith("path/") && format.endsWith(".tex")) {
            String pathId = format.substring("path/".length(), format.length() - ".tex".length());
            String tex = workbenchExports.renderPathLatex(pathId);
            if (tex == null) {
                sendStatus(exchange, 404, "path not found: " + pathId);
                return;
            }
            sendText(exchange, 200, tex);
            return;
        }
        if (format.startsWith("identity/") && format.endsWith(".md")) {
            String identityId = format.substring("identity/".length(), format.length() - ".md".length());
            String md = workbenchExports.renderIdentityMarkdown(identityId);
            if (md == null) {
                sendStatus(exchange, 404, "identity not found: " + identityId);
                return;
            }
            sendText(exchange, 200, md);
            return;
        }
        if (format.equals("bundle.zip")) {
            byte[] zipBytes = workbenchExports.buildReportBundleZip();
            exchange.getResponseHeaders().add("Content-Type", "application/zip");
            exchange.getResponseHeaders().add(
                "Content-Disposition", "attachment; filename=\"regelsuche-report-bundle.zip\"");
            exchange.sendResponseHeaders(200, zipBytes.length);
            try (OutputStream body = exchange.getResponseBody()) {
                body.write(zipBytes);
            }
            return;
        }
        if (format.startsWith("search-analysis-report")) {
            var report = new de.regelsuche.export.SearchAnalysisReportService();
            var ctx = workbenchExports.analysisReportContext();
            switch (format) {
                case "search-analysis-report.md" -> sendText(exchange, 200, report.renderMarkdown(ctx));
                case "search-analysis-report.tex" -> sendText(exchange, 200, report.renderLatex(ctx));
                case "search-analysis-report.json" -> sendJson(exchange, 200, report.renderJson(ctx));
                default -> sendStatus(exchange, 404, "unknown analysis report format: " + format);
            }
            return;
        }
        List<DiscoveredTransformation> transformations = graphStore.discoveredTransformations();
        switch (format.toLowerCase(Locale.ROOT)) {
            case "markdown", "md" -> sendText(exchange, 200, exportService.exportMarkdown(transformations));
            case "latex", "tex" -> sendText(exchange, 200, exportService.exportLatex(transformations));
            case "mermaid", "mmd" -> sendText(exchange, 200, exportService.exportMermaid(transformations));
            case "json" -> sendJson(exchange, 200, exportService.exportBundle(exportQuery.bundle()));
            case "search-graph", "search-graph.json" -> {
                var graph = graphQueries.buildSearchGraph();
                String filterExpr = queryParam(exchange, "filter", "");
                if (!filterExpr.isBlank()) {
                    graph = de.regelsuche.api.searchgraph.SearchGraphFilter.parse(filterExpr).apply(graph);
                }
                sendJson(exchange, 200, exportService.exportSearchGraphJson(graph));
            }
            case "search-graph-semantic", "search-graph-semantic.json" -> {
                var graph = graphQueries.buildSemanticSearchGraph(
                    de.regelsuche.api.searchgraph.semantic.SemanticGraphViewMode.parse(
                        queryParam(exchange, "mode", "semantic")),
                    de.regelsuche.api.searchgraph.semantic.SemanticMacroStepDisplay.parse(
                        queryParam(exchange, "showMacroSteps", "compact")),
                    parseBooleanParam(queryParam(exchange, "showLowSignal", "false")),
                    parseBooleanParam(queryParam(exchange, "showAlternatives", "true")),
                    parseBooleanParam(queryParam(exchange, "showVariants", "false")),
                    parseIntParam(queryParam(exchange, "maxAlternatives", "12"), 12),
                    parseIntParam(queryParam(exchange, "maxVariantsPerCluster", "8"), 8),
                    queryParam(exchange, "pathId", "")
                );
                sendJson(exchange, 200, de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphJsonSerializer.toJson(graph));
            }
            case "search-graph.mmd" -> {
                var graph = graphQueries.buildSearchGraph();
                String filterExpr = queryParam(exchange, "filter", "");
                if (!filterExpr.isBlank()) {
                    graph = de.regelsuche.api.searchgraph.SearchGraphFilter.parse(filterExpr).apply(graph);
                }
                sendText(exchange, 200, exportService.exportSearchGraphMermaid(graph));
            }
            case "search-graph-semantic.mmd" -> {
                var graph = graphQueries.buildSemanticSearchGraph(
                    de.regelsuche.api.searchgraph.semantic.SemanticGraphViewMode.parse(
                        queryParam(exchange, "mode", "semantic")),
                    de.regelsuche.api.searchgraph.semantic.SemanticMacroStepDisplay.parse(
                        queryParam(exchange, "showMacroSteps", "compact")),
                    parseBooleanParam(queryParam(exchange, "showLowSignal", "false")),
                    parseBooleanParam(queryParam(exchange, "showAlternatives", "true")),
                    parseBooleanParam(queryParam(exchange, "showVariants", "false")),
                    parseIntParam(queryParam(exchange, "maxAlternatives", "12"), 12),
                    parseIntParam(queryParam(exchange, "maxVariantsPerCluster", "8"), 8),
                    queryParam(exchange, "pathId", "")
                );
                sendText(exchange, 200, de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphJsonSerializer.toMermaid(graph));
            }
            case "search-graph.graphml" -> {
                var graph = graphQueries.buildSearchGraph();
                String filterExpr = queryParam(exchange, "filter", "");
                if (!filterExpr.isBlank()) {
                    graph = de.regelsuche.api.searchgraph.SearchGraphFilter.parse(filterExpr).apply(graph);
                }
                sendText(exchange, 200, exportService.exportSearchGraphGraphMl(graph));
            }
            case "best-path.md", "best-path" -> sendText(exchange, 200, exportService.exportBestPathMarkdown(transformations));
            case "identity-report.tex", "identity-report" -> {
                var macros = new de.regelsuche.mining.MacroRuleMiner().mine(transformations);
                var known = new de.regelsuche.mining.KnownRuleRepository();
                var identities = macros.stream()
                    .map(m -> de.regelsuche.api.IdentityReportDto.from(
                        m, known.statusFor(m.leftPattern(), m.rightPattern())))
                    .toList();
                sendText(exchange, 200, exportService.exportIdentityReportLatex(
                    graphQueries.buildSearchGraph(), transformations, graphStore.ruleCandidates(), identities));
            }
            default -> sendStatus(exchange, 404, "unknown format: " + format);
        }
    }
}
