package de.regelsuche.application.query;

import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.graph.ExpressionGraphStore;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Queries over retained transformations and their exact replay edges, independent of HTTP. */
public final class WorkbenchGraphQueries {
    private final ExpressionGraphStore graphStore;

    public WorkbenchGraphQueries(ExpressionGraphStore graphStore) {
        this.graphStore = graphStore;
    }

    public List<de.regelsuche.search.SimplificationSuccess> successesFromGraph() {
        // Build SimplificationSuccess records from the discovered transformations
        // we already have in the graph store. This avoids needing a running search
        // service to render /api/search-graph after the fact.
        java.util.List<de.regelsuche.search.SimplificationSuccess> result = new java.util.ArrayList<>();
        for (de.regelsuche.discovery.DiscoveredTransformation transformation : graphStore.discoveredTransformations()) {
            result.add(new de.regelsuche.search.SimplificationSuccess(
                transformation.originalExpression(),
                transformation.improvedExpression(),
                transformation.steps().isEmpty() ? "" : transformation.steps().getLast().ruleId(),
                transformation.steps().size(),
                transformation.totalImprovement(),
                transformation.discoveredAt()
            ));
        }
        return result;
    }

    public java.util.Map<Integer, de.regelsuche.graph.replay.MacroMoveExpansion> macroExpansionsFor(
        de.regelsuche.discovery.DiscoveredTransformation path
    ) {
        MacroExpansionIndex index = macroExpansionIndex();
        java.util.Map<Integer, de.regelsuche.graph.replay.MacroMoveExpansion> byStep = new java.util.LinkedHashMap<>();
        for (de.regelsuche.discovery.TransformationStep step : path.steps()) {
            de.regelsuche.graph.replay.MacroMoveExpansion expansion = index.find(path.id(), step);
            if (expansion != null) {
                byStep.put(step.index(), expansion);
            }
        }
        return byStep;
    }

    private MacroExpansionIndex macroExpansionIndex() {
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> byPathAndDepth =
            new java.util.HashMap<>();
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> byPath =
            new java.util.HashMap<>();
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> relaxed =
            new java.util.HashMap<>();
        for (de.regelsuche.graph.GraphEdge edge : graphStore.snapshot().edges()) {
            de.regelsuche.graph.replay.MacroMoveExpansion expansion = edge.macroMoveExpansion();
            if (expansion == null) {
                continue;
            }
            byPathAndDepth.computeIfAbsent(
                ReplayMacroExpansionKey.of(edge, edge.pathId(), edge.depth()),
                key -> new java.util.ArrayList<>()
            ).add(expansion);
            byPath.computeIfAbsent(
                ReplayMacroExpansionKey.of(edge, edge.pathId(), null),
                key -> new java.util.ArrayList<>()
            ).add(expansion);
            relaxed.computeIfAbsent(
                ReplayMacroExpansionKey.of(edge, "", null),
                key -> new java.util.ArrayList<>()
            ).add(expansion);
        }
        return new MacroExpansionIndex(byPathAndDepth, byPath, relaxed);
    }

    private static de.regelsuche.graph.replay.MacroMoveExpansion uniqueOrNull(
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> index,
        ReplayMacroExpansionKey key
    ) {
        java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion> matches = index.get(key);
        return matches != null && matches.size() == 1 ? matches.getFirst() : null;
    }

    public de.regelsuche.api.searchgraph.SearchGraphDto buildSearchGraph() {
        var transformations = graphStore.discoveredTransformations();
        var macros = new de.regelsuche.mining.MacroRuleMiner().mine(transformations);
        return new de.regelsuche.api.searchgraph.SearchGraphAssembler().assemble(
            graphStore.snapshot(),
            successesFromGraph(),
            graphStore.ruleCandidates(),
            macros.size(),
            transformations
        );
    }

