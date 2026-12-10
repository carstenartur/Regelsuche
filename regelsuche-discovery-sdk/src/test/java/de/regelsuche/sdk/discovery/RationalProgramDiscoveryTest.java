package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.program.ProgramPlan;
import de.regelsuche.discovery.program.ProgramPlanDiscoveryDomain;
import de.regelsuche.discovery.program.ProgramPlanPlanner;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static de.regelsuche.discovery.program.ProgramPlan.*;
import static org.junit.jupiter.api.Assertions.*;

class RationalProgramDiscoveryTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 50_000, 10_000);
    private static DiscoveryDomainCatalog.Registration registration;
    private static final Coefficient ZERO = c(0), ONE = c(1);

    @BeforeAll static void register() {
        registration = RegelsucheDiscovery.loadDomains().find("program-plan", "v1").orElseThrow();
        assertEquals("regelsuche-program-plans", registration.providerId());
    }
    private static DiscoveryRun<?, ?> run(ProgramPlan source) {
        return RegelsucheDiscovery.forRegistration(registration).campaign("rational-multioutput-discovery")
            .seed("original-formulas", ProgramPlanDomainProvider.inputCodec().encode(source), "independent-rational-families")
            .budget(DiscoveryBudgets.small()).run();
    }
    private static ProgramPlan input(RationalOutputs source, List<Claim> claims) {
        return new ProgramPlan(List.of(source), claims, Weights.structural(), LIMITS);
    }
    private static List<Claim> assumptions(RationalOutputs source) {
        var claims = new ArrayList<Claim>();
        claims.add(new Claim(source.id(), Obligation.UNIT_DENOMINATORS, Assertion.ASSUMED, "all original inversions defined in the residue ring"));
        if (source.modulus() instanceof RuntimeModulus)
            claims.add(new Claim(source.id(), Obligation.RUNTIME_MODULUS_MATCHES_PLAN, Assertion.ASSUMED, "caller checks the exact proposed modulus"));
        return claims;
    }
    private static ProgramPlanDiscoveryDomain.Candidate selected(ProgramPlan source) {
        var result = run(source);
        assertTrue(result.isConfirmed(), result.canonicalEvidence());
        var certificate = assertInstanceOf(ProgramPlanDiscoveryDomain.Certificate.class, result.selectedCertificate().orElseThrow());
        assertEquals(Admission.CALLER_CONTRACT, certificate.admission());
        assertFalse(certificate.authorizesJavaRewrite());
        return assertInstanceOf(ProgramPlanDiscoveryDomain.Candidate.class, result.selectedCandidate().orElseThrow());
    }
    private static RationalOutputs source(String id, List<RationalOutput> outputs, long modulus) {
        return new RationalOutputs(id, "sample", outputs, new ExplicitModulus(BigInteger.valueOf(modulus)), RationalWeights.uniform());
    }
    private static RationalOutput output(String id, List<Coefficient> numerator, List<Coefficient> denominator) {
        return new RationalOutput(id, numerator, denominator);
    }

    @Test void ordinaryDiscoveryFindsReorderedOriginalOutputsAndCountsEveryUntouchedOperation() {
        var h = List.of(c(2), ONE);
        var original = source("sensor-ratios", List.of(output("temperature", List.of(c(7), c(3)), power(h, 3)),
            output("reference", List.of(c(2), c(5), ONE), List.of(c(3), c(2), ONE)),
            output("pressure", List.of(c(9)), power(h, 2))), 11);
        var program = input(original, assumptions(original));
        assertEquals(program, ProgramPlanDomainProvider.inputCodec().decode(ProgramPlanDomainProvider.inputCodec().encode(program)));
        var candidate = selected(program);
        var target = assertInstanceOf(SharedDenominator.class, candidate.alternative().target());
        assertEquals(2, target.squareOutput()); assertEquals(0, target.cubeOutput());
        assertEquals(new RationalOperations(10, 13, 0, 3), target.originalOperations());
        assertEquals(new RationalOperations(6, 10, 1, 2), target.targetOperations());
        assertEquals(26, candidate.alternative().originalCost().operations());
        assertEquals(19, candidate.alternative().targetCost().operations());
        assertAllPoints(original, target, 11);

        var priced = new RationalOutputs(original.id(), original.variable(), original.outputs(), original.modulus(), new RationalWeights(2, 3, 2, 5));
        var changed = selected(input(priced, assumptions(priced))).alternative();
        assertEquals(74, changed.originalCost().operations()); assertEquals(54, changed.targetCost().operations());
    }

    @Test void enumerationChoosesTheCheaperPairAcrossIndependentQuadraticAndCompositeFamilies() {
        var h = List.of(c(2), ONE);
        var k = List.of(q(2, 1), q(1, 2), ONE);
        for (long modulus : new long[]{7, 11, 15, 22}) {
            var original = source("transfer-functions-" + modulus, List.of(output("a", List.of(ONE), power(h, 2)),
                output("b", List.of(ONE), power(h, 3)), output("c", List.of(c(3), ONE), power(k, 2)),
                output("d", List.of(q(2, 1)), power(k, 3))), modulus);
            var target = assertInstanceOf(SharedDenominator.class, selected(input(original, assumptions(original))).alternative().target());
            assertEquals(2, target.squareOutput()); assertEquals(3, target.cubeOutput());
            assertEquals(4, target.originalOperations().inversions()); assertEquals(3, target.targetOperations().inversions());
            assertAllPoints(original, target, modulus);
        }
    }

    @Test void runtimeModulusInferenceIsAnExplicitConditionalAlternative() {
        var original = new RationalOutputs("unbound-residue-transform", "argument", List.of(
            output("first", List.of(ONE), List.of(c(9), c(6), ONE)),
            output("second", List.of(c(2), ONE), List.of(c(5), c(5), c(9), ONE))),
            new RuntimeModulus("runtime-modulus"), RationalWeights.uniform());
        var open = run(input(original, assumptions(original).subList(0, 1)));
        assertFalse(open.isConfirmed()); assertTrue(open.selectedCandidate().isEmpty());
        assertTrue(open.canonicalEvidence().contains("RUNTIME_MODULUS_MATCHES_PLAN"));
        assertTrue(open.canonicalEvidence().contains("OPEN_CALLER_OBLIGATIONS"));
        var program = input(original, assumptions(original));
        var alternative = selected(program).alternative();
        var target = assertInstanceOf(SharedDenominator.class, alternative.target());
        assertEquals(BigInteger.valueOf(22), target.plan().source().modulus());
        assertInstanceOf(RuntimeModulus.class, original.modulus());
        assertAllPoints(original, target, 22);
        assertNotEquals(original(original, c(1), BigInteger.valueOf(7)), transformed(original, target, c(1), BigInteger.valueOf(7)),
            "the discovered modulus is a real condition, not an unconditional identity");
        var differentRing = new RationalOutputs(original.id(), original.variable(), original.outputs(), new ExplicitModulus(BigInteger.valueOf(7)), original.arithmeticWeights());
        var rebound = new Alternative(alternative.region(), target, alternative.originalCost(), alternative.targetCost(),
            List.of(alternative.requirements().getFirst()), alternative.rule());
        assertFalse(ProgramPlanPlanner.verify(input(differentRing, assumptions(differentRing)), rebound, LIMITS).accepted());
    }

    @Test void independentReplayRejectsChangedSourceOutputMappingScheduleAndCounts() {
        var h = List.of(q(3, 2), ONE);
        var original = source("wave-ratios", List.of(output("i", List.of(ONE), power(h, 2)),
            output("j", List.of(ONE), power(h, 3))), 19);
        var program = input(original, assumptions(original));
        var alternative = selected(program).alternative();
        var target = assertInstanceOf(SharedDenominator.class, alternative.target());
        var plan = target.plan();
        var wrongSteps = new RationalDenominatorPlan(plan.source(), plan.commonBase(),
            List.of(new RationalDenominatorPlan.Invert(0), new RationalDenominatorPlan.Square(1),
                new RationalDenominatorPlan.Multiply(1, 1)), plan.outputs());
        var wrongCounts = new RationalOperations(0, 0, 0, 0);
        var wrongRing = new RationalDenominatorPlan(new RationalDenominatorSearch.Request(plan.source().squareDenominator(),
            plan.source().cubeDenominator(), BigInteger.valueOf(23)), plan.commonBase(), plan.steps(), plan.outputs());
        for (var forged : List.of(new SharedDenominator(1, 0, plan, target.originalOperations(), target.targetOperations()),
                new SharedDenominator(0, 1, wrongSteps, target.originalOperations(), target.targetOperations()),
                new SharedDenominator(0, 1, wrongRing, target.originalOperations(), target.targetOperations()),
                new SharedDenominator(0, 1, plan, wrongCounts, target.targetOperations()),
                new SharedDenominator(0, 1, plan, target.originalOperations(), wrongCounts))) {
            var changed = new Alternative(0, forged, alternative.originalCost(), alternative.targetCost(), alternative.requirements(), alternative.rule());
            assertFalse(ProgramPlanPlanner.verify(program, changed, LIMITS).accepted());
        }
        var changedDenominator = new ArrayList<>(original.outputs().getFirst().denominator());
        changedDenominator.set(0, c(10));
        var changedSource = source(original.id(), List.of(output("i", List.of(ONE), changedDenominator), original.outputs().get(1)), 19);
        assertFalse(ProgramPlanPlanner.verify(input(changedSource, assumptions(changedSource)), alternative, LIMITS).accepted());
    }

    @Test void nonzeroQuadraticValuesAreNotConfusedWithUnitsAndNoPartialOutputIsCertified() {
        var h = List.of(q(1, 2), ONE);
        var original = source("ring-with-zero-divisors", List.of(output("left", List.of(ONE), power(h, 2)),
            output("right", List.of(ONE), power(h, 3))), 5);
        var open = run(input(original, List.of()));
        assertFalse(open.isConfirmed()); assertTrue(open.selectedCertificate().isEmpty());
        assertTrue(open.canonicalEvidence().contains("UNIT_DENOMINATORS"));
        var target = assertInstanceOf(SharedDenominator.class, selected(input(original, assumptions(original))).alternative().target());
        assertNotEquals(ZERO, canonical(h.getFirst(), BigInteger.valueOf(5)));
        assertThrows(ArithmeticException.class, () -> original(original, ZERO, BigInteger.valueOf(5)));
        var proof = RationalDenominatorSearch.verify(target.plan().source(), target.plan(), LIMITS, () -> false).verified().orElseThrow();
        var evaluation = RationalDenominatorSearch.evaluate(proof, ZERO, LIMITS, () -> false);
        assertEquals("NON_UNIT_COMMON_DENOMINATOR", evaluation.reason()); assertTrue(evaluation.values().isEmpty());
        var violated = new Claim(original.id(), Obligation.UNIT_DENOMINATORS, Assertion.VIOLATED, "nonzero 1+2u has zero norm modulo 5");
        var result = run(input(original, List.of(violated)));
        assertFalse(result.isConfirmed()); assertFalse(result.counterexamples().isEmpty());
    }

    @Test void resourceStopsAndCompletedGenerationWithoutReplayNeverConfirm() throws Exception {
        var h = List.of(c(1), c(2), ONE);
        var original = source("resource-bounded-model", List.of(output("x", List.of(ONE), power(h, 2)),
            output("y", List.of(ONE), power(h, 3))), 17);
        var program = input(original, assumptions(original));
        var successful = run(program);
        assertTrue(successful.isConfirmed());
        long generation = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
            successful.evidence().domainEvidence().properties().get("analysis")).path("work").asLong();
        for (var limits : List.of(new IterationLimits(1, 50_000, 10_000), new IterationLimits(generation + 1, 50_000, 10_000),
                new IterationLimits(1_000_000, 1, 10_000))) {
            var stopped = run(new ProgramPlan(program.regions(), program.claims(), program.weights(), limits));
            assertFalse(stopped.isConfirmed()); assertTrue(stopped.selectedCandidate().isEmpty());
            assertTrue(stopped.canonicalEvidence().contains("LIMIT"));
        }
        try {
            Thread.currentThread().interrupt();
            assertFalse(run(program).isConfirmed()); assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void originalRemainsWhenThereIsNoPairOrNoStructuralBenefitAndUnsafeTransportIsRejected() {
        var none = source("unrelated-poles", List.of(output("p", List.of(ONE), List.of(c(2), ONE)),
            output("q", List.of(ONE), List.of(c(3), ONE))), 11);
        var result = run(input(none, assumptions(none)));
        assertFalse(result.isConfirmed()); assertTrue(result.canonicalEvidence().contains("NO_SHARED_RATIONAL_DENOMINATOR"));
        assertTrue(result.evidence().domainEvidence().properties().get("analysis").contains("originals"));
        var h = List.of(c(2), ONE);
        var possible = source("cost-tie", List.of(output("p", List.of(ONE), power(h, 2)), output("q", List.of(ONE), power(h, 3))), 11);
        var tied = run(new ProgramPlan(List.of(possible), assumptions(possible), new Weights(0, 0, 0, 0, 0, 0, 0), LIMITS));
        assertFalse(tied.isConfirmed()); assertTrue(tied.canonicalEvidence().contains("ORIGINAL_STRUCTURAL_COST_IS_NOT_WORSE"));
        class Forged extends BigInteger {
            private static final long serialVersionUID = 1L;
            Forged() { super("1"); }
            @Override public int bitLength() { throw new AssertionError("numeric dispatch must not happen"); }
        }
        assertThrows(IllegalArgumentException.class, () -> new ExplicitModulus(new Forged()));
        assertThrows(IllegalArgumentException.class, () -> output("unsafe", List.of(new Coefficient(new Forged(), BigInteger.ZERO)), List.of(ONE)));
        assertThrows(IllegalArgumentException.class, () -> output("large", Collections.nCopies(258, ONE), List.of(ONE)));
        String encoded = ProgramPlanDomainProvider.inputCodec().encode(input(possible, List.of()));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanDomainProvider.inputCodec().decode(encoded.replace("\"kind\":\"explicit\"", "\"kind\":\"assumed-field\"")));
    }

    // Independent coefficient arithmetic and dense expansion: no polynomial or denominator production helpers.
    private static Coefficient c(long value) { return q(value, 0); }
    private static Coefficient q(long real, long imaginary) { return new Coefficient(BigInteger.valueOf(real), BigInteger.valueOf(imaginary)); }
    private static Coefficient add(Coefficient a, Coefficient b) { return new Coefficient(a.real().add(b.real()), a.imaginary().add(b.imaginary())); }
    private static Coefficient multiply(Coefficient a, Coefficient b) {
        return new Coefficient(a.real().multiply(b.real()).subtract(a.imaginary().multiply(b.imaginary())),
            a.real().multiply(b.imaginary()).add(a.imaginary().multiply(b.real())));
    }
    private static Coefficient canonical(Coefficient a, BigInteger modulus) {
        return new Coefficient(a.real().mod(modulus), a.imaginary().mod(modulus));
    }
    private static Coefficient inverse(Coefficient a, BigInteger modulus) {
        BigInteger normInverse = a.real().multiply(a.real()).add(a.imaginary().multiply(a.imaginary())).mod(modulus).modInverse(modulus);
        return canonical(new Coefficient(a.real().multiply(normInverse), a.imaginary().negate().multiply(normInverse)), modulus);
    }
    private static List<Coefficient> power(List<Coefficient> value, int exponent) {
        List<Coefficient> answer = List.of(ONE);
        for (int p = 0; p < exponent; p++) {
            var next = new ArrayList<>(Collections.nCopies(answer.size() + value.size() - 1, ZERO));
            for (int i = 0; i < answer.size(); i++) for (int j = 0; j < value.size(); j++)
                next.set(i + j, add(next.get(i + j), multiply(answer.get(i), value.get(j))));
            answer = next;
        }
        return answer;
    }
    private static Coefficient evaluate(List<Coefficient> coefficients, Coefficient point, BigInteger modulus) {
        Coefficient value = ZERO, power = ONE;
        for (var coefficient : coefficients) {
            value = canonical(add(value, multiply(coefficient, power)), modulus);
            power = canonical(multiply(power, point), modulus);
        }
        return value;
    }
    private static List<Coefficient> original(RationalOutputs source, Coefficient point, BigInteger modulus) {
        var values = new ArrayList<Coefficient>();
        for (var output : source.outputs()) values.add(canonical(multiply(evaluate(output.numerator(), point, modulus),
            inverse(evaluate(output.denominator(), point, modulus), modulus)), modulus));
        return values;
    }
    private static List<Coefficient> transformed(RationalOutputs source, SharedDenominator target, Coefficient point, BigInteger modulus) {
        var slots = new ArrayList<Coefficient>();
        slots.add(evaluate(target.plan().commonBase().denominator(), point, modulus));
        for (var step : target.plan().steps()) {
            Coefficient next;
            if (step instanceof RationalDenominatorPlan.Invert inverse) next = inverse(slots.get(inverse.operand()), modulus);
            else if (step instanceof RationalDenominatorPlan.Square square) next = multiply(slots.get(square.operand()), slots.get(square.operand()));
            else { var product = (RationalDenominatorPlan.Multiply) step; next = multiply(slots.get(product.left()), slots.get(product.right())); }
            slots.add(canonical(next, modulus));
        }
        var values = new ArrayList<Coefficient>();
        for (int i = 0; i < source.outputs().size(); i++) {
            var output = source.outputs().get(i);
            Coefficient reciprocal = i == target.squareOutput() ? slots.get(target.plan().outputs().getFirst())
                : i == target.cubeOutput() ? slots.get(target.plan().outputs().getLast())
                : inverse(evaluate(output.denominator(), point, modulus), modulus);
            values.add(canonical(multiply(evaluate(output.numerator(), point, modulus), reciprocal), modulus));
        }
        return values;
    }
    private static void assertAllPoints(RationalOutputs source, SharedDenominator target, long modulus) {
        int compared = 0;
        for (int real = 0; real < modulus; real++) for (int imaginary = 0; imaginary < modulus; imaginary++) {
            var point = q(real, imaginary); var m = BigInteger.valueOf(modulus);
            List<Coefficient> expected;
            try { expected = original(source, point, m); } catch (ArithmeticException nonunit) { continue; }
            assertEquals(expected, transformed(source, target, point, m)); compared++;
        }
        assertTrue(compared > 0);
    }
}
