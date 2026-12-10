package de.regelsuche.sdk.optimization;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.iteration.BinaryFieldArithmetic;
import de.regelsuche.math.algorithms.iteration.BinaryFieldPacking;
import de.regelsuche.math.algorithms.power.FixedPowerCostModel;
import de.regelsuche.math.algorithms.power.FixedPowerOptimizer;
import de.regelsuche.math.algorithms.power.FixedPowerPlan;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Proposals for explicit pure field operations, using the existing checked core kernels. */
final class BinaryFieldCandidates {
    // At most 12 exponent bits and three windows need fewer than 512 transient cells.
    // The request's maximumStates bounds frontier states, not this kernel's temporary storage.
    private static final int MAX_POWER_CELLS = 512;
    record Rewrite(List<Expr> outputs, String rule) { Rewrite { outputs = List.copyOf(outputs); } }
    record Generated(List<Rewrite> rewrites, boolean complete) { Generated { rewrites = List.copyOf(rewrites); } }
    private record Group(BinaryFieldExpressions.Field field, Expr scalar) { }
    private final OptimizationRequest request;
    private final VerificationWork work;
    private final Map<BinaryFieldExpressions.Field, BinaryFieldArithmetic.Domain> fields = new HashMap<>();
    private final Map<BinaryFieldExpressions.Field, List<Integer>> squares = new HashMap<>();
    private boolean complete = true;

    BinaryFieldCandidates(OptimizationRequest request, VerificationWork work) { this.request = request; this.work = work; }

    Generated generate(List<Expr> outputs, List<Expr> nodes, int maximum) {
        var rewrites = new ArrayList<Rewrite>();
        var replacements = new IdentityHashMap<Expr, Expr>();
        boolean hasField = false;
        for (var node : nodes) {
            work.charge(1);
            if (!BinaryFieldExpressions.isField(node)) continue;
            hasField = true;
            var decoded = BinaryFieldExpressions.decode(node);
            Expr changed = replacement(decoded);
            if (changed != null) replacements.put(node, changed);
        }
        if (!hasField) return new Generated(List.of(), true);
        if (!replacements.isEmpty()) {
            var memo = new IdentityHashMap<Expr, Expr>();
            add(outputs, outputs.stream().map(output -> replace(output, replacements, memo)).toList(),
                "explicit-field-fixed-power-and-linear-square", maximum, rewrites);
        }
        if (request.selectedKinds().contains(NumericKind.INT) && request.selectedKinds().contains(NumericKind.LONG))
            add(outputs, packed(outputs), "explicit-field-computed-lanes", maximum, rewrites);
        return new Generated(rewrites, complete);
    }

    private BinaryFieldArithmetic.Domain domain(BinaryFieldExpressions.Field field) {
        work.charge(1);
        var known = fields.get(field); if (known != null) return known;
        var result = BinaryFieldArithmetic.verifyDomain(field.polynomial(), field.degree(), work.remaining(8), work::stopped);
        work.chargeCompleted(result.work());
        var verified = result.verified().orElseThrow(() -> new IllegalArgumentException(result.reason()));
        fields.put(field, verified); return verified;
    }

    private List<Integer> columns(BinaryFieldExpressions.Field field) {
        var known = squares.get(field); if (known != null) return known;
        var domain = domain(field); var columns = new ArrayList<Integer>();
        for (int bit = 0; bit < field.degree(); bit++) {
            work.charge(field.degree()); columns.add(domain.multiply(1 << bit, 1 << bit));
        }
        var result = List.copyOf(columns); squares.put(field, result); return result;
    }

    private Expr replacement(BinaryFieldExpressions.Decoded decoded) {
        var field = decoded.field(); var values = decoded.values();
        int exponent;
        switch (decoded.operation()) {
            case FIELD_SQUARE -> exponent = 2;
            case FIELD_MULTIPLY -> {
                BinaryFieldWork.inspect(values.getFirst(), work, 1);
                BinaryFieldWork.inspect(values.get(1), work, 1);
                if (!values.getFirst().equals(values.get(1))) return null;
                exponent = 2;
            }
            case FIELD_POWER -> exponent = decoded.integer(1);
            case FIELD_INVERSE_OR_ZERO -> exponent = (1 << field.degree()) - 2;
            default -> { return null; }
        }
        // Irreducibility and the polynomial representation establish a total multiplicative monoid.
        // The source's ordered trace is not an associativity premise.
        domain(field);
        var costs = new FixedPowerCostModel(BinaryFieldBackend.multiplyWork(field.degree()),
            BinaryFieldBackend.squareWork(field.degree()), 0, 1);
        var result = new FixedPowerOptimizer().searchBest(BigInteger.valueOf(exponent), 3, costs, true,
            work.remaining(MAX_POWER_CELLS), work::stopped);
        work.chargeCompleted(result.work()); complete &= result.complete();
        if (result.plan().isEmpty()) return null;
        return expression(field, values.getFirst(), result.plan().orElseThrow());
    }

