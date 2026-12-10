package de.regelsuche.sdk.discovery.computation;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.discovery.domain.DomainDiscoveryEvidence.Outcome;
import de.regelsuche.sdk.discovery.*;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import de.regelsuche.sdk.optimization.*;
import de.regelsuche.search.program.JointComputationPlan;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavaComputationDiscoveryTest {
    private static final Expr X = new VariableExpr("x");
    @Test void typedOrdinaryDiscoveryReplaysTheExactSelectedValues() {
        for (int polynomial : new int[] {0x13, 0x11b, 0x11d}) {
            var input = fieldInput(polynomial, OptimizationBudget.DEFAULT);
            var run = run(input);
            assertEquals(Outcome.CONFIRMED, run.outcome(), run.canonicalEvidence());
            assertEquals(run.canonicalEvidence(), run.replay().canonicalEvidence());
            var certificate = run.selectedCertificate().orElseThrow();
            assertFalse(certificate.authorizesJavaRewrite());
            assertTrue(certificate.replacementScore() < certificate.originalScore());
            assertTrue(certificate.proofMethods().contains("EXPLICIT_BINARY_FIELD_MONOMIAL_AND_PROJECTION"));
            var original = ComputationOptimizer.prepare(input.toPlan());
            var replacement = ComputationOptimizer.prepare(certificate.replacement().toPlan());
            for (int x = -128; x <= 255; x++) assertEquals(original.execute(Map.of("x", x)), replacement.execute(Map.of("x", x)));
            var properties = run.evidence().domainEvidence().properties();
            assertTrue(Long.parseLong(properties.get("independentReplayWork")) > 0);
            assertTrue(Long.parseLong(properties.get("mathematicalWork")) <= input.budget().maximumWork());
        }
    }
    @Test void publicModularChainsRemainConditionalOnTheirDeclaredMonoidFacts() {
        Expr modulus = new VariableExpr("m"), power = X;
        for (int i = 1; i < 15; i++) power = JavaExpressions.operation(NumericKind.BIG_INTEGER, NumericOperation.MOD_MULTIPLY, power, X, modulus);
        var plan = new JointComputationPlan(Map.of("x", NumericKind.BIG_INTEGER.type(), "m", NumericKind.BIG_INTEGER.type()), Map.of(),
            List.of(new JointComputationPlan.Output("power", NumericKind.BIG_INTEGER.type(), power)));
        var assumptions = Set.of(
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_VALUE_SEMANTICS, "x", "", "exact integer input"),
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_VALUE_SEMANTICS, "m", "", "exact integer modulus"),
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_BIT_LENGTH_BOUND, "x", "32", "declared 32-bit bound"),
            new SemanticAssumption(SemanticAssumption.Kind.BIG_INTEGER_BIT_LENGTH_BOUND, "m", "32", "declared 32-bit bound"),
            new SemanticAssumption(SemanticAssumption.Kind.POSITIVE, "m", "", "positive modulus"));
        var input = JavaComputationInput.fromPlan(plan, Set.of(NumericKind.BIG_INTEGER), assumptions,
            OptimizationGoal.LOWER_ESTIMATED_RUNTIME, OptimizationBudget.DEFAULT);
        var run = run(input); assertEquals(Outcome.CONFIRMED, run.outcome(), run.canonicalEvidence());
        assertEquals(assumptions, Set.copyOf(run.selectedCertificate().orElseThrow().assumptions()));
        var replacement = ComputationOptimizer.prepare(run.selectedCandidate().orElseThrow().replacement().orElseThrow().toPlan());
        for (int value = 0; value < 35; value++) assertEquals(BigInteger.valueOf(value).modPow(BigInteger.valueOf(15), BigInteger.valueOf(35)),
            replacement.execute(Map.of("x", BigInteger.valueOf(value), "m", BigInteger.valueOf(35))).get("power"));
    }
    @Test void declaredLongPackingIsReachableThroughOrdinaryDiscoveryWithAnUnpackedTail() {
        var field = new BinaryFieldExpressions.Field(8, 0x11d, BinaryFieldExpressions.Representation.POLYNOMIAL_LOW_BITS_INT);
        var inputs = new java.util.TreeMap<String, de.regelsuche.search.program.ComputationBackend.Type>();
        var outputs = new java.util.ArrayList<JointComputationPlan.Output>(); inputs.put("x", NumericKind.INT.type());
        for (int lane = 0; lane < 9; lane++) {
            inputs.put("v" + lane, NumericKind.INT.type());
            outputs.add(new JointComputationPlan.Output("out" + lane, NumericKind.INT.type(),
                BinaryFieldExpressions.multiply(field, X, new VariableExpr("v" + lane))));
        }
        var source = new JointComputationPlan(inputs, Map.of(), outputs);
        var run = run(JavaComputationInput.fromPlan(source, Set.of(NumericKind.INT, NumericKind.LONG), Set.of(),
            OptimizationGoal.LOWER_ESTIMATED_RUNTIME, OptimizationBudget.DEFAULT));
        assertTrue(run.isConfirmed(), run::canonicalEvidence);
        var target = run.selectedCertificate().orElseThrow().replacement();
        assertTrue(target.expression().contains("field_packed_multiply"));
        assertEquals(source.outputExpressions().getLast(), target.toPlan().outputExpressions().getLast());
        var values = new java.util.TreeMap<String, Object>();
        for (int lane = 0; lane < 9; lane++) values.put("v" + lane, 0xff00ff80 + 17 * lane);
        var before = ComputationOptimizer.prepare(source); var after = ComputationOptimizer.prepare(target.toPlan());
        for (int scalar = 0; scalar < 256; scalar++) {
            values.put("x", scalar); assertEquals(before.execute(values), after.execute(values));
        }
    }
    @Test void normalCatalogAndCliDiscoverAndRunTheExplicitProvider(@TempDir Path temp) throws Exception {
        String provider = JavaComputationDomainProvider.class.getName();
        var catalog = DiscoveryDomainCatalog.load(getClass().getClassLoader(), Set.of(provider));
        assertTrue(catalog.find("java-computation", "v1").isPresent());
        var bytes = new ByteArrayOutputStream(); var out = new PrintStream(bytes);
        assertEquals(0, DiscoveryCli.execute(new String[] {"list", provider}, out, getClass().getClassLoader()));
        assertTrue(bytes.toString().contains("java-computation@v1"));
        Path seed = Files.writeString(temp.resolve("field.json"), JavaComputationJson.encode(fieldInput(0x13, OptimizationBudget.DEFAULT)));
        Path evidence = temp.resolve("evidence.json");
        assertEquals(0, DiscoveryCli.execute(new String[] {"run", provider, "java-computation@v1", "field-cli",
            seed.toString(), evidence.toString(), "small"}, out, getClass().getClassLoader()), bytes::toString);
        assertTrue(Files.readString(evidence).contains("INDEPENDENT_TYPED_VALUE_REPLAY"));
    }
    @Test void originalSelectionUnsupportedAlgebraAndCancellationNeverBecomeCertificates() {
        var original = new JointComputationPlan(Map.of("x", NumericKind.INT.type()), Map.of(),
            List.of(new JointComputationPlan.Output("out", NumericKind.INT.type(), X)));
        var unchanged = run(JavaComputationInput.fromPlan(original, Set.of(NumericKind.INT), Set.of(),
            OptimizationGoal.LOWER_ESTIMATED_RUNTIME, OptimizationBudget.DEFAULT));
        assertFalse(unchanged.isConfirmed()); assertEquals("ORIGINAL_RETAINED", unchanged.evidence().domainEvidence().properties().get("optimization"));
        assertEquals(Outcome.UNSUPPORTED, run(fieldInput(0x101, OptimizationBudget.DEFAULT)).outcome());
        var small = run(fieldInput(0x13, new OptimizationBudget(10, 128, 32, 5000)));
        assertFalse(small.isConfirmed()); assertTrue(small.selectedCertificate().isEmpty());
        Thread.currentThread().interrupt();
        try { var stopped = run(fieldInput(0x13, OptimizationBudget.DEFAULT)); assertFalse(stopped.isConfirmed());
            assertTrue(stopped.canonicalEvidence().contains("CANCELLED")); }
        finally { Thread.interrupted(); }
    }
    @Test void replayConsumesTheSameRemainingWorkAndOriginalDeadline() {
        var input = fieldInput(0x13, new OptimizationBudget(150_000, 128, 32, 5000));
        var clock = new AtomicLong();
        var session = new JavaComputationSession(JavaComputationJson.encode(input), clock::get);
        assertTrue(session.hasCandidate(), session::status);
        long before = session.used(); var replay = session.replay();
        assertInstanceOf(VerificationResult.Verified.class, replay.verification());
        assertEquals(before + replay.work(), session.used());
        boolean exhausted = false;
        for (int attempt = 0; attempt < 100 && !exhausted; attempt++) {
            try { exhausted = !(session.replay().verification() instanceof VerificationResult.Verified); }
            catch (JavaComputationSession.Stopped stop) { exhausted = true; }
        }
        assertTrue(exhausted, "independent replay must not replenish the request allowance");
        var timed = new JavaComputationSession(JavaComputationJson.encode(fieldInput(0x13, OptimizationBudget.DEFAULT)), clock::get);
        assertTrue(timed.hasCandidate(), timed::status);
        clock.set(5_000_000_000L);
        assertEquals("DEADLINE_EXCEEDED", assertThrows(JavaComputationSession.Stopped.class, timed::replay).getMessage());
    }
    private static DiscoveryRun<JavaComputationDiscoveryDomain.Candidate, JavaComputationDiscoveryDomain.Certificate> run(JavaComputationInput input) {
        return RegelsucheDiscovery.forDomain(JavaComputationDomainProvider.typed()).campaign("typed-values")
            .seed("source", input, "synthetic typed value fixture").budget(DiscoveryBudgets.small()).run();
    }
    static JavaComputationInput fieldInput(int polynomial, OptimizationBudget budget) {
        var field = new BinaryFieldExpressions.Field(31 - Integer.numberOfLeadingZeros(polynomial), polynomial,
            BinaryFieldExpressions.Representation.POLYNOMIAL_LOW_BITS_INT);
        var source = new JointComputationPlan(Map.of("x", NumericKind.INT.type()), Map.of(), List.of(
            new JointComputationPlan.Output("inverse", NumericKind.INT.type(), BinaryFieldExpressions.inverseOrZero(field, X)),
            new JointComputationPlan.Output("square", NumericKind.INT.type(), BinaryFieldExpressions.square(field, X)),
            new JointComputationPlan.Output("unrelated", NumericKind.INT.type(), JavaExpressions.literal(7))));
        return JavaComputationInput.fromPlan(source, Set.of(NumericKind.INT), Set.of(), OptimizationGoal.LOWER_ESTIMATED_RUNTIME, budget);
    }
}
