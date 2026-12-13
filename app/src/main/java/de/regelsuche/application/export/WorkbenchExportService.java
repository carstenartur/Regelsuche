package de.regelsuche.application.export;

import de.regelsuche.application.query.ExportQueryService;
import de.regelsuche.application.query.WorkbenchGraphQueries;
import de.regelsuche.application.query.SearchMemoryJson;
import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.export.TransformationExportService;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.search.memory.SearchMemory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Retained-result exports and report bundles, without transport or request state. */
public final class WorkbenchExportService {
    private final ExpressionGraphStore graphStore;
    private final RuleInventoryRepository inventoryRepository;
    private final TransformationExportService exportService;
    private final ExportQueryService exportQuery;
    private final SearchMemory searchMemory;
    private final WorkbenchGraphQueries graphQueries;

    public WorkbenchExportService(ExpressionGraphStore graphStore, RuleInventoryRepository inventoryRepository,
            TransformationExportService exportService, ExportQueryService exportQuery, SearchMemory searchMemory,
            WorkbenchGraphQueries graphQueries) {
        this.graphStore = graphStore;
        this.inventoryRepository = inventoryRepository;
        this.exportService = exportService;
        this.exportQuery = exportQuery;
        this.searchMemory = searchMemory;
        this.graphQueries = graphQueries;
    }

