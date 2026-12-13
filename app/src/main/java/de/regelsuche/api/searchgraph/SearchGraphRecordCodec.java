package de.regelsuche.api.searchgraph;

import de.regelsuche.api.IdentityReportDto;
import de.regelsuche.api.PathReplayDto;
import de.regelsuche.discovery.TransformationStep;
import de.regelsuche.presentation.MathLayoutJsonWriter;
import de.regelsuche.json.JsonReader;
import de.regelsuche.json.JsonWriter;
import de.regelsuche.graph.replay.MacroMoveExpansion;
import de.regelsuche.validation.CandidateProofStatus;
import de.regelsuche.validation.CounterexampleSearchService;
import de.regelsuche.mining.MacroRuleCandidate;
import de.regelsuche.mining.RuleStatus;
import de.regelsuche.transform.RewriteKind;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * JSON codec for {@link SearchGraphRecord} (full session: graph, replays,
 * macro rules, identities, exports, timestamp, search profile, domains).
 *
 * <p>Self-contained: relies only on the project's tiny
 * {@link JsonWriter}/{@link JsonReader}, no external dependency.</p>
 */
public final class SearchGraphRecordCodec {

    private SearchGraphRecordCodec() {
    }

    // ============================================================ toJson
    public static String toJson(SearchGraphRecord record) {
        Objects.requireNonNull(record, "record");
        JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.property("id", record.id());
        writer.property("createdAt", record.createdAt().toString());
        writer.property("searchProfile", record.searchProfile());
        writer.stringArray("domains", record.domains());
        writer.object("graph", graph -> writeGraph(graph, record.graph()));
        writer.array("replays", w -> record.replays().forEach(replay -> w.objectValue(inner -> writeReplay(inner, replay))));
        writer.array("macroRules", w -> record.macroRules().forEach(macro -> w.objectValue(inner -> writeMacro(inner, macro))));
        writer.array("identities", w -> record.identities().forEach(identity -> w.objectValue(inner -> writeIdentity(inner, identity))));
        writer.object("exports", exports -> record.exports().forEach(exports::property));
        writer.endObject();
        return writer.toString();
    }

    private static void writeGraph(JsonWriter writer, SearchGraphDto dto) {
        writer.array("nodes", w -> dto.nodes().forEach(node -> w.objectValue(inner -> {
            inner.property("id", node.id());
            inner.property("expression", node.expression());
            inner.property("latex", node.latex());
            inner.property("expressionLatex", node.expressionLatex());
            MathLayoutJsonWriter.write(inner, "layout", node.layout());
            inner.property("score", node.score());
            inner.property("depth", node.depth());
            inner.property("visitedCount", node.visitedCount());
            inner.property("isBest", node.isBest());
            inner.property("isDeadEnd", node.isDeadEnd());
            inner.property("candidateStatus", node.candidateStatus().name());
            inner.property("clusterId", node.clusterId());
        })));
        writer.array("edges", w -> dto.edges().forEach(edge -> w.objectValue(inner -> {
            inner.property("from", edge.from());
            inner.property("to", edge.to());
            inner.property("ruleId", edge.ruleId());
            de.regelsuche.transform.RecordedExecution.writeOptional(inner, edge.execution());
            inner.property("ruleLatex", edge.ruleLatex());
            MathLayoutJsonWriter.write(inner, "layout", edge.layout());
            inner.property("ruleKind", edge.ruleKind().name());
            inner.property("scoreDelta", edge.scoreDelta());
            inner.stringArray("assumptions", edge.assumptions());
            inner.stringArray("pathIds", edge.pathIds());
            inner.property("equivalencePreserving", edge.equivalencePreserving());
            writeMacroExpansion(inner, edge.macroMoveExpansion());
        })));
        writer.array("clusters", w -> dto.clusters().forEach(cluster -> w.objectValue(inner -> {
            inner.property("id", cluster.id());
            inner.property("label", cluster.label());
            inner.property("type", cluster.type().name());
            inner.stringArray("nodeIds", cluster.nodeIds());
            inner.stringArray("supportingPathIds", cluster.supportingPathIds());
            inner.property("cohesionScore", cluster.cohesionScore());
        })));
        writer.object("stats", stats -> {
            SearchGraphStatsDto s = dto.stats();
            stats.property("nodesVisited", s.nodesVisited());
            stats.property("edgesGenerated", s.edgesGenerated());
            stats.property("deadEnds", s.deadEnds());
            stats.property("bestScore", s.bestScore());
            stats.property("averageBranchingFactor", s.averageBranchingFactor());
            stats.property("maxDepthReached", s.maxDepthReached());
            stats.object("ruleUsageFrequency", rules -> s.ruleUsageFrequency().forEach(rules::property));
            stats.stringArray("mostUsefulRules", s.mostUsefulRules());
            stats.property("candidateCount", s.candidateCount());
            stats.property("macroRuleCount", s.macroRuleCount());
            stats.property("searchSpaceSize", s.searchSpaceSize());
            stats.object("matchStats", match -> s.matchStats().forEach(match::property));
            stats.object("macroMoveUsage", macro -> {
                macro.property("timesConsidered", s.macroMoveUsage().timesConsidered());
                macro.property("timesApplied", s.macroMoveUsage().timesApplied());
                macro.property("timesImprovedScore", s.macroMoveUsage().timesImprovedScore());
                macro.property("averageCostReduction", s.macroMoveUsage().averageCostReduction());
                macro.stringArray("usefulForGoals", s.macroMoveUsage().usefulForGoals());
            });
            stats.property("memoryUsage", s.memoryUsage());
            stats.object("counterexampleStats", counterexamples -> {
                counterexamples.property("checked", s.counterexampleStats().checked());
                counterexamples.property("found", s.counterexampleStats().found());
            });
            stats.property("proofSuccessRate", s.proofSuccessRate());
            stats.object("artifactCounts", artifacts -> s.artifactCounts().forEach(artifacts::property));
        });
    }

