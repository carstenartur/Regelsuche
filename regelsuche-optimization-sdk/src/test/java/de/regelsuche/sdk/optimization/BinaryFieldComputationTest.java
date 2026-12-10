package de.regelsuche.sdk.optimization;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.search.program.JointComputationPlan;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

class BinaryFieldComputationTest {
    static final Expr X = new VariableExpr("x");
    static BinaryFieldExpressions.Field field(int polynomial) {
        return new BinaryFieldExpressions.Field(31 - Integer.numberOfLeadingZeros(polynomial), polynomial,
            BinaryFieldExpressions.Representation.POLYNOMIAL_LOW_BITS_INT);
    }

    @Test void normalEntryOptimizesVerifiesAndReplaysMultipleFieldsAndOutputs() {
        for (int polynomial : new int[] {7, 11, 19, 0x11b, 0x11d}) checkField(field(polynomial));
    }

    private static void checkField(BinaryFieldExpressions.Field field) {
        var source = plan(BinaryFieldExpressions.inverseOrZero(field, X), BinaryFieldExpressions.power(field, X, 15),
            BinaryFieldExpressions.square(field, X), BinaryFieldExpressions.power(field, X, 0),
            BinaryFieldExpressions.power(field, X, 1), JavaExpressions.literal(37));
        var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT));
        var optimizer = new ComputationOptimizer();
        var outcome = optimizer.optimize(request, CancellationToken.NONE);
        var candidate = assertInstanceOf(OptimizationResult.Candidate.class, outcome, outcome::toString);
        assertInstanceOf(VerificationResult.Verified.class, optimizer.verify(request, candidate.plan(), CancellationToken.NONE));
        assertInstanceOf(VerificationResult.Verified.class, optimizer.reverify(request, candidate, CancellationToken.NONE));
        assertTrue(candidate.cost().candidateCost().operationWork() < candidate.cost().sourceCost().operationWork());
        assertTrue(candidate.evidence().proofMethods().contains("EXPLICIT_BINARY_FIELD_MONOMIAL_AND_PROJECTION"));
        var original = ComputationOptimizer.prepare(source);
        for (int value = -128; value <= 255; value++) {
            var input = Map.<String, Object>of("x", value); var actual = candidate.prepared().execute(input);
            assertEquals(original.execute(input), actual);
            assertEquals(power(value, field.mask() - 1, field), actual.get("out0"));
            assertEquals(power(value, 15, field), actual.get("out1"));
            assertEquals(product(value, value, field), actual.get("out2"));
            assertEquals(1, actual.get("out3")); assertEquals(value & field.mask(), actual.get("out4"));
            assertEquals(37, actual.get("out5"));
        }
    }

    @Test void independentCheckerRejectsChangedFieldRepresentationAndSquareColumns() {
        var source = plan(BinaryFieldExpressions.inverseOrZero(field(0x11b), X));
        var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT)); var optimizer = new ComputationOptimizer();
        var outcome = optimizer.optimize(request, CancellationToken.NONE);
        var candidate = assertInstanceOf(OptimizationResult.Candidate.class, outcome, outcome::toString);
        var otherField = candidate.plan().withOutputs(candidate.plan().outputExpressions().stream()
            .map(e -> mutate(e, f -> metadata(f, 2, JavaExpressions.literal(0x11d)))).toList());
        assertFalse(optimizer.verify(request, otherField, CancellationToken.NONE) instanceof VerificationResult.Verified);
        var forged = new OptimizationResult.Candidate(otherField, ComputationOptimizer.prepare(otherField), candidate.evidence(),
            candidate.obligations(), candidate.cost(), candidate.searchCompletion(), candidate.work());
        assertFalse(optimizer.reverify(request, forged, CancellationToken.NONE) instanceof VerificationResult.Verified);
        rejectMutation(optimizer, request, candidate.plan(), f -> metadata(f, 1, JavaExpressions.literal(1)));
        rejectMutation(optimizer, request, candidate.plan(), f -> metadata(f, 3, JavaExpressions.literal(7)));
        rejectMutation(optimizer, request, candidate.plan(), f -> {
            if (JavaExpressions.operationOf(f).orElseThrow() != NumericOperation.FIELD_LINEAR_MAP) return f;
            var arguments = new ArrayList<>(f.arguments());
            arguments.set(1, JavaExpressions.literal(BinaryFieldExpressions.longLiteral(arguments.get(1)) ^ 1));
            return new FunctionExpr(f.name(), arguments);
        });
    }

    private static void rejectMutation(ComputationOptimizer optimizer, OptimizationRequest request,
            JointComputationPlan candidate, UnaryOperator<FunctionExpr> mutation) {
        var changed = candidate.withOutputs(candidate.outputExpressions().stream().map(e -> mutate(e, mutation)).toList());
        assertNotEquals(candidate.outputExpressions(), changed.outputExpressions());
        assertFalse(optimizer.verify(request, changed, CancellationToken.NONE) instanceof VerificationResult.Verified);
    }

    @Test void integerKindsDoNotDeclareAFieldAndNormalizationCannotBeDropped() {
        var optimizer = new ComputationOptimizer(); var field = field(0x11b);
        var ordinary = plan(JavaExpressions.operation(NumericKind.INT, NumericOperation.MULTIPLY, X, X));
        assertFalse(optimizer.verify(request(ordinary, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT)),
            plan(BinaryFieldExpressions.square(field, X)), CancellationToken.NONE) instanceof VerificationResult.Verified);
        var normalized = plan(BinaryFieldExpressions.power(field, X, 1));
        assertFalse(optimizer.verify(request(normalized, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT)),
            plan(X), CancellationToken.NONE) instanceof VerificationResult.Verified);
        var reducible = plan(BinaryFieldExpressions.square(field(0x101), X));
        assertInstanceOf(OptimizationResult.Unsupported.class,
            optimizer.optimize(request(reducible, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT)), CancellationToken.NONE));
    }

    @Test void originalSelectionBudgetAndCancellationRemainNormalEntryDecisions() {
        var source = plan(BinaryFieldExpressions.power(field(19), X, 15));
        var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT)); var optimizer = new ComputationOptimizer();
        int[] assessed = new int[2];
        CandidateRanking original = (plan, prepared) -> {
            int alternative = plan.outputExpressions().equals(source.outputExpressions()) ? 0 : 1;
            assessed[alternative]++;
            return new CandidateRanking.Assessment(alternative * 1_000_000L, 1, 1);
        };
        var retained = optimizer.optimize(request, CancellationToken.NONE, original);
        assertTrue(retained instanceof OptimizationResult.NoImprovement || retained instanceof OptimizationResult.Inconclusive,
            retained::toString);
        assertTrue(assessed[0] > 0 && assessed[1] > 0, "original and an admitted alternative must both be ranked");
        assertInstanceOf(OptimizationResult.BudgetExceeded.class, optimizer.optimize(request(source,
            new OptimizationBudget(10, 128, 32, 5000), Set.of(NumericKind.INT)), CancellationToken.NONE));
        assertInstanceOf(OptimizationResult.Cancelled.class, optimizer.optimize(request, () -> true));
        assertInstanceOf(VerificationResult.Cancelled.class, optimizer.verify(request, source, () -> true));
    }

    @Test void constantFoldingReservesActualFixedFieldWorkBeforeEvaluation() {
        var field = field(0x11b);
        for (Expr expression : List.of(BinaryFieldExpressions.power(field, JavaExpressions.literal(16), 4095),
                BinaryFieldExpressions.inverseOrZero(field, JavaExpressions.literal(16)))) {
            var source = plan(expression); var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT));
            long runtimeWork = BinaryFieldBackend.operation(expression).work();
            var work = new VerificationWork(request, CancellationToken.NONE, runtimeWork - 1);
            var generator = new JavaCandidateGenerator(request, work);
            assertThrows(VerificationWork.Stopped.class, () -> generator.generate(source, 1));
            assertTrue(work.used() < runtimeWork);
        }
    }

    @Test void mutableIntegerSubclassesCannotSupplyFieldMetadataOrLiteralValues() {
        var polynomial = new MutableInteger("283", 0x11b);
        Expr bad = encoded(NumericKind.INT, ExactRational.integer(polynomial));
        var source = plan(metadata((FunctionExpr) BinaryFieldExpressions.square(field(0x11b), X), 2, bad));
        var request = request(source, OptimizationBudget.DEFAULT, Set.of(NumericKind.INT));
        var optimizer = new ComputationOptimizer();
        assertInstanceOf(OptimizationResult.Unsupported.class, optimizer.optimize(request, CancellationToken.NONE));
        polynomial.result = 0x11d;
        assertFalse(optimizer.verify(request, source, CancellationToken.NONE) instanceof VerificationResult.Verified);
        assertThrows(IllegalArgumentException.class, () -> ComputationOptimizer.prepare(source));
        assertThrows(IllegalArgumentException.class, () -> JavaExpressions.literalValue(encoded(NumericKind.LONG,
            ExactRational.integer(polynomial))));
        var denominator = new MutableInteger("1", 1);
        assertThrows(IllegalArgumentException.class, () -> JavaExpressions.literalValue(encoded(NumericKind.INT,
            new ExactRational(BigInteger.valueOf(8), denominator))));
        assertEquals(0, polynomial.reads); assertEquals(0, denominator.reads);
        assertEquals(0x1b, product(16, 16, field(0x11b))); assertEquals(0x1d, product(16, 16, field(0x11d)));
    }

    private static Expr encoded(NumericKind kind, ExactRational rational) {
        return new FunctionExpr(JavaExpressions.prefix(kind) + "literal", List.of(new NumberExpr(rational)));
    }
    private static final class MutableInteger extends BigInteger {
        private static final long serialVersionUID = 1L;
        int result, reads;
        MutableInteger(String stored, int result) { super(stored); this.result = result; }
        @Override public BigInteger divide(BigInteger value) { return this; }
        @Override public int intValueExact() { reads++; return result; }
        @Override public long longValueExact() { reads++; return result; }
    }

    static Expr mutate(Expr expression, UnaryOperator<FunctionExpr> mutation) {
        if (!(expression instanceof FunctionExpr function) || JavaExpressions.isLiteral(expression)) return expression;
        var result = new FunctionExpr(function.name(), function.arguments().stream().map(e -> mutate(e, mutation)).toList());
        return BinaryFieldExpressions.isField(result) ? mutation.apply(result) : result;
    }
    private static FunctionExpr metadata(FunctionExpr expression, int fromEnd, Expr value) {
        var arguments = new ArrayList<>(expression.arguments()); arguments.set(arguments.size() - fromEnd, value);
        return new FunctionExpr(expression.name(), arguments);
    }
    static JointComputationPlan plan(Expr... expressions) {
        var outputs = new ArrayList<JointComputationPlan.Output>();
        for (int i = 0; i < expressions.length; i++) outputs.add(new JointComputationPlan.Output("out" + i, NumericKind.INT.type(), expressions[i]));
        return new JointComputationPlan(Map.of("x", NumericKind.INT.type()), Map.of(), outputs);
    }
    static OptimizationRequest request(JointComputationPlan plan, OptimizationBudget budget, Set<NumericKind> kinds) {
        return new OptimizationRequest(plan, SourceEvaluationTrace.fromPlan(plan), kinds, ComputationOptimizer.SEMANTICS_REVISION,
            Set.of(), SafetyProfile.PRESERVE_JAVA, OptimizationGoal.LOWER_ESTIMATED_RUNTIME, budget, CheckedPolicy.NONE);
    }
    static int product(int x, int y, BinaryFieldExpressions.Field field) {
        int polynomial = 0; x &= field.mask(); y &= field.mask();
        for (int left = 0; left < field.degree(); left++) for (int right = 0; right < field.degree(); right++)
            polynomial ^= (((x >>> left) & (y >>> right)) & 1) << (left + right);
        for (int bit = 2 * field.degree() - 2; bit >= field.degree(); bit--)
            if (((polynomial >>> bit) & 1) != 0) polynomial ^= field.polynomial() << (bit - field.degree());
        return polynomial;
    }
    private static int power(int base, int exponent, BinaryFieldExpressions.Field field) {
        int result = 1;
        for (int step = 0; step < exponent; step++) result = product(result, base, field);
        return result;
    }
}
