package de.regelsuche.web;

import de.regelsuche.application.query.SearchMemoryJson;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.inventory.RuleInventoryRepository;
import de.regelsuche.json.JsonWriter;
import java.io.IOException;
import java.util.Map;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Read-only search memory and pruning views. */
final class MemoryRoutes {
    private final RuleInventoryRepository inventoryRepository;
    private final de.regelsuche.search.memory.SearchMemory searchMemory;

    MemoryRoutes(
        RuleInventoryRepository inventoryRepository,
        de.regelsuche.search.memory.SearchMemory searchMemory
    ) {
        this.inventoryRepository = inventoryRepository;
        this.searchMemory = searchMemory;
    }

    void handleMemory(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String suffix = path.substring("/api/memory".length()).replaceFirst("^/", "");
        de.regelsuche.json.JsonWriter w = new de.regelsuche.json.JsonWriter();
        switch (suffix) {
            case "states" -> {
                w.beginObject();
                w.property("size", searchMemory.table().size());
                w.array("entries", arr -> searchMemory.table().entries().forEach(e ->
                    arr.objectValue(inner -> {
                        inner.property("canonicalHash", e.canonicalHash());
                        inner.property("canonicalExpression", e.canonicalExpression());
                        inner.property("bestScore", e.bestScore());
                        inner.property("minDepthSeen", e.minDepthSeen());
                        inner.property("bestScoreDepth", e.bestScoreDepth());
                        inner.property("bestKnownPathId", e.bestKnownPathId());
                        inner.stringArray("reachedByRuleIds",
                            new java.util.ArrayList<>(e.reachedByRuleIds()));
                        inner.property("visitCount", e.visitCount());
                        inner.property("firstSeen", e.firstSeen().toString());
                        inner.property("lastSeen", e.lastSeen().toString());
                    })));
                w.endObject();
                sendJson(exchange, 200, w.toString());
            }
            case "pruning" -> sendJson(exchange, 200, SearchMemoryJson.renderPruningDecisionsJson(searchMemory));
            case "macros" -> {
                w.beginObject();
                w.array("macros", arr -> inventoryRepository.findAll().stream()
                    .filter(r -> r.occurrenceCount() > 0 || r.confidenceScore() > 0)
                    .forEach(r -> arr.objectValue(inner -> {
                        inner.property("id", r.id());
                        inner.property("leftPattern", r.leftPattern());
                        inner.property("rightPattern", r.rightPattern());
                        inner.property("occurrenceCount", r.occurrenceCount());
                        inner.property("confidenceScore", r.confidenceScore());
                        inner.property("averageImprovement", r.averageImprovement());
                        inner.stringArray("supportingPathIds", r.supportingPathIds());
                        inner.property("enabled", inventoryRepository.isEnabled(r.id()));
                    })));
                w.endObject();
                sendJson(exchange, 200, w.toString());
            }
            case "universal" -> {
                // Surfaces the top universal patterns + cross-task rule
                // coverage so the workbench UI can show "the moves that work
                // everywhere" — see GlobalMemoryService for the scoring rule.
                de.regelsuche.search.memory.GlobalMemoryService global =
                    new de.regelsuche.search.memory.GlobalMemoryService(searchMemory.table());
                java.time.Instant now = java.time.Instant.now();
                var topPatterns = global.topUniversalPatterns(20, now);
                java.util.Map<String, Integer> coverage = global.ruleCoverage();
                w.beginObject();
                w.property("size", searchMemory.table().size());
                w.array("patterns", arr -> topPatterns.forEach(entry ->
                    arr.objectValue(inner -> {
                        inner.property("canonicalHash", entry.canonicalHash());
                        inner.property("canonicalExpression", entry.canonicalExpression());
                        inner.property("universalityScore", global.universalityScore(entry, now));
                        inner.property("visitCount", entry.visitCount());
                        inner.property("bestScore", entry.bestScore());
                        inner.property("minDepthSeen", entry.minDepthSeen());
                        inner.property("bestScoreDepth", entry.bestScoreDepth());
                        inner.property("bestKnownPathId", entry.bestKnownPathId());
                        inner.stringArray("reachedByRuleIds",
                            new java.util.ArrayList<>(entry.reachedByRuleIds()));
                        inner.property("firstSeen", entry.firstSeen().toString());
                        inner.property("lastSeen", entry.lastSeen().toString());
                    })));
                w.array("ruleCoverage", arr -> coverage.forEach((ruleId, count) ->
                    arr.objectValue(inner -> {
                        inner.property("ruleId", ruleId);
                        inner.property("coverage", count);
                    })));
                w.endObject();
                sendJson(exchange, 200, w.toString());
            }
            case "" -> {
                w.beginObject();
                w.property("size", searchMemory.table().size());
                w.property("pruningDecisions", searchMemory.decisions().size());
                w.object("links", l -> {
                    l.property("states", "/api/memory/states");
                    l.property("pruning", "/api/memory/pruning");
                    l.property("macros", "/api/memory/macros");
                    l.property("universal", "/api/memory/universal");
                });
                w.endObject();
                sendJson(exchange, 200, w.toString());
            }
            default -> sendStatus(exchange, 404, "unknown memory endpoint: " + suffix);
        }
    }
}