    public String renderClusterMarkdown(String clusterId) {
        de.regelsuche.api.searchgraph.SearchGraphDto graph = graphQueries.buildSearchGraph();
        de.regelsuche.api.searchgraph.SearchGraphClusterDto cluster = graph.clusters().stream()
            .filter(c -> c.id().equals(clusterId))
            .findFirst()
            .orElse(null);
        if (cluster == null) {
            return "# Cluster nicht gefunden: " + clusterId + "\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("# Cluster: ").append(cluster.label()).append("\n\n");
        sb.append("- **Id:** `").append(cluster.id()).append("`\n");
        sb.append("- **Typ:** ").append(cluster.type().name()).append("\n");
        sb.append("- **Cohesion:** ").append(String.format(Locale.ROOT, "%.3f", cluster.cohesionScore())).append("\n");
        sb.append("- **Knoten:** ").append(cluster.nodeIds().size()).append("\n");
        if (!cluster.supportingPathIds().isEmpty()) {
            sb.append("- **Supporting paths:** ").append(String.join(", ", cluster.supportingPathIds())).append("\n");
        }
        sb.append("\n## Knoten\n\n");
        for (String n : cluster.nodeIds()) {
            sb.append("- `").append(n).append("`\n");
        }
        return sb.toString();
    }

    public String renderPathLatex(String pathId) {
        var match = graphStore.discoveredTransformations().stream()
            .filter(t -> t.id().equals(pathId))
            .findFirst();
        if (match.isEmpty()) {
            return null;
        }
        return exportService.exportLatex(List.of(match.get()));
    }

    public String renderIdentityMarkdown(String identityId) {
        var macros = new de.regelsuche.mining.MacroRuleMiner().mine(graphStore.discoveredTransformations());
        var match = macros.stream().filter(m -> m.id().equals(identityId)).findFirst();
        if (match.isEmpty()) {
            return null;
        }
        var macro = match.get();
        StringBuilder sb = new StringBuilder();
        sb.append("# Identität ").append(macro.id()).append("\n\n");
        sb.append("- **Pattern:** `").append(macro.leftPattern()).append("` → `")
            .append(macro.rightPattern()).append("`\n");
        sb.append("- **Sequenz:** ").append(String.join(" → ", macro.ruleIdSequence())).append("\n");
        sb.append("- **Vorkommen:** ").append(macro.occurrences()).append("\n");
        sb.append("- **Proof:** ").append(macro.proofStatus().name()).append("\n");
        sb.append("- **Supporting Pfade:** ")
            .append(String.join(", ", macro.supportingTransformationIds())).append("\n");
        return sb.toString();
    }

    public de.regelsuche.export.SearchAnalysisReportService.SearchAnalysisReportContext analysisReportContext() {
        var transformations = graphStore.discoveredTransformations();
        var best = transformations.stream()
            .max(java.util.Comparator.comparingInt(DiscoveredTransformation::totalImprovement))
            .orElse(null);
        java.util.List<DiscoveredTransformation> alternatives;
        if (best != null) {
            alternatives = transformations.stream().filter(t -> !t.id().equals(best.id())).toList();
        } else {
            alternatives = java.util.List.of();
        }
        var macros = new de.regelsuche.mining.MacroRuleMiner().mine(transformations);
        var known = new de.regelsuche.mining.KnownRuleRepository();
        var identities = macros.stream()
            .map(m -> de.regelsuche.api.IdentityReportDto.from(m, known.statusFor(m.leftPattern(), m.rightPattern())))
            .toList();
        java.util.Set<String> assumptions = new java.util.LinkedHashSet<>();
        for (var t : transformations) {
            for (var step : t.steps()) {
                if (!step.equivalencePreserving()) {
                    assumptions.add("Pfad " + t.id() + ", Schritt " + step.index() + ": " + step.ruleId());
                }
            }
        }
        return new de.regelsuche.export.SearchAnalysisReportService.SearchAnalysisReportContext(
            best == null ? "" : best.originalExpression(),
            "DISCOVERY",
            java.util.List.of("core"),
            graphQueries.buildSearchGraph(),
            best,
            alternatives,
            macros,
            identities,
            new java.util.ArrayList<>(assumptions),
            inventoryRepository.findAll()
        );
    }

    public byte[] buildReportBundleZip() throws IOException {
        var report = new de.regelsuche.export.SearchAnalysisReportService();
        var ctx = analysisReportContext();
        var transformations = graphStore.discoveredTransformations();
        var graph = graphQueries.buildSearchGraph();
        var semanticGraph = graphQueries.buildSemanticSearchGraph(
            de.regelsuche.api.searchgraph.semantic.SemanticGraphViewMode.SEMANTIC,
            de.regelsuche.api.searchgraph.semantic.SemanticMacroStepDisplay.COMPACT,
            false,
            true,
            false,
            12,
            8,
            ""
        );
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out)) {
            putZipEntry(zip, "search-analysis-report.md", report.renderMarkdown(ctx));
            putZipEntry(zip, "search-analysis-report.tex", report.renderLatex(ctx));
            putZipEntry(zip, "search-analysis-report.json", report.renderJson(ctx));
            putZipEntry(zip, "transformations.md", exportService.exportMarkdown(transformations));
            putZipEntry(zip, "transformations.tex", exportService.exportLatex(transformations));
            putZipEntry(zip, "transformations.json", exportService.exportBundle(exportQuery.bundle()));
            putZipEntry(zip, "search-graph.mmd", exportService.exportSearchGraphMermaid(graph));
            putZipEntry(zip, "search-graph.graphml", exportService.exportSearchGraphGraphMl(graph));
            putZipEntry(zip, "search-graph.json", exportService.exportSearchGraphJson(graph));
            putZipEntry(zip, "search-graph-semantic.mmd",
                de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphJsonSerializer.toMermaid(semanticGraph));
            putZipEntry(zip, "search-graph-semantic.json",
                de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphJsonSerializer.toJson(semanticGraph));
            putZipEntry(zip, "best-path.md", exportService.exportBestPathMarkdown(transformations));
            putZipEntry(zip, "rule-inventory.json",
                exportService.exportJson(List.of(), List.of(), inventoryRepository.findAll()));
            putZipEntry(zip, "pruning-decisions.json", SearchMemoryJson.renderPruningDecisionsJson(searchMemory));
        }
        return out.toByteArray();
    }

    private static void putZipEntry(java.util.zip.ZipOutputStream zip, String name, String content)
        throws IOException {
        java.util.zip.ZipEntry entry = new java.util.zip.ZipEntry(name);
        zip.putNextEntry(entry);
        if (content != null) {
            zip.write(content.getBytes(StandardCharsets.UTF_8));
        }
        zip.closeEntry();
    }
}
