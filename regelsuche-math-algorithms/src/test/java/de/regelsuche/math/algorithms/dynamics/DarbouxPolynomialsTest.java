package de.regelsuche.math.algorithms.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DarbouxPolynomialsTest {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
        List.of(new PolynomialVariable("x"), new PolynomialVariable("y")),
        PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 100_000, 30_000);
    private static final SparsePolynomial<ExactRational> X = polynomial(1, 1, 0);
    private static final SparsePolynomial<ExactRational> Y = polynomial(1, 0, 1);
    private static final SparsePolynomial<ExactRational> ZERO = SparsePolynomial.zero(RING);
    private static final SparsePolynomial<ExactRational> ONE = SparsePolynomial.one(RING);

    @Test
    void prescribedCofactorReturnsTheWholeNonconstantKernel() {
        var field = new DarbouxPolynomials.Field(X, Y.scale(ExactRational.integer(2)));
        var result = DarbouxPolynomials.solve(new DarbouxPolynomials.Prescription(field,
            ONE.scale(ExactRational.integer(2)), 2), LIMITS, () -> false);
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_PRESCRIPTION, result.status());
        assertEquals(Set.of(X.pow(2), Y), polynomials(result));
        for (var certificate : result.certificates()) assertIndependentIdentity(certificate);
    }

    @Test
    void discoversOscillatorConservationLawsExactly() {
        var field = new DarbouxPolynomials.Field(Y, X.negate());
        var result = DarbouxPolynomials.firstIntegrals(field, 4, LIMITS, () -> false);
        var energy = X.pow(2).add(Y.pow(2));
        assertEquals(Set.of(energy, energy.pow(2)), polynomials(result));
        assertTrue(result.certificates().stream().allMatch(c -> c.cofactor().isZero()));
        for (var certificate : result.certificates()) assertIndependentIdentity(certificate);
    }

    @Test
    void inverseIntegratingFactorUsesDivergenceWithTheCorrectSign() {
        var field = predatorPrey();
        var result = DarbouxPolynomials.inverseIntegratingFactors(field, 2, LIMITS, () -> false);
        assertEquals(Set.of(X.multiply(Y)), polynomials(result));
        assertEquals(X.subtract(Y), result.certificates().getFirst().cofactor());
        assertIndependentIdentity(result.certificates().getFirst());
    }

    @Test
    void rationalFieldsAndCoefficientsRemainExact() {
        var half = ExactRational.parse("1/2");
        var field = new DarbouxPolynomials.Field(X.scale(half), Y.negate());
        var result = DarbouxPolynomials.solve(new DarbouxPolynomials.Prescription(field, ONE.scale(half), 2),
            LIMITS, () -> false);
        assertEquals(Set.of(X), polynomials(result));
        assertIndependentIdentity(result.certificates().getFirst());
    }

    @Test
    void inverseFactorsKeepValidConstantDirectionsAndDerivedCoefficientGrowth() {
        var translation = new DarbouxPolynomials.Field(ONE, ZERO);
        assertEquals(Set.of(ONE, Y, Y.pow(2)),
            polynomials(DarbouxPolynomials.inverseIntegratingFactors(translation, 2, LIMITS, () -> false)));
        var large = ExactRational.integer(BigInteger.ONE.shiftLeft(255));
        var field = new DarbouxPolynomials.Field(X.pow(2).scale(large), ZERO);
        assertEquals(Set.of(X.pow(2)),
            polynomials(DarbouxPolynomials.inverseIntegratingFactors(field, 2, LIMITS, () -> false)));
    }

    @Test
    void inverseFactorsAllowTheSumOfTwoLargeRationalDerivativeCoefficients() {
        var denominator = BigInteger.ONE.shiftLeft(255);
        var first = new ExactRational(BigInteger.ONE, denominator);
        var second = new ExactRational(BigInteger.ONE, denominator.subtract(BigInteger.ONE));
        var field = new DarbouxPolynomials.Field(X.scale(first), Y.scale(second));
        var divergence = first.add(second);
        assertTrue(divergence.denominator().bitLength() > DarbouxPolynomials.MAX_INPUT_BITS + 8);
        var result = DarbouxPolynomials.inverseIntegratingFactors(field, 2, LIMITS, () -> false);
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_PRESCRIPTION, result.status());
        assertEquals(Set.of(X.multiply(Y)), polynomials(result));
        var certificate = result.certificates().getFirst();
        assertEquals(ONE.scale(divergence), certificate.cofactor());
        assertTrue(DarbouxVerifier.verify(field, certificate, LIMITS, () -> false).valid());
        assertIndependentIdentity(certificate);
    }

    @Test
    void zeroOperatorReservesItsQuadraticNullspaceBeforeElimination() {
        var field = new DarbouxPolynomials.Field(ZERO, ZERO);
        var request = new DarbouxPolynomials.Prescription(field, ZERO, 8);
        var limited = DarbouxPolynomials.solve(request, new IterationLimits(20_000_000, 300, 30_000), () -> false);
        assertEquals(DarbouxPolynomials.Status.INCONCLUSIVE, limited.status());
        assertEquals("TERM_LIMIT", limited.reason());
        assertEquals(0, limited.linearSolves());
        assertTrue(limited.certificates().isEmpty());
        var complete = DarbouxPolynomials.solve(request, LIMITS, () -> false);
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_PRESCRIPTION, complete.status());
        assertEquals(44, complete.certificates().size());
        for (var certificate : complete.certificates())
            assertTrue(DarbouxVerifier.verify(field, certificate, LIMITS, () -> false).valid());
    }

    @Test
    void noBoundedSolutionDoesNotProduceAFalseCertificate() {
        var field = new DarbouxPolynomials.Field(Y, X.negate());
        var result = DarbouxPolynomials.solve(new DarbouxPolynomials.Prescription(field, ONE, 3), LIMITS, () -> false);
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_PRESCRIPTION, result.status());
        assertTrue(result.certificates().isEmpty());
    }

    @Test
    void zeroAndConstantFieldsHandleEmptyNewtonPolytopes() {
        var grid = List.of(ExactRational.NEGATIVE_ONE, ExactRational.ZERO, ExactRational.ONE);
        var zero = DarbouxPolynomials.search(new DarbouxPolynomials.Search(new DarbouxPolynomials.Field(ZERO, ZERO),
            2, grid, List.of(), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES), LIMITS, () -> false);
        assertEquals(0, zero.cofactorSupportSize());
        assertEquals(1, zero.cofactorCandidates());
        assertEquals(Set.of(X, Y, X.pow(2), X.multiply(Y), Y.pow(2)), polynomials(zero));
        var constant = DarbouxPolynomials.search(new DarbouxPolynomials.Search(new DarbouxPolynomials.Field(ONE, ZERO),
            2, grid, List.of(), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES), LIMITS, () -> false);
        assertEquals(Set.of(Y, Y.pow(2)), polynomials(constant));
    }

    @Test
    void structuralPruningPreservesTheDeclaredDenseGridAndReducesLinearProblems() {
        var field = new DarbouxPolynomials.Field(X.pow(2), Y);
        var points = List.of(new DarbouxPolynomials.Point(ExactRational.ZERO, ExactRational.ZERO));
        var baseline = grid(field, points, DarbouxPolynomials.Pruning.NONE);
        var structured = grid(field, points, DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES);
        assertSameCertificates(baseline, structured);
        assertEquals(125, baseline.linearSolves());
        assertEquals(25, structured.cofactorCandidates());
        assertEquals(10, structured.spectralRejections());
        assertEquals(15, structured.linearSolves());
        assertEquals(5, structured.certificates().size());
        assertTrue(structured.work() < baseline.work());
        for (var certificate : structured.certificates()) assertIndependentIdentity(certificate);
        evidence("sparse-quadratic", baseline, structured);
    }

    @Test
    void spectralFilterHandlesComplexEigenvaluesWithoutFloatingPoint() {
        var origin = new DarbouxPolynomials.Point(ExactRational.ZERO, ExactRational.ZERO);
        var center = new DarbouxPolynomials.Point(ExactRational.ONE, ExactRational.ONE);
        var baseline = grid(predatorPrey(), List.of(origin, center), DarbouxPolynomials.Pruning.NONE);
        var structured = grid(predatorPrey(), List.of(origin, center), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES);
        assertSameCertificates(baseline, structured);
        assertEquals(19, structured.linearSolves());
        assertEquals(106, structured.spectralRejections());
        assertEquals(5, structured.certificates().size());
        assertTrue(structured.work() < baseline.work());
        evidence("predator-prey", baseline, structured);
    }

    @Test
    void invalidSingularityCannotSilentlyPruneValidPolynomials() {
        var point = new DarbouxPolynomials.Point(ExactRational.integer(2), ExactRational.ONE);
        var search = new DarbouxPolynomials.Search(predatorPrey(), 2,
            List.of(ExactRational.ZERO), List.of(point), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES);
        assertThrows(IllegalArgumentException.class, () -> DarbouxPolynomials.search(search, LIMITS, () -> false));
    }

    @Test
    void cancellationAndResourceLimitsNeverClaimCompleteness() {
        var request = new DarbouxPolynomials.Prescription(predatorPrey(), ZERO, 3);
        var workLimit = DarbouxPolynomials.solve(request, new IterationLimits(1, 100_000, 30_000), () -> false);
        var cellLimit = DarbouxPolynomials.solve(request, new IterationLimits(100_000, 1, 30_000), () -> false);
        var cancelled = DarbouxPolynomials.solve(request, LIMITS, () -> true);
        for (var result : List.of(workLimit, cellLimit, cancelled)) {
            assertEquals(DarbouxPolynomials.Status.INCONCLUSIVE, result.status());
            assertTrue(result.certificates().isEmpty());
        }
        assertEquals("CANCELLED", cancelled.reason());
        assertTrue(workLimit.work() <= 1);
    }

    @Test
    void verifierRejectsTamperedSourceCofactorAndZeroPolynomial() {
        var field = new DarbouxPolynomials.Field(X, Y);
        var valid = new DarbouxPolynomials.Certificate(field, X, ONE);
        assertTrue(DarbouxVerifier.verify(field, valid, LIMITS, () -> false).valid());
        assertFalse(DarbouxVerifier.verify(predatorPrey(), valid, LIMITS, () -> false).valid());
        assertFalse(DarbouxVerifier.verify(field, new DarbouxPolynomials.Certificate(field, X, ZERO),
            LIMITS, () -> false).valid());
        assertFalse(DarbouxVerifier.verify(field, new DarbouxPolynomials.Certificate(field, ZERO, ONE),
            LIMITS, () -> false).valid());
        assertFalse(DarbouxVerifier.verify(field, new DarbouxPolynomials.Certificate(field, ONE, ONE),
            LIMITS, () -> false).valid());
        assertTrue(DarbouxVerifier.verify(field, valid, LIMITS, () -> true).inconclusive());
    }

    @Test
    void requestsEnforceFiniteUnambiguousDomains() {
        assertThrows(IllegalArgumentException.class, () -> new DarbouxPolynomials.Prescription(predatorPrey(), ZERO, 0));
        assertThrows(IllegalArgumentException.class, () -> new DarbouxPolynomials.Field(X.pow(9), Y));
        var oversizedField = ExactRational.integer(BigInteger.ONE.shiftLeft(DarbouxPolynomials.MAX_INPUT_BITS));
        assertThrows(IllegalArgumentException.class,
            () -> new DarbouxPolynomials.Field(X.scale(oversizedField), Y));
        var oversizedCofactor = ExactRational.integer(BigInteger.ONE.shiftLeft(DarbouxPolynomials.MAX_COFACTOR_BITS));
        assertThrows(IllegalArgumentException.class,
            () -> new DarbouxPolynomials.Prescription(predatorPrey(), ONE.scale(oversizedCofactor), 2));
        assertThrows(IllegalArgumentException.class, () -> new DarbouxPolynomials.Search(predatorPrey(), 2,
            List.of(ExactRational.ONE), List.of(), DarbouxPolynomials.Pruning.NONE));
        assertThrows(IllegalArgumentException.class, () -> new DarbouxPolynomials.Search(predatorPrey(), 2,
            List.of(ExactRational.ZERO, ExactRational.ZERO), List.of(), DarbouxPolynomials.Pruning.NONE));
    }

    private static DarbouxPolynomials.Field predatorPrey() {
        return new DarbouxPolynomials.Field(X.subtract(X.multiply(Y)), X.multiply(Y).subtract(Y));
    }

    private static DarbouxPolynomials.Result grid(DarbouxPolynomials.Field field, List<DarbouxPolynomials.Point> points,
                                                  DarbouxPolynomials.Pruning pruning) {
        return DarbouxPolynomials.search(new DarbouxPolynomials.Search(field, 2,
            List.of(ExactRational.integer(-2), ExactRational.NEGATIVE_ONE, ExactRational.ZERO,
                ExactRational.ONE, ExactRational.integer(2)), points, pruning), LIMITS, () -> false);
    }

    private static void assertSameCertificates(DarbouxPolynomials.Result baseline, DarbouxPolynomials.Result structured) {
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_GRID, baseline.status());
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_GRID, structured.status());
        assertEquals(new HashSet<>(baseline.certificates()), new HashSet<>(structured.certificates()));
    }

    private static void evidence(String name, DarbouxPolynomials.Result baseline, DarbouxPolynomials.Result structured) {
        System.out.println("DARBOUX_PANEL," + name + "," + baseline.linearSolves() + "," + structured.linearSolves()
            + "," + baseline.work() + "," + structured.work() + "," + structured.certificates().size());
    }

    private static Set<SparsePolynomial<ExactRational>> polynomials(DarbouxPolynomials.Result result) {
        var polynomials = new HashSet<SparsePolynomial<ExactRational>>();
        for (var certificate : result.certificates()) polynomials.add(certificate.polynomial());
        return polynomials;
    }

    private static SparsePolynomial<ExactRational> polynomial(int coefficient, int x, int y) {
        return new SparsePolynomial<>(RING, Map.of(Monomial.of(x, y), ExactRational.integer(coefficient)));
    }

    /** Independent dual-number evaluation at a rational tensor grid verifies the degree-bounded identity. */
    private static void assertIndependentIdentity(DarbouxPolynomials.Certificate certificate) {
        int degree = certificate.polynomial().totalDegree()
            + Math.max(certificate.cofactor().totalDegree(), Math.max(certificate.source().dx().totalDegree(),
                certificate.source().dy().totalDegree()));
        for (int x = 0; x <= degree; x++) {
            for (int y = 0; y <= degree; y++) {
                var p = dual(certificate.polynomial(), x, y);
                var dx = dual(certificate.source().dx(), x, y)[0];
                var dy = dual(certificate.source().dy(), x, y)[0];
                var q = dual(certificate.cofactor(), x, y)[0];
                assertEquals(p[0].multiply(q), dx.multiply(p[1]).add(dy.multiply(p[2])));
            }
        }
    }

    private static ExactRational[] dual(SparsePolynomial<ExactRational> polynomial, int x, int y) {
        var values = new ExactRational[] {ExactRational.ZERO, ExactRational.ZERO, ExactRational.ZERO};
        for (var term : polynomial.terms().entrySet()) {
            var value = new ExactRational[] {term.getValue(), ExactRational.ZERO, ExactRational.ZERO};
            for (int axis = 0; axis < 2; axis++) {
                for (int i = 0; i < term.getKey().exponent(axis); i++) {
                    var factor = ExactRational.integer(axis == 0 ? x : y);
                    value[axis + 1] = value[axis + 1].multiply(factor).add(value[0]);
                    value[2 - axis] = value[2 - axis].multiply(factor);
                    value[0] = value[0].multiply(factor);
                }
            }
            for (int i = 0; i < 3; i++) values[i] = values[i].add(value[i]);
        }
        return values;
    }
}
