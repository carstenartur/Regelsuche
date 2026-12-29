package de.regelsuche.web;

import com.sun.net.httpserver.HttpHandler;
import de.regelsuche.application.SearchApplicationService;
import de.regelsuche.application.export.WorkbenchExportService;
import de.regelsuche.application.query.ExportQueryService;
import de.regelsuche.application.query.RuleInventoryQueryService;
import de.regelsuche.application.query.TransformationQueryService;
import de.regelsuche.application.query.WorkbenchGraphQueries;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.explain.ExplanationService;
import de.regelsuche.export.TransformationExportService;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.http.StreamingJsonRequestBody;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.plugin.PluginRuntimeConfig;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Composition and lifecycle for the embedded workbench. Route adapters own HTTP use cases. */
public class WebWorkbenchServer {
    private final WorkbenchHttpTransport transport;
    private final Map<String, HttpHandler> handlers;
    private final NativeSearchOperations nativeSearchOperations;
    private final de.regelsuche.radar.RuleRadarHttpHandler ruleRadarHandler;

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService
    ) {
        this(host, port, graphStore, inventoryRepository, exportService, WebSecurityConfig.none());
    }

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        WebSecurityConfig securityConfig
    ) {
        this(host, port, graphStore, inventoryRepository, exportService, securityConfig, PluginRuntimeConfig.defaults());
    }

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        WebSecurityConfig securityConfig,
        PluginRuntimeConfig pluginRuntimeConfig
    ) {
        this(host, port, graphStore, inventoryRepository, exportService, securityConfig, null,
            defaultProofBridgeService(new de.regelsuche.proof.LeanProofBridge()),
            defaultProofBridgeService(new de.regelsuche.proof.SmtProofBridge()), null, pluginRuntimeConfig);
    }

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        WebSecurityConfig securityConfig,
        de.regelsuche.search.memory.SearchMemory searchMemory
    ) {
        this(host, port, graphStore, inventoryRepository, exportService, securityConfig, searchMemory,
            defaultProofBridgeService(new de.regelsuche.proof.LeanProofBridge()),
            defaultProofBridgeService(new de.regelsuche.proof.SmtProofBridge()));
    }

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        WebSecurityConfig securityConfig,
        de.regelsuche.search.memory.SearchMemory searchMemory,
        de.regelsuche.proof.ProofBridgeService leanProofBridgeService,
        de.regelsuche.proof.ProofBridgeService smtProofBridgeService
    ) {
        this(host, port, graphStore, inventoryRepository, exportService,
            securityConfig, searchMemory, leanProofBridgeService, smtProofBridgeService, null,
            PluginRuntimeConfig.defaults());
    }

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        WebSecurityConfig securityConfig,
        de.regelsuche.search.memory.SearchMemory searchMemory,
        de.regelsuche.proof.ProofBridgeService leanProofBridgeService,
        de.regelsuche.proof.ProofBridgeService smtProofBridgeService,
        de.regelsuche.proof.ProofWorkbenchService proofWorkbenchService
    ) {
        this(host, port, graphStore, inventoryRepository, exportService, securityConfig, searchMemory,
            leanProofBridgeService, smtProofBridgeService, proofWorkbenchService, PluginRuntimeConfig.defaults());
    }

    public WebWorkbenchServer(
        String host,
        int port,
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        TransformationExportService exportService,
        WebSecurityConfig securityConfig,
        de.regelsuche.search.memory.SearchMemory searchMemory,
        de.regelsuche.proof.ProofBridgeService leanProofBridgeService,
        de.regelsuche.proof.ProofBridgeService smtProofBridgeService,
        de.regelsuche.proof.ProofWorkbenchService proofWorkbenchService,
        PluginRuntimeConfig pluginRuntimeConfig
    ) {
        securityConfig = securityConfig == null ? WebSecurityConfig.none() : securityConfig;
        WorkbenchRequestBodies requestBodies = new WorkbenchRequestBodies(
            new StreamingJsonRequestBody(securityConfig.maxRequestBytes()));
        pluginRuntimeConfig = pluginRuntimeConfig == null ? PluginRuntimeConfig.defaults() : pluginRuntimeConfig;
        searchMemory = searchMemory == null ? new de.regelsuche.search.memory.SearchMemory() : searchMemory;
        leanProofBridgeService = leanProofBridgeService == null
            ? defaultProofBridgeService(new de.regelsuche.proof.LeanProofBridge())
            : leanProofBridgeService;
        smtProofBridgeService = smtProofBridgeService == null
            ? defaultProofBridgeService(new de.regelsuche.proof.SmtProofBridge())
            : smtProofBridgeService;
        TransformationQueryService transformationQuery = new TransformationQueryService(graphStore);
        RuleInventoryQueryService inventoryQuery = new RuleInventoryQueryService(graphStore, inventoryRepository);
        ExportQueryService exportQuery = new ExportQueryService(graphStore, inventoryRepository);
        de.regelsuche.didactic.analytics.DidacticEventStore didacticEventStore = DidacticRoutes.createDidacticEventStore();
        de.regelsuche.didactic.analytics.DidacticAnalyticsService didacticAnalytics = new de.regelsuche.didactic.analytics.DidacticAnalyticsService(didacticEventStore);
        de.regelsuche.didactic.StudentStepValidator didacticStepValidator = new de.regelsuche.didactic.StudentStepValidator(new SymPyEquivalenceService());
        this.ruleRadarHandler = new de.regelsuche.radar.RuleRadarHttpHandler(
            inventoryRepository,
            graphStore,
            pluginRuntimeConfig,
            securityConfig.maxRequestBytes()
        );
        Path representationRunDirectory =
            defaultRepresentationRunDirectory();
        this.nativeSearchOperations = new NativeSearchOperations(representationRunDirectory, RetainedRunActions::nativeRevision);
        LiteratureWorkbenchActions literatureActions = new LiteratureWorkbenchActions(representationRunDirectory, host, securityConfig);
        var explanationService = new ExplanationService();
        var didacticExporter = new de.regelsuche.didactic.export.EducationalExporter();
        var graphQueries = new WorkbenchGraphQueries(graphStore);
        var historicalReplay = new HistoricalDemoReplayState();
        this.transport = new WorkbenchHttpTransport(host, port, securityConfig);
        var handlers = new LinkedHashMap<String, HttpHandler>();
        var searchRoutes = new SearchRoutes(new SearchApplicationService(graphStore), securityConfig, requestBodies, pluginRuntimeConfig);
        var graphRoutes = new GraphRoutes(graphStore, inventoryRepository, exportService, transformationQuery, explanationService, graphQueries, historicalReplay);
        var inventoryRoutes = new InventoryRoutes(inventoryRepository, requestBodies, inventoryQuery);
        var pluginRoutes = new PluginRoutes(pluginRuntimeConfig);
        var exportRoutes = new ExportRoutes(graphStore, exportService, exportQuery, graphQueries,
            new WorkbenchExportService(graphStore, inventoryRepository, exportService, exportQuery, searchMemory, graphQueries));
        var inspectionRoutes = new InspectionRoutes(graphStore, requestBodies, explanationService, graphQueries);
        var didacticRoutes = new DidacticRoutes(graphStore, requestBodies, didacticEventStore, didacticAnalytics, didacticStepValidator, didacticExporter);
        var demoRoutes = new DemoRoutes(graphStore, inventoryRepository, searchMemory, leanProofBridgeService, historicalReplay);
        var memoryRoutes = new MemoryRoutes(inventoryRepository, searchMemory);
        var proofRoutes = new ProofRoutes(requestBodies, leanProofBridgeService, smtProofBridgeService, proofWorkbenchService);
        var benchmarkRoutes = new BenchmarkRoutes();
        var mathematicalWorkbenchRoutes = new MathematicalWorkbenchRoutes(securityConfig, requestBodies);
        var discoveryDomainRoutes = new DiscoveryDomainRoutes(securityConfig, representationRunDirectory);
        var retainedDiscoveryRoutes = new RetainedDiscoveryRoutes(securityConfig, ruleRadarHandler, representationRunDirectory, literatureActions, nativeSearchOperations);
        handlers.put("/api/search", searchRoutes::handleSearch);
        handlers.put("/api/discover", searchRoutes::handleDiscover);
        handlers.put("/api/scientific-search", new ScientificSearchRoutes(securityConfig.maxRequestBytes()));
        handlers.put("/api/paths", graphRoutes::handlePaths);
        handlers.put("/api/graph", graphRoutes::handleGraph);
        handlers.put("/api/search-graph", graphRoutes::handleSearchGraph);
        handlers.put("/api/search-graph/semantic", graphRoutes::handleSemanticSearchGraph);
        handlers.put("/api/identities", graphRoutes::handleIdentities);
        handlers.put("/api/candidates", inventoryRoutes::handleCandidates);
        handlers.put("/api/inventory", inventoryRoutes::handleInventory);
        handlers.put("/api/exports", exportRoutes::handleExports);
        handlers.put("/api/explain", inspectionRoutes::handleExplain);
        handlers.put("/api/analyze", inspectionRoutes::handleAnalyze);
        handlers.put("/api/demo", demoRoutes::handleDemo);
        handlers.put("/api/plugins", pluginRoutes::handlePlugins);
        handlers.put("/api/memory", memoryRoutes::handleMemory);
        handlers.put("/api/proof-status", proofRoutes::handleProofStatus);
        handlers.put("/api/proof-bridge", proofRoutes::handleProofBridge);
        handlers.put("/api/proof/jobs", proofRoutes::handleProofJobs);
        handlers.put("/api/benchmark", benchmarkRoutes::handleBenchmark);
        handlers.put("/api/didactic", didacticRoutes::handleDidactic);
        handlers.put("/api/inspect", inspectionRoutes::handleInspect);
        handlers.put("/api/representations", mathematicalWorkbenchRoutes::handleMatrixRepresentations);
        handlers.put("/api/pair-reductions", mathematicalWorkbenchRoutes::handlePairReductions);
        handlers.put("/api/certificate-demos", mathematicalWorkbenchRoutes::handleCertificateDemos);
        handlers.put("/api/discovery-domains", discoveryDomainRoutes::handleDiscoveryDomains);
        handlers.put("/api/rule-radar", ruleRadarHandler);
        handlers.put(
            RetainedDiscoveryRoutes.REPRESENTATION_RUN_CONTEXT,
            retainedDiscoveryRoutes::handleRepresentationDiscoveryRuns
        );

        this.handlers = java.util.Collections.unmodifiableMap(handlers);

    }

    private static Path defaultRepresentationRunDirectory() {
        String configured = System.getProperty(
            "regelsuche.discovery.runs.directory",
            ""
        ).trim();
        if (!configured.isEmpty()) {
            return Path.of(configured);
        }
        return Path.of(
            System.getProperty("user.home", "."),
            ".regelsuche",
            "discovery-runs"
        );
    }

    private static de.regelsuche.proof.ProofBridgeService defaultProofBridgeService(
        de.regelsuche.proof.ProofBridge bridge
    ) {
        return new de.regelsuche.proof.ProofBridgeService(bridge);
    }

    public void start() throws IOException {
        transport.start(handlers);
    }

    public void stop() {
        transport.stop();
        nativeSearchOperations.close();
        ruleRadarHandler.close();
    }

    public int boundPort() {
        return transport.boundPort();
    }

}
