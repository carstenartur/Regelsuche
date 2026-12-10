package de.regelsuche.sdk.optimization;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.search.program.JointComputationPlan;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FixedPowerComputationTest {
    private static final Expr X = new VariableExpr("x"), M = new VariableExpr("m");

    @Test void ordinarySearchFindsCheckedChainsAndKeepsAllOutputsForNonUnits() {
        var source = plan(chain(15), chain(3));
        var request = request(source, OptimizationBudget.DEFAULT);
        var optimizer = new ComputationOptimizer();
        var candidate = assertInstanceOf(OptimizationResult.Candidate.class, optimizer.optimize(request, CancellationToken.NONE));
        assertInstanceOf(VerificationResult.Verified.class, optimizer.verify(request, candidate.plan(), CancellationToken.NONE));
        assertInstanceOf(VerificationResult.Verified.class, optimizer.reverify(request, candidate, CancellationToken.NONE));
        assertTrue(candidate.cost().candidateCost().operationWork() < candidate.cost().sourceCost().operationWork());
        assertTrue(candidate.evidence().proofMethods().contains("AFFINE_MODULAR_NORMAL_FORM"));
        var original = ComputationOptimizer.prepare(source);
        for (int modulus : new int[] {1, 7, 35, 101}) checkResidues(original, candidate, modulus);
    }

    private static void checkResidues(de.regelsuche.search.program.PreparedJointComputation original,
            OptimizationResult.Candidate candidate, int modulus) {
        for (int value = -35; value <= 35; value++) {
            var input = Map.<String, Object>of("x", BigInteger.valueOf(value), "m", BigInteger.valueOf(modulus));
            var result = candidate.prepared().execute(input);
            assertEquals(original.execute(input), result);
            assertEquals(BigInteger.valueOf(value).modPow(BigInteger.valueOf(15), BigInteger.valueOf(modulus)), result.get("power0"));
            assertEquals(7, result.get("unrelated"));
        }
    }

    @Test void zeroOneAndOpaqueLargeModPowKeepTheirOriginalBackendOperation() {
        var optimizer = new ComputationOptimizer();
        for (int exponent : new int[] {0, 1, 254}) {
            var source = plan(power(exponent));
            var request = request(source, OptimizationBudget.DEFAULT);
            assertInstanceOf(OptimizationResult.NoImprovement.class, optimizer.optimize(request, CancellationToken.NONE));
            assertInstanceOf(VerificationResult.Verified.class, optimizer.verify(request, source, CancellationToken.NONE));
            for (int base : new int[] {0, 1, 5, 7, 35}) {
                var input = Map.<String, Object>of("x", BigInteger.valueOf(base), "m", BigInteger.valueOf(35));
                assertEquals(BigInteger.valueOf(base).modPow(BigInteger.valueOf(exponent), BigInteger.valueOf(35)),
                    ComputationOptimizer.prepare(source).execute(input).get("power0"));
            }
        }
    }

    @Test void originalRemainsACompetingCandidateAndForgedResultsAreRejected() {
        var source = plan(chain(5));
        var request = request(source, OptimizationBudget.DEFAULT);
        var optimizer = new ComputationOptimizer();
        CandidateRanking preferOriginal = (plan, prepared) -> new CandidateRanking.Assessment(
            plan.outputExpressions().equals(source.outputExpressions()) ? 0 : 1_000, 1, 1);
        var retained = optimizer.optimize(request, CancellationToken.NONE, preferOriginal);
        assertTrue(retained instanceof OptimizationResult.NoImprovement || retained instanceof OptimizationResult.Inconclusive,
            "A rejected alternative may leave the relation incomplete; it cannot replace the cheaper original: " + retained);
        var candidate = assertInstanceOf(OptimizationResult.Candidate.class, optimizer.optimize(request, CancellationToken.NONE));
        var wrong = source.withOutputs(List.of(chain(4), JavaExpressions.literal(7)));
        assertFalse(optimizer.verify(request, wrong, CancellationToken.NONE) instanceof VerificationResult.Verified);
        var forged = new OptimizationResult.Candidate(wrong, ComputationOptimizer.prepare(wrong), candidate.evidence(),
            candidate.obligations(), candidate.cost(), candidate.searchCompletion(), candidate.work());
        assertFalse(optimizer.reverify(request, forged, CancellationToken.NONE) instanceof VerificationResult.Verified);
    }

    @Test void workAndCancellationStopTheNormalEntryWithoutAnUncheckedCandidate() {
        var source = plan(chain(15));
        var optimizer = new ComputationOptimizer();
        assertInstanceOf(OptimizationResult.BudgetExceeded.class, optimizer.optimize(
            request(source, new OptimizationBudget(10, 128, 32, 5_000)), CancellationToken.NONE));
        var request = request(source, OptimizationBudget.DEFAULT);
        assertInstanceOf(OptimizationResult.Cancelled.class, optimizer.optimize(request, () -> true));
        assertInstanceOf(VerificationResult.Cancelled.class, optimizer.verify(request, source, () -> true));
    }

    private static Expr chain(int exponent) {
        Expr result = X;
        for (int i = 1; i < exponent; i++) result = JavaExpressions.operation(NumericKind.BIG_INTEGER,
            NumericOperation.MOD_MULTIPLY, result, X, M);
        return result;
    }

    private static Expr power(int exponent) {
        return JavaExpressions.operation(NumericKind.BIG_INTEGER, NumericOperation.MOD_POW,
            X, JavaExpressions.literal(BigInteger.valueOf(exponent)), M);
    }

    private static JointComputationPlan plan(Expr... expressions) {
        var outputs = new ArrayList<JointComputationPlan.Output>();
        for (int i = 0; i < expressions.length; i++) outputs.add(new JointComputationPlan.Output("power" + i,
            NumericKind.BIG_INTEGER.type(), expressions[i]));
        outputs.add(new JointComputationPlan.Output("unrelated", NumericKind.INT.type(), JavaExpressions.literal(7)));
        return new JointComputationPlan(Map.of("x", NumericKind.BIG_INTEGER.type(), "m", NumericKind.BIG_INTEGER.type()), Map.of(), outputs);
    }

    private static OptimizationRequest request(JointComputationPlan plan, OptimizationBudget budget) {
        var assumptions = Set.of(
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_VALUE_SEMANTICS, "x", "", "immutable integer value"),
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_VALUE_SEMANTICS, "m", "", "immutable integer value"),
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_BIT_LENGTH_BOUND, "x", "32", "bounded input"),
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_BIT_LENGTH_BOUND, "m", "32", "bounded modulus"),
            new SemanticAssumption(SemanticAssumption.Kind.POSITIVE, "m", "", "positive modulus"));
        return new OptimizationRequest(plan, SourceEvaluationTrace.fromPlan(plan), Set.of(NumericKind.BIG_INTEGER, NumericKind.INT),
            ComputationOptimizer.SEMANTICS_REVISION, assumptions, SafetyProfile.PRESERVE_JAVA,
            OptimizationGoal.LOWER_ESTIMATED_RUNTIME, budget, CheckedPolicy.NONE);
    }
}