    private static void writeReplay(JsonWriter writer, PathReplayDto replay) {
        writer.property("pathId", replay.pathId());
        writer.property("alignedDerivationLatex", replay.alignedDerivationLatex());
        writer.property("alignedDerivationLatexWithDiff", replay.alignedDerivationLatexWithDiff());
        MathLayoutJsonWriter.write(writer, "derivationLayout", replay.derivationLayout());
        writer.array("steps", w -> replay.steps().forEach(step -> w.objectValue(inner -> {
            inner.property("stepIndex", step.stepIndex());
            inner.property("fromExpression", step.fromExpression());
            inner.property("fromLatex", step.fromLatex());
            inner.property("toExpression", step.toExpression());
            inner.property("toLatex", step.toLatex());
            inner.property("ruleId", step.ruleId());
            de.regelsuche.transform.RecordedExecution.writeOptional(inner, step.execution());
            inner.property("ruleExplanation", step.ruleExplanation());
            inner.property("scoreDelta", step.scoreDelta());
            inner.property("equivalencePreserving", step.equivalencePreserving());
            inner.property("comparatorFlipped", step.comparatorFlipped());
            writeSpanArray(inner, "changedFromSpans", step.changedFromSpans());
            writeSpanArray(inner, "changedToSpans", step.changedToSpans());
            writeMacroExpansion(inner, step.macroMoveExpansion());
            MathLayoutJsonWriter.write(inner, "layout", step.layout());
        })));
    }

    private static void writeMacroExpansion(JsonWriter writer, MacroMoveExpansion expansion) {
        if (expansion == null) {
            writer.nullProperty("macroMoveExpansion");
            return;
        }
        writer.object("macroMoveExpansion", macro -> {
            macro.property("macroRuleId", expansion.macroRuleId());
            macro.property("fromExpression", expansion.fromExpression());
            macro.property("toExpression", expansion.toExpression());
            macro.stringArray("supportingPathIds", expansion.supportingPathIds());
            if (!expansion.assumptions().isEmpty()) macro.stringArray("assumptions", expansion.assumptions());
            macro.property("compressionRatio", expansion.compressionRatio());
            macro.property("expanded", expansion.expanded());
            macro.object("stats", stats -> {
                stats.property("timesConsidered", expansion.stats().timesConsidered());
                stats.property("timesApplied", expansion.stats().timesApplied());
                stats.property("timesImprovedScore", expansion.stats().timesImprovedScore());
                stats.property("averageCostReduction", expansion.stats().averageCostReduction());
                stats.stringArray("usefulForGoals", expansion.stats().usefulForGoals());
            });
            macro.array("atomicSteps", steps -> expansion.atomicSteps().forEach(step -> steps.objectValue(s -> {
                writeTransformationStep(s, step);
            })));
        });
    }

