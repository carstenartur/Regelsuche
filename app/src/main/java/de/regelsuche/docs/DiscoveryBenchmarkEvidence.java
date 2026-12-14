package de.regelsuche.docs;

import de.regelsuche.search.SearchSpaceAnalytics;
import java.util.List;
import java.util.Map;

public record DiscoveryBenchmarkEvidence(
        String scenarioId,
        String inputExpression,
        String targetExpression,
        boolean success,
        String failureReason,
        SearchRunEvidence withoutMacroRun,
        SearchRunEvidence withMacroRun,
        List<List<String>> foundPaths,
        List<String> bridgeRulesUsed,
        List<String> ruleFamiliesUsed,
        List<String> convergentStates,
        List<String> learnedMacros,
        List<String> reusedMacros,
        SearchSpaceAnalytics analytics,
        String validationStatus,
        String oracleStatus,
        String oracleEvidence,
        boolean promotionEligible,
        List<EvidenceNode> nodes,
        List<EvidenceEdge> edges,
        String smallGraphMessage) {
    public DiscoveryBenchmarkEvidence {
        foundPaths = foundPaths == null ? List.of() : foundPaths.stream().map(List::copyOf).toList();
        bridgeRulesUsed = bridgeRulesUsed == null ? List.of() : List.copyOf(bridgeRulesUsed);
        ruleFamiliesUsed = ruleFamiliesUsed == null ? List.of() : List.copyOf(ruleFamiliesUsed);
        convergentStates = convergentStates == null ? List.of() : List.copyOf(convergentStates);
        learnedMacros = learnedMacros == null ? List.of() : List.copyOf(learnedMacros);
        reusedMacros = reusedMacros == null ? List.of() : List.copyOf(reusedMacros);
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        edges = edges == null ? List.of() : List.copyOf(edges);
        oracleStatus = oracleStatus == null || oracleStatus.isBlank() ? "UNAVAILABLE" : oracleStatus;
        oracleEvidence = oracleEvidence == null ? "" : oracleEvidence;
    }

    public DiscoveryBenchmarkEvidence(
            String scenarioId,
            String inputExpression,
            String targetExpression,
            boolean success,
            String failureReason,
            SearchRunEvidence withoutMacroRun,
            SearchRunEvidence withMacroRun,
            List<List<String>> foundPaths,
            List<String> bridgeRulesUsed,
            List<String> ruleFamiliesUsed,
            List<String> convergentStates,
            List<String> learnedMacros,
            List<String> reusedMacros,
            SearchSpaceAnalytics analytics,
            String validationStatus,
            List<EvidenceNode> nodes,
            List<EvidenceEdge> edges,
            String smallGraphMessage) {
        this(
                scenarioId,
                inputExpression,
                targetExpression,
                success,
                failureReason,
                withoutMacroRun,
                withMacroRun,
                foundPaths,
                bridgeRulesUsed,
                ruleFamiliesUsed,
                convergentStates,
                learnedMacros,
                reusedMacros,
                analytics,
                validationStatus,
                "UNAVAILABLE",
                "",
                false,
                nodes,
                edges,
                smallGraphMessage);
    }

    public int nodeCount() {
        return nodes.size();
    }

    public int edgeCount() {
        return edges.size();
    }

    public record SearchRunEvidence(
            boolean success,
            String failureReason,
            List<String> path,
            List<String> appliedRuleIds,
            SearchSpaceAnalytics analytics) {
        public SearchRunEvidence {
            path = path == null ? List.of() : List.copyOf(path);
            appliedRuleIds = appliedRuleIds == null ? List.of() : List.copyOf(appliedRuleIds);
        }
    }

    public record EvidenceNode(String id, String label, String kind, int depth, List<String> tags) {
        public EvidenceNode {
            tags = tags == null ? List.of() : List.copyOf(tags);
        }

        public EvidenceNode(String id, String label, String kind) {
            this(id, label, kind, 0, List.of());
        }
    }

    public record EvidenceEdge(
            String from,
            String to,
            String ruleId,
            String kind,
            String source,
            String packId,
            String operatorId,
            List<String> assumptions,
            String maturity,
            boolean enabledByProfile,
            List<de.regelsuche.knowledge.SearchEffect> searchEffect,
            List<String> tags,
            @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
            de.regelsuche.moves.model.RewriteMove rewriteMove) {
        public EvidenceEdge {
            operatorId = operatorId == null ? "" : operatorId;
            assumptions = assumptions == null ? List.of() : List.copyOf(assumptions);
            maturity = maturity == null ? "" : maturity;
            searchEffect = searchEffect == null ? List.of() : List.copyOf(searchEffect);
            tags = tags == null ? List.of() : List.copyOf(tags);
        }

        public EvidenceEdge(
                String from,
                String to,
                String ruleId,
                String kind,
                String source,
                String packId,
                String operatorId,
                List<String> assumptions,
                String maturity,
                boolean enabledByProfile,
                List<de.regelsuche.knowledge.SearchEffect> searchEffect,
                List<String> tags) {
            this(from, to, ruleId, kind, source, packId, operatorId, assumptions, maturity,
                    enabledByProfile, searchEffect, tags, null);
        }

        public EvidenceEdge(
                String from,
                String to,
                String ruleId,
                String kind,
                String source,
                String packId,
                List<de.regelsuche.knowledge.SearchEffect> searchEffect) {
            this(from, to, ruleId, kind, source, packId, "", List.of(), "", false, searchEffect, List.of(), null);
        }
    }

    public Map<String, Object> summary() {
        return Map.of(
                "scenarioId", scenarioId,
                "success", success,
                "nodeCount", nodeCount(),
                "edgeCount", edgeCount(),
                "bridgeRulesUsed", bridgeRulesUsed,
                "learnedMacros", learnedMacros,
                "reusedMacros", reusedMacros,
                "oracleStatus", oracleStatus,
                "promotionEligible", promotionEligible);
    }
}
