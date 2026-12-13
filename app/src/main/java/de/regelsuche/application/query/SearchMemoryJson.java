package de.regelsuche.application.query;

import de.regelsuche.json.JsonWriter;

/** Pruning serialization shared by the memory API and report export. */
public final class SearchMemoryJson {
    public static String renderPruningDecisionsJson(de.regelsuche.search.memory.SearchMemory searchMemory) {
        de.regelsuche.json.JsonWriter w = new de.regelsuche.json.JsonWriter();
        w.beginObject();
        w.property("count", searchMemory.decisions().size());
        w.array("decisions", arr -> searchMemory.decisions().forEach(d ->
            arr.objectValue(inner -> {
                inner.property("expression", d.expression());
                inner.property("canonicalHash", d.canonicalHash());
                inner.property("reason", d.reason().name());
                inner.property("explanation", d.explanation());
            })));
        w.endObject();
        return w.toString();
    }
}
