package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.graph.ExpressionGraphStore;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.json.JsonWriter;
import de.regelsuche.mining.KnownRuleRepository;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchProfile;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import static de.regelsuche.web.HistoricalDemoReplayState.writeConstructionSummary;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Demo execution and its existing workbench JSON contract. */
final class DemoRoutes {
    private final ExpressionGraphStore graphStore;
    private final RuleInventoryRepository inventoryRepository;
    private final de.regelsuche.search.memory.SearchMemory searchMemory;
    private final de.regelsuche.proof.ProofBridgeService leanProofBridgeService;
    private final HistoricalDemoReplayState historicalReplay;

    DemoRoutes(
        ExpressionGraphStore graphStore,
        RuleInventoryRepository inventoryRepository,
        de.regelsuche.search.memory.SearchMemory searchMemory,
        de.regelsuche.proof.ProofBridgeService leanProofBridgeService,
        HistoricalDemoReplayState historicalReplay
    ) {
        this.graphStore = graphStore;
        this.inventoryRepository = inventoryRepository;
        this.searchMemory = searchMemory;
        this.leanProofBridgeService = leanProofBridgeService;
        this.historicalReplay = historicalReplay;
    }

    void handleDemo(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/demo".length()).replaceFirst("^/", "");
        if (suffix.isEmpty()) {
            // List all available demos.
            JsonWriter writer = new JsonWriter();
            writer.beginObject();
            writer.array("demos", arr -> de.regelsuche.demo.DemoCatalog.all().values().forEach(demo ->
                arr.objectValue(inner -> {
                    inner.property("id", demo.id());
                    inner.property("title", demo.title());
                    inner.property("description", demo.description());
                    inner.property("expression", demo.expression());
                    inner.property("inputType", demo.inputType().name());
                    inner.property("profile", demo.profileName());
                    inner.property("expectedHighlight", demo.expectedHighlight());
                    inner.property("expectedResultExpression", demo.expectedResultExpression());
                    inner.property("domain", demo.domain());
                })));
            writer.endObject();
            sendJson(exchange, 200, writer.toString());
            return;
        }
        de.regelsuche.demo.DemoCatalog.Demo demo = de.regelsuche.demo.DemoCatalog.byId(suffix);
        if (demo == null) {
            sendStatus(exchange, 404, "unknown demo: " + suffix);
            return;
        }
        String method = exchange.getRequestMethod();
        if (!"GET".equalsIgnoreCase(method) && !"POST".equalsIgnoreCase(method)) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        if ("macro-learning".equals(demo.id()) && "POST".equalsIgnoreCase(method)) {
            sendJson(exchange, 200, runMacroLearningDemo());
            return;
        }
        de.regelsuche.demo.DemoService demoService =
            new de.regelsuche.demo.DemoService(graphStore,
                new de.regelsuche.transform.AstRewriteTransformationEngine(
                    de.regelsuche.demo.DemoRuleSet.rules()),
                searchMemory);
        demoService.useProofBridge(leanProofBridgeService);
        de.regelsuche.demo.DemoService.DemoRunResult result = demoService.run(demo);
        if (result.constructionSummary() != null && result.selectedPath() != null) {
            historicalReplay.latest = new HistoricalDemoReplayState.HistoricalDemoReplay(result.selectedPath().id(), result.constructionSummary());
        }
        sendJson(exchange, 200, renderDemoBundle(result));
    }

