package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.program.ComputationBackend;
import de.regelsuche.search.program.JointComputationPlan;
import de.regelsuche.search.program.JointPlanSearch;
import de.regelsuche.search.program.PreparedJointComputation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/** Binary64 domain of the shared typed plan search. A prepared topological schedule runs
 * on primitive doubles, without parsing, reflection or Java compilation on incoming samples. */
public final class ScientificEvaluationPlan implements ToDoubleFunction<double[]> {
    private static final ComputationBackend.Type DOUBLE = new ComputationBackend.Type("scientific.binary64", Double.class);
    private static final Backend BACKEND = new Backend();
    private static final Domain DOMAIN = new Domain();

    private record Slot(ScientificFormula.Op op, int left, int right, int column, double literal) {
        double value(double[] row, double[] scratch) {
            if (op != null) return op.evaluate(scratch[left], right < 0 ? 0.0 : scratch[right]);
            return column < 0 ? literal : row[column];
        }
    }

    private final Slot[] schedule;
    private final int operations;
    private final int output;

    private ScientificEvaluationPlan(SharedFormula dag) {
        var slots = dag.slots();
        schedule = new Slot[slots.size()];
        output = schedule.length-1;
        operations = dag.operations();
        for (int i=0;i<schedule.length;i++) {
            var s = slots.get(i);
            schedule[i] = new Slot(s.op(),s.left(),s.right(),s.op()==null ? s.left() : -1,s.literal());
        }
    }

    private ScientificEvaluationPlan(PreparedJointComputation prepared) {
        var nodes = prepared.nodes();
        schedule = new Slot[nodes.size()];
        output = prepared.outputBindings().get("prediction");
        operations = Math.toIntExact(prepared.cost().operationWork());
        for (int i = 0; i < nodes.size(); i++) {
            var node = nodes.get(i);
            if (node.expression() instanceof VariableExpr variable) {
                schedule[i] = new Slot(null, -1, -1, Integer.parseInt(variable.name().substring(1)), 0);
            } else {
                var function = (FunctionExpr) node.expression();
                if (ScientificFormula.isLiteral(function)) {
                    schedule[i] = new Slot(null, -1, -1, -1, ScientificFormula.literalValue(function));
                } else {
                    var arguments = node.arguments();
                    schedule[i] = new Slot(ScientificFormula.operation(function), arguments.getFirst(),
                            arguments.size() == 2 ? arguments.get(1) : -1, -1, 0);
                }
            }
        }
    }

    /** Bounded search over binary64 identities and sharing of structurally identical pure subexpressions.
     * The work measure counts scalar operations, including a Math call as one operation. */
    public static Optional<ScientificEvaluationPlan> prepare(ScientificFormula formula) {
        // At most 481 expanded expression nodes plus the plan's output envelope.
        // This is below both the planner's structural and preparation-work limits.
        if (formula.boundedOperationCount() == 0) return Optional.empty();
        if (formula.boundedOperationCount() > 240 || formula.depth() >= JointComputationPlan.MAX_DEPTH - 2)
            return formula.portableTree().map(ignored -> new ScientificEvaluationPlan(SharedFormula.compile(formula)));
        var inputs = new HashMap<String, ComputationBackend.Type>();
        collectInputs(formula.tree(), inputs);
        var source = new JointComputationPlan(inputs, Map.of(), List.of(
                new JointComputationPlan.Output("prediction", DOUBLE, formula.tree())));
        var search = new JointPlanSearch(BACKEND, DOMAIN, new JointPlanSearch.Weights(1, 0, 0, 0), 1);
        var found = search.optimize(source, new MoveSearch.Budget(2, 2, 200_000, 4, 200_000));
        return Optional.of(new ScientificEvaluationPlan(found.prepared()));
    }

    public int operationCount() { return operations; }

    @Override public double applyAsDouble(double[] inputs) {
        return evaluate(inputs, new double[schedule.length]);
    }

    /** An independent single-consumer evaluator that reuses its primitive register buffer. */
    public ToDoubleFunction<double[]> newEvaluator() {
        double[] scratch = new double[schedule.length];
        return row -> evaluate(row, scratch);
    }

