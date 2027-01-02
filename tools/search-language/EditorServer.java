package de.regelsuche.math.algorithms.scientific;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Synchronous, ordered pipe. No network, file paths, datasets, or search execution. */
public final class EditorServer {
    private static String decode(String encoded) {
        return new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
    }

    private static void row(PrintWriter out, Object... fields) {
        var line = new java.util.StringJoiner("\t");
        for (Object value : fields)
            line.add(Base64.getEncoder().encodeToString(value.toString().getBytes(StandardCharsets.UTF_8)));
        out.println(line);
    }

    private static void reply(PrintWriter out, String request) {
        String[] parts = request.split("\t", 3);
        String source = decode(parts[1]);
        String argument = decode(parts[2]);
        switch (parts[0]) {
            case "analyze" -> {
                var document = ScriptEditor.analyze(source);
                row(out, "document", document.legacy(), document.errorLine(), document.diagnostic());
                for (var item : document.occurrences())
                    row(out, "token", item.line(), item.start(), item.name(), item.detail(), item.definition());
            }
            case "inputs" -> {
                var script = SearchScript.parse(source);
                if (script.needsEvidence()) {
                    row(out, "--validate", "Messwerte mit Fehlergrenzen auswählen");
                    row(out, "", "Zusätzliche Eingaben mit Fehlergrenzen auswählen");
                } else if (script.needsData()) {
                    row(out, "", "Messwerte für Regelsuche auswählen");
                }
            }
            case "complete" -> {
                for (var item : ScriptEditor.complete(source))
                    row(out, item.kind(), item.name(), item.detail(), item.snippet());
            }
            case "format" -> {
                for (String line : ScriptEditor.format(source, argument)) row(out, "line", line);
            }
            case "breakpoint" -> row(out, ScriptEditor.breakpoint(source, Integer.parseInt(argument)));
            case "rename" -> {
                if (argument.isEmpty() || !argument.chars().allMatch(Character::isJavaIdentifierPart))
                    throw new IllegalArgumentException("Invalid name");
                SearchScript.parse(source);
            }
            default -> throw new IllegalArgumentException("Unknown editor request");
        }
    }

    public static void main(String[] args) throws IOException {
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        var out = new PrintWriter(System.out, false, StandardCharsets.UTF_8);
        for (String request; (request = input.readLine()) != null;) {
            try {
                reply(out, request);
            } catch (RuntimeException ex) {
                row(out, "error", ex.toString());
            }
            out.println();
            out.flush();
        }
    }
}