    private Expr expression(BinaryFieldExpressions.Field field, Expr base, FixedPowerPlan plan) {
        var nodes = new ArrayList<Expr>(); nodes.add(JavaExpressions.literal(1)); nodes.add(BinaryFieldExpressions.normalize(field, base));
        for (var operation : plan.multiplications()) {
            work.charge(1);
            Expr left = nodes.get(operation.left()), right = nodes.get(operation.right());
            nodes.add(operation.left() == operation.right() ? BinaryFieldExpressions.linearMap(field, left, columns(field))
                : BinaryFieldExpressions.multiply(field, left, right));
        }
        return nodes.get(plan.resultIndex());
    }

    private Expr replace(Expr expression, Map<Expr, Expr> replacements, Map<Expr, Expr> memo) {
        work.charge(1);
        Expr replacement = replacements.get(expression); if (replacement != null) return replacement;
        if (JavaExpressions.isLiteral(expression) || expression instanceof VariableExpr) return expression;
        Expr known = memo.get(expression); if (known != null) return known;
        Expr result = new FunctionExpr(((FunctionExpr) expression).name(), JavaExpressions.operands(expression).stream()
            .map(child -> replace(child, replacements, memo)).toList());
        memo.put(expression, result); return result;
    }

    private List<Expr> packed(List<Expr> outputs) {
        var groups = new LinkedHashMap<Group, List<Integer>>();
        for (int output = 0; output < outputs.size(); output++) {
            work.charge(1); Expr expression = outputs.get(output);
            if (JavaExpressions.operationOf(expression).orElse(null) != NumericOperation.FIELD_MULTIPLY) continue;
            var decoded = BinaryFieldExpressions.decode(expression); var scalar = decoded.values().getFirst();
            BinaryFieldWork.inspect(scalar, work, 2L + groups.size());
            groups.computeIfAbsent(new Group(decoded.field(), scalar), ignored -> new ArrayList<>()).add(output);
        }
        if (groups.isEmpty()) return outputs;
        var changed = new ArrayList<>(outputs);
        for (var group : groups.entrySet()) for (int start = 0; start < group.getValue().size(); start += Long.BYTES)
            packGroup(outputs, changed, group.getKey(), group.getValue(), start);
        return changed;
    }

    private void packGroup(List<Expr> original, List<Expr> changed, Group group, List<Integer> positions, int start) {
        int lanes = Math.min(Long.BYTES, positions.size() - start); if (lanes < 2) return;
        var checked = BinaryFieldPacking.prepare(domain(group.field()), lanes, work.remaining(8), work::stopped);
        work.chargeCompleted(checked.work());
        if (checked.verified().isEmpty()) { complete = false; return; }
        var values = new ArrayList<Expr>();
        for (int lane = 0; lane < lanes; lane++) {
            work.charge(1); values.add(BinaryFieldExpressions.decode(original.get(positions.get(start + lane))).values().get(1));
        }
        Expr packed = BinaryFieldExpressions.packedMultiply(group.field(), group.scalar(), BinaryFieldExpressions.pack(group.field(), values),
            lanes, checked.verified().orElseThrow().plan().selectionMask());
        for (int lane = 0; lane < lanes; lane++) changed.set(positions.get(start + lane), BinaryFieldExpressions.lane(group.field(), packed, lane));
    }

    private void add(List<Expr> original, List<Expr> changed, String rule, int maximum, List<Rewrite> target) {
        if (changed == original) return;
        try {
            for (Expr output : changed) BinaryFieldWork.inspect(output, work, 3L + target.size());
        } catch (IllegalArgumentException outsideTransportBound) { complete = false; return; }
        if (changed.equals(original)) return;
        if (target.size() == maximum) { complete = false; return; }
        target.add(new Rewrite(changed, rule));
    }
}
