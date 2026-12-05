package de.regelsuche.sdk.optimization.linalg;

import static de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status.UNAVAILABLE;
import static de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status.VERIFIED;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static de.regelsuche.scalar.ExactRational.integer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Infeasible;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinearProgramReconstructionSdkTest {
    private static final OptimizationBudget BUDGET = OptimizationBudget.DEFAULT;
    private static final CancellationToken NONE = CancellationToken.NONE;

    @Test
    void reconstructsTheScipyLinprogExampleWithUnrestrictedVariables() {
        // The SciPy linprog example converted to maximization, with the lower bound as row 3.
        // Scaling rows 2 and 3 by 3 and 7 preserves x and introduces fractional dual multipliers.
        var problem = new Problem(List.of(List.of(integer(-3), ONE), List.of(integer(3), integer(6)),
            List.of(ZERO, integer(-7))), List.of(integer(6), integer(12), integer(21)),
            List.of(ONE, integer(-4)));
        var result = LinearProgramSdk.reconstructOptimal(problem, List.of(9.9999999, -3.0000001),
            List.of(0.0, 0.3333333, 0.8571429), 10, BUDGET, NONE);

        assertEquals(VERIFIED, result.status());
        var proof = assertInstanceOf(Optimal.class, result.certificate().orElseThrow());
        assertEquals(List.of(integer(10), integer(-3)), proof.x());
        assertEquals(List.of(ZERO, fraction(1, 3), fraction(6, 7)), proof.y());
        assertTrue(LinearProgramSdk.verify(problem, proof, BUDGET, NONE).valid());
    }

    @Test
    void reconstructsFarkasMultipliersAndRejectsAnIncorrectRelativeWeight() {
        var problem = new Problem(List.of(List.of(integer(3)), List.of(integer(-5))),
            List.of(ZERO, integer(-1)), List.of(ZERO));
        var result = LinearProgramSdk.reconstructInfeasible(problem, List.of(0.3333333, 0.2000001),
            5, BUDGET, NONE);

        assertEquals(VERIFIED, result.status());
        var proof = assertInstanceOf(Infeasible.class, result.certificate().orElseThrow());
        assertEquals(List.of(fraction(1, 3), fraction(1, 5)), proof.y());
        assertTrue(LinearProgramSdk.verify(problem, proof, BUDGET, NONE).valid());
        assertUnavailable(LinearProgramSdk.reconstructInfeasible(problem, List.of(1.0, 1.0),
            5, BUDGET, NONE));
    }

    @Test
    void rejectsANearZeroResidualOnOriginalRationalCoefficients() {
        var objective = ONE.add(fraction(1, 1_000_000_000_000L));
        var problem = new Problem(List.of(List.of(ONE)), List.of(ONE), List.of(objective));

        assertUnavailable(LinearProgramSdk.reconstructOptimal(problem, List.of(1.0), List.of(1.0),
            64, BUDGET, NONE));
        assertUnavailable(LinearProgramSdk.reconstructInfeasible(problem, List.of(1.0), 64, BUDGET, NONE));
    }

    @Test
    void honorsWorkLimitsAndCancellationAcrossSdkCalls() {
        var problem = new Problem(List.of(List.of(ONE)), List.of(ONE), List.of(ONE));
        var exhausted = LinearProgramSdk.reconstructOptimal(problem, List.of(1.0), List.of(1.0),
            8, new OptimizationBudget(1, 128, 1, 5_000), NONE);
        assertUnavailable(exhausted);
        var cancelled = LinearProgramSdk.reconstructInfeasible(problem, List.of(1.0),
            8, BUDGET, () -> true);
        assertUnavailable(cancelled);
        assertEquals("CANCELLED", cancelled.reason());
    }

    @Test
    void limitsTheNumberOfCompleteCandidateCertificates() {
        var problem = new Problem(List.of(List.of(ONE)), List.of(fraction(1, 3)), List.of(ONE));
        var result = LinearProgramSdk.reconstructOptimal(problem, List.of(0.3333333), List.of(1.0),
            3, new OptimizationBudget(100_000, 128, 1, 5_000), NONE);
        assertUnavailable(result);
        assertEquals("CANDIDATE_LIMIT", result.reason());
    }

    private static ExactRational fraction(long numerator, long denominator) {
        return new ExactRational(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }

    private static void assertUnavailable(LinearProgramSearch.Result result) {
        assertEquals(UNAVAILABLE, result.status());
        assertTrue(result.certificate().isEmpty());
    }
}
