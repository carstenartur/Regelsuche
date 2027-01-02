package de.regelsuche.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Small, explicitly bounded declaration syntax; this is not a Lean parser. */
final class RuleDeclarationSyntax {
    private static final Set<String> ATTRIBUTES = Set.of("simp", "expand", "factor", "search");

    private RuleDeclarationSyntax() { }

    static Header header(String text) {
        var h = de.regelsuche.parse.RuleHeaderSyntax.header(text);
        return new Header(h.kind(), h.id(), h.parameters().stream()
                .map(n -> new RuleFileParser.RuleParameter(n, RuleFileParser.RuleValueType.REAL)).toList(),
                h.hypotheses().stream().map(v -> new RuleFileParser.RuleHypothesis(v.name(), v.predicate())).toList(),
                h.equation(), h.typed());
    }

    static boolean startsDeclaration(String line) {
        return startsWithKeyword(line, "rule") || startsWithKeyword(line, "macro") || startsWithKeyword(line, "profile")
            || startsWithKeyword(line, "namespace") || startsWithKeyword(line, "end")
            || line.startsWith("@[") || startsWithKeyword(line, "import");
    }

    static boolean startsWithKeyword(String line, String keyword) {
        return line.startsWith(keyword) && (line.length() == keyword.length()
            || Character.isWhitespace(line.charAt(keyword.length())));
    }

    static List<String> attributes(String line) {
        if (!line.endsWith("]")) throw new IllegalArgumentException("Unclosed attribute list");
        List<String> result = new ArrayList<>();
        for (String item : line.substring(2, line.length() - 1).split(",")) {
            String attribute = item.trim();
            if (!ATTRIBUTES.contains(attribute)) {
                throw new IllegalArgumentException("Unsupported rule attribute '" + attribute + "'");
            }
            if (!result.contains(attribute)) result.add(attribute);
        }
        return List.copyOf(result);
    }

    record Header(String kind, String id, List<RuleFileParser.RuleParameter> parameters,
                  List<RuleFileParser.RuleHypothesis> hypotheses, String equation, boolean typed) {
        Header {
            parameters = List.copyOf(parameters);
            hypotheses = List.copyOf(hypotheses);
        }
    }
}
