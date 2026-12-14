package de.regelsuche.plugin;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Small, explicitly bounded declaration syntax; this is not a Lean parser. */
final class RuleDeclarationSyntax {
    private static final Pattern START = Pattern.compile(
        "^(rule|macro|profile)\\s+([A-Za-z0-9_.-]+)(.*)$");
    private static final Pattern NAMES = Pattern.compile(
        "[A-Za-z_][A-Za-z0-9_]*(?:\\s+[A-Za-z_][A-Za-z0-9_]*)*");
    private static final Set<String> ATTRIBUTES = Set.of("simp", "expand", "factor", "search");

    private RuleDeclarationSyntax() { }

    static Header header(String text) {
        var start = START.matcher(text);
        if (!start.matches()) {
            throw new IllegalArgumentException(
                "Expected 'rule <id>:', 'macro <id>:' or 'profile <id>:'");
        }
        String tail = start.group(3).trim();
        List<RuleFileParser.RuleParameter> parameters = new ArrayList<>();
        List<RuleFileParser.RuleHypothesis> hypotheses = new ArrayList<>();
        Set<String> names = new LinkedHashSet<>();
        boolean binders = false;
        while (tail.startsWith("(")) {
            binders = true;
            int end = binderEnd(tail);
            addBinder(tail.substring(1, end - 1), names, parameters, hypotheses);
            tail = tail.substring(end).trim();
        }
        if (!tail.startsWith(":")) throw new IllegalArgumentException("Expected ':' after declaration header");
        String equation = tail.substring(1).trim();
        if (!start.group(1).equals("rule") && (binders || !equation.isEmpty())) {
            throw new IllegalArgumentException("Only rules support typed parameters and equation bodies");
        }
        return new Header(start.group(1), start.group(2), parameters, hypotheses,
            equation, binders || !equation.isEmpty());
    }

    private static int binderEnd(String tail) {
        int depth = 1;
        int end = 1;
        while (end < tail.length() && depth != 0) {
            char character = tail.charAt(end++);
            if (character == '(') depth++;
            if (character == ')') depth--;
        }
        if (depth != 0) throw new IllegalArgumentException("Unclosed rule parameter or hypothesis");
        return end;
    }

    private static void addBinder(String binder, Set<String> names,
                                  List<RuleFileParser.RuleParameter> parameters,
                                  List<RuleFileParser.RuleHypothesis> hypotheses) {
        int colon = binder.indexOf(':');
        if (colon < 1) throw new IllegalArgumentException("A binder requires a name and ':'");
        String identifiers = binder.substring(0, colon).trim();
        String value = binder.substring(colon + 1).trim();
        if (!NAMES.matcher(identifiers).matches() || value.isEmpty()) {
            throw new IllegalArgumentException("Invalid rule binder: " + binder);
        }
        String[] declared = identifiers.split("\\s+");
        for (String name : declared) {
            if (!names.add(name)) throw new IllegalArgumentException("Duplicate binder '" + name + "'");
        }
        if (value.equals("Real") || value.equals("ℝ")) {
            for (String name : declared) {
                parameters.add(new RuleFileParser.RuleParameter(name, RuleFileParser.RuleValueType.REAL));
            }
        } else {
            addHypothesis(declared, value, hypotheses);
        }
    }

    private static void addHypothesis(String[] declared, String value, List<RuleFileParser.RuleHypothesis> hypotheses) {
        if (value.matches("[\\p{L}_][\\p{L}\\p{N}_]*")) {
            throw new IllegalArgumentException("Unsupported parameter type '" + value + "'; use Real or ℝ");
        }
        if (declared.length != 1) throw new IllegalArgumentException("A hypothesis requires one name");
        hypotheses.add(new RuleFileParser.RuleHypothesis(declared[0], value));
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
