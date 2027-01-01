package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Cross-task library. Only operation skeletons and aggregate utility leave training. */
public final class TransferLibrary {
    public record Example(String id, String program, double[][] x, double[] y) {}
    public record Family(ScientificFormula body, int support, double gain, int cost) {
        public double priority() { return gain * Math.log1p(support) / cost; }
    }

    private final List<Family> families;
    private static final String VERSION = "transfer-v1";
    private TransferLibrary(List<Family> families) {
        this.families = families.stream().sorted(Comparator.comparingDouble(Family::priority).reversed()
                .thenComparing(f -> f.body.expression())).toList();
    }

    public static TransferLibrary empty() { return new TransferLibrary(List.of()); }
    public List<Family> families() { return families; }

    /** Replace differing subtrees and all numerical leaves with fresh formal arguments. */
    static ScientificFormula common(Expr a, Expr b, int[] count) {
        if (a instanceof FunctionExpr l && b instanceof FunctionExpr r && !ScientificFormula.isLiteral(l)
                && l.name().equals(r.name()) && l.arguments().size() == r.arguments().size()) {
            var left = common(l.argument(), r.argument(), count);
            var op = ScientificFormula.operation(l);
            return l.arguments().size() == 1 ? left.unary(op) :
                    left.binary(op, common(l.arguments().get(1), r.arguments().get(1), count));
        }
        return ScientificFormula.input(count[0]++);
    }

    static String declaration(ScientificFormula f) {
        int arity = SharedFormula.compile(f).width();
        var args = IntStream.range(0, arity).mapToObj(i -> "x" + i).collect(Collectors.joining(" "));
        return "def basis (" + args + " : Real) : Real := " + f.expression().replace("**", "^");
    }

    public String serialize() {
        var out = new StringBuilder(VERSION).append('\n');
        for (var f : families) out.append(f.support).append('\t').append(f.gain).append('\t')
                .append(f.cost).append('\t').append(declaration(f.body)).append('\n');
        return out.toString();
    }

    public static TransferLibrary parse(String text) {
        var lines = text.lines().iterator();
        if (!lines.hasNext() || !VERSION.equals(lines.next())) throw new IllegalArgumentException("Invalid library");
        var list = new ArrayList<Family>();
        while (lines.hasNext()) {
            var fields = lines.next().split("\\t", -1);
            if (fields.length != 4 || list.size() >= 128) throw new IllegalArgumentException("Invalid entry");
            var bodies = SearchProgram.templates(fields[3]);
            if (bodies.size() != 1) throw new IllegalArgumentException("Missing definition");
            var f = new Family(bodies.getFirst(), Integer.parseInt(fields[0]), Double.parseDouble(fields[1]),
                    Integer.parseInt(fields[2]));
            if (f.support < 2 || !Double.isFinite(f.gain) || Math.abs(f.gain) > 1 || f.cost <= 0 ||
                    SharedFormula.compile(f.body).width() > 8 || f.body.boundedOperationCount() < 2 ||
                    f.body.boundedOperationCount() > 12 || !declaration(f.body).equals(fields[3]))
                throw new IllegalArgumentException("Invalid family");
            list.add(f);
        }
        return new TransferLibrary(list);
    }

    public static TransferLibrary learn(List<Example> examples) {
        var names = new HashSet<String>();
        var forms = new java.util.TreeMap<String,ScientificFormula>();
        var owners = new HashMap<String,Set<String>>();
        for (var e : examples) {
            if (!names.add(e.id)) throw new IllegalArgumentException("Duplicate training series");
            TransferFit.check(e.x,e.y);
            for (var f : SearchProgram.templates(e.program)) {
                if (f.boundedOperationCount() > 12) continue;
                var shape = common(f.tree(), f.tree(), new int[1]);
                if (SharedFormula.compile(shape).width() > 8) continue;
                forms.put(shape.expression(), shape);
                owners.computeIfAbsent(shape.expression(), k -> new HashSet<>()).add(e.id);
                if (forms.size() > 128) throw new IllegalArgumentException("Too many training forms");
            }
        }
        var support = new HashMap<String,Set<String>>();
        var candidates = new java.util.TreeMap<String,ScientificFormula>();
        for (var left : forms.values()) for (var right : forms.values()) {
            var body = common(left.tree(),right.tree(),new int[1]);
            if (body.boundedOperationCount() < 2) continue;
            String key = body.expression();
            var ids = support.computeIfAbsent(key, k -> new HashSet<>());
            ids.addAll(owners.get(left.expression()));
            ids.addAll(owners.get(right.expression()));
            candidates.put(key,body);
        }
        var ranked = new ArrayList<Family>();
        for (var item : candidates.entrySet()) {
            int n = support.get(item.getKey()).size();
            if (n < 2) continue;
            var body = item.getValue();
            double gain = 0;
            int cost = 0;
            for (var e : examples) {
                var score = TransferFit.utility(e.x,e.y,body);
                gain += score.gain();
                cost += score.cost();
            }
            ranked.add(new Family(body,n,gain/examples.size(),Math.max(1,cost)));
        }
        return new TransferLibrary(new TransferLibrary(ranked).families.stream().limit(128).toList());
    }

    /** Deterministic work budget in expanded feature operations, with a hard syntax filter. */
    public List<Family> select(FormulaLanguage language, int budget) {
        var chosen = new ArrayList<Family>();
        for (var family : families) {
            int work = family.body.boundedOperationCount();
            if (family.gain > 0 && work <= budget && language.allows(family.body)) {
                chosen.add(family);
                budget -= work;
            }
        }
        return List.copyOf(chosen);
    }

    /** Same selection as predictModel, retaining grouped out-of-fold losses and tie decisions. */
    public ForecastTrace explainPrediction(double[][] x, double[] y) {
        return TransferFit.trace(x,y,select(FormulaLanguage.unrestricted(),18));
    }

    /** Refit the model selected on inner groups. No test inputs or labels are needed. */
    public ScientificFormula predictModel(double[][] x, double[] y) {
        return TransferFit.choose(x, y, select(FormulaLanguage.unrestricted(), 18));
    }
}
