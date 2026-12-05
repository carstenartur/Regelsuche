package de.regelsuche.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CalibratedLightPlansTest {
    private static final CalibratedLightPlans.Limits LIMITS =
        new CalibratedLightPlans.Limits(30_000_000L, 1_000_000, 30_000);

    private static Fraction f(long n) {
        return new Fraction(BigInteger.valueOf(n), BigInteger.ONE);
    }

    private static List<CalibratedLightPlans.Light> catalogue(int n) {
        return IntStream.range(0, n).mapToObj(t ->
            CalibratedLightPlans.Light.decimal("L" + t, BigDecimal.valueOf(t),
                BigDecimal.valueOf(t * t), BigDecimal.valueOf(t * t * t))).toList();
    }

    @Test void exactFourColumnDesignCorrectsEverySingleCorruption() {
        var lights = catalogue(6);
        var search = CalibratedLightPlans.search(lights);
        assertEquals(1, search.subsets());
        assertEquals(1, search.robust());
        var plan = search.best().orElseThrow();
        assertEquals(List.of("L0", "L1", "L2", "L3", "L4", "L5"), plan.lightIds());
        // Independently calculated maximum row sum of the 15 Vandermonde inverses.
        assertEquals(f(49), plan.worstInverseInfinityNorm());
        var truth = List.of(f(2), f(3), f(-2), f(1));
        var readings = IntStream.range(0, 6).mapToObj(t -> f(2 + 3*t - 2*t*t + t*t*t)).toList();
        for (int bad = 0; bad < 6; bad++) {
            var corrupted = new ArrayList<>(readings);
            corrupted.set(bad, corrupted.get(bad).add(f(100)));
            var result = CalibratedLightPlans.reconstruct(plan.lights(), corrupted, Fraction.ZERO, LIMITS,
                () -> false);
            assertEquals("COMPLETE", result.reason());
            assertTrue(result.work() > 0);
            var bounds = result.value().orElseThrow().orElseThrow();
            assertEquals(truth, bounds.lower(), "outlier " + bad);
            assertEquals(truth, bounds.upper(), "outlier " + bad);
        }
    }

    @Test void reconstructsExactNonzeroErrorSlabExtrema() {
        // Independent rational vertex enumeration: 15 quartets * 16 sign assignments,
        // retaining only intersections satisfying at least five of the six slabs.
        var result = CalibratedLightPlans.reconstruct(catalogue(6), Collections.nCopies(6, Fraction.ZERO),
            Fraction.ONE, LIMITS, () -> false);
        assertEquals("COMPLETE", result.reason());
        var bounds = result.value().orElseThrow().orElseThrow();
        var upper = List.of(f(9), f(12), f(9).divide(f(2)), f(1).divide(f(2)));
        assertEquals(upper, bounds.upper());
        assertEquals(upper.stream().map(Fraction::negate).toList(), bounds.lower());
    }

    @Test void separatesInconsistentReadingsAndSingularPlansFromResourceStops() {
        var readings = IntStream.range(0, 6).mapToObj(t -> f((long)t*t*t*t)).toList();
        // A degree-four polynomial cannot agree with a cubic at five distinct points.
        var inconsistent = CalibratedLightPlans.reconstruct(catalogue(6), readings, Fraction.ZERO, LIMITS,
            () -> false);
        assertEquals("COMPLETE", inconsistent.reason());
        assertTrue(inconsistent.value().orElseThrow().isEmpty());

        var singular = IntStream.range(0, 6).mapToObj(t ->
            new CalibratedLightPlans.Light("S" + t, f(t), Fraction.ZERO, Fraction.ZERO)).toList();
        var search = CalibratedLightPlans.search(singular);
        assertEquals(1, search.subsets());
        assertEquals(0, search.robust());
        assertTrue(search.best().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> CalibratedLightPlans.reconstruct(
            singular, readings, Fraction.ZERO, LIMITS, () -> false));
    }

    @Test void multipleCandidatesAndResourceLimitsAreExplicit() {
        var lights = catalogue(7);
        var complete = CalibratedLightPlans.search(lights, 7, LIMITS, () -> false).value().orElseThrow();
        assertEquals(7, complete.subsets());
        assertEquals(7, complete.robust());
        assertTrue(complete.best().isPresent());
        assertStopped("CANDIDATE_LIMIT", CalibratedLightPlans.search(lights, 1, LIMITS, () -> false));
        assertStopped("TERM_LIMIT", CalibratedLightPlans.search(lights, 7,
            new CalibratedLightPlans.Limits(30_000_000, 1, 30_000), () -> false));
        assertStopped("WORK_LIMIT", CalibratedLightPlans.search(lights, 7,
            new CalibratedLightPlans.Limits(1, 1_000_000, 30_000), () -> false));
        assertStopped("CANCELLED", CalibratedLightPlans.search(lights, 7, LIMITS, () -> true));
        assertStopped("LIGHT_CATALOGUE_LIMIT",
            CalibratedLightPlans.search(catalogue(63), 7, LIMITS, () -> false));
        assertStopped("CANCELLED", CalibratedLightPlans.reconstruct(catalogue(6),
            Collections.nCopies(6, Fraction.ZERO), Fraction.ZERO, LIMITS, () -> true));
    }

    private static void assertStopped(String reason, CalibratedLightPlans.Result<?> result) {
        assertEquals(reason, result.reason());
        assertTrue(result.value().isEmpty());
    }

    @Test void rejectsInvalidInputsAndBoundsCalibrationArithmetic() {
        var lights = catalogue(6);
        var readings = Collections.nCopies(6, Fraction.ZERO);
        assertThrows(IllegalArgumentException.class, () -> CalibratedLightPlans.search(catalogue(5)));
        var duplicate = new ArrayList<>(lights);
        duplicate.set(5, duplicate.getFirst());
        assertThrows(IllegalArgumentException.class, () -> CalibratedLightPlans.search(duplicate));
        assertThrows(IllegalArgumentException.class, () -> CalibratedLightPlans.search(lights, 0, LIMITS,
            () -> false));
        assertThrows(IllegalArgumentException.class, () -> CalibratedLightPlans.reconstruct(lights,
            readings, f(-1), LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> CalibratedLightPlans.reconstruct(lights,
            readings.subList(0, 5), Fraction.ZERO, LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> new CalibratedLightPlans.Limits(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new CalibratedLightPlans.Limits(1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new CalibratedLightPlans.Limits(1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CalibratedLightPlans.Light(
            " ", Fraction.ZERO, Fraction.ZERO, Fraction.ZERO));

        assertEquals("-3/2", Fraction.decimal(new BigDecimal("-1.50")).toString());
        assertEquals(f(1000), Fraction.decimal(new BigDecimal("1E+3")));
        assertEquals(f(2), new Fraction(BigInteger.valueOf(-4), BigInteger.valueOf(-2)));
        assertThrows(IllegalArgumentException.class, () -> new Fraction(BigInteger.ONE, BigInteger.ZERO));
        assertThrows(IllegalArgumentException.class, () -> Fraction.decimal(new BigDecimal("1E-19001")));
        assertThrows(IllegalArgumentException.class, () -> Fraction.decimal(
            new BigDecimal(BigInteger.ONE.shiftLeft(65_536))));
        var huge = new ArrayList<>(lights);
        huge.set(0, new CalibratedLightPlans.Light("L0",
            new Fraction(BigInteger.ONE.shiftLeft(65_536), BigInteger.ONE), Fraction.ZERO, Fraction.ZERO));
        assertStopped("RUNTIME_BIT_LIMIT", CalibratedLightPlans.search(huge, 1, LIMITS, () -> false));
    }
}
