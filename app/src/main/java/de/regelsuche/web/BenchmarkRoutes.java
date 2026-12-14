package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.json.JsonWriter;
import java.io.IOException;
import java.util.List;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Benchmark results with explicit quality and availability fields. */
final class BenchmarkRoutes {
    void handleBenchmark(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendStatus(exchange, 405, "method not allowed");
            return;
        }
        long started = System.nanoTime();
        var suite = new de.regelsuche.benchmark.BenchmarkSuite();
        List<de.regelsuche.benchmark.BenchmarkScenarioResult> results = suite.runAll();
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000L;
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("elapsedMillis", elapsedMillis);
        writer.array("scenarios", scenarios -> results.forEach(scenario ->
            scenarios.objectValue(s -> {
                s.property("name", scenario.name());
                s.array("results", rows -> scenario.results().forEach(row ->
                    rows.objectValue(r -> {
                        r.property("strategy", row.strategyName());
                        r.property("expression", row.expression());
                        r.property("exploredStates", row.exploredStates());
                        r.property("visitedStates", row.visitedStates());
                        r.property("bestImprovement", row.bestImprovement());
                        r.property("shortestImprovingDepth", row.shortestImprovingDepth());
                        r.property("expandedSteps", row.expandedSteps());
                        r.property("distinctRules", row.distinctRules());
                        r.property("elapsedMillis", row.elapsedMillis());
                        r.property("proofStatus", row.proofStatus().name());
                        r.property("found", row.found());
                        // Quality metrics ("Ampelstatus" surface).
                        if (row.expectedResultMatched() != null) {
                            r.property("expectedResultMatched", row.expectedResultMatched());
                        } else {
                            r.nullProperty("expectedResultMatched");
                        }
                        r.property("prunedStates", row.prunedStates());
                        r.property("eGraphClasses", row.eGraphClasses());
                        r.property("eGraphNodes", row.eGraphNodes());
                        r.property("classesScanned", row.classesScanned());
                        r.property("nodesScanned", row.nodesScanned());
                        r.property("candidateClassesSkipped", row.candidateClassesSkipped());
                        r.property("matchesFound", row.matchesFound());
                        r.property("matcherCacheHits", row.matcherCacheHits());
                        r.property("matcherCacheMisses", row.matcherCacheMisses());
                        r.property("saturationIterations", row.saturationIterations());
                        r.property("rulesFired", row.rulesFired());
                        r.nullProperty("saturationSavings");
                        r.property("saturationSavingsStatus", row.saturationSavingsStatus());
                        r.property("saturationSavingsReason", row.saturationSavingsReason());
                        r.property("learnedRuleUsed", row.learnedRuleUsed());
                        r.property("exportBundleValid", row.exportBundleValid());
                        r.property("quality", row.qualityLabel());
                    })));
            })));
        writer.endObject();
        sendJson(exchange, 200, writer.toString());
    }
}
