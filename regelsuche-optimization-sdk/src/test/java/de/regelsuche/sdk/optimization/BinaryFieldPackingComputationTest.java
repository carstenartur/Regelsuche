package de.regelsuche.sdk.optimization;

import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.sdk.optimization.BinaryFieldComputationTest.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.search.program.ComputationBackend;
import de.regelsuche.search.program.JointComputationPlan;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BinaryFieldPackingComputationTest {
    @Test void ordinarySearchPacksIndependentOutputsWithSignedValuesAndAnUnpackedTail() {
        for (int polynomial : new int[] {19, 0x11b, 0x11d}) checkPacked(field(polynomial), 9);
    }

    private static void checkPacked(BinaryFieldExpressions.Field field, int lanes) {
        var source = vector(field, lanes);
        var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT, NumericKind.LONG));
        var optimizer = new ComputationOptimizer();
        var candidate = assertInstanceOf(OptimizationResult.Candidate.class, optimizer.optimize(request, CancellationToken.NONE));
        assertInstanceOf(VerificationResult.Verified.class, optimizer.verify(request, candidate.plan(), CancellationToken.NONE));
        assertInstanceOf(VerificationResult.Verified.class, optimizer.reverify(request, candidate, CancellationToken.NONE));
        assertEquals(NumericOperation.FIELD_MULTIPLY, JavaExpressions.operationOf(candidate.plan().outputExpressions().get(8)).orElseThrow());
        assertTrue(candidate.cost().candidateCost().operationWork() < candidate.cost().sourceCost().operationWork());
        var original = ComputationOptimizer.prepare(source);
        for (int scalar = 0; scalar <= 255; scalar++) {
            var input = new HashMap<String, Object>(); input.put("x", scalar - 256);
            for (int lane = 0; lane < lanes; lane++) input.put("v" + lane, (scalar * 257) ^ (0x12345678 + lane * 131));
            var actual = candidate.prepared().execute(input); assertEquals(original.execute(input), actual);
            for (int lane = 0; lane < lanes; lane++) assertEquals(product(scalar, (Integer) input.get("v" + lane), field), actual.get("lane" + lane));
        }
    }

    @Test void packingRequiresLongSelectionAndChecksTheActualSelectorAndLaneSource() {
        var source = vector(field(0x11b), 3); var optimizer = new ComputationOptimizer();
        assertFalse(optimizer.optimize(request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT)),
            CancellationToken.NONE) instanceof OptimizationResult.Candidate);
        var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT, NumericKind.LONG));
        var candidate = assertInstanceOf(OptimizationResult.Candidate.class, optimizer.optimize(request, CancellationToken.NONE));
        var wrongSelector = candidate.plan().withOutputs(candidate.plan().outputExpressions().stream().map(e -> mutate(e, f -> {
            if (JavaExpressions.operationOf(f).orElseThrow() != NumericOperation.FIELD_PACKED_MULTIPLY) return f;
            var args = new ArrayList<>(f.arguments()); args.set(3, JavaExpressions.literal(0L)); return new FunctionExpr(f.name(), args);
        })).toList());
        assertFalse(optimizer.verify(request, wrongSelector, CancellationToken.NONE) instanceof VerificationResult.Verified);
        var reordered = new ArrayList<>(candidate.plan().outputExpressions()); reordered.set(0, reordered.get(1));
        assertFalse(optimizer.verify(request, candidate.plan().withOutputs(reordered), CancellationToken.NONE) instanceof VerificationResult.Verified);
    }

    private static JointComputationPlan vector(BinaryFieldExpressions.Field field, int lanes) {
        var inputs = new HashMap<String, ComputationBackend.Type>(); inputs.put("x", NumericKind.INT.type());
        var outputs = new ArrayList<JointComputationPlan.Output>();
        for (int lane = 0; lane < lanes; lane++) {
            inputs.put("v" + lane, NumericKind.INT.type()); Expr value = new VariableExpr("v" + lane);
            outputs.add(new JointComputationPlan.Output("lane" + lane, NumericKind.INT.type(), BinaryFieldExpressions.multiply(field, X, value)));
        }
        return new JointComputationPlan(inputs, java.util.Map.of(), outputs);
    }
}