    private static void writeTransformationStep(JsonWriter writer, TransformationStep step) {
        writer.property("index", step.index());
        writer.property("beforeExpression", step.beforeExpression());
        writer.property("afterExpression", step.afterExpression());
        writer.property("ruleId", step.ruleId());
        writer.property("ruleKind", step.ruleKind().name());
        writer.property("scoreBefore", step.scoreBefore());
        writer.property("scoreAfter", step.scoreAfter());
        writer.property("equivalencePreserving", step.equivalencePreserving());
        writer.property("explanation", step.explanation());
        if (!step.assumptions().isEmpty()) writer.stringArray("assumptions", step.assumptions());
        de.regelsuche.transform.RecordedExecution.writeOptional(writer, step.execution());
        if (step.ruleRevision() != null) writer.property("ruleRevision", step.ruleRevision());
    }

    /**
     * Writes a list of {@code [start, length]} integer pairs as a JSON
     * array of two-element arrays. Used by the Stage 3 diff payload.
     */
    private static void writeSpanArray(JsonWriter writer, String key, List<int[]> spans) {
        writer.array(key, w -> {
            for (int[] span : spans) {
                int start = span.length > 0 ? span[0] : 0;
                int length = span.length > 1 ? span[1] : 0;
                w.arrayValue(inner -> inner.value(start).value(length));
            }
        });
    }

    private static void writeMacro(JsonWriter writer, MacroRuleCandidate macro) {
        writer.property("id", macro.id());
        writer.stringArray("ruleIdSequence", macro.ruleIdSequence());
        writer.property("occurrences", macro.occurrences());
        writer.property("leftPattern", macro.leftPattern());
        writer.property("rightPattern", macro.rightPattern());
        writer.property("compressionRatio", macro.compressionRatio());
        writer.property("proofStatus", macro.proofStatus().name());
        writer.stringArray("supportingTransformationIds", macro.supportingTransformationIds());
    }

    private static void writeIdentity(JsonWriter writer, IdentityReportDto identity) {
        writer.property("id", identity.id());
        writer.property("leftPattern", identity.leftPattern());
        writer.property("rightPattern", identity.rightPattern());
        writer.stringArray("ruleIdSequence", identity.ruleIdSequence());
        writer.property("occurrences", identity.occurrences());
        writer.property("compressionRatio", identity.compressionRatio());
        writer.property("proofStatus", identity.proofStatus().name());
        writer.property("knownRuleStatus", identity.knownRuleStatus().name());
        writer.stringArray("supportingTransformationIds", identity.supportingTransformationIds());
        if (identity.counterexampleStatus() != null) {
            writer.property("counterexampleStatus", identity.counterexampleStatus().name());
        }
        writer.stringArray("counterexampleAttemptedSources", identity.counterexampleAttemptedSources());
        writer.stringArray("inferredAssumptions", identity.inferredAssumptions());
        writer.property("counterexampleExplanation", identity.counterexampleExplanation());
    }

    // ============================================================ fromJson
    public static SearchGraphRecord fromJson(String json) {
        Objects.requireNonNull(json, "json");
        return fromMap(new JsonReader(json).readObject());
    }