    private String runMacroLearningDemo() {
        String[] expressions = {"(x+1)^2", "(x+2)^2", "(x+3)^2", "(x+7)^2"};
        de.regelsuche.learning.MacroRuleLearningService learner =
            new de.regelsuche.learning.MacroRuleLearningService(inventoryRepository);
        de.regelsuche.canonical.ExpressionCanonicalizer canonicalizer =
            new de.regelsuche.canonical.ExpressionCanonicalizer();
        de.regelsuche.scoring.ExpressionScorer scorer = new de.regelsuche.scoring.ExpressionScorer();
        de.regelsuche.transform.TransformationEngine engine =
            new de.regelsuche.transform.AstRewriteTransformationEngine(
                de.regelsuche.demo.DemoRuleSet.rules());
        de.regelsuche.equivalence.SymPyEquivalenceService equivalence =
            new de.regelsuche.equivalence.SymPyEquivalenceService();
        List<java.util.Map<String, Object>> stepReports = new java.util.ArrayList<>();
        List<de.regelsuche.mining.SuccessfulTransformationPath> aggregated = new java.util.ArrayList<>();
        long firstRunSteps = -1, firstRunMillis = -1, lastRunSteps = -1, lastRunMillis = -1;
        boolean usedLearnedRule = false;
        double lastConfidence = 0.0;
        List<Double> confidenceTrace = new java.util.ArrayList<>();
        for (int i = 0; i < expressions.length; i++) {
            String expr = expressions[i];
            long t0 = System.nanoTime();
            String root = canonicalizer.canonicalize(expr);
            de.regelsuche.scoring.ExpressionScore before = scorer.score(root);
            de.regelsuche.search.SearchProfile profile = de.regelsuche.search.SearchProfile.DISCOVERY_PLUS;
            de.regelsuche.search.strategy.SearchProblem problem =
                new de.regelsuche.search.strategy.SearchProblem(
                    root, engine, scorer, canonicalizer, profile.heuristic())
                    .withMemory(searchMemory);
            List<de.regelsuche.search.strategy.SearchState> states =
                profile.newStrategy().search(problem);
            long elapsed = (System.nanoTime() - t0) / 1_000_000L;
            int stepsOnBest = 0;
            de.regelsuche.search.strategy.SearchState best = null;
            boolean usedLearnedHere = false;
            for (de.regelsuche.search.strategy.SearchState s : states) {
                if (s.depth() == 0 || !equivalence.areEquivalent(root, s.expression())) {
                    continue;
                }
                if (best == null || s.depth() < best.depth()) {
                    best = s;
                }
                aggregated.add(new de.regelsuche.mining.SuccessfulTransformationPath(
                    "macro-" + i + "-d" + s.depth() + "-" + Integer.toHexString(s.canonicalHash().hashCode()),
                    root, s.expression(), s.path(), s.appliedRuleIds(),
                    before, s.score(), true, "macro-demo",
                    java.util.Map.of("variable", "x")));
                for (String rid : s.appliedRuleIds()) {
                    if (rid != null && rid.startsWith("macro_")) {
                        usedLearnedHere = true;
                    }
                }
            }
            if (best != null) {
                stepsOnBest = best.appliedRuleIds().size();
            }
            de.regelsuche.learning.MacroLearningResult learning = learner.learn(aggregated);
            double confidence = learning.touchedRules().isEmpty()
                ? 0.0 : learning.touchedRules().get(0).confidenceScore();
            confidenceTrace.add(confidence);
            lastConfidence = confidence;
            if (i == 0) {
                firstRunSteps = stepsOnBest;
                firstRunMillis = elapsed;
            }
            if (i == expressions.length - 1) {
                lastRunSteps = stepsOnBest;
                lastRunMillis = elapsed;
                usedLearnedRule = usedLearnedHere;
            }
            stepReports.add(java.util.Map.of(
                "index", i,
                "expression", expr,
                "stepCount", stepsOnBest,
                "elapsedMillis", elapsed,
                "confidenceScore", confidence,
                "learnedRulesActive", inventoryRepository.findEnabled().stream()
                    .filter(r -> r.id().startsWith("macro_")).count()
            ));
        }
        de.regelsuche.json.JsonWriter w = new de.regelsuche.json.JsonWriter();
        w.beginObject();
        w.property("id", "macro-learning");
        w.property("title", de.regelsuche.demo.DemoCatalog.byId("macro-learning").title());
        w.property("usedLearnedRule", usedLearnedRule);
        w.property("finalConfidenceScore", lastConfidence);
        w.array("confidenceTrace", arr -> confidenceTrace.forEach(v -> arr.value(v.toString())));
        final long fSteps = firstRunSteps, fMs = firstRunMillis;
        final long lSteps = lastRunSteps, lMs = lastRunMillis;
        w.object("speedup", s -> {
            s.property("firstRunSteps", fSteps);
            s.property("firstRunMillis", fMs);
            s.property("lastRunSteps", lSteps);
            s.property("lastRunMillis", lMs);
        });
        w.array("steps", arr -> stepReports.forEach(rep -> arr.objectValue(inner -> {
            inner.property("index", (int) rep.get("index"));
            inner.property("expression", (String) rep.get("expression"));
            inner.property("stepCount", (int) rep.get("stepCount"));
            inner.property("elapsedMillis", (long) rep.get("elapsedMillis"));
            inner.property("confidenceScore", (double) rep.get("confidenceScore"));
            inner.property("learnedRulesActive", (long) rep.get("learnedRulesActive"));
        })));
        w.endObject();
        return w.toString();
    }

