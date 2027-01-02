package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compiled, single-assignment search on labelled rows. All metrics are descriptive.
 * Keep evaluation labels outside this program. Existing run-based plans use {@link SearchFlow}.
 */
public final class SearchScript {
    public enum Type { Dataset, Residuals, Predictions, Formula, Archive, Real }
    public record Instruction(int line, String target, String command, List<String> inputs,
                              long milliseconds, Type type, String dataset) {
        public Instruction { inputs = List.copyOf(inputs); }
    }

    private final long milliseconds;
    private final List<Instruction> instructions;

    private SearchScript(Compiler compiler) {
        milliseconds = compiler.budget;
        instructions = List.copyOf(compiler.code);
    }

    public long milliseconds() { return milliseconds; }
    public List<Instruction> instructions() { return instructions; }
    public static SearchScript parse(String source) { return new Compiler().compile(source); }

    public SearchSession debug(double[][] x, double[] y) { return debug(x, y, TransferLibrary.empty()); }
    public SearchSession debug(double[][] x, double[] y, TransferLibrary library) {
        return new SearchSession(this, x, y, library);
    }
    public ScientificFormula fit(double[][] x, double[] y) { return debug(x, y).finish(); }
    /**
     * Lower a linear sequence ending in best and return to the original Java execution engine.
     * This optional batch path uses SearchFlow budget finalization and omits the debugger.
     * A fork, watch, breakpoint, repeated operation or residual pass keeps the full interpreter.
     */
    public java.util.Optional<SearchFlow> asFlow() {
        int n = instructions.size();
        if (n < 3) return java.util.Optional.empty();
        var steps = new ArrayList<SearchFlow.Step>();
        var seen = java.util.EnumSet.noneOf(SearchFlow.Operation.class);
        String previous = "data";
        for (var i : instructions.subList(0, n - 2)) {
            if (i.milliseconds() == 0 || !i.inputs().getFirst().equals(previous)
                    || seen.contains(SearchFlow.Operation.ABSTRACT)) return java.util.Optional.empty();
            var op = SearchFlow.Operation.valueOf(i.command().toUpperCase(Locale.ROOT));
            if (!seen.add(op)) return java.util.Optional.empty();
            steps.add(new SearchFlow.Step(op, i.milliseconds()));
            previous = i.target();
        }
        var pick = instructions.get(n - 2);
        if (!pick.command().equals("best") || !pick.inputs().getFirst().equals(previous)
                || !instructions.getLast().inputs().getFirst().equals(pick.target())) return java.util.Optional.empty();
        return java.util.Optional.of(new SearchFlow(milliseconds, steps));
    }


    private record Symbol(Type type, String dataset, boolean basis) {}
    private record Signature(Type result, Type... inputs) {}
    private static final Map<String, Signature> FUNCTIONS = Map.of(
            "best", new Signature(Type.Formula, Type.Archive),
            "simplest", new Signature(Type.Formula, Type.Archive),
            "add", new Signature(Type.Formula, Type.Formula, Type.Formula),
            "offer", new Signature(Type.Archive, Type.Dataset, Type.Formula),
            "union", new Signature(Type.Archive, Type.Archive, Type.Archive),
            "predict", new Signature(Type.Predictions, Type.Dataset, Type.Formula),
            "residuals", new Signature(Type.Residuals, Type.Dataset, Type.Formula),
            "rmse", new Signature(Type.Real, Type.Dataset, Type.Formula));

    /** Canonical machine-readable signatures for editor parity checks. */
    public static Map<String,String> commands() {
        var result = new LinkedHashMap<String,String>();
        FUNCTIONS.forEach((name, sig) -> result.put(name, String.join(" ",
                java.util.Arrays.stream(sig.inputs).map(Type::name).toList()) + " -> " + sig.result));
        for (var op : SearchFlow.Operation.values())
            result.put(op.name().toLowerCase(Locale.ROOT), (SearchFlow.needsBasis(op) ? "Basis" : "Source") + " Millis -> Archive");
        return Map.copyOf(result);
    }

    private static final class Compiler {
        private final Map<String, Symbol> names = new LinkedHashMap<>();
        private final List<Instruction> code = new ArrayList<>();
        private boolean header;
        private long budget;
        private int line;
        private boolean returned;

