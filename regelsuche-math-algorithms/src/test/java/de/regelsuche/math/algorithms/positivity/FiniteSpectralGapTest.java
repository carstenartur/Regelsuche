package de.regelsuche.math.algorithms.positivity;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FiniteSpectralGapTest {
    private static final IterationLimits LIMITS = new IterationLimits(2_000_000, 100_000, 10_000);
    private static final List<List<ExactRational>> PATH = matrix(
        new long[][] {{1, -1, 0}, {-1, 2, -1}, {0, -1, 1}});

    @Test
    void certifiesPathGapAndRejectsAnExcessiveBound() {
        // The three-vertex path Laplacian has spectrum {0, 1, 3}.
        var source = new FiniteSpectralGap.Problem(PATH, ONE);
        var result = FiniteSpectralGap.certify(source, LIMITS, () -> false);
        assertEquals(FiniteSpectralGap.Status.VERIFIED, result.status(), result.reason());
        var checked = FiniteSpectralGapVerifier.verify(source, result.certificate().orElseThrow(), LIMITS, () -> false);
        assertTrue(checked.valid(), checked.reason());
        assertEquals(2, checked.positiveEigenvalues().orElseThrow());
        assertEquals(1, checked.zeroEigenvalues().orElseThrow());
        var tooLarge = new FiniteSpectralGap.Problem(PATH, fraction(3, 2));
        var rejected = FiniteSpectralGap.certify(tooLarge, LIMITS, () -> false);
        assertEquals(FiniteSpectralGap.Status.INVALID, rejected.status());
        assertTrue(rejected.certificate().isEmpty());
    }

    @Test
    void distinguishesZeroOperatorFromPositiveSpectrumAndGroundState() {
        var zero = new FiniteSpectralGap.Problem(matrix(new long[][] {{0, 0}, {0, 0}}), integer(100));
        var result = FiniteSpectralGap.certify(zero, LIMITS, () -> false);
        var checked = FiniteSpectralGapVerifier.verify(zero, result.certificate().orElseThrow(), LIMITS, () -> false);
        assertTrue(checked.valid());
        assertEquals(0, checked.positiveEigenvalues().orElseThrow());
        assertEquals(2, checked.zeroEigenvalues().orElseThrow());
        var positive = new FiniteSpectralGap.Problem(matrix(new long[][] {{2, 1}, {1, 2}}), ONE);
        var certificate = FiniteSpectralGap.certify(positive, LIMITS, () -> false).certificate().orElseThrow();
        var fullRank = FiniteSpectralGapVerifier.verify(positive, certificate, LIMITS, () -> false);
        assertEquals(2, fullRank.positiveEigenvalues().orElseThrow());
        assertEquals(0, fullRank.zeroEigenvalues().orElseThrow());
    }

    @Test
    void handlesAFamilyWithAnIndependentlyKnownRationalSpectrum() {
        // [[a+b,a-b],[a-b,a+b]] has eigenvalues 2a and 2b.
        for (int a = 0; a <= 3; a++) {
            for (int b = 1; b <= 4; b++) {
                var half = fraction(1, 2);
                var matrix = List.of(
                    List.of(integer(a + b).multiply(half), integer(a - b).multiply(half)),
                    List.of(integer(a - b).multiply(half), integer(a + b).multiply(half)));
                var expectedGap = integer(a == 0 ? b : Math.min(a, b));
                var source = new FiniteSpectralGap.Problem(matrix, expectedGap);
                var result = FiniteSpectralGap.certify(source, LIMITS, () -> false);
                assertEquals(FiniteSpectralGap.Status.VERIFIED, result.status(), result.reason());
                assertTrue(FiniteSpectralGapVerifier.verify(source, result.certificate().orElseThrow(), LIMITS, () -> false).valid());
                var excessive = new FiniteSpectralGap.Problem(matrix, expectedGap.add(half));
                assertEquals(FiniteSpectralGap.Status.INVALID, FiniteSpectralGap.certify(excessive, LIMITS, () -> false).status());
            }
        }
    }

    @Test
    void sourceAndGapAreBoundAndReboundFactorsDoNotPass() {
        var source = new FiniteSpectralGap.Problem(PATH, ONE);
        var certificate = FiniteSpectralGap.certify(source, LIMITS, () -> false).certificate().orElseThrow();
        var changed = new FiniteSpectralGap.Problem(PATH, integer(2));
        assertFalse(FiniteSpectralGapVerifier.verify(changed, certificate, LIMITS, () -> false).valid());
        var rebound = new FiniteSpectralGap.Certificate(changed, certificate.hamiltonian(), certificate.residual());
        assertFalse(FiniteSpectralGapVerifier.verify(changed, rebound, LIMITS, () -> false).valid());
        var alteredMatrix = new FiniteSpectralGap.Problem(matrix(new long[][] {{2, -1, 0}, {-1, 2, -1}, {0, -1, 1}}), ONE);
        assertFalse(FiniteSpectralGapVerifier.verify(alteredMatrix, certificate, LIMITS, () -> false).valid());
        assertFalse(FiniteSpectralGapVerifier.verify(source, null, LIMITS, () -> false).valid());
    }

    @Test
    void rejectsForgedWeightsShapesAndNonunitFactors() {
        var source = new FiniteSpectralGap.Problem(PATH, ONE);
        var certificate = FiniteSpectralGap.certify(source, LIMITS, () -> false).certificate().orElseThrow();
        var weights = new ArrayList<>(certificate.hamiltonian().diagonal());
        weights.set(0, integer(2));
        var wrongWeights = new FiniteSpectralGap.Factorization(certificate.hamiltonian().lower(), weights);
        assertFalse(FiniteSpectralGapVerifier.verify(source,
            new FiniteSpectralGap.Certificate(source, wrongWeights, certificate.residual()), LIMITS, () -> false).valid());
        var nonunit = matrix(new long[][] {{2, 0, 0}, {-1, 1, 0}, {0, -1, 1}});
        var wrongFactor = new FiniteSpectralGap.Factorization(nonunit, certificate.hamiltonian().diagonal());
        assertFalse(FiniteSpectralGapVerifier.verify(source,
            new FiniteSpectralGap.Certificate(source, wrongFactor, certificate.residual()), LIMITS, () -> false).valid());
        var malformed = new FiniteSpectralGap.Factorization(List.of(List.of(ONE)), List.of(ONE));
        assertFalse(FiniteSpectralGapVerifier.verify(source,
            new FiniteSpectralGap.Certificate(source, malformed, certificate.residual()), LIMITS, () -> false).valid());
    }

    @Test
    void rejectsIndefiniteNonsymmetricAndMalformedProblems() {
        var negative = new FiniteSpectralGap.Problem(matrix(new long[][] {{-1, 0}, {0, 2}}), ONE);
        assertEquals(FiniteSpectralGap.Status.INVALID, FiniteSpectralGap.certify(negative, LIMITS, () -> false).status());
        var nonsymmetric = new FiniteSpectralGap.Problem(matrix(new long[][] {{1, 1}, {0, 1}}), ONE);
        assertEquals(FiniteSpectralGap.Status.INVALID, FiniteSpectralGap.certify(nonsymmetric, LIMITS, () -> false).status());
        assertThrows(IllegalArgumentException.class, () -> new FiniteSpectralGap.Problem(PATH, ZERO));
        assertThrows(IllegalArgumentException.class, () -> new FiniteSpectralGap.Problem(List.of(List.of(ONE, ZERO)), ONE));
        assertThrows(IllegalArgumentException.class, () -> new FiniteSpectralGap.Problem(List.of(), ONE));
    }

    @Test
    void searchesOnlyTheSuppliedCandidateBoundsAndAccountsForAllWork() {
        var result = FiniteSpectralGap.search(PATH, List.of(fraction(1, 2), integer(2), ONE), LIMITS, () -> false);
        assertEquals(FiniteSpectralGap.Status.VERIFIED, result.status(), result.reason());
        assertEquals(ONE, result.certificate().orElseThrow().source().gap());
        assertEquals(3, result.candidatesChecked());
        var unavailable = FiniteSpectralGap.search(PATH, List.of(integer(2), integer(3)), LIMITS, () -> false);
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE, unavailable.status());
        assertTrue(unavailable.certificate().isEmpty());
        assertEquals("NO_VERIFIED_CANDIDATE", unavailable.reason());
    }

    @Test
    void respectsExactWorkCellAndCancellationBoundaries() {
        var source = new FiniteSpectralGap.Problem(PATH, ONE);
        var baseline = FiniteSpectralGap.certify(source, LIMITS, () -> false);
        assertEquals(FiniteSpectralGap.Status.VERIFIED,
            FiniteSpectralGap.certify(source, LIMITS.withMaximumWork(baseline.work()), () -> false).status());
        var exhausted = FiniteSpectralGap.certify(source, LIMITS.withMaximumWork(baseline.work() - 1), () -> false);
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE, exhausted.status());
        assertTrue(exhausted.certificate().isEmpty());
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE,
            FiniteSpectralGap.certify(source, new IterationLimits(2_000_000, 8, 10_000), () -> false).status());
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE,
            FiniteSpectralGap.certify(source, LIMITS, () -> true).status());
        var checked = FiniteSpectralGapVerifier.verify(source, baseline.certificate().orElseThrow(), LIMITS, () -> false);
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE,
            FiniteSpectralGapVerifier.verify(source, baseline.certificate().orElseThrow(),
                LIMITS.withMaximumWork(checked.work() - 1), () -> false).status());
    }

    @Test void candidateMaximumUsesOneSnapshotOfBothInputs() {
        var value = new java.util.concurrent.atomic.AtomicReference<>(ONE);
        var read = new java.util.concurrent.atomic.AtomicBoolean();
        var row = new java.util.AbstractList<ExactRational>() {
            @Override public int size() { return 1; }
            @Override public ExactRational get(int index) { read.set(true); return value.get(); }
        };
        var gaps = new ArrayList<>(List.of(integer(2), ONE));
        var answer = FiniteSpectralGap.search(List.of(row), gaps, LIMITS, () -> {
            if (read.get()) {
                value.set(integer(2));
                gaps.set(1, integer(3));
            }
            return false;
        });
        assertTrue(read.get());
        assertEquals(FiniteSpectralGap.Status.VERIFIED, answer.status(), answer.reason());
        var source = answer.certificate().orElseThrow().source();
        assertEquals(List.of(List.of(ONE)), source.matrix());
        assertEquals(ONE, source.gap());
        assertEquals(2, answer.candidatesChecked());
    }

    @Test void exhaustedSnapshotBudgetAvoidsReadingTheRawTables() {
        var reads = new java.util.concurrent.atomic.AtomicInteger();
        var entries = new java.util.AbstractList<ExactRational>() {
            @Override public int size() { return 64; }
            @Override public ExactRational get(int index) { reads.incrementAndGet(); return ONE; }
        };
        var matrix = java.util.Collections.<List<ExactRational>>nCopies(64, entries);
        var answer = FiniteSpectralGap.search(matrix, entries, LIMITS.withMaximumWork(1), () -> false);
        assertEquals("WORK_LIMIT", answer.reason());
        assertEquals(0, reads.get());
    }

    @Test void verifierReservesRowsDiagonalsAndGapsOfLiveEvidence() {
        var matrix = List.of(List.of(ONE));
        var source = new FiniteSpectralGap.Problem(matrix, ONE);
        var c = FiniteSpectralGap.certify(source, LIMITS, () -> false).certificate().orElseThrow();
        var independent = new FiniteSpectralGap.Problem(matrix, ONE);
        // Two independent 1x1 source matrices + two 1x1 lower factors + two diagonals + two gap slots.
        var small = new IterationLimits(LIMITS.maximumWork(), 11, LIMITS.timeoutMillis());
        assertEquals("TERM_LIMIT", FiniteSpectralGapVerifier.verify(independent, c, small, () -> false).reason());
        var enough = new IterationLimits(LIMITS.maximumWork(), 12, LIMITS.timeoutMillis());
        assertTrue(FiniteSpectralGapVerifier.verify(independent, c, enough, () -> false).valid());
    }

    @Test void lowerTriangleBitLimitPrecedesSymmetryClassification() {
        var huge = ExactRational.integer(java.math.BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS));
        var bad = new FiniteSpectralGap.Problem(List.of(List.of(ONE, ZERO), List.of(huge, ONE)), ONE);
        var unit = List.of(List.of(ONE, ZERO), List.of(ZERO, ONE));
        var f = new FiniteSpectralGap.Factorization(unit, List.of(ONE, ONE));
        var c = new FiniteSpectralGap.Certificate(bad, f, f);
        assertAll(
            () -> assertEquals("RUNTIME_BIT_LIMIT", FiniteSpectralGap.certify(bad, LIMITS, () -> false).reason()),
            () -> assertEquals("RUNTIME_BIT_LIMIT", FiniteSpectralGapVerifier.verify(bad, c, LIMITS, () -> false).reason()));
    }

    private static ExactRational integer(long value) { return ExactRational.integer(value); }
    private static ExactRational fraction(long n, long d) { return integer(n).divide(integer(d)); }
    private static List<List<ExactRational>> matrix(long[][] values) {
        var rows = new ArrayList<List<ExactRational>>();
        for (long[] row : values) {
            var entries = new ArrayList<ExactRational>();
            for (long entry : row) entries.add(integer(entry));
            rows.add(List.copyOf(entries));
        }
        return List.copyOf(rows);
    }
}
