package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional post-fit stage. Input order defines local search branches.
 * Scores use fitting observations only. A proposal is not an identity proof. */
public final class DiverseFormulaSearch {
    public record Result(Optional<ScientificFormula> proposal, int evaluated, int transfers,
                         int frontierSize, int structures, double residualScale) {}
    private record Entry(ScientificFormula formula, double[] predictions, int owner,
                         double error, String shape) {
        int size() { return formula.boundedOperationCount(); }
    }

    private static String shape(Expr e) {
        if (!(e instanceof FunctionExpr f)) return "x";
        if (isLiteral(f)) return "#";
        var s = new StringBuilder(f.name()).append('(');
        for (var child : f.arguments()) s.append(shape(child)).append(',');
        return s.append(')').toString();
    }

    private static final class Archive {
        final List<Entry> front = new ArrayList<>();
        final List<Entry> diverse = new ArrayList<>();
        final Entry[] local;
        Archive(int count) { local = new Entry[count]; }

        void add(Entry next) {
            var old = local[next.owner];
            if (old == null || next.error < old.error) local[next.owner] = next;
            boolean dominated = false;
            for (int i = front.size() - 1; i >= 0; --i) {
                var other = front.get(i);
                if (other.error <= next.error && other.size() <= next.size()) dominated = true;
                else if (next.error <= other.error && next.size() <= other.size()) front.remove(i);
            }
            if (!dominated) front.add(next);
            for (int i = 0; i < diverse.size(); i++) {
                var other = diverse.get(i);
                if (other.shape.equals(next.shape)) {
                    if (next.error < other.error) diverse.set(i, next);
                    return;
                }
            }
            diverse.add(next);
        }
    }

    private static final class Run {
        final double[][] x;
        final double[] y;
        final Archive pool;
        final double scale, noise, prior;
        final List<Entry> parts = new ArrayList<>();
        final double[] scratch;
        int evaluated, transfers;
        Entry chosen;
        ScientificFormula phaseChange;

        Run(double[][] x, double[] y, double[] incumbent, int count) {
            this.x = x;
            this.y = y;
            pool = new Archive(count);
            scratch = new double[y.length];
            double max = 0;
            for (int i = 0; i < y.length; i++) {
                max = Math.max(max, Math.abs(y[i]));
                scratch[i] = y[i] - incumbent[i];
            }
            scale = Math.max(max, 1e-100);
            Arrays.sort(scratch);
            double center = scratch[y.length / 2];
            for (int i = 0; i < y.length; i++) scratch[i] = Math.abs(scratch[i] - center);
            Arrays.sort(scratch);
            // Residual MAD includes model bias and measurement noise.
            noise = Math.min(.25, 1.4826 * scratch[y.length / 2] / scale);
            prior = loss(incumbent);
        }

        double loss(double[] prediction) {
            double sum = 0, cap = Math.max(1e-10, 2.5 * noise);
            for (int i = 0; i < y.length; i++) {
                double d = Math.abs(prediction[i] - y[i]) / scale;
                if (!Double.isFinite(d)) return Double.POSITIVE_INFINITY;
                sum += d < cap ? d*d : cap*(2*d-cap);
            }
            return Math.sqrt(sum / y.length);
        }

        void insert(ScientificFormula f, int owner) {
            if (f.boundedOperationCount() > 30) return;
            for (var e : parts) if (owner == e.owner && f.tree().equals(e.formula.tree())) return;
            double[] v = new double[y.length];
            for (int i = 0; i < y.length; i++) v[i] = f.applyAsDouble(x[i]);
            double loss = loss(v);
            if (!Double.isFinite(loss)) return;
            var entry = new Entry(f, v, owner, loss, shape(f.tree()));
            parts.add(entry);
            pool.add(entry);
        }

