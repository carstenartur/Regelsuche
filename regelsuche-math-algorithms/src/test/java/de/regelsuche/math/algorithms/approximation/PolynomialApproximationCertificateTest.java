package de.regelsuche.math.algorithms.approximation;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PolynomialApproximationCertificateTest {
    private static final IterationLimits LIMITS = new IterationLimits(30_000_000, 200_000, 30_000);
    private static final PolynomialApproximationSearch.SearchSpace SPACE =
        new PolynomialApproximationSearch.SearchSpace(1, List.of(q(0), q(1)), true, true, 4);

    @Test void handlesNonnormalMatricesNotPresentInAnyConstructionCatalogue() {
        var random = new Random(51297);
        for (int trial = 0; trial < 12; trial++) {
            int a = random.nextInt(7) + 1, b = random.nextInt(7) + 1, center = random.nextInt(7) - 3;
            // N = (a,b)^T (-b,a), so N^2=0, including dense nonnormal matrices.
            var matrix = List.of(List.of(q(center - a * b), q(a * a)), List.of(q(-b * b), q(center + a * b)));
            var problem = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix),
                poly(center * center, -2L * center, 1), q(0));
            var result = PolynomialApproximationSearch.search(problem, SPACE, 40, LIMITS, () -> false);
            assertTrue(result.improved(), result.reason());
            assertEquals(poly(0), result.certificate().orElseThrow().candidate());
            assertTrue(PolynomialApproximationVerifier.verify(problem, result.certificate().orElseThrow(), LIMITS, () -> false).valid());
        }
    }

    @Test void coefficientGrammarDiscoversAnExactLinearPlanAndExecutesIt() {
        var matrix = List.of(List.of(q(2), q(7)), List.of(q(0), q(2)));
        var source = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix), poly(0, 0, 0, 1), q(0));
        var grammar = new PolynomialApproximationSearch.SearchSpace(1, List.of(q(-16), q(0), q(12)), false, false, 0);
        var result = PolynomialApproximationSearch.search(source, grammar, 30, LIMITS, () -> false);
        assertEquals(poly(-16, 12), result.certificate().orElseThrow().candidate());
        assertEquals(13, result.candidatesChecked());
        var plan = PolynomialApproximationVerifier.prepare(source, result.certificate().orElseThrow(), LIMITS, () -> false).plan().orElseThrow();
        assertEquals(List.of(q(-144), q(-16)), plan.apply(matrix, List.of(q(3), q(-2)), LIMITS, () -> false).value().orElseThrow());
        assertEquals(new PolynomialApproximationSearch.Cost(1, 8, 4), plan.cost());
        var changed = List.of(List.of(q(2), q(8)), List.of(q(0), q(2)));
        assertEquals(RationalHornerPlan.Status.OUTSIDE_DOMAIN, plan.apply(changed, List.of(q(1), q(1)), LIMITS, () -> false).status());
    }

    @Test void independentParameterIntervalsHaveAWholeBoxCertificate() {
        var source = family(q(1));
        var result = PolynomialApproximationSearch.search(source, SPACE, 100, LIMITS, () -> false);
        var certificate = result.certificate().orElseThrow();
        assertTrue(certificate.evidence() instanceof PolynomialApproximationSearch.NumericalRange);
        assertEquals(poly(1), certificate.candidate());
        var plan = PolynomialApproximationVerifier.prepare(source, certificate, LIMITS, () -> false).plan().orElseThrow();
        for (int i = 0; i <= 8; i++) {
            var t = q(i).divide(q(80));
            var matrix = List.of(List.of(t.negate(), t), List.of(q(0), t));
            assertEquals(List.of(q(3), q(-2)), plan.apply(matrix, List.of(q(3), q(-2)), LIMITS, () -> false).value().orElseThrow());
            // A^2=t^2 I, so the exact residual is A+t^2 I. Frobenius^2 <= 1 on this entire tested range.
            var t2 = t.multiply(t);
            var squared = t2.subtract(t).pow(2).add(t2.add(t).pow(2)).add(t2);
            assertTrue(squared.compareTo(q(1)) <= 0);
        }
        var exact = PolynomialApproximationSearch.search(family(q(0)), SPACE, 100, LIMITS, () -> false);
        assertFalse(exact.improved());
        assertEquals(PolynomialApproximationSearch.Status.SEARCH_COMPLETE, exact.status());
    }

    @Test void rejectsChangedSourceDomainToleranceCostResidualFactorAndContinuumEvidence() {
        var source = family(q(1));
        var certificate = PolynomialApproximationSearch.search(source, SPACE, 100, LIMITS, () -> false).certificate().orElseThrow();
        assertFalse(PolynomialApproximationVerifier.verify(family(q(2)), certificate, LIMITS, () -> false).valid());
        var changedPolynomial = new PolynomialApproximationSearch.Problem(source.domain(), poly(1, 1, 2), q(1));
        assertFalse(PolynomialApproximationVerifier.verify(changedPolynomial, certificate, LIMITS, () -> false).valid());
        var largerBox = new PolynomialApproximationSearch.MatrixBox(List.of(
            List.of(interval(-1, 1, 2), interval(0, 1, 10)), List.of(interval(0, 0, 1), interval(-1, 1, 10))));
        assertFalse(PolynomialApproximationVerifier.verify(new PolynomialApproximationSearch.Problem(largerBox, source.reference(), q(1)),
            certificate, LIMITS, () -> false).valid());
        reject(source, new PolynomialApproximationSearch.Certificate(source, certificate.candidate(), certificate.evidence(),
            new PolynomialApproximationSearch.Cost(0, 0, 0)));
        var range = (PolynomialApproximationSearch.NumericalRange) certificate.evidence();
        var proof = range.margin();
        reject(source, new PolynomialApproximationSearch.Certificate(source, certificate.candidate(),
            new PolynomialApproximationSearch.NumericalRange(range.rectangle(), new BernsteinPositivity.Certificate(
                proof.source(), proof.claim(), List.of())), certificate.cost()));
        var terms = new TreeMap<>(proof.source().polynomial().terms());
        terms.put(new SparsePolynomial.Exponent(0, 0), q(100));
        var forgedSource = new BernsteinPositivity.Request(new SparsePolynomial(proof.source().polynomial().degrees(), terms), proof.source().box());
        reject(source, new PolynomialApproximationSearch.Certificate(source, certificate.candidate(),
            new PolynomialApproximationSearch.NumericalRange(range.rectangle(), new BernsteinPositivity.Certificate(
                forgedSource, proof.claim(), proof.steps())), certificate.cost()));
        var matrix = List.of(List.of(q(2), q(7)), List.of(q(0), q(2)));
        var fixedSource = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix), poly(4, -4, 1), q(0));
        var fixedCertificate = PolynomialApproximationSearch.search(fixedSource, SPACE, 100, LIMITS, () -> false).certificate().orElseThrow();
        var fixed = (PolynomialApproximationSearch.FixedMatrix) fixedCertificate.evidence();
        var residual = new ArrayList<>(fixed.residual());
        residual.set(0, List.of(q(1), q(0)));
        reject(fixedSource, new PolynomialApproximationSearch.Certificate(fixedSource, fixedCertificate.candidate(),
            new PolynomialApproximationSearch.FixedMatrix(residual, fixed.lower(), fixed.diagonal()), fixedCertificate.cost()));
        reject(fixedSource, new PolynomialApproximationSearch.Certificate(fixedSource, fixedCertificate.candidate(),
            new PolynomialApproximationSearch.FixedMatrix(fixed.residual(), fixed.lower(), List.of(q(-1), q(0))), fixedCertificate.cost()));
    }

    @Test void constantsDegenerateRealAxesAndSnapshotsAreExact() {
        var row = new ArrayList<>(List.of(q(0)));
        var matrix = new ArrayList<List<ExactRational>>(); matrix.add(row);
        var source = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix), poly(3), q(0));
        row.set(0, q(50));
        var constant = PolynomialApproximationSearch.search(source, SPACE, 20, LIMITS, () -> false);
        assertFalse(constant.improved());
        assertTrue(constant.certificate().orElseThrow().evidence() instanceof PolynomialApproximationSearch.EqualPolynomial);
        var zero = new PolynomialApproximationSearch.Problem(source.domain(), poly(0), q(0));
        assertEquals(poly(0), PolynomialApproximationSearch.search(zero, SPACE, 20, LIMITS, () -> false).certificate().orElseThrow().candidate());
        var line = new PolynomialApproximationSearch.MatrixBox(List.of(List.of(interval(-1, 1, 10))));
        var lineSource = new PolynomialApproximationSearch.Problem(line, poly(1, 0, 1), q(1));
        var lineResult = PolynomialApproximationSearch.search(lineSource, SPACE, 20, LIMITS, () -> false);
        assertTrue(lineResult.improved());
        var range = (PolynomialApproximationSearch.NumericalRange) lineResult.certificate().orElseThrow().evidence();
        assertEquals(1, range.margin().source().box().size());
        assertTrue(range.rectangle().imaginary().singleton());
    }

    @Test void nonzeroFixedResidualUsesExactPsdNormAndExecutionBudgets() {
        var tenth = q(1).divide(q(10));
        var matrix = List.of(List.of(tenth, tenth), List.of(q(0), tenth.negate()));
        var source = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix), poly(1, 1), q(1).divide(q(5)));
        var space = new PolynomialApproximationSearch.SearchSpace(0, List.of(q(0), q(1)), true, false, 0);
        var result = PolynomialApproximationSearch.search(source, space, 10, LIMITS, () -> false);
        assertEquals(poly(1), result.certificate().orElseThrow().candidate());
        var fixed = (PolynomialApproximationSearch.FixedMatrix) result.certificate().orElseThrow().evidence();
        assertEquals(List.of(q(3).divide(q(100)), q(1).divide(q(60))), fixed.diagonal());
        assertEquals(q(-1).divide(q(3)), fixed.lower().get(1).getFirst());
        var prepared = PolynomialApproximationVerifier.prepare(source, result.certificate().orElseThrow(), LIMITS, () -> false);
        var plan = prepared.plan().orElseThrow();
        var applied = plan.apply(matrix, List.of(q(3), q(-2)), LIMITS, () -> false);
        assertEquals(RationalHornerPlan.Status.UNAVAILABLE, plan.apply(matrix, List.of(q(3), q(-2)),
            new IterationLimits(applied.work() - 1, 200_000, 30_000), () -> false).status());
        assertTrue(PolynomialApproximationVerifier.prepare(source, result.certificate().orElseThrow(),
            new IterationLimits(prepared.work() - 1, 200_000, 30_000), () -> false).plan().isEmpty());
        var tighter = new PolynomialApproximationSearch.Problem(source.domain(), source.reference(), tenth);
        assertFalse(PolynomialApproximationSearch.search(tighter, space, 10, LIMITS, () -> false).improved());
        var family = family(q(1));
        reject(family, new PolynomialApproximationSearch.Certificate(family, poly(1), fixed, result.certificate().orElseThrow().cost()));
    }

    @Test void boundedStopsRetainOnlyProvenPlansAndChargeNestedWork() {
        var source = family(q(1));
        var complete = PolynomialApproximationSearch.search(source, SPACE, 100, LIMITS, () -> false);
        var partial = PolynomialApproximationSearch.search(source, SPACE, 1, LIMITS, () -> false);
        assertEquals(PolynomialApproximationSearch.Status.BEST_SO_FAR, partial.status());
        assertEquals("CANDIDATE_LIMIT", partial.reason());
        assertFalse(partial.improved());
        var stopped = PolynomialApproximationSearch.search(source, SPACE, 100,
            new IterationLimits(complete.work() - 1, 200_000, 30_000), () -> false);
        assertEquals(PolynomialApproximationSearch.Status.BEST_SO_FAR, stopped.status());
        assertTrue(stopped.work() <= complete.work() - 1);
        stopped.certificate().ifPresent(c -> assertTrue(PolynomialApproximationVerifier.verify(source, c, LIMITS, () -> false).valid()));
        assertEquals("TERM_LIMIT", PolynomialApproximationSearch.search(source, SPACE, 100,
            new IterationLimits(30_000_000, 20, 30_000), () -> false).reason());
        assertEquals("CANCELLED", PolynomialApproximationSearch.search(source, SPACE, 100, LIMITS, () -> true).reason());
        var timed = PolynomialApproximationSearch.search(source, SPACE, 100, new IterationLimits(30_000_000, 200_000, 1), () -> {
            java.util.concurrent.locks.LockSupport.parkNanos(2_000_000);
            return false;
        });
        assertEquals("TIME_LIMIT", timed.reason());
        var calls = new AtomicInteger();
        var cancelled = PolynomialApproximationSearch.search(source, SPACE, 100, LIMITS, () -> calls.incrementAndGet() > 500);
        assertTrue(cancelled.reason().endsWith("CANCELLED"));
        assertNotEquals(PolynomialApproximationSearch.Status.SEARCH_COMPLETE, cancelled.status());
        var huge = new ExactRational(BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS + 1), BigInteger.ONE);
        var oversized = new PolynomialApproximationSearch.Problem(source.domain(), new PolynomialApproximationSearch.Polynomial(List.of(huge)), q(1));
        assertEquals("RUNTIME_BIT_LIMIT", PolynomialApproximationSearch.search(oversized, SPACE, 100, LIMITS, () -> false).reason());
    }

    private static PolynomialApproximationSearch.Problem family(ExactRational tolerance) {
        var box = new PolynomialApproximationSearch.MatrixBox(List.of(
            List.of(interval(-1, 1, 10), interval(0, 1, 10)), List.of(interval(0, 0, 1), interval(-1, 1, 10))));
        return new PolynomialApproximationSearch.Problem(box, poly(1, 1, 1), tolerance);
    }
    private static void reject(PolynomialApproximationSearch.Problem source, PolynomialApproximationSearch.Certificate certificate) {
        assertFalse(PolynomialApproximationVerifier.verify(source, certificate, LIMITS, () -> false).valid());
        assertTrue(PolynomialApproximationVerifier.prepare(source, certificate, LIMITS, () -> false).plan().isEmpty());
    }
    private static ExactRational q(long value) { return ExactRational.integer(value); }
    private static PolynomialApproximationSearch.Polynomial poly(long... coefficients) {
        return new PolynomialApproximationSearch.Polynomial(java.util.Arrays.stream(coefficients).mapToObj(ExactRational::integer).toList());
    }
    private static PolynomialApproximationSearch.Interval interval(long lower, long upper, long denominator) {
        return new PolynomialApproximationSearch.Interval(q(lower).divide(q(denominator)), q(upper).divide(q(denominator)));
    }
}
