package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Editor queries on the actual compiler's output. No dataset or evaluation is required. */
final class ScriptEditor {
    private ScriptEditor() {}

    // Zero-based lines and UTF-16 columns, also for documents using CRLF.
    record Occurrence(int line, int start, String name, String detail, int definition) {}
    record Document(boolean legacy, int errorLine, String diagnostic, List<Occurrence> occurrences) {}
    record Proposal(String kind, String name, String detail, String snippet) {}
    private static final Pattern WORD = Pattern.compile("\\S+");
    private static final Pattern LEGACY = Pattern.compile("^(fit|run|allow|offer|limit|def|rule)\\s+.*|^let\\s+\\w+\\s+:\\s+.*");
    private static final Map<String, String> COMMANDS = new TreeMap<>(SearchScript.commands());

    private static boolean legacy(String source) {
        return source.lines().map(String::stripLeading).anyMatch(line -> LEGACY.matcher(line).matches())
                && source.lines().map(String::stripLeading).noneMatch(line -> line.startsWith("return "));
    }

    static Document analyze(String source) {
        if (legacy(source)) return new Document(true, -1, "", List.of());
        if (source.isBlank()) return new Document(false, -1, "", List.of());
        var lines = source.lines().toList();
        try {
            var code = SearchScript.parse(source).instructions();
            return new Document(false, -1, "", occurrences(lines, code));
        } catch (SearchScript.SyntaxException ex) {
            int line = Math.clamp(ex.line - 1, 0, lines.size() - 1);
            // Keep navigation alive on the valid prefix while typing an incomplete line.
            var prefix = String.join("\n", lines.subList(0, line));
            return new Document(false, line, ex.getMessage(), occurrences(lines, SearchScript.inspect(prefix).instructions()));
        }
    }

    private static List<Occurrence> occurrences(List<String> lines, List<SearchScript.Instruction> code) {
        var result = new ArrayList<Occurrence>();
        var declarations = new java.util.HashMap<String, Occurrence>();
        declarations.put("data", new Occurrence(-1, 0, "data", "Dataset", -1));
        for (var instruction : code) {
            int line = instruction.line() - 1;
            var tokens = WORD.matcher(lines.get(line).split("#", 2)[0]);
            String command = instruction.command();
            var inputs = instruction.inputs();
            int index = -1;
            while (tokens.find()) {
                index++;
                String token = tokens.group();
                if (index == 1 && token.equals(instruction.target())) {
                    var item = new Occurrence(line, tokens.start(), token, instruction.type().name(), line);
                    result.add(item);
                    declarations.put(token, item);
                } else if (index == 3 && COMMANDS.containsKey(command) && command.equals(token)) {
                    result.add(new Occurrence(line, tokens.start(), token, COMMANDS.get(command), -2));
                } else if (index >= argumentStart(command) && inputs.contains(token)
                        && !(command.equals("sort") && index == 5)) {
                    var variable = declarations.get(token);
                    if (variable != null) result.add(new Occurrence(line, tokens.start(), token,
                            variable.detail(), variable.definition()));
                }
            }
        }
        return List.copyOf(result);
    }

    private static int argumentStart(String command) {
        if (COMMANDS.containsKey(command)) return 4;
        return command.equals("for") ? 3 : 1;
    }

    /** Provide all applicable items. The client handles fuzzy matching of the last word. */
    static List<Proposal> complete(String beforeCursor) {
        int start = Math.max(beforeCursor.lastIndexOf('\n'), beforeCursor.lastIndexOf('\r')) + 1;
        String line = beforeCursor.substring(start).stripLeading();
        if (line.contains("#")) return List.of();
        SearchScript.Scope scope;
        try {
            scope = SearchScript.inspect(beforeCursor.substring(0, start));
        } catch (SearchScript.SyntaxException invalidPrefix) {
            return List.of();
        }
        if (scope.returned()) return List.of();
        String[] parts = line.split("\\s+", -1);
        int words = parts.length - 1;
        if (words == 0) return statements(scope);
        if (!scope.header() || scope.budget() == 0) return List.of();
        if (words == 1) {
            return switch (parts[0]) {
                case "watch" -> variables(scope, "", null);
                case "plot" -> variables(scope, "Plot", null);
                case "return" -> variables(scope, "Result", null);
                default -> List.of();
            };
        }
        if (words == 3 && parts[0].equals("for") && parts[2].equals("in"))
            return variables(scope, "Archive", null);
        if (words < 3 || !parts[0].equals("let") || !parts[2].equals(":=")) return List.of();
        if (words == 3) return COMMANDS.keySet().stream().map(name -> call(scope, name)).toList();
        if (!COMMANDS.containsKey(parts[3])) return List.of();
        var types = arguments(parts[3]);
        if (words - 4 >= types.length) return List.of();
        String expected = types[words - 4];
        if (expected.equals("Order")) return List.of(keyword("error", ""), keyword("complexity", ""));
        var first = words == 5 && parts[3].equals("union") ? scope.names().get(parts[4]) : null;
        return variables(scope, expected, first);
    }

