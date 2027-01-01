package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import de.regelsuche.parse.ExpressionParser;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Compile declarations and operations together. A rule proposes both sides, never a proof of equality. */
final class SearchProgram {
    private record Definition(int arity, ScientificFormula body) {}
    private final Map<String, Definition> functions = new HashMap<>();
    private boolean functionBody;
    private final int inputWidth;

    private SearchProgram() { this(Integer.MAX_VALUE); }

    SearchProgram(int inputWidth) { this.inputWidth = inputWidth; }
    private static final java.util.regex.Pattern DEF = java.util.regex.Pattern.compile(
            "def ([a-zA-Z]\\w*) \\(([a-zA-Z]\\w*(?: [a-zA-Z]\\w*)*) : Real\\) : Real := (.+)");
    private final ExpressionParser parser = new ExpressionParser();
    private final Map<String, ScientificFormula> locals = new HashMap<>();
    private final ArrayList<SearchFlow.Binding> bindings = new ArrayList<>();
    private final ArrayList<SearchFlow.Step> steps = new ArrayList<>();
    private FormulaLanguage language = FormulaLanguage.unrestricted();

    static java.util.List<ScientificFormula> templates(String source) {
        var scope = new SearchProgram();
        var result = new ArrayList<ScientificFormula>();
        source.lines().map(String::strip).filter(s -> s.startsWith("def ")).forEach(line -> {
            scope.define(line);
            result.add(scope.functions.get(line.split(" ")[1]).body());
        });
        return result;
    }

    /** Compile one diagnostic assignment. Replace only previously defined names by scratch slots. */
    ScientificFormula witnessTerm(String line, int column) {
        if (line.length() > 4096) throw new IllegalArgumentException("Witness line too long");
        if (line.startsWith("offer ")) return term(parser.parseTerm(line.substring(6)));
        if (!line.startsWith("let ")) throw new IllegalArgumentException("Expected let or offer");
        declare(line, "let");
        String name = line.substring(4,line.indexOf(" : Real := "));
        return locals.put(name, ScientificFormula.input(column));
    }

    static SearchFlow parse(String source) {
        return new SearchProgram().compile(source);
    }

    private SearchFlow compile(String source) {
        var lines = source.lines().map(String::strip).filter(s -> !s.isEmpty()).iterator();
        if (!lines.hasNext()) throw new IllegalArgumentException("Missing plan");
        String header = lines.next();
        boolean shortForm = header.matches("fit\\s+all\\s+\\d+");
        if (!shortForm && !header.matches("search [a-zA-Z]\\w* : Search := by"))
            throw new IllegalArgumentException("Invalid search header");
        String budget = shortForm ? header.replaceFirst("fit\\s+all", "budget") : lines.hasNext() ? lines.next() : "";
        if (!budget.matches("budget\\s+\\d+")) throw new IllegalArgumentException("Missing budget");
        Integer limit = null;
        while (lines.hasNext()) {
            String line = lines.next();
            if (shortForm) line = "run " + line;
            if (line.length() > 4096 || locals.size() + bindings.size() > 16385)
                throw new IllegalArgumentException("Program too large");
            String[] words = line.split("\\s+");
            switch (words[0]) {
                case "limit" -> {
                    if (words.length != 2 || limit != null) throw new IllegalArgumentException(line);
                    limit = Integer.valueOf(words[1]);
                }
                case "run" -> {
                    if (words.length != 3) throw new IllegalArgumentException(line);
                    steps.add(new SearchFlow.Step(SearchFlow.Operation.valueOf(words[1].toUpperCase(Locale.ROOT)),
                            Long.parseLong(words[2])));
                }
                case "allow" -> {
                    if (language.restricted()) throw new IllegalArgumentException("Repeated allow");
                    var allowed = EnumSet.noneOf(FormulaOperator.class);
                    for (int i = 1; i < words.length; i++) allowed.add(FormulaOperator.valueOf(words[i].toUpperCase(Locale.ROOT)));
                    language = new FormulaLanguage(allowed, Set.of(), Set.of());
                }
                case "def" -> define(line);
                case "let", "rule" -> declare(line, words[0]);
                case "offer", "watch" -> {
                    if (words.length < 2) throw new IllegalArgumentException(line);
                    bindings.add(new SearchFlow.Binding("term" + bindings.size(),
                            term(parser.parseTerm(line.substring(6))), words[0].equals("watch")));
                }
                default -> throw new IllegalArgumentException(line);
            }
        }
        return new SearchFlow(Long.parseLong(budget.split("\\s+")[1]), steps, language, bindings, limit == null ? 1024 : limit);
    }

