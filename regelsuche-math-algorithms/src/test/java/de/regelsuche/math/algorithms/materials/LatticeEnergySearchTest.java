package de.regelsuche.math.algorithms.materials;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;

class LatticeEnergySearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 20_000, 30_000);
    private static ExactRational r(String value) { return ExactRational.parse(value); }
    private static final LatticeEnergySearch.Lattice SQUARE = new LatticeEnergySearch.Lattice(ONE, ZERO, ONE, ONE);
    private static final LatticeEnergySearch.Lattice RECTANGLE = new LatticeEnergySearch.Lattice(r("1/2"), ZERO, integer(2), r("1/2"));

    @Test void infiniteEnergyBoundsEncloseIndependentLargerPatch() {
        var potential = new LatticeEnergySearch.Potential(List.of(new LatticeEnergySearch.Power(3, ONE)));
        var source = new LatticeEnergySearch.Problem(SQUARE, potential, 4);
        var certificate = LatticeEnergySearch.certify(source, LIMITS, () -> false).certificate().orElseThrow();
        assertTrue(LatticeEnergyVerifier.verify(source, certificate, LIMITS, () -> false).valid());
        var larger = ZERO;
        for (int x = -12; x <= 12; x++) for (int y = -12; y <= 12; y++) {
            long q = (long) x * x + (long) y * y;
            if (q != 0) larger = larger.add(new ExactRational(java.math.BigInteger.ONE,
                java.math.BigInteger.valueOf(q).pow(3)));
        }
        assertTrue(certificate.lower().compareTo(larger) < 0);
        assertTrue(certificate.upper().compareTo(larger) > 0);
        assertTrue(certificate.upper().subtract(certificate.lower()).compareTo(r("1/100")) < 0);
    }

    @Test void searchesCoefficientsAndCertifiesOnlyDeclaredCompetitors() {
        var request = new LatticeEnergySearch.Request(SQUARE, List.of(RECTANGLE), List.of(3),
            List.of(r("-1"), ZERO, ONE), 4, r("1/10"));
        var result = LatticeEnergySearch.search(request, 10, LIMITS, () -> false);
        assertTrue(result.complete());
        var evidence = result.design().orElseThrow();
        assertEquals(ONE, evidence.potential().terms().getFirst().coefficient());
        assertTrue(LatticeEnergyVerifier.verifyDesign(request, evidence, LIMITS, () -> false).valid());
        assertFalse(LatticeEnergySearch.search(request, 1, LIMITS, () -> false).complete());
        var reverse = new LatticeEnergySearch.Request(RECTANGLE, List.of(SQUARE), List.of(3),
            List.of(r("-1"), ONE), 4, r("1/10"));
        assertEquals(r("-1"), LatticeEnergySearch.search(reverse, 10, LIMITS, () -> false)
            .design().orElseThrow().potential().terms().getFirst().coefficient());
    }

    @Test void sourceAndTailMutationsAreRejectedAndClassHasExplicitExternalAssumption() {
        var potential = new LatticeEnergySearch.Potential(List.of(new LatticeEnergySearch.Power(2, ONE)));
        var source = new LatticeEnergySearch.Problem(SQUARE, potential, 2);
        var certificate = LatticeEnergySearch.certify(source, LIMITS, () -> false).certificate().orElseThrow();
        var lie = new LatticeEnergySearch.Certificate(source, certificate.lower(), certificate.lower());
        assertFalse(LatticeEnergyVerifier.verify(source, lie, LIMITS, () -> false).valid());
        assertFalse(LatticeEnergyVerifier.verify(new LatticeEnergySearch.Problem(RECTANGLE, potential, 2),
            certificate, LIMITS, () -> false).valid());
        var obstruction = LatticeEnergySearch.triangularObstruction(potential, LIMITS, () -> false).obstruction().orElseThrow();
        assertTrue(obstruction.requiresExternalTheorem());
        assertTrue(LatticeEnergyVerifier.verifyObstruction(potential, obstruction, LIMITS, () -> false).valid());
        var hiddenDependency = new LatticeEnergySearch.ConditionalObstruction(potential, obstruction.theorem(), false, 0);
        assertFalse(LatticeEnergyVerifier.verifyObstruction(potential, hiddenDependency, LIMITS, () -> false).valid());
        var signed = new LatticeEnergySearch.Potential(List.of(new LatticeEnergySearch.Power(2, r("-1"))));
        assertTrue(LatticeEnergySearch.triangularObstruction(signed, LIMITS, () -> false).obstruction().isEmpty());
        assertEquals("CANCELLED",LatticeEnergySearch.triangularObstruction(potential, LIMITS, () -> true).reason());
        assertTrue(LatticeEnergySearch.certify(source, LIMITS, () -> true).certificate().isEmpty());
        var invalidLower = new LatticeEnergySearch.Lattice(ONE, r("9/10"), ONE, ONE);
        assertTrue(LatticeEnergySearch.certify(new LatticeEnergySearch.Problem(invalidLower, potential, 2),
            LIMITS, () -> false).certificate().isEmpty());
    }
}