        static ScientificFormula rotate(Expr node, int dimensions) {
            if (!(node instanceof FunctionExpr f) || isLiteral(f))
                return fromPortableTree(node, dimensions);
            var op = operation(f);
            if ((op == Op.SIN || op == Op.COS) && f.argument() instanceof FunctionExpr arg
                    && !isLiteral(arg) && (operation(arg) == Op.ADD || operation(arg) == Op.SUBTRACT)) {
                for (int i = 0; i < 2; i++) {
                    if (!(arg.arguments().get(i) instanceof FunctionExpr c) || !isLiteral(c)) continue;
                    boolean minus = operation(arg) == Op.SUBTRACT;
                    double angle = literalValue(c) * (minus && i == 1 ? -1 : 1);
                    double k = Math.rint(angle / (Math.PI / 2));
                    if (Math.abs(k) > 1024 || k == 0 || Math.abs(angle - k * (Math.PI / 2)) > 1e-11) continue;
                    var u = rotate(arg.arguments().get(1-i), dimensions);
                    int phase = Math.floorMod((int) k + (op == Op.COS ? 1 : 0), 4);
                    var base = phase % 2 == 0 ? u.sin() : u.cos();
                    boolean negate = (phase >= 2) != (minus && i == 0 && phase % 2 == 0);
                    return negate ? literal(-1).multiply(base) : base;
                }
            }
            var left = rotate(f.argument(), dimensions);
            return f.arguments().size() == 1 ? left.unary(op)
                    : left.binary(op, rotate(f.arguments().get(1), dimensions));
        }

        static boolean number(ScientificFormula f, double n) {
            return f.tree() instanceof FunctionExpr c && isLiteral(c) && literalValue(c) == n;
        }

        static ScientificFormula compact(Expr node, int dimensions) {
            if (!(node instanceof FunctionExpr f)) return fromPortableTree(node, dimensions);
            if (isLiteral(f)) {
                double v = literalValue(f);
                double half = Math.rint(2*v)/2;
                return literal(Math.abs(half-v) < 1e-14 ? half : v);
            }
            var op = operation(f);
            var a = compact(f.argument(), dimensions);
            if (f.arguments().size() == 1) return a.unary(op);
            var b = compact(f.arguments().get(1), dimensions);
            if (op == Op.MULTIPLY) {
                if (number(a, 0) || number(b, 0)) return literal(0);
                if (number(a, 1)) return b;
                if (number(b, 1)) return a;
            }
            if (op == Op.ADD && number(a, 0)) return b;
            if ((op == Op.ADD || op == Op.SUBTRACT) && number(b, 0)) return a;
            return a.binary(op, b);
        }

        void seed(ScientificFormula f, int owner) {
            if (f.boundedOperationCount() > 30 || f.portableTree().isEmpty()) return;
            String text = owner == 0 ? f.expression() : "";
            if (text.contains("sin") || text.contains("cos")) {
                var simplified = compact(f.tree(), x[0].length);
                var rotated = rotate(simplified.tree(), x[0].length);
                if (!rotated.tree().equals(simplified.tree())) {
                    phaseChange = rotated;
                    insert(rotated, owner);
                }
            }
            insert(f, owner);
            if (!(f.tree() instanceof FunctionExpr root) || isLiteral(root)) return;
            for (var child : root.arguments()) {
                if (child instanceof FunctionExpr c && isLiteral(c)) continue;
                insert(fromPortableTree(child, x[0].length), owner);
            }
            if (operation(root) == Op.SIN || operation(root) == Op.COS) {
                Expr arg = root.argument();
                if (arg instanceof FunctionExpr c && !isLiteral(c)
                        && (operation(c) == Op.ADD || operation(c) == Op.SUBTRACT)) {
                    for (var t : c.arguments()) if (!(t instanceof FunctionExpr z && isLiteral(z))) {
                        var g = fromPortableTree(t, x[0].length);
                        insert(operation(root) == Op.SIN ? g.cos() : g.sin(), owner);
                    }
                }
            }
        }