    public de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphDto buildSemanticSearchGraph(
        de.regelsuche.api.searchgraph.semantic.SemanticGraphViewMode mode,
        de.regelsuche.api.searchgraph.semantic.SemanticMacroStepDisplay showMacroSteps,
        boolean showLowSignal,
        boolean showAlternatives,
        boolean showVariants,
        int maxAlternatives,
        int maxVariantsPerCluster,
        String pathId
    ) {
        var transformations = graphStore.discoveredTransformations();
        var rawGraph = buildSearchGraph();
        var selectedTransformations = selectSemanticTransformations(transformations, pathId);
        var macroRules = new de.regelsuche.mining.MacroRuleMiner().mine(selectedTransformations);
        return new de.regelsuche.api.searchgraph.semantic.SemanticSearchGraphAssembler().assemble(
            rawGraph,
            selectedTransformations,
            macroRules,
            mode,
            showMacroSteps,
            showLowSignal,
            showAlternatives,
            showVariants,
            maxAlternatives,
            maxVariantsPerCluster
        );
    }

    private List<de.regelsuche.discovery.DiscoveredTransformation> selectSemanticTransformations(
        List<de.regelsuche.discovery.DiscoveredTransformation> transformations,
        String pathId
    ) {
        if (pathId == null || pathId.isBlank()) {
            return transformations;
        }
        var selected = transformations.stream()
            .filter(transformation -> pathId.equals(transformation.id()))
            .toList();
        if (selected.isEmpty()) {
            return List.of();
        }
        return selected;
    }

    private record MacroExpansionIndex(
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> byPathAndDepth,
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> byPath,
        java.util.Map<ReplayMacroExpansionKey, java.util.List<de.regelsuche.graph.replay.MacroMoveExpansion>> relaxed
    ) {
        private de.regelsuche.graph.replay.MacroMoveExpansion find(
            String pathId,
            de.regelsuche.discovery.TransformationStep step
        ) {
            de.regelsuche.graph.replay.MacroMoveExpansion exact = uniqueOrNull(
                byPathAndDepth,
                ReplayMacroExpansionKey.of(step, pathId + "#" + step.index(), step.index())
            );
            if (exact != null) {
                return exact;
            }
            de.regelsuche.graph.replay.MacroMoveExpansion pathOnly = uniqueOrNull(
                byPath,
                ReplayMacroExpansionKey.of(step, pathId + "#" + step.index(), null)
            );
            if (pathOnly != null) {
                return pathOnly;
            }
            de.regelsuche.graph.replay.MacroMoveExpansion rootPathExact = uniqueOrNull(
                byPathAndDepth,
                ReplayMacroExpansionKey.of(step, pathId, step.index())
            );
            if (rootPathExact != null) {
                return rootPathExact;
            }
            de.regelsuche.graph.replay.MacroMoveExpansion rootPathOnly = uniqueOrNull(
                byPath,
                ReplayMacroExpansionKey.of(step, pathId, null)
            );
            if (rootPathOnly != null) {
                return rootPathOnly;
            }
            return uniqueOrNull(relaxed, ReplayMacroExpansionKey.of(step, "", null));
        }
    }

    private record ReplayMacroExpansionKey(
        String fromExpression,
        String toExpression,
        String ruleId,
        int scoreBefore,
        int scoreAfter,
        String pathId,
        Integer depth
    ) {
        private static ReplayMacroExpansionKey of(de.regelsuche.graph.GraphEdge edge, String pathId, Integer depth) {
            return new ReplayMacroExpansionKey(
                edge.fromExpression(),
                edge.toExpression(),
                edge.transformationRule(),
                edge.scoreBefore(),
                edge.scoreAfter(),
                pathId == null ? "" : pathId,
                depth
            );
        }

        private static ReplayMacroExpansionKey of(
            de.regelsuche.discovery.TransformationStep step,
            String pathId,
            Integer depth
        ) {
            return new ReplayMacroExpansionKey(
                step.beforeExpression(),
                step.afterExpression(),
                step.ruleId(),
                step.scoreBefore(),
                step.scoreAfter(),
                pathId == null ? "" : pathId,
                depth
            );
        }
    }
}
