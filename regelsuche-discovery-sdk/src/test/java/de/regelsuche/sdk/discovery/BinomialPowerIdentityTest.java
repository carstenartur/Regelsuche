package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.BinomialPowerIdentities;
import de.regelsuche.math.algorithms.sequence.BinomialPowerReplay;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BinomialPowerIdentityTest {
    private static final BinomialPowerIdentities.Bounds BOUNDS = new BinomialPowerIdentities.Bounds(6, 5);

    @Test void recoversTheCubicIdentityFromTheTwoInputPolynomials() {
        check(ints(2, 7, 7), ints(0, 0, 0, 0, 8), 3, 2, 24);
    }

    @Test void changesThePowerAndTheDegreeOfTheContinuantRecurrence() {
        check(ints(2, 10, 18, 12), ints(0, 0, 0, 0, -4, 0, 64), 4, 3, 30);
    }

    @Test void synthesizesTheQuarticFractionFromTheExponentAlone() {
        var example = BinomialPowerIdentities.synthesize(4, BOUNDS).orElseThrow();
        assertEquals(ints(2, 10, 18, 12), example.denominators());
        assertEquals(ints(0, 0, 0, 0, -4, 0, 64), example.numerators());
        assertEquals(30, example.proof().inversePiSquaredCoefficient());
        assertTrue(BinomialPowerIdentities.synthesize(5, new BinomialPowerIdentities.Bounds(5, 3)).isEmpty());
    }

    @Test void abstainsOnBoundsAndRejectsSourceAndWitnessMutations() {
        var a = ints(2, 7, 7);
        var b = ints(0, 0, 0, 0, 8);
        assertTrue(RegelsucheDiscovery.discoverBinomialPowerIdentity(a, b,
                new BinomialPowerIdentities.Bounds(6, 1)).isEmpty());
        var witness = RegelsucheDiscovery.discoverBinomialPowerIdentity(a, b, BOUNDS).orElseThrow().witness();
        // Same a(0), a(1): the cheap initial-value filter alone cannot reject this mutation.
        var changed = ints(2, 6, 8);
        assertTrue(BinomialPowerReplay.verify(changed, b, witness).isEmpty());
        assertTrue(RegelsucheDiscovery.discoverBinomialPowerIdentity(changed, b, BOUNDS).isEmpty());
        var differences = new ArrayList<>(witness.differences());
        var row = new ArrayList<>(differences.getLast());
        row.set(0, row.getFirst().add(BigInteger.ONE));
        differences.set(differences.size() - 1, row);
        assertTrue(BinomialPowerReplay.verify(a, b, new BinomialPowerIdentities.Witness(3, 2, differences)).isEmpty());
        assertTrue(BinomialPowerReplay.verify(a, b, new BinomialPowerIdentities.Witness(4, 2, witness.differences())).isEmpty());
    }

    @Test void fullGridRejectsAChangeAtEveryNewtonDifferenceInBothCertificates() {
        for (int power : List.of(3, 4)) {
            var example = BinomialPowerIdentities.synthesize(power, BOUNDS).orElseThrow();
            var witness = example.proof().witness();
            var original = witness.differences();
            for (int i = 0; i < original.size(); i++) {
                for (int j = 0; j < original.get(i).size(); j++) {
                    var grid = new ArrayList<>(original);
                    var row = new ArrayList<>(grid.get(i));
                    row.set(j, row.get(j).add(BigInteger.ONE));
                    grid.set(i, row);
                    var altered = new BinomialPowerIdentities.Witness(power, witness.factorialPower(), grid);
                    assertTrue(BinomialPowerReplay.verify(example.denominators(), example.numerators(), altered).isEmpty());
                }
            }
        }
    }

    private static void check(List<BigInteger> a, List<BigInteger> b, int s, int d, int coefficient) {
        var identity = RegelsucheDiscovery.discoverBinomialPowerIdentity(a, b, BOUNDS).orElseThrow();
        assertEquals(s, identity.witness().power());
        assertEquals(d, identity.witness().factorialPower());
        assertEquals(BigInteger.ZERO, identity.offset());
        assertEquals(coefficient, identity.inversePiSquaredCoefficient());
        assertEquals(coefficient, BinomialPowerReplay.verify(a, b, identity.witness()).orElseThrow().inversePiSquaredCoefficient());
        // Independent from certificate construction: evaluate a finite truncation bottom-up.
        double value = 0;
        for (int i = 28; i >= 1; i--) value = horner(b, i) / (horner(a, i) + value);
        assertEquals(coefficient / (Math.PI * Math.PI), a.getFirst().doubleValue() + value, 1e-12);
    }

    private static double horner(List<BigInteger> coefficients, int n) {
        double value = 0;
        for (var c : coefficients.reversed()) value = n * value + c.doubleValue();
        return value;
    }

    private static List<BigInteger> ints(int... coefficients) {
        return Arrays.stream(coefficients).mapToObj(BigInteger::valueOf).toList();
    }
}