        void consider(Entry e, int complexity) {
            if (prior < 1e-10 && (phaseChange != e.formula || e.size() >= complexity)) return;
            if (e.error > 1e-11 || e.size() + 2 >= y.length || e.size() > complexity) return;
            if (!(e.error < prior * .05 || (prior < 1e-11 && e.error <= 1e-13))) return;
            for (int i = 0; i < y.length; i++)
                if (Math.abs(e.predictions[i] - y[i]) > 1e-10 * Math.min(scale, 1 + Math.abs(y[i]))) return;
            if (chosen == null || e.size() < chosen.size()
                    || (e.size() == chosen.size() && e.error < chosen.error)) chosen = e;
        }

        double exchange(Entry a, Entry b, int op, int complexity) {
            evaluated++;
            if (a.owner != b.owner) transfers++;
            for (int i = 0; i < y.length; i++) {
                double u = a.predictions[i], v = b.predictions[i];
                scratch[i] = switch (op) {
                    case 0 -> u + v;
                    case 1 -> u - v;
                    case 2 -> u * v;
                    default -> u / v;
                };
            }
            double score = loss(scratch);
            if (score < a.error && a.size() + b.size() < 29) {
                var f = switch (op) {
                    case 0 -> a.formula.add(b.formula);
                    case 1 -> a.formula.subtract(b.formula);
                    case 2 -> a.formula.multiply(b.formula);
                    default -> a.formula.divide(b.formula);
                };
                var e = new Entry(f, scratch.clone(), a.owner, score, shape(f.tree()));
                pool.add(e);
                consider(e, complexity);
            }
            return Math.max(0, a.error - score) / Math.max(1e-12, a.error + noise);
        }
    }

    /** In local-only mode no formula or subtree is transferred between ranks. */
    public Result search(double[][] x, double[] y, double[] incumbent, int complexity,
                         List<ScientificFormula> ranked, int budget, boolean share,
                         EquationSearchDeadline deadline) {
        EquationCandidateContext.checkObservations(x, y);
        Objects.requireNonNull(deadline);
        if (incumbent.length != y.length || complexity < 0 || budget < 0 || budget > 4096
                || Arrays.stream(incumbent).anyMatch(v -> !Double.isFinite(v)))
            throw new IllegalArgumentException("Invalid incumbent or budget");
        int count = Math.min(8, ranked.size());
        var run = new Run(x, y, incumbent, count);
        if (budget > 0) for (int i = 0; i < count && !deadline.stopRequested(); i++)
            run.seed(ranked.get(i), i);
        for (var e : run.parts) run.consider(e, complexity);
        int[] pulls = new int[count];
        double[] gain = new double[count];
        while (run.evaluated < budget && !deadline.stopRequested()) {
            int best = -1;
            double priority = -1;
            for (int i = 0; i < count; i++) {
                if (run.pool.local[i] == null) continue;
                double value = gain[i] / (1 + pulls[i]) + 1.0 / Math.sqrt(1 + pulls[i]);
                if (value > priority) { best = i; priority = value; }
            }
            if (best < 0) break;
            int k = pulls[best]++;
            var a = run.pool.local[best];
            var source = switch ((k / 4) % 3) {
                case 0 -> run.pool.diverse;
                case 1 -> run.pool.front;
                default -> run.parts;
            };
            var b = source.get((best + 1 + k / 12) % source.size());
            if (!share) {
                b = a;
                for (int i = 0; i < run.parts.size(); i++) {
                    var p = run.parts.get((i + k / 4) % run.parts.size());
                    if (p.owner == best) { b = p; break; }
                }
            }
            gain[best] += run.exchange(a, b, k % 4, complexity);
        }
        return new Result(Optional.ofNullable(run.chosen).map(Entry::formula), run.evaluated,
                run.transfers, run.pool.front.size(), run.pool.diverse.size(), run.noise);
    }
}
