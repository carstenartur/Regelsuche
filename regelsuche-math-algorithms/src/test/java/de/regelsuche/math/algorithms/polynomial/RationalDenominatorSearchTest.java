package de.regelsuche.math.algorithms.polynomial;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Invert;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Multiply;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Square;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Plan;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch.Request;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RationalDenominatorSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 20_000, 10_000);

    @Test
    void derivesAndExecutesRealAndQuadraticFamilies() {
        List<List<Coefficient>> bases = List.of(real(2, 1), real(2, -1, 1),
            real(-5, 3, 0, 7, -2, 1), List.of(c(2, 3), c(1, 0)),
            List.of(c(7, -4), c(-3, 2), c(1, 0)));
        for (int modulus : new int[]{11, 19, 101}) {
            for (List<Coefficient> base : bases) {
                Request source = request(base, BigInteger.valueOf(modulus));
                var result = RationalDenominatorSearch.search(source, LIMITS, () -> false);
                var verified = result.verified().orElseThrow();
                var plan = verified.certificate();
                assertEquals(source, plan.source());
                assertEquals(base.stream().map(value -> canonical(value, source.modulus())).toList(),
                    plan.commonBase().denominator());
                assertEquals(List.of(new Invert(0), new Square(1), new Multiply(1, 2)), plan.steps());
                assertEquals(List.of(2, 3), plan.outputs());
                assertEquals(2, verified.originalInversions());
                assertEquals(1, verified.plannedInversions());
                assertEquals(1, verified.plannedSquares());
                assertEquals(1, verified.plannedMultiplications());
                for (int x = 0; x < 12; x++) checkEvaluation(verified, c(x, x % 3));
            }
        }
    }

    @Test
    void acceptsIndependentScheduleAndRejectsChangedSourceBaseOrOutput() {
        Request source = request(real(2, 1), BigInteger.valueOf(11));
        var acquired = RationalDenominatorSearch.search(source, LIMITS, () -> false)
            .verified().orElseThrow().certificate();
        var alternate = new RationalDenominatorPlan(source, acquired.commonBase(),
            List.of(new Square(0), new Invert(1), new Multiply(0, 2), new Multiply(2, 3)), List.of(2, 4));
        var replay = RationalDenominatorSearch.verify(source, alternate, LIMITS, () -> false);
        checkEvaluation(replay.verified().orElseThrow(), c(4, 2));

        Request other = request(real(3, 1), source.modulus());
        assertEquals("SOURCE_MISMATCH", RationalDenominatorSearch.verify(other, acquired, LIMITS, () -> false).reason());
        Request otherModulus = new Request(source.squareDenominator(), source.cubeDenominator(), BigInteger.valueOf(13));
        assertEquals("SOURCE_MISMATCH",
            RationalDenominatorSearch.verify(otherModulus, acquired, LIMITS, () -> false).reason());
        var badBase = new RationalDenominatorPlan(source, new Plan(real(3, 1)), acquired.steps(), acquired.outputs());
        assertEquals("INVALID_COMMON_DENOMINATOR",
            RationalDenominatorSearch.verify(source, badBase, LIMITS, () -> false).reason());
        var badOutputs = new RationalDenominatorPlan(source, acquired.commonBase(), acquired.steps(), List.of(3, 2));
        assertEquals("INVALID_DENOMINATOR_SCHEDULE",
            RationalDenominatorSearch.verify(source, badOutputs, LIMITS, () -> false).reason());
    }

    @Test
    void corruptDenominatorOrDegreeRatioNeverProducesVerifiedPlan() {
        Request source = request(real(2, 1), BigInteger.valueOf(11));
        var badCube = new ArrayList<>(source.cubeDenominator());
        badCube.set(0, c(9, 0));
        assertFalse(RationalDenominatorSearch.search(new Request(source.squareDenominator(), badCube, source.modulus()),
            LIMITS, () -> false).verified().isPresent());
        assertFalse(RationalDenominatorSearch.search(new Request(real(4, 4, 1), real(8, 12, 6, 1, 1), source.modulus()),
            LIMITS, () -> false).verified().isPresent());
        assertFalse(RationalDenominatorSearch.search(new Request(List.of(), List.of(), source.modulus()),
            LIMITS, () -> false).verified().isPresent());
    }

    @Test
    void compositeModulusKeepsItsUnitConditionAtExecution() {
        Request source = request(real(2, 1), BigInteger.valueOf(8));
        var verified = RationalDenominatorSearch.search(source, LIMITS, () -> false).verified().orElseThrow();
        assertEquals(List.of(c(1, 0), c(3, 0)), RationalDenominatorSearch.evaluate(verified, c(1, 0),
            LIMITS, () -> false).values().orElseThrow());
        var nonUnit = RationalDenominatorSearch.evaluate(verified, c(0, 0), LIMITS, () -> false);
        assertTrue(nonUnit.values().isEmpty());
        assertEquals("NON_UNIT_COMMON_DENOMINATOR", nonUnit.reason());
        var zero = RationalDenominatorSearch.evaluate(verified, c(6, 0), LIMITS, () -> false);
        assertTrue(zero.values().isEmpty());
        assertEquals("NON_UNIT_COMMON_DENOMINATOR", zero.reason());
    }

    @Test
    void handlesLargeModulusWithoutEnumeratingFieldElements() {
        BigInteger modulus = BigInteger.ONE.shiftLeft(127).subtract(BigInteger.ONE);
        Request source = request(real(4, -2, 7, 0, 1, 1), modulus);
        var verified = RationalDenominatorSearch.search(source, LIMITS, () -> false).verified().orElseThrow();
        checkEvaluation(verified, c(41, 17));
        checkEvaluation(verified, new Coefficient(modulus.negate().add(BigInteger.TWO), BigInteger.ONE));
    }

    @Test
    void certificateListsCannotBeMutatedAfterVerification() {
        Request source = request(real(2, 1), BigInteger.valueOf(11));
        var plan = RationalDenominatorSearch.search(source, LIMITS, () -> false).verified().orElseThrow().certificate();
        assertThrows(UnsupportedOperationException.class, () -> plan.steps().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.outputs().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.commonBase().denominator().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.source().squareDenominator().clear());
    }

    private static void checkEvaluation(RationalDenominatorSearch.Verified verified, Coefficient point) {
        Request source = verified.certificate().source();
        Coefficient square = evaluate(source.squareDenominator(), point, source.modulus());
        Coefficient cube = evaluate(source.cubeDenominator(), point, source.modulus());
        var result = RationalDenominatorSearch.evaluate(verified, point, LIMITS, () -> false);
        BigInteger norm = square.real().pow(2).add(square.imaginary().pow(2));
        if (!norm.gcd(source.modulus()).equals(BigInteger.ONE)) {
            assertEquals("NON_UNIT_COMMON_DENOMINATOR", result.reason());
            assertTrue(result.values().isEmpty());
            return;
        }
        var values = result.values().orElseThrow();
        assertEquals(c(1, 0), multiply(square, values.get(0), source.modulus()));
        assertEquals(c(1, 0), multiply(cube, values.get(1), source.modulus()));
    }

    private static Coefficient evaluate(List<Coefficient> polynomial, Coefficient point, BigInteger modulus) {
        Coefficient value = c(0, 0), power = c(1, 0);
        for (Coefficient coefficient : polynomial) {
            value = add(value, multiply(coefficient, power, modulus), modulus);
            power = multiply(power, point, modulus);
        }
        return value;
    }

    static Request request(List<Coefficient> base, BigInteger modulus) {
        List<Coefficient> square = convolution(base, base, modulus);
        return new Request(square, convolution(square, base, modulus), modulus);
    }

    private static List<Coefficient> convolution(List<Coefficient> left, List<Coefficient> right, BigInteger modulus) {
        var result = new ArrayList<Coefficient>();
        for (int i = 0; i < left.size() + right.size() - 1; i++) result.add(c(0, 0));
        for (int i = 0; i < left.size(); i++) {
            for (int j = 0; j < right.size(); j++) {
                result.set(i + j, add(result.get(i + j), multiply(left.get(i), right.get(j), modulus), modulus));
            }
        }
        return List.copyOf(result);
    }

    private static Coefficient multiply(Coefficient a, Coefficient b, BigInteger modulus) {
        return canonical(new Coefficient(a.real().multiply(b.real()).subtract(a.imaginary().multiply(b.imaginary())),
            a.real().multiply(b.imaginary()).add(a.imaginary().multiply(b.real()))), modulus);
    }

    private static Coefficient add(Coefficient a, Coefficient b, BigInteger modulus) {
        return canonical(new Coefficient(a.real().add(b.real()), a.imaginary().add(b.imaginary())), modulus);
    }

    private static Coefficient canonical(Coefficient value, BigInteger modulus) {
        return new Coefficient(value.real().mod(modulus), value.imaginary().mod(modulus));
    }

    static List<Coefficient> real(long... values) {
        return java.util.Arrays.stream(values).mapToObj(value -> c(value, 0)).toList();
    }

    static Coefficient c(long real, long imaginary) {
        return new Coefficient(BigInteger.valueOf(real), BigInteger.valueOf(imaginary));
    }
}
