package de.regelsuche.math.algorithms.linalg;

import static de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status.UNAVAILABLE;
import static de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status.VERIFIED;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch.Result;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinearProgramReconstructionTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 256, 5_000);

    @Test
    void reachesTheUniqueNearestFractionFromAnIndependentEnumeration() {
        // Within [-2, 2], these dyadic inputs avoid midpoint ties at all tested caps.
        for (int numerator : new int[]{-75, -39, -17, -3, 1, 19, 37, 73}) {
            var target = fraction(numerator, 64);
            for (int cap = 1; cap <= 9; cap++) {
                var expected = nearestByEnumeration(target, cap);
                assertRecovers(expected, numerator / 64.0, cap);
            }
        }
    }

    private static ExactRational nearestByEnumeration(ExactRational target, int cap) {
        var best = ZERO;
        var minimumError = target.abs();
        for (int denominator = 1; denominator <= cap; denominator++) {
            for (int numerator = -2 * denominator; numerator <= 2 * denominator; numerator++) {
                var candidate = fraction(numerator, denominator);
                var error = target.subtract(candidate).abs();
                if (error.compareTo(minimumError) < 0) {
                    best = candidate;
                    minimumError = error;
                }
            }
        }
        return best;
    }

    @Test
    void testsABoundarySemiconvergentAndTheFinalNonPowerOfTwoCap() {
        // At cap 3, the boundary semiconvergent 1/3 is closer than the convergent 1/2.
        assertRecovers(fraction(1, 3), 13.0 / 32, 3);
        var expected = fraction(-2, 7);
        double approximate = -0.28571;
        assertStopped(recover(expected, approximate, 6), "NO_VERIFIED_RECONSTRUCTION");
        assertRecovers(expected, approximate, 7);
    }

    @Test
    void usesTheExactBinary64ValueAtAMidpointAndHandlesExtremeExponents() {
        // Binary64 0.1 is strictly above 1/10, the midpoint between 0 and 1/5 at cap 5.
        assertRecovers(fraction(1, 5), 0.1, 5);
        assertRecovers(fraction(-1, 5), -0.1, 5);
        assertRecovers(ZERO, Double.MIN_VALUE, Integer.MAX_VALUE);
        assertRecovers(ZERO, -Double.MIN_VALUE, Integer.MAX_VALUE);
        assertRecovers(ZERO, -0.0, 1);
        var largest = BigInteger.ONE.shiftLeft(53).subtract(BigInteger.ONE).shiftLeft(971);
        assertRecovers(ExactRational.integer(largest), Double.MAX_VALUE, 1);
    }

    @Test
    void rejectsMalformedAndNonfiniteSuggestionsBeforeCertification() {
        var problem = upperBound(ONE);
        assertStopped(LinearProgramReconstruction.optimal(problem, null, List.of(1.0), 9, LIMITS),
            "HINT_SHAPE");
        assertStopped(LinearProgramReconstruction.optimal(problem, List.of(1.0, 0.0), List.of(1.0),
            9, LIMITS), "HINT_SHAPE");
        assertStopped(LinearProgramReconstruction.infeasible(problem, List.of(), 9, LIMITS), "HINT_SHAPE");
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertStopped(recover(ONE, value, 9), "NONFINITE_HINT");
        }
        assertStopped(LinearProgramReconstruction.infeasible(problem, Collections.singletonList(null),
            9, LIMITS), "NONFINITE_HINT");
        assertStopped(recover(ONE, 1.0, 0), "INVALID_DENOMINATOR_LIMIT");
    }

    @Test
    void accountsForRejectedCandidatesAndForTheirFinalIndependentCheck() {
        var problem = upperBound(fraction(1, 7));
        var point = List.of(1.0 / 7);
        var dual = List.of(1.0);
        var complete = LinearProgramReconstruction.optimal(problem, point, dual, 7, LIMITS);
        assertEquals(VERIFIED, complete.status());
        assertStopped(LinearProgramReconstruction.optimal(problem, point, dual, 7,
            LIMITS.withMaximumWork(complete.work() - 1)), "WORK_LIMIT");
        var tooSmall = new IterationLimits(LIMITS.maximumWork(), 1, LIMITS.timeoutMillis());
        assertStopped(LinearProgramReconstruction.optimal(problem, point, dual, 7, tooSmall), "TERM_LIMIT");
        assertStopped(LinearProgramReconstruction.optimal(problem, point, dual, 7, LIMITS,
            () -> true), "CANCELLED");
    }

    private static void assertRecovers(ExactRational expected, double approximate, int cap) {
        var result = recover(expected, approximate, cap);
        assertEquals(VERIFIED, result.status(), () -> approximate + " with cap " + cap + ": " + result);
        var proof = assertInstanceOf(Optimal.class, result.certificate().orElseThrow());
        assertEquals(List.of(expected), proof.x());
    }

    private static Result recover(ExactRational expected, double approximate, int cap) {
        return LinearProgramReconstruction.optimal(upperBound(expected), List.of(approximate), List.of(1.0),
            cap, LIMITS);
    }

    /** Maximizing the single variable forces an optimal witness to recover the exact upper bound. */
    private static Problem upperBound(ExactRational bound) {
        return new Problem(List.of(List.of(ONE)), List.of(bound), List.of(ONE));
    }

    private static ExactRational fraction(long numerator, long denominator) {
        return new ExactRational(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }

    private static void assertStopped(Result result, String reason) {
        assertEquals(UNAVAILABLE, result.status());
        assertTrue(result.certificate().isEmpty());
        assertEquals(reason, result.reason());
    }
}