    @SuppressWarnings("unchecked")
    public static SearchGraphRecord fromMap(Map<String, Object> root) {
        SearchGraphDto graph = readGraph(asMap(root.get("graph")));
        List<PathReplayDto> replays = readList(root.get("replays")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(SearchGraphRecordCodec::readReplay)
            .toList();
        List<MacroRuleCandidate> macros = readList(root.get("macroRules")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(SearchGraphRecordCodec::readMacro)
            .toList();
        List<IdentityReportDto> identities = readList(root.get("identities")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(SearchGraphRecordCodec::readIdentity)
            .toList();
        Map<String, String> exports = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : asMap(root.get("exports")).entrySet()) {
            exports.put(entry.getKey(), String.valueOf(entry.getValue()));
        }
        return new SearchGraphRecord(
            stringValue(root.get("id"), ""),
            parseInstant(root.get("createdAt"), Instant.EPOCH),
            stringValue(root.get("searchProfile"), ""),
            stringList(root.get("domains")),
            graph,
            replays,
            macros,
            identities,
            exports
        );
    }

    private static SearchGraphDto readGraph(Map<String, Object> values) {
        List<SearchGraphNodeDto> nodes = readList(values.get("nodes")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(m -> {
                return new SearchGraphNodeDto(
                    stringValue(m.get("id"), ""),
                    stringValue(m.get("expression"), ""),
                    stringValue(m.get("latex"), ""),
                    intValue(m.get("score"), 0),
                    intValue(m.get("depth"), 0),
                    intValue(m.get("visitedCount"), 0),
                    booleanValue(m.get("isBest"), false),
                    booleanValue(m.get("isDeadEnd"), false),
                    CandidateProofStatus.valueOf(stringValue(m.get("candidateStatus"), CandidateProofStatus.OBSERVED.name())),
                    stringValue(m.get("clusterId"), ""),
                    SearchExpression.classify(stringValue(m.get("expression"), "")),
                    m.get("expressionLatex") == null ? null : String.valueOf(m.get("expressionLatex"))
                );
            })
            .toList();
        List<SearchGraphEdgeDto> edges = readList(values.get("edges")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(m -> {
                String ruleId = stringValue(m.get("ruleId"), "");
                String ruleLatex = stringValue(m.get("ruleLatex"),
                    de.regelsuche.presentation.MathPresentation.DEFAULT.ruleLatex(ruleId));
                return new SearchGraphEdgeDto(
                    stringValue(m.get("from"), ""),
                    stringValue(m.get("to"), ""),
                    ruleId,
                    ruleLatex,
                    RewriteKind.valueOf(stringValue(m.get("ruleKind"), RewriteKind.NORMALIZE.name())),
                    intValue(m.get("scoreDelta"), 0),
                    stringList(m.get("assumptions")),
                    stringList(m.get("pathIds")),
                    booleanValue(m.get("equivalencePreserving"), true),
                    readMacroExpansion(m.get("macroMoveExpansion")),
                    de.regelsuche.transform.RecordedExecution.readOptional(m)
                );
            })
            .toList();
        List<SearchGraphClusterDto> clusters = readList(values.get("clusters")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(m -> new SearchGraphClusterDto(
                stringValue(m.get("id"), ""),
                stringValue(m.get("label"), ""),
                ClusterType.valueOf(stringValue(m.get("type"), ClusterType.RULE_USAGE.name())),
                stringList(m.get("nodeIds")),
                stringList(m.get("supportingPathIds")),
                doubleValue(m.get("cohesionScore"), 0.0)
            ))
            .toList();
        Map<String, Object> stats = asMap(values.get("stats"));
        Map<String, Integer> ruleUsage = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : asMap(stats.get("ruleUsageFrequency")).entrySet()) {
            ruleUsage.put(entry.getKey(), intValue(entry.getValue(), 0));
        }
        Map<String, Integer> matchStats = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : asMap(stats.get("matchStats")).entrySet()) {
            matchStats.put(entry.getKey(), intValue(entry.getValue(), 0));
        }
        Map<String, Integer> artifactCounts = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : asMap(stats.get("artifactCounts")).entrySet()) {
            artifactCounts.put(entry.getKey(), intValue(entry.getValue(), 0));
        }
        Map<String, Object> macroMoveUsage = asMap(stats.get("macroMoveUsage"));
        Map<String, Object> counterexampleStats = asMap(stats.get("counterexampleStats"));
        SearchGraphStatsDto statsDto = new SearchGraphStatsDto(
            intValue(stats.get("nodesVisited"), 0),
            intValue(stats.get("edgesGenerated"), 0),
            intValue(stats.get("deadEnds"), 0),
            intValue(stats.get("bestScore"), 0),
            doubleValue(stats.get("averageBranchingFactor"), 0.0),
            intValue(stats.get("maxDepthReached"), 0),
            ruleUsage,
            stringList(stats.get("mostUsefulRules")),
            intValue(stats.get("candidateCount"), 0),
            intValue(stats.get("macroRuleCount"), 0),
            intValue(stats.get("searchSpaceSize"), 0),
            matchStats,
            new SearchGraphStatsDto.MacroMoveUsage(
                intValue(macroMoveUsage.get("timesConsidered"), 0),
                intValue(macroMoveUsage.get("timesApplied"), 0),
                intValue(macroMoveUsage.get("timesImprovedScore"), 0),
                doubleValue(macroMoveUsage.get("averageCostReduction"), 0.0),
                stringList(macroMoveUsage.get("usefulForGoals"))
            ),
            longValue(stats.get("memoryUsage"), 0L),
            new SearchGraphStatsDto.CounterexampleStats(
                intValue(counterexampleStats.get("checked"), 0),
                intValue(counterexampleStats.get("found"), 0)
            ),
            doubleValue(stats.get("proofSuccessRate"), 0.0),
            artifactCounts
        );
        return new SearchGraphDto(nodes, edges, clusters, statsDto);
    }

    private static MacroMoveExpansion readMacroExpansion(Object raw) {
        if (raw == null) return null;
        var values = asMap(raw);
        var stats = asMap(values.get("stats"));
        List<TransformationStep> steps = readList(values.get("atomicSteps")).stream()
            .map(SearchGraphRecordCodec::asMap).map(step -> new TransformationStep(
                intValue(step.get("index"), 0), stringValue(step.get("beforeExpression"), ""),
                stringValue(step.get("afterExpression"), ""), stringValue(step.get("ruleId"), ""),
                RewriteKind.valueOf(stringValue(step.get("ruleKind"), RewriteKind.NORMALIZE.name())),
                intValue(step.get("scoreBefore"), 0), intValue(step.get("scoreAfter"), 0),
                booleanValue(step.get("equivalencePreserving"), true), stringValue(step.get("explanation"), ""),
                stringList(step.get("assumptions")), de.regelsuche.transform.RecordedExecution.readOptional(step),
                stringValue(step.get("ruleRevision"), null))).toList();
        return new MacroMoveExpansion(stringValue(values.get("macroRuleId"), ""),
            stringValue(values.get("fromExpression"), ""), stringValue(values.get("toExpression"), ""),
            steps, stringList(values.get("supportingPathIds")), stringList(values.get("assumptions")),
            doubleValue(values.get("compressionRatio"), 1), booleanValue(values.get("expanded"), false),
            new de.regelsuche.graph.replay.MacroMoveStatistics(intValue(stats.get("timesConsidered"), 0),
                intValue(stats.get("timesApplied"), 0), intValue(stats.get("timesImprovedScore"), 0),
                doubleValue(stats.get("averageCostReduction"), 0), stringList(stats.get("usefulForGoals"))));
    }

    private static PathReplayDto readReplay(Map<String, Object> values) {
        List<PathReplayDto.ReplayStep> steps = readList(values.get("steps")).stream()
            .map(SearchGraphRecordCodec::asMap)
            .map(m -> {
                return new PathReplayDto.ReplayStep(
                    intValue(m.get("stepIndex"), 0),
                    stringValue(m.get("fromExpression"), ""),
                    stringValue(m.get("fromLatex"), ""),
                    stringValue(m.get("toExpression"), ""),
                    stringValue(m.get("toLatex"), ""),
                    stringValue(m.get("ruleId"), ""),
                    stringValue(m.get("ruleExplanation"), ""),
                    intValue(m.get("scoreDelta"), 0),
                    booleanValue(m.get("equivalencePreserving"), true),
                    booleanValue(m.get("comparatorFlipped"),
                        de.regelsuche.presentation.MathPresentation.detectComparatorFlip(
                            stringValue(m.get("ruleId"), ""),
                            stringValue(m.get("fromExpression"), ""),
                            stringValue(m.get("toExpression"), ""))),
                    readSpanList(m.get("changedFromSpans")),
                    readSpanList(m.get("changedToSpans")),
                    readMacroExpansion(m.get("macroMoveExpansion")),
                    de.regelsuche.transform.RecordedExecution.readOptional(m)
                );
            })
            .toList();
        String pathId = stringValue(values.get("pathId"), "?");
        Object persisted = values.get("alignedDerivationLatex");
        Object persistedDiff = values.get("alignedDerivationLatexWithDiff");
        String alignedPlain = persisted instanceof String s && !s.isBlank() ? s : null;
        String alignedDiff = persistedDiff instanceof String d && !d.isBlank() ? d : null;
        if (alignedPlain != null && alignedDiff != null) {
            return new PathReplayDto(pathId, steps, alignedPlain, alignedDiff);
        }
        if (alignedPlain != null) {
            return new PathReplayDto(pathId, steps, alignedPlain);
        }
        return new PathReplayDto(pathId, steps);
    }

    /** Read a list of {@code [start, length]} pairs back into {@code int[]} spans. */
    private static List<int[]> readSpanList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<int[]> out = new ArrayList<>(list.size());
        for (Object element : list) {
            if (!(element instanceof List<?> pair) || pair.size() < 2) {
                continue;
            }
            int start = intValue(pair.get(0), 0);
            int length = intValue(pair.get(1), 0);
            out.add(new int[] { start, length });
        }
        return out;
    }

    private static MacroRuleCandidate readMacro(Map<String, Object> values) {
        return new MacroRuleCandidate(
            stringValue(values.get("id"), "?"),
            stringList(values.get("ruleIdSequence")),
            intValue(values.get("occurrences"), 0),
            stringValue(values.get("leftPattern"), ""),
            stringValue(values.get("rightPattern"), ""),
            doubleValue(values.get("compressionRatio"), 0.0),
            CandidateProofStatus.valueOf(stringValue(values.get("proofStatus"), CandidateProofStatus.OBSERVED.name())),
            stringList(values.get("supportingTransformationIds"))
        );
    }

    private static IdentityReportDto readIdentity(Map<String, Object> values) {
        return new IdentityReportDto(
            stringValue(values.get("id"), "?"),
            stringValue(values.get("leftPattern"), ""),
            stringValue(values.get("rightPattern"), ""),
            stringList(values.get("ruleIdSequence")),
            intValue(values.get("occurrences"), 0),
            doubleValue(values.get("compressionRatio"), 0.0),
            CandidateProofStatus.valueOf(stringValue(values.get("proofStatus"), CandidateProofStatus.OBSERVED.name())),
            RuleStatus.valueOf(stringValue(values.get("knownRuleStatus"), RuleStatus.NEW.name())),
            stringList(values.get("supportingTransformationIds")),
            statusValue(values.get("counterexampleStatus")),
            stringList(values.get("counterexampleAttemptedSources")),
            stringList(values.get("inferredAssumptions")),
            stringValue(values.get("counterexampleExplanation"), "")
        );
    }

    private static CounterexampleSearchService.Status statusValue(Object raw) {
        String value = stringValue(raw, "");
        return value.isBlank() ? null : CounterexampleSearchService.Status.valueOf(value);
    }

    // ============================================================ helpers

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object raw) {
        if (raw == null) {
            return Map.of();
        }
        if (raw instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new IllegalArgumentException("Expected object, got " + raw);
    }

    private static List<Object> readList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (raw instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        throw new IllegalArgumentException("Expected array, got " + raw);
    }

    private static List<String> stringList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        throw new IllegalArgumentException("Expected array of strings, got " + raw);
    }

    private static String stringValue(Object raw, String fallback) {
        return raw == null ? fallback : String.valueOf(raw);
    }

    private static int intValue(Object raw, int fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(raw));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static long longValue(Object raw, long fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(raw));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static double doubleValue(Object raw, double fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(raw));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static boolean booleanValue(Object raw, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(String.valueOf(raw));
    }

    private static Instant parseInstant(Object raw, Instant fallback) {
        if (raw == null) {
            return fallback;
        }
        try {
            return Instant.parse(String.valueOf(raw));
        } catch (RuntimeException ex) {
            return fallback;
        }
    }
}
