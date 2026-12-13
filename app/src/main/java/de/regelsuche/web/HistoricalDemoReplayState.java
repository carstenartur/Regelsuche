package de.regelsuche.web;

import de.regelsuche.demo.HistoricalConstructionDemo;
import de.regelsuche.json.JsonWriter;

/** Shared historical-demo display state; publishing the replay summary remains atomic. */
final class HistoricalDemoReplayState {
    volatile HistoricalDemoReplay latest;

    record HistoricalDemoReplay(String pathId, HistoricalConstructionDemo.Summary summary) {}

    static void writeConstructionSummary(JsonWriter writer, HistoricalConstructionDemo.Summary summary) {
        var budget = summary.budget();
        writer.object("constructionSummary", object -> object
            .property("goal", summary.goal().name())
            .property("profile", summary.profile().name())
            .property("totalWork", summary.totalWork())
            .object("budget", value -> value
                .property("maxPrimitiveSteps", budget.maxPrimitiveSteps())
                .property("maxSearchDepth", budget.maxSearchDepth())
                .property("maxTheoryWork", budget.maxTheoryWork())
                .property("maxStates", budget.maxStates())
                .property("totalWork", budget.totalWork())
                .property("maxComplexityDebt", budget.maxComplexityDebt()))
            .array("steps", values -> summary.steps().forEach(step -> values.objectValue(value -> value
                .property("stepIndex", step.stepIndex())
                .property("sourceExpression", step.sourceExpression())
                .property("targetExpression", step.targetExpression())
                .property("ruleId", step.ruleId())
                .property("sourceKind", step.sourceKind().name())
                .property("provenanceHash", step.provenanceHash())
                .object("verification", verification -> verification
                    .property("accepted", step.verification().accepted())
                    .property("work", step.verification().work())
                    .property("reason", step.verification().reason())
                    .stringArray("receipts", step.verification().receipts()))))));
    }
}
