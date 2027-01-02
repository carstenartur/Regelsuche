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
    public enum Type { Dataset, Residuals, Predictions, Formula, Archive, Real, Validation, Series }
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

    /** The archive workflow is a single packaged DSL resource, also readable in the editor. */
    public static SearchScript archive() {
        try (var stream = SearchScript.class.getResourceAsStream("archive.rsearch")) {
            if (stream == null) throw new IllegalStateException("Missing archive.rsearch on the module classpath");
            return parse(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    public Type resultType() { return instructions.getLast().type(); }

    boolean needsData() { return instructions.stream().anyMatch(i -> i.inputs().contains("data")); }
    boolean needsEvidence() { return instructions.stream().anyMatch(i -> i.command().equals("validate")); }

    public SearchSession debug() { return debug(new double[0][], new double[0]); }

    public SearchSession debug(double[][] x, double[] y, TransferLibrary library, Evidence evidence) {
        return new SearchSession(this, x, y, library, evidence);
    }

    /** Per-observation radii and feasible unlabelled measurement sites. Evaluation labels stay outside the session. */
    public static final class Evidence {
        final double[] radii;
        final double[][] probes;
        final double[] uncertainty;

        public Evidence(double[] radii, double[][] probes, double[] uncertainty) {
            this.radii = radii.clone();
            this.probes = java.util.Arrays.stream(probes).map(double[]::clone).toArray(double[][]::new);
            this.uncertainty = uncertainty.clone();
        }
    }

    public record Series(List<java.math.BigInteger> coefficients) {
        public Series { coefficients = List.copyOf(coefficients); }
    }

    public SearchSession debug(double[][] x, double[] y) { return debug(x, y, TransferLibrary.empty()); }
    public SearchSession debug(double[][] x, double[] y, TransferLibrary library) {
        return debug(x, y, library, null);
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


    record Symbol(Type type, String dataset, boolean basis) {}
    record Scope(Map<String, Symbol> names, List<Instruction> instructions,
                 boolean header, long budget, boolean returned, boolean inLoop) {}

    /** A prefix uses the very same parser, including the current loop's lexical scope. */
    static Scope inspect(String prefix) {
        var compiler = new Compiler();
        compiler.read(prefix);
        return new Scope(Map.copyOf(compiler.names), List.copyOf(compiler.code),
                compiler.header, compiler.budget, compiler.returned, compiler.outer != null);
    }

    static final class SyntaxException extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        final int line;
        SyntaxException(int line, String message) {
            super("Line " + line + ": " + message);
            this.line = line;
        }
    }

    static boolean accepts(String expected, Symbol actual) {
        return switch (expected) {
            case "Source" -> actual.type == Type.Archive || accepts("Dataset", actual);
            case "Basis" -> actual.basis;
            case "Dataset" -> actual.type == Type.Dataset || actual.type == Type.Residuals;
            case "Plot" -> accepts("Dataset", actual) || actual.type == Type.Predictions || actual.type == Type.Series;
            case "Measured" -> actual.type == Type.Archive && actual.dataset.equals("data");
            case "Result" -> actual.type == Type.Formula || actual.type == Type.Validation || actual.type == Type.Series;
            default -> actual.type.name().equals(expected);
        };
    }

    private record Signature(Type result, String... inputs) {}
    private static final Map<String, Signature> FUNCTIONS = Map.ofEntries(
            Map.entry("validate", new Signature(Type.Validation, "Measured")),
            Map.entry("accepted", new Signature(Type.Formula, "Validation")),
            Map.entry("reservoir", new Signature(Type.Formula, "Dataset")),
            Map.entry("thermal", new Signature(Type.Formula, "Dataset")),
            Map.entry("graphs", new Signature(Type.Series, "Degree")),
            Map.entry("trees", new Signature(Type.Series, "Degree")),
            Map.entry("best", new Signature(Type.Formula, "Archive")),
            Map.entry("simplest", new Signature(Type.Formula, "Archive")),
            Map.entry("add", new Signature(Type.Formula, "Formula", "Formula")),
            Map.entry("offer", new Signature(Type.Archive, "Dataset", "Formula")),
            Map.entry("union", new Signature(Type.Archive, "Archive", "Archive")),
            Map.entry("predict", new Signature(Type.Predictions, "Dataset", "Formula")),
            Map.entry("residuals", new Signature(Type.Residuals, "Dataset", "Formula")),
            Map.entry("apply", new Signature(Type.Dataset, "Dataset", "Formula")),
            Map.entry("inverse", new Signature(Type.Dataset, "Dataset", "Formula", "Column", "Number", "Number")),
            Map.entry("sort", new Signature(Type.Archive, "Archive", "Order")),
            Map.entry("filter", new Signature(Type.Archive, "Archive", "Threshold")),
            Map.entry("top", new Signature(Type.Archive, "Archive", "Count")),
            Map.entry("rmse", new Signature(Type.Real, "Dataset", "Formula")));

    /** Canonical machine-readable signatures for editor parity checks. */
    public static Map<String,String> commands() {
        var result = new LinkedHashMap<String,String>();
        FUNCTIONS.forEach((name, sig) -> result.put(name, String.join(" ", sig.inputs) + " -> " + sig.result));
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

        private java.util.Set<String> outer;
        private int loop;

        SearchScript compile(String source) {
            read(source);
            require(outer == null, "missing end");
            require(returned, "missing return");
            return new SearchScript(this);
        }

        void read(String source) {
            names.put("data", new Symbol(Type.Dataset, "data", false));
            for (String raw : source.lines().toList()) {
                line++;
                String text = raw.split("#", 2)[0].strip();
                if (!text.isEmpty()) statement(text.replaceAll("\\s+", " "));
            }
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
                case "for" -> begin(tokens);
                case "end" -> {
                    require(tokens.size() == 1 && outer != null, "unexpected end");
                    names.keySet().retainAll(outer);
                    outer = null;
                    code.add(new Instruction(line, "", "end", List.of(Integer.toString(loop)), 0, null, ""));
                }
                case "watch", "plot", "return" -> {
                    require(tokens.size() == 2, "expected one name");
                    returned = tokens.getFirst().equals("return");
                    var symbol = lookup(tokens.getLast());
                    require(!returned || outer == null, "return inside loop");
                    if (tokens.getFirst().equals("plot")) require(accepts("Plot", symbol), "expected plottable data");
                    require(!returned || accepts("Result", symbol), "expected Formula, Validation or Series");
                    code.add(new Instruction(line, "", tokens.getFirst(), List.of(tokens.getLast()), 0, symbol.type, symbol.dataset));
                }
                case "let" -> assign(tokens);
                default -> throw error("expected let, for, end, watch, plot, breakpoint or return");
            }
        }

        private void begin(List<String> tokens) {
            require(outer == null && tokens.size() == 4 && tokens.get(2).equals("in"), "expected for name in archive, no nesting");
            String name = tokens.get(1);
            checkName(name);
            var source = lookup(tokens.getLast());
            require(source.type == Type.Archive, "expected Archive");
            outer = java.util.Set.copyOf(names.keySet());
            loop = code.size();
            bind(name, "for", List.of(tokens.getLast()), 0, new Symbol(Type.Formula, source.dataset, false));
        }

        private void checkName(String name) {
            require(name.matches("[A-Za-z]\\w*") && !names.containsKey(name), "invalid or duplicate name " + name);
        }

        private void assign(List<String> tokens) {
            require(tokens.size() >= 5 && tokens.get(2).equals(":="), "expected let name := command arguments");
            String name = tokens.get(1);
            checkName(name);
            String command = tokens.get(3);
            List<String> args = tokens.subList(4, tokens.size());
            var signature = FUNCTIONS.get(command);
            if (signature == null) {
                search(name, command, args);
                return;
            }
            require(args.size() == signature.inputs.length, "wrong argument count for " + command);
            for (int i = 0; i < args.size(); i++) argument(signature.inputs[i], args.get(i));
            if (command.equals("inverse")) require(number(args.get(3)) < number(args.get(4)), "expected increasing bounds");
            if (signature.result == Type.Series) {
                bind(name, command, args, 0, new Symbol(Type.Series, "", false));
                return;
            }
            var first = lookup(args.getFirst());
            boolean union = command.equals("union");
            if (union) require(first.dataset.equals(lookup(args.getLast()).dataset), "different targets in union");
            String dataset = signature.result == Type.Residuals || signature.result == Type.Dataset ? name : first.dataset;
            boolean basis = union && (first.basis || lookup(args.getLast()).basis);
            bind(name, command, args, 0, new Symbol(signature.result, dataset, basis));
        }

        private void argument(String expected, String token) {
            boolean valid = switch (expected) {
                case "Degree" -> token.matches("[0-9]{1,3}") && Integer.parseInt(token) <= ImplicitSeries.MAX_DEGREE;
                case "Order" -> token.equals("error") || token.equals("complexity");
                case "Column", "Count" -> token.matches("[0-9]{1,9}") && (expected.equals("Column") || Integer.parseInt(token) > 0);
                case "Threshold", "Number" -> expected.equals("Threshold") ? number(token) >= 0 : Double.isFinite(number(token));
                default -> accepts(expected, lookup(token));
            };
            require(valid, token + " must be " + expected);
        }

        private double number(String token) {
            try {
                double d = Double.parseDouble(token);
                require(Double.isFinite(d), "expected finite number");
                return d;
            } catch (NumberFormatException e) { throw error("invalid number " + token); }
        }

        private void search(String name, String command, List<String> args) {
            require(args.size() == 2 && command.matches("[a-z]+"), "expected operation source milliseconds");
            SearchFlow.Operation op;
            try { op = SearchFlow.Operation.valueOf(command.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { throw error("unknown operation " + command); }
            var source = lookup(args.getFirst());
            require(accepts("Source", source),
                    "expected Dataset, Residuals or Archive");
            require(!SearchFlow.needsBasis(op) || accepts("Basis", source), "expected adaptive archive");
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
        private SyntaxException error(String message) { return new SyntaxException(line, message); }
    }
}