    private double evaluate(double[] inputs, double[] scratch) {
        for (int slot = 0; slot < schedule.length; slot++) scratch[slot] = schedule[slot].value(inputs, scratch);
        return scratch[output];
    }

    private static void collectInputs(Expr tree, Map<String, ComputationBackend.Type> inputs) {
        if (tree instanceof VariableExpr variable) {
            inputs.put(variable.name(), DOUBLE);
        } else {
            for (var child : ((FunctionExpr) tree).arguments()) collectInputs(child, inputs);
        }
    }

    private static final class Domain implements JointPlanSearch.Domain {
        @Override public String revision() { return "scientific-binary64/v1"; }

        @Override public JointPlanSearch.Generation generate(JointComputationPlan source, int maximum) {
            var original = source.outputs().getFirst().expression();
            int[] visits = {0};
            var reduced = reduce(original, visits);
            var proposals = original.equals(reduced) ? List.<JointPlanSearch.Proposal>of() : List.of(
                    new JointPlanSearch.Proposal("binary64-constant-and-identity", source.withOutputs(List.of(reduced)).expression()));
            return new JointPlanSearch.Generation(proposals, visits[0], true);
        }

        @Override public JointPlanSearch.Verification verify(JointComputationPlan source, JointComputationPlan target) {
            int[] visits = {0};
            var left = reduce(source.outputs().getFirst().expression(), visits);
            var right = reduce(target.outputs().getFirst().expression(), visits);
            return new JointPlanSearch.Verification(left.equals(right), visits[0]);
        }
    }

    private static Expr reduce(Expr tree, int[] visits) {
        visits[0]++;
        if (!(tree instanceof FunctionExpr function) || ScientificFormula.isLiteral(function)) return tree;
        var op = ScientificFormula.operation(function);
        var args = function.arguments().stream().map(child -> reduce(child, visits)).toList();
        var left = args.getFirst();
        var right = args.size() == 2 ? args.get(1) : null;
        if (left instanceof FunctionExpr l && ScientificFormula.isLiteral(l) && (right == null
                || right instanceof FunctionExpr r && ScientificFormula.isLiteral(r))) {
            double value = op.evaluate(ScientificFormula.literalValue(l),
                    right == null ? 0.0 : ScientificFormula.literalValue((FunctionExpr) right));
            return ScientificFormula.literalTree(value);
        }
        // These identities preserve finite values, infinities, signed zeros and the NaN classification.
        if (op == ScientificFormula.Op.MULTIPLY && is(left, 1.0)) return right;
        if ((op == ScientificFormula.Op.MULTIPLY || op == ScientificFormula.Op.DIVIDE) && is(right, 1.0)) return left;
        if (op == ScientificFormula.Op.SUBTRACT && is(right, 0.0)) return left;
        if (op == ScientificFormula.Op.ADD && is(right, -0.0)) return left;
        if (op == ScientificFormula.Op.ADD && is(left, -0.0)) return right;
        return new FunctionExpr(function.name(), args);
    }

    private static boolean is(Expr tree, double value) {
        return tree instanceof FunctionExpr function && ScientificFormula.isLiteral(function)
                && Double.doubleToRawLongBits(ScientificFormula.literalValue(function)) == Double.doubleToRawLongBits(value);
    }

    private static final class Backend implements ComputationBackend {
        @Override public Type literalType(NumberExpr literal) { throw new IllegalArgumentException("expected binary64 literal"); }
        @Override public Object literal(NumberExpr literal) { throw new IllegalArgumentException("expected binary64 literal"); }
        @Override public Operation operation(Expr expression) {
            var function = (FunctionExpr) expression;
            boolean literal = ScientificFormula.isLiteral(function);
            return new Operation(function.name(), java.util.Collections.nCopies(function.arguments().size(), DOUBLE),
                    DOUBLE, literal ? 0 : 1, 1);
        }
        @Override public Object apply(Operation op, List<Object> args) {
            var function = new FunctionExpr(op.id(), List.of());
            if (ScientificFormula.isLiteral(function)) return ScientificFormula.literalValue(function);
            return ScientificFormula.operation(function).evaluate((Double) args.getFirst(), args.size() == 1 ? 0.0 : (Double) args.get(1));
        }
    }
}