        SearchScript compile(String source) {
            names.put("data", new Symbol(Type.Dataset, "data", false));
            for (String raw : source.lines().toList()) {
                line++;
                String text = raw.split("#", 2)[0].strip();
                if (!text.isEmpty()) statement(text.replaceAll("\\s+", " "));
            }
            require(returned, "missing return");
            return new SearchScript(this);
        }

        private void statement(String text) {
            require(!returned, "statement after return");
            if (!header) {
                require(text.matches("search [A-Za-z]\\w* : Search := by"), "expected search name : Search := by");
                header = true;
                return;
            }
            var tokens = List.of(text.split(" "));
            if (budget == 0) {
                require(tokens.size() == 2 && tokens.getFirst().equals("budget"), "expected budget in CPU milliseconds");
                budget = time(tokens.getLast());
                return;
            }
            switch (tokens.getFirst()) {
                case "breakpoint" -> {
                    require(tokens.size() == 1, "unexpected breakpoint argument");
                    code.add(new Instruction(line, "", "breakpoint", List.of(), 0, null, ""));
                }
                case "watch", "return" -> {
                    require(tokens.size() == 2, "expected one name");
                    returned = tokens.getFirst().equals("return");
                    var symbol = lookup(tokens.getLast());
                    require(!returned || symbol.type == Type.Formula, "expected Formula");
                    code.add(new Instruction(line, "", tokens.getFirst(), List.of(tokens.getLast()), 0, symbol.type, symbol.dataset));
                }
                case "let" -> assign(tokens);
                default -> throw error("expected let, watch, breakpoint or return");
            }
        }

        private void assign(List<String> tokens) {
            require(tokens.size() >= 5 && tokens.get(2).equals(":="), "expected let name := command arguments");
            String name = tokens.get(1);
            require(name.matches("[A-Za-z]\\w*") && !names.containsKey(name), "invalid or duplicate name " + name);
            String command = tokens.get(3);
            List<String> args = tokens.subList(4, tokens.size());
            var signature = FUNCTIONS.get(command);
            if (signature == null) {
                search(name, command, args);
                return;
            }
            require(args.size() == signature.inputs.length, "wrong argument count for " + command);
            for (int i = 0; i < args.size(); i++) {
                Type actual = lookup(args.get(i)).type;
                Type expected = signature.inputs[i];
                require(actual == expected || actual == Type.Residuals && expected == Type.Dataset,
                        args.get(i) + " must be " + expected);
            }
            var first = lookup(args.getFirst());
            boolean union = command.equals("union");
            if (union) require(first.dataset.equals(lookup(args.getLast()).dataset), "different targets in union");
            String dataset = signature.result == Type.Residuals ? name : first.dataset;
            boolean basis = union && (first.basis || lookup(args.getLast()).basis);
            bind(name, command, args, 0, new Symbol(signature.result, dataset, basis));
        }

        private void search(String name, String command, List<String> args) {
            require(args.size() == 2 && command.matches("[a-z]+"), "expected operation source milliseconds");
            SearchFlow.Operation op;
            try { op = SearchFlow.Operation.valueOf(command.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { throw error("unknown operation " + command); }
            var source = lookup(args.getFirst());
            require(source.type == Type.Dataset || source.type == Type.Residuals || source.type == Type.Archive,
                    "expected Dataset, Residuals or Archive");
            require(!SearchFlow.needsBasis(op) || source.basis, "expected adaptive archive");
            boolean basis = source.basis || op == SearchFlow.Operation.ADAPTIVE;
            bind(name, command, List.of(args.getFirst()), time(args.getLast()), new Symbol(Type.Archive, source.dataset, basis));
        }

        private void bind(String name, String command, List<String> args, long ms, Symbol result) {
            names.put(name, result);
            code.add(new Instruction(line, name, command, args, ms, result.type, result.dataset));
        }

        private Symbol lookup(String name) {
            require(names.containsKey(name), "unknown name " + name);
            return names.get(name);
        }

        private long time(String word) {
            require(word.matches("[0-9]{1,7}"), "invalid CPU milliseconds");
            long ms = Long.parseLong(word);
            require(ms > 0 && ms <= 3_600_000, "expected 1..3600000 CPU milliseconds");
            return ms;
        }
        private void require(boolean valid, String message) { if (!valid) throw error(message); }
        private IllegalArgumentException error(String message) { return new IllegalArgumentException("Line " + line + ": " + message); }
    }
}