    private String renderDemoBundle(de.regelsuche.demo.DemoService.DemoRunResult result) {
        de.regelsuche.demo.DemoCatalog.Demo demo = result.demo();
        var macros = new de.regelsuche.mining.MacroRuleMiner().mine(graphStore.discoveredTransformations());
        var known = new de.regelsuche.mining.KnownRuleRepository();
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("id", demo.id());
        writer.property("title", demo.title());
        writer.property("description", demo.description());
        writer.property("expression", demo.expression());
        // Stage 4+: ship a LaTeX rendering of the raw user expression
        // alongside the original ASCII string so the front-end demo banner
        // and "Eingabe" cells can typeset it via KaTeX instead of falling
        // back to a hand-styled ASCII fragment with literal `^`, `*`, `/`.
        String expressionLatex =
            de.regelsuche.presentation.MathPresentation.DEFAULT.latex(demo.expression());
        if (!expressionLatex.isEmpty()) {
            writer.property("expressionLatex", expressionLatex);
        }
        writer.property("inputType", demo.inputType().name());
        writer.property("profile", demo.profileName());
        writer.property("expectedHighlight", demo.expectedHighlight());
        writer.property("expectedResultExpression", demo.expectedResultExpression());
        writer.property("domain", demo.domain());
        writer.property("expressionType", result.expressionType().name());
        writer.property("comparatorFlipped", result.comparatorFlipped());
        if (!result.inputLatex().isEmpty()) {
            writer.property("inputLatex", result.inputLatex());
        }
        if (!result.resultLatex().isEmpty()) {
            writer.property("resultLatex", result.resultLatex());
        }
        if (result.constructionSummary() != null) {
            writeConstructionSummary(writer, result.constructionSummary());
        }
        if (result.proofOutcome() != null) {
            writer.object("proofOutcome", po -> {
                var outcome = result.proofOutcome();
                po.property("proofStatus", outcome.candidate().proofStatus().name());
                if (outcome.execution() != null) {
                    po.property("proverStatus", outcome.execution().status().name());
                    po.property("exitCode", outcome.execution().exitCode());
                    po.property("stdout", outcome.execution().stdout());
                    po.property("stderr", outcome.execution().stderr());
                    po.property("elapsedMillis", outcome.execution().durationMillis());
                }
                if (outcome.attempt() != null) {
                    po.property("artifact", outcome.attempt().artifact());
                    po.property("tool", outcome.attempt().tool());
                }
            });
        }
        writer.property("canonicalTargetExpression",
            result.canonicalTargetExpression() == null ? "" : result.canonicalTargetExpression());
        writer.property("rootExpression", result.rootExpression());
        writer.property("targetReached", result.targetReached());
        writer.stringArray("assumptions", result.assumptions());
        writer.object("metrics", m -> {
            m.property("nodes", result.nodesSaved());
            m.property("edges", result.edgesSaved());
            m.property("pathsDiscovered", result.pathsDiscovered());
            m.property("elapsedMillis", result.elapsedMillis());
            m.property("identitiesFound", macros.size());
            m.property("appliedRuleCount", result.appliedRuleIds().size());
        });
        writePath(writer, "selectedPath", result.selectedPath());
        writePath(writer, "bestPath", result.bestPath());
        writePath(writer, "targetPath", result.targetPath());
        writer.array("identities", arr -> macros.forEach(macro ->
            arr.objectValue(inner -> {
                inner.property("id", macro.id());
                inner.property("leftPattern", macro.leftPattern());
                inner.property("rightPattern", macro.rightPattern());
                // Stage 4+: KaTeX-ready LaTeX of the pattern endpoints so
                // the identities list in the demo summary can render the
                // pattern visually instead of as raw `*`/`^` ASCII.
                String leftPatternLatex = de.regelsuche.presentation.MathPresentation.DEFAULT
                    .latex(macro.leftPattern());
                String rightPatternLatex = de.regelsuche.presentation.MathPresentation.DEFAULT
                    .latex(macro.rightPattern());
                if (!leftPatternLatex.isEmpty()) {
                    inner.property("leftPatternLatex", leftPatternLatex);
                }
                if (!rightPatternLatex.isEmpty()) {
                    inner.property("rightPatternLatex", rightPatternLatex);
                }
                inner.property("occurrences", macro.occurrences());
                inner.property("compressionRatio", macro.compressionRatio());
                inner.property("proofStatus", macro.proofStatus().name());
                inner.property("knownRuleStatus",
                    known.statusFor(macro.leftPattern(), macro.rightPattern()).name());
                inner.property("domain",
                    new de.regelsuche.mining.MacroDomainInferrer().inferDomain(macro));
            })));
        writer.object("links", l -> {
            l.property("searchGraph", "/api/search-graph");
            l.property("semanticSearchGraph", "/api/search-graph/semantic");
            l.property("paths", "/api/paths");
            l.property("identities", "/api/identities");
            l.property("candidates", "/api/candidates");
            l.property("inventory", "/api/inventory");
            l.property("reportMarkdown", "/api/exports/search-analysis-report.md");
            l.property("reportLatex", "/api/exports/search-analysis-report.tex");
            l.property("reportJson", "/api/exports/search-analysis-report.json");
            l.property("searchGraphMermaid", "/api/exports/search-graph.mmd");
            l.property("searchGraphGraphMl", "/api/exports/search-graph.graphml");
            l.property("reportBundleZip", "/api/exports/bundle.zip");
            l.property("analyzeMove", "/api/analyze/move?expression=" + demo.expression());
        });
        writer.endObject();
        return writer.toString();
    }

