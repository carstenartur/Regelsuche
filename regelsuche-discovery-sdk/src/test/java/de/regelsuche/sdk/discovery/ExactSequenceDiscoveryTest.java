package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.sequence.AlgebraicModularSeries;
import de.regelsuche.math.algorithms.sequence.JointPolynomialSequenceRelations;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class ExactSequenceDiscoveryTest {
    @Test void centralFacadeAcceptsExplicitTrainingAndIndependentReservedTerms() {
        var values = new ArrayList<BigInteger>();
        for (int n = 0; n < 40; n++) values.add(BigInteger.valueOf((n % 2 == 0 ? 1L : -1L) * (n + 1)));
        var limits = new JointPolynomialSequenceRelations.Limits(1, 2, 256, 64, 2_000_000, 4096);
        var result = RegelsucheDiscovery.discoverJointSequenceRelations(0, values.subList(0, 25), values.subList(25, 30), 10, limits);
        assertEquals(JointPolynomialSequenceRelations.Status.UNIQUE, result.continuation().status());
        assertEquals(values.subList(30, 40), result.continuation().values());
        assertFalse(SequenceGenerators.Limits.standard().polynomialRelations());
    }

    @Test void centralAlgebraicFacadeKeepsMathematicalConstructionSeparateFromPrefixEvidence() {
        var x = Polynomial.variable("x");
        var y = Polynomial.variable("y");
        var polynomial = y.subtract(Polynomial.constant(Rational.ONE)).subtract(x.multiply(y.pow(2)));
        var limits = AlgebraicModularSeries.Limits.standard();
        var built = RegelsucheDiscovery.algebraicSeriesModuloPrimePower(polynomial, BigInteger.ONE, 2, 3, limits);
        assertEquals(AlgebraicModularSeries.Status.CONSTRUCTED, built.status());
        assertEquals(BigInteger.valueOf(6), built.automaton().orElseThrow().evaluate(BigInteger.valueOf(4), 100).residue().orElseThrow());
        var observations = new ArrayList<BigInteger>();
        observations.add(BigInteger.ONE);
        for (int n = 1; n < 20; n++) observations.add(observations.getLast().multiply(BigInteger.valueOf(4L * n - 2)).divide(BigInteger.valueOf(n + 1L)));
        var checked = ExactSequenceDiscovery.validateAlgebraicSeries(polynomial, BigInteger.ONE, 2, 3, observations, limits, 10_000);
        assertEquals(AlgebraicModularSeries.ValidationStatus.AGREES, checked.validation().orElseThrow().status());
        observations.set(19, observations.getLast().add(BigInteger.ONE));
        var rejected = ExactSequenceDiscovery.validateAlgebraicSeries(polynomial, BigInteger.ONE, 2, 3, observations, limits, 10_000);
        assertEquals(AlgebraicModularSeries.ValidationStatus.INCONSISTENT, rejected.validation().orElseThrow().status());
        assertTrue(rejected.construction().automaton().isPresent());
    }
}
