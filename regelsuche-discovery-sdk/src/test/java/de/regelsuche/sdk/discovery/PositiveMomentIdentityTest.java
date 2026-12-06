package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Bounds;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Factors;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.PiLinear;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Status;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Value;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Witness;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.AbstractList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PositiveMomentIdentityTest {
    private static final List<BigInteger> A = integers(-42, -301, -484, -220);
    private static final List<BigInteger> B = integers(0, 0, -96, -344, -124, 560, 400);
    private static final Bounds LIMITS = new Bounds(2, 3, 702);

    @Test void findsTheChallengeSolutionFromTheCoefficientsAndChecksTheExactAnchors() {
        var result = RegelsucheDiscovery.discoverContinuedFractionIdentity(A, B, LIMITS);
        assertEquals(Status.PROVED, result.status());
        assertEquals(381, result.examinedFamilies());
        var certificate = result.certificate().orElseThrow();
        assertEquals(new Witness(new Factors(1,1,2), new Factors(1,2,2), integers(6,40,54,20)), certificate.witness());
        assertEquals(new PiLinear(new ExactRational(BigInteger.valueOf(-3), BigInteger.TWO),
                new ExactRational(BigInteger.ONE, BigInteger.TWO)), certificate.value().denominator());
        assertTrue(certificate.value().equalsValue(value(6, 0, 3, -1)));
        assertFalse(certificate.value().equalsValue(value(6, 0, 3, 1)));
        assertTrue(RegelsucheDiscovery.verifyContinuedFractionIdentity(A, B, certificate.witness()).orElseThrow()
                .value().equalsValue(certificate.value()));
    }

    @Test void transfersToDifferentWeightsAndStepAndRejectsChangedCoefficients() {
        var a = integers(-328,-822,-656,-168);
        var b = integers(-132,-380,3352,16880,27872,19200,4608);
        var result = RegelsucheDiscovery.discoverContinuedFractionIdentity(a,b,LIMITS);
        var proof = result.certificate().orElseThrow();
        assertEquals(350, result.examinedFamilies());
        assertTrue(proof.value().equalsValue(value(0,66,-10,3)));
        assertEquals(new Factors(1,1,0), proof.witness().step());
        assertTrue(RegelsucheDiscovery.verifyContinuedFractionIdentity(A,B,proof.witness()).isEmpty());
        var corrupted = integers(-131,-380,3352,16880,27872,19200,4608);
        assertTrue(RegelsucheDiscovery.verifyContinuedFractionIdentity(a,corrupted,proof.witness()).isEmpty());
    }

    @Test void discoversAnIndependentlyHeldOutMomentFamilyWithoutAnExpectedValueInput() {
        var a = integers(-5440, -13876, -11288, -2912);
        var b = integers(-6240, -23328, 242592, 1257120, 2086080, 1427328, 338688);
        var result = RegelsucheDiscovery.discoverContinuedFractionIdentity(a, b, LIMITS);
        var proof = result.certificate().orElseThrow();
        assertEquals(431, result.examinedFamilies());
        assertEquals(new Factors(1, 2, 0), proof.witness().step());
        assertTrue(proof.value().equalsValue(value(0, 520, -16, 5)));
        assertTrue(RegelsucheDiscovery.verifyContinuedFractionIdentity(a, b, proof.witness()).orElseThrow()
                .value().equalsValue(proof.value()));
    }

    @Test void distinguishesFamilyLimitsAndInapplicableProofs() {
        var shallow = RegelsucheDiscovery.discoverContinuedFractionIdentity(A,B,new Bounds(2,3,100));
        assertEquals(Status.FAMILY_BUDGET,shallow.status());
        assertEquals(100, shallow.examinedFamilies());
        assertEquals(Status.NO_MATCH, RegelsucheDiscovery.discoverContinuedFractionIdentity(A,B,
                new Bounds(0,0,1)).status());
        assertEquals(Status.UNSUPPORTED_CONVERGENCE, RegelsucheDiscovery.discoverContinuedFractionIdentity(
                integers(0), B, LIMITS).status());
        var badScale = new Witness(new Factors(1,1,2), new Factors(1,2,2), integers(7,40,54,20));
        assertTrue(RegelsucheDiscovery.verifyContinuedFractionIdentity(A,B,badScale).isEmpty());
        var negative = new Witness(badScale.weight(), badScale.step(), integers(-6,40,54,20));
        assertTrue(RegelsucheDiscovery.verifyContinuedFractionIdentity(A,B,negative).isEmpty());
    }

    @Test void rejectsOversizedPolynomialsBeforeTraversingThem() {
        var tooLong = new AbstractList<BigInteger>() {
            @Override public int size() { return 1_000_000; }
            @Override public BigInteger get(int index) { throw new AssertionError("validated input was read"); }
        };
        var factors = new Factors(1, 1, 1);
        var validWitness = new Witness(factors, factors, integers(1));
        assertThrows(IllegalArgumentException.class, () -> new Witness(factors, factors, tooLong));
        assertThrows(IllegalArgumentException.class, () ->
                RegelsucheDiscovery.discoverContinuedFractionIdentity(tooLong, B, LIMITS));
        assertThrows(IllegalArgumentException.class, () ->
                RegelsucheDiscovery.verifyContinuedFractionIdentity(A, tooLong, validWitness));
    }

    private static Value value(long a, long b, long c, long d) {
        return new Value(new PiLinear(ExactRational.integer(a), ExactRational.integer(b)),
                new PiLinear(ExactRational.integer(c), ExactRational.integer(d)));
    }
    private static List<BigInteger> integers(long... values) {
        return Arrays.stream(values).mapToObj(BigInteger::valueOf).toList();
    }
}