    private static void writePath(JsonWriter writer, String key,
                                  de.regelsuche.discovery.DiscoveredTransformation path) {
        if (path == null) {
            writer.nullProperty(key);
            return;
        }
        // Use the central MathPresentation so the LaTeX rendering goes
        // through the AST-based renderer (with safe fallback) rather than
        // raw string concatenation.
        de.regelsuche.presentation.MathPresentation latex = de.regelsuche.presentation.MathPresentation.DEFAULT;
        writer.object(key, b -> {
            b.property("id", path.id());
            b.property("originalExpression", path.originalExpression());
            b.property("improvedExpression", path.improvedExpression());
            // Stage 4+: dedicated LaTeX fields for the path endpoints so
            // the front-end can typeset the demo-summary banner and the
            // "Treffer (selectedPath)" row with KaTeX instead of ASCII.
            String originalLatex = latex.latex(path.originalExpression());
            String improvedLatex = latex.latex(path.improvedExpression());
            if (!originalLatex.isEmpty()) {
                b.property("originalExpressionLatex", originalLatex);
            }
            if (!improvedLatex.isEmpty()) {
                b.property("improvedExpressionLatex", improvedLatex);
            }
            b.property("totalImprovement", path.totalImprovement());
            b.property("steps", path.steps().size());
            b.property("proofStatus", path.validationStatus().name());
            b.array("stepDetails", arr -> path.steps().forEach(step ->
                arr.objectValue(s -> {
                    s.property("index", step.index());
                    s.property("beforeExpression", step.beforeExpression());
                    s.property("afterExpression", step.afterExpression());
                    // Stage 4+: matching LaTeX fields per step so the
                    // best-move block and replay views can KaTeX-typeset
                    // before/after expressions without a client-side
                    // ASCII fallback.
                    String beforeLatex = latex.latex(step.beforeExpression());
                    String afterLatex = latex.latex(step.afterExpression());
                    if (!beforeLatex.isEmpty()) {
                        s.property("beforeLatex", beforeLatex);
                    }
                    if (!afterLatex.isEmpty()) {
                        s.property("afterLatex", afterLatex);
                    }
                    s.property("ruleId", step.ruleId());
                    s.property("ruleKind", step.ruleKind().name());
                    s.property("scoreBefore", step.scoreBefore());
                    s.property("scoreAfter", step.scoreAfter());
                    s.property("equivalencePreserving", step.equivalencePreserving());
                })));
        });
    }
}
