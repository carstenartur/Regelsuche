package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;
import static de.regelsuche.math.algorithms.quantum.LocalProjectorChainsTest.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatrixProductStatesTest {
    private static MatrixProductStates.State product(ExactRational zero, ExactRational one) {
        return new MatrixProductStates.State(List.of(List.of(List.of(zero)), List.of(List.of(one))));
    }
    @Test void transferCertificateMatchesIndependentFullStateEnumeration() {
        var source = new LocalProjectorChains.Source(2, projector(), ONE, ONE);
        var gap = LocalProjectorChains.search(source, List.of(3), List.of(ONE), 10, LIMITS, () -> false).certificate().orElseThrow();
        var state = product(ONE, r("1/3"));
        var problem = new MatrixProductStates.Problem(source, gap, state, 6);
        var certificate = MatrixProductStates.analyze(problem, LIMITS, () -> false).certificate().orElseThrow();
        var norm = ZERO; var energy = ZERO; var exactGroundProbability = ZERO;
        for (int word = 0; word < 64; word++) {
            int ones = Integer.bitCount(word);
            var amplitude = ONE;
            for (int i = 0; i < ones; i++) amplitude = amplitude.divide(integer(3));
            var probability = amplitude.multiply(amplitude);
            norm = norm.add(probability); energy = energy.add(probability.multiply(integer(ones)));
            if (word == 0) exactGroundProbability = probability;
        }
        assertEquals(norm, certificate.normSquared());
        assertEquals(energy, certificate.unweightedEnergy());
        assertEquals(r("2/5"), certificate.groundWeightLower());
        assertTrue(certificate.groundWeightLower().compareTo(exactGroundProbability.divide(norm)) <= 0);
        assertTrue(MatrixProductStateVerifier.verify(problem, certificate, LIMITS, () -> false).valid());
        var mutation = new MatrixProductStates.Certificate(problem, certificate.normSquared(), ZERO, ONE);
        assertFalse(MatrixProductStateVerifier.verify(problem, mutation, LIMITS, () -> false).valid());
    }
    @Test void genericTensorGrammarFindsGroundStateAndProvesAnInfiniteFamily() {
        var source = new LocalProjectorChains.Source(2, projector(), ONE, ONE);
        var gap = LocalProjectorChains.search(source, List.of(3), List.of(ONE), 10, LIMITS, () -> false).certificate().orElseThrow();
        var request = new MatrixProductStates.Request(source, gap, 1, List.of(ZERO, ONE, r("-1")), 100, ONE);
        var result = MatrixProductStates.search(request, 20, LIMITS, () -> false);
        assertTrue(result.complete());
        var certificate = result.certificate().orElseThrow();
        assertEquals(ONE, certificate.groundWeightLower());
        var family = MatrixProductStates.findGroundFamily(source, certificate.source().state(), 3, 100, LIMITS, () -> false)
            .certificate().orElseThrow();
        assertTrue(MatrixProductStateVerifier.verifyGroundFamily(source, certificate.source().state(), family, LIMITS, () -> false).valid());
        assertFalse(MatrixProductStates.search(request, 1, LIMITS, () -> false).complete());
    }
    @Test void nontrivialBondDimensionAndZeroStatesHaveHonestResults() {
        var source = new LocalProjectorChains.Source(2, projector(), ONE, ONE);
        var gap = LocalProjectorChains.search(source, List.of(3), List.of(ONE), 10, LIMITS, () -> false).certificate().orElseThrow();
        var a0 = List.of(List.of(ONE,ZERO), List.of(ZERO,r("1/2")));
        var a1 = List.of(List.of(ZERO,ONE), List.of(ZERO,ZERO));
        var state = new MatrixProductStates.State(List.of(a0,a1));
        var problem = new MatrixProductStates.Problem(source,gap,state,8);
        var evidence = MatrixProductStates.analyze(problem, LIMITS, () -> false).certificate().orElseThrow();
        assertEquals(r("66049/65536"), evidence.normSquared());
        assertEquals(ZERO, evidence.unweightedEnergy());
        assertEquals(ONE, evidence.groundWeightLower());
        assertTrue(MatrixProductStateVerifier.verify(problem, evidence, LIMITS, () -> false).valid());
        assertTrue(MatrixProductStates.analyze(new MatrixProductStates.Problem(source,gap,product(ZERO,ZERO),8), LIMITS, () -> false).certificate().isEmpty());
        assertTrue(MatrixProductStates.analyze(problem, LIMITS, () -> true).certificate().isEmpty());
        var rows = new ArrayList<>(a0); var tensors = new ArrayList<List<List<ExactRational>>>(); tensors.add(rows); tensors.add(a1);
        var owned = new MatrixProductStates.State(tensors); rows.set(0,List.of(ZERO,ZERO)); tensors.clear();
        assertEquals(ONE, owned.tensors().getFirst().getFirst().getFirst());
    }
}
