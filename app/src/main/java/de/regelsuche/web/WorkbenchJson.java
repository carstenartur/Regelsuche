package de.regelsuche.web;

import de.regelsuche.json.JsonWriter;
import java.util.List;

/** Existing compact JSON representations for path list and detail responses. */
final class WorkbenchJson {
    static String dtoListToJson(String wrapper, List<?> dtos) {
        // Reuse the existing export JSON shape for transformations.
        StringBuilder builder = new StringBuilder("{\"" + wrapper + "\":[");
        for (int i = 0; i < dtos.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(singleDtoJson(dtos.get(i)));
        }
        builder.append("]}");
        return builder.toString();
    }

    static String singleDtoJson(Object dto) {
        if (dto instanceof de.regelsuche.api.TransformationPathDto pathDto) {
            JsonWriter writer = new JsonWriter();
            writer.beginObject();
            writer.property("id", pathDto.id());
            writer.property("originalExpression", pathDto.originalExpression());
            writer.property("improvedExpression", pathDto.improvedExpression());
            writer.property("originalScore", pathDto.originalScore());
            writer.property("improvedScore", pathDto.improvedScore());
            writer.property("totalImprovement", pathDto.totalImprovement());
            writer.property("validationStatus", pathDto.validationStatus());
            writer.property("discoveredAt", pathDto.discoveredAt() == null ? "" : pathDto.discoveredAt().toString());
            writer.array("steps", w -> pathDto.steps().forEach(step ->
                w.objectValue(inner -> {
                    inner.property("index", step.index());
                    inner.property("beforeExpression", step.beforeExpression());
                    inner.property("afterExpression", step.afterExpression());
                    inner.property("ruleId", step.ruleId());
                    inner.property("ruleKind", step.ruleKind());
                    inner.property("scoreBefore", step.scoreBefore());
                    inner.property("scoreAfter", step.scoreAfter());
                    inner.property("equivalencePreserving", step.equivalencePreserving());
                })));
            writer.endObject();
            return writer.toString();
        }
        return "{}";
    }

    static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