    private static List<Proposal> statements(SearchScript.Scope scope) {
        if (!scope.header()) return List.of(keyword("search", "search ${1:experiment} : Search := by\n    budget ${2:45000}\n    $0"));
        if (scope.budget() == 0) return List.of(keyword("budget", "budget ${1:45000}"));
        var result = new ArrayList<>(List.of(keyword("let", "let ${1:name} := $0"), keyword("watch", ""),
                keyword("plot", ""), keyword("breakpoint", "")));
        if (scope.inLoop()) result.add(keyword("end", ""));
        else {
            result.add(keyword("for", "for ${1:f} in ${2:candidates}\n    $0\nend"));
            result.add(keyword("return", ""));
        }
        return result;
    }

    private static Proposal keyword(String name, String snippet) {
        return new Proposal("Keyword", name, "", snippet);
    }

    private static List<Proposal> variables(SearchScript.Scope scope, String expected, SearchScript.Symbol first) {
        var result = new ArrayList<Proposal>();
        new TreeMap<>(scope.names()).forEach((name, symbol) -> {
            if ((expected.isEmpty() || SearchScript.accepts(expected, symbol))
                    && (first == null || first.dataset().equals(symbol.dataset())))
                result.add(new Proposal("Variable", name, symbol.type().name(), ""));
        });
        return result;
    }

    private static String[] arguments(String name) {
        return COMMANDS.get(name).split(" -> ", 2)[0].split(" ");
    }

    private static Proposal call(SearchScript.Scope scope, String name) {
        var text = new StringBuilder(name);
        String[] args = arguments(name);
        for (int i = 0; i < args.length; i++) {
            String type = args[i];
            String example = switch (type) {
                case "Millis" -> "1000";
                case "Degree" -> "135";
                case "Column" -> "0";
                case "Count" -> "5";
                case "Order" -> "error";
                case "Threshold" -> "0.05";
                case "Number" -> i == args.length - 1 ? "1" : "-1";
                default -> variables(scope, type, null).stream().findFirst().map(Proposal::name).orElse(type);
            };
            text.append(" ${").append(i + 1).append(':').append(example).append('}');
        }
        return new Proposal("Function", name, COMMANDS.get(name), text.toString());
    }

    static List<String> format(String source, String indent) {
        if (legacy(source)) return List.of();
        var result = new ArrayList<String>();
        int depth = 1;
        for (String line : source.lines().toList()) {
            String[] parts = line.split("#", 2);
            String code = parts[0].strip().replaceAll("\\s+", " ");
            if (code.equals("end")) depth = 1;
            String padding = code.startsWith("search ") ? "" : indent.repeat(depth);
            String comment = parts.length == 1 ? "" : "  #" + parts[1].stripTrailing();
            result.add(code.isEmpty() ? line.stripTrailing() : padding + code + comment);
            if (code.startsWith("for ")) depth = 2;
        }
        return result;
    }

    /** Negative values encode deletion as -(line+1). Zero means no change. */
    static int breakpoint(String source, int line) {
        var lines = source.lines().toList();
        if (line >= lines.size() || legacy(source)) return 0;
        for (int i = line; i >= Math.max(0, line - 1); i--)
            if (lines.get(i).strip().equals("breakpoint")) return -i - 1;
        return lines.get(line).stripLeading().matches("(let|watch|for|plot|return)\\s+.*") ? line + 1 : 0;
    }
}
