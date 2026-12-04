package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LocalProjectorChainsTest {
    static final IterationLimits LIMITS = new IterationLimits(100_000_000, 500_000, 30_000);
    static ExactRational r(String value) { return ExactRational.parse(value); }
    static List<List<ExactRational>> projector() {
        return List.of(List.of(ZERO,ZERO,ZERO,ZERO), List.of(ZERO,ONE,ZERO,ZERO),
            List.of(ZERO,ZERO,ZERO,ZERO), List.of(ZERO,ZERO,ZERO,ONE));
    }
    @Test void provesEveryRingLengthAndEveryCouplingInBox() {
        var source = new LocalProjectorChains.Source(2, projector(), r("1/3"), integer(7));
        var result = LocalProjectorChains.search(source, List.of(3,4), List.of(r("1/2"), ONE), 10, LIMITS, () -> false);
        var certificate = result.certificate().orElseThrow();
        assertTrue(result.complete());
        assertEquals(r("1/3"), certificate.uniformGap());
        assertTrue(LocalProjectorChainVerifier.verify(source, certificate, LIMITS, () -> false).valid());
        assertEquals(5, certificate.minimumLength());
        // Independent classical energies: every nonzero binary word has positive energy >= lower coupling.
        for (int n = certificate.minimumLength(); n <= 9; n++) for (int word = 1; word < (1 << n); word++) {
            var energy = ZERO;
            for (int i = 0; i < n; i++) if ((word & (1 << i)) != 0) energy = energy.add(i % 2 == 0 ? r("1/3") : integer(7));
            assertTrue(energy.compareTo(certificate.uniformGap()) >= 0);
        }
    }
    @Test void checksRationalNonDiagonalProjectorsAndRejectsFalseQuantifiers() {
        var vector = List.of(r("4/5"), r("2/5"), r("2/5"), r("1/5"));
        var matrix = new ArrayList<List<ExactRational>>();
        for (var x : vector) { var row = new ArrayList<ExactRational>(); for (var y : vector) row.add(x.multiply(y)); matrix.add(row); }
        var source = new LocalProjectorChains.Source(2, matrix, ONE, ONE);
        var certificate = LocalProjectorChains.search(source, List.of(3), List.of(ONE), 10, LIMITS, () -> false)
            .certificate().orElseThrow();
        assertTrue(LocalProjectorChainVerifier.verify(source, certificate, LIMITS, () -> false).valid());
        var falseGap = new LocalProjectorChains.Certificate(source, certificate.clusterSites(), certificate.localGap(),
            integer(2), certificate.minimumLength());
        assertFalse(LocalProjectorChainVerifier.verify(source, falseGap, LIMITS, () -> false).valid());
        var falseLength = new LocalProjectorChains.Certificate(source, certificate.clusterSites(), certificate.localGap(),
            certificate.uniformGap(), 2);
        assertFalse(LocalProjectorChainVerifier.verify(source, falseLength, LIMITS, () -> false).valid());
        var wrong = new LocalProjectorChains.Source(2, projector(), ONE, ONE);
        assertFalse(LocalProjectorChainVerifier.verify(wrong, certificate, LIMITS, () -> false).valid());
    }
    @Test void nonProjectorsAndStopsRemainUnproved() {
        var bad = new ArrayList<>(projector());
        bad.set(1, List.of(ZERO, r("1/2"), ZERO, ZERO));
        var source = new LocalProjectorChains.Source(2, bad, ONE, ONE);
        assertTrue(LocalProjectorChains.search(source, List.of(3), List.of(r("1/2")), 10, LIMITS, () -> false).certificate().isEmpty());
        var good = new LocalProjectorChains.Source(2, projector(), ONE, ONE);
        assertFalse(LocalProjectorChains.search(good, List.of(3,4), List.of(ONE), 1, LIMITS, () -> false).complete());
        assertTrue(LocalProjectorChains.search(good, List.of(3), List.of(ONE), 10, LIMITS, () -> true).certificate().isEmpty());
        assertTrue(LocalProjectorChains.search(good, List.of(1000), List.of(ONE), 10, LIMITS, () -> false).certificate().isEmpty());
    }
}