    private void define(String line) {
        var match = DEF.matcher(line);
        if (!match.matches() || functions.size() >= 128) throw new IllegalArgumentException("Invalid definition");
        String name = match.group(1);
        String[] params = match.group(2).split(" ");
        if (params.length > ScientificFormula.MAX_INPUTS || functions.containsKey(name) || locals.containsKey(name)
                || name.equals("split") || name.startsWith("f64_") || name.matches("x\\d+")
                || java.util.Arrays.stream(Op.values()).anyMatch(op -> op.key.equalsIgnoreCase(name)))
            throw new IllegalArgumentException("Invalid function " + name);
        // No dynamic capture or recursion. Compile once with parameter indices as the only inputs.
        var scope = new SearchProgram();
        scope.functionBody = true;
        scope.functions.putAll(functions);
        for (int i = 0; i < params.length; i++) {
            if (params[i].startsWith("f64_") || scope.locals.put(params[i], ScientificFormula.input(i)) != null)
                throw new IllegalArgumentException("Invalid parameter " + params[i]);
        }
        functions.put(name, new Definition(params.length, scope.term(parser.parseTerm(match.group(3)))));
    }

    private void declare(String line, String kind) {
        if (kind.equals("rule")) {
            var rule = de.regelsuche.parse.RuleHeaderSyntax.header(line);
            if (!rule.hypotheses().isEmpty()) throw new IllegalArgumentException("Conditional rules require a proof");
            for (var name : rule.parameters()) {
                if (!name.matches("x[0-9]{1,8}") && !locals.containsKey(name))
                    throw new IllegalArgumentException("Unbound parameter " + name);
            }
            var equation = parser.parseEquation(rule.equation());
            bindings.add(new SearchFlow.Binding(rule.id() + "/left", term(equation.left()), false));
            bindings.add(new SearchFlow.Binding(rule.id() + "/right", term(equation.right()), false));
            return;
        }
        var parts = line.substring(4).split(" : Real := ", 2);
        String name = parts[0];
        if (parts.length != 2 || !name.matches("[a-zA-Z]\\w*") || name.matches("x\\d+")
                || name.startsWith("f64_") || functions.containsKey(name) || locals.containsKey(name)) throw new IllegalArgumentException(line);
        locals.put(name, term(parser.parseTerm(parts[1])));
    }

    private ScientificFormula term(Expr expr) {
        if (expr instanceof NumberExpr n) {
            var v = n.value();
            return ScientificFormula.literal(new BigDecimal(v.numerator())
                    .divide(new BigDecimal(v.denominator()), MathContext.DECIMAL128).doubleValue());
        }
        if (expr instanceof VariableExpr v) {
            if (v.name().matches("f64_[0-9a-f]{1,16}")) {
                double d = Double.longBitsToDouble(Long.parseUnsignedLong(v.name().substring(4), 16));
                if (!Double.isFinite(d)) throw new IllegalArgumentException("Expected finite coefficient");
                return ScientificFormula.literal(d);
            }
            if (locals.containsKey(v.name())) return locals.get(v.name());
            if (!functionBody && v.name().matches("x[0-9]{1,8}")) {
                int column = Integer.parseInt(v.name().substring(1));
                if (column >= inputWidth) throw new IllegalArgumentException("Undefined input");
                return ScientificFormula.input(column);
            }
        }
        if (expr instanceof BinaryExpr b) {
            Op op = switch (b.operator()) {
                case ADD -> Op.ADD;
                case SUB -> Op.SUBTRACT;
                case MUL -> Op.MULTIPLY;
                case DIV -> Op.DIVIDE;
                case POW -> Op.POWER;
                default -> throw new IllegalArgumentException("Unsupported operator");
            };
            return bounded(term(b.left()).binary(op, term(b.right())));
        }
        if (expr instanceof FunctionExpr fn && functions.containsKey(fn.name())) {
            var def = functions.get(fn.name());
            if (fn.arguments().size() != def.arity) throw new IllegalArgumentException("Bad arity for " + fn.name());
            var args = fn.arguments().stream().map(this::term).toArray(ScientificFormula[]::new);
            return bounded(def.body.withInputs(args));
        }
        if (expr instanceof FunctionExpr fn && fn.name().equals("split") && fn.arguments().size() == 4) {
            var a = fn.arguments();
            return bounded(ScientificFormula.split(term(a.get(0)), term(a.get(1)), term(a.get(2)), term(a.get(3))));
        }
        if (expr instanceof FunctionExpr fn && fn.arguments().size() == 1) {
            Op op = Op.valueOf(fn.name().toUpperCase(Locale.ROOT));
            if (op.symbol.equals(op.key)) return bounded(term(fn.argument()).unary(op));
        }
        throw new IllegalArgumentException("Unknown term " + expr);
    }

    private static ScientificFormula bounded(ScientificFormula f) {
        if (f.depth() > 128 || f.operationCount() > 8192) throw new IllegalArgumentException("Expression too large");
        return f;
    }
}
