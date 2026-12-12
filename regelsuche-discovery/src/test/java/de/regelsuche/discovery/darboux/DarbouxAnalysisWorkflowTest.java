package de.regelsuche.discovery.darboux;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.dynamics.DarbouxIntegrals;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxSpectralSearch;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DarbouxAnalysisWorkflowTest {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
        List.of(new PolynomialVariable("x"), new PolynomialVariable("y")), PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
    private static final SparsePolynomial<ExactRational> X = new SparsePolynomial<>(RING, Map.of(Monomial.of(1, 0), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> Y = new SparsePolynomial<>(RING, Map.of(Monomial.of(0, 1), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> ONE = SparsePolynomial.one(RING);
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 300_000, 30_000);

    @Test void exactLogarithmicRequestAndWholeRunEvidenceRoundTripCanonically() {
        var request = predatorPrey();
        assertEquals(request, DarbouxAnalysisJson.decodeRequest(DarbouxAnalysisJson.encodeRequest(request)));
        var run = DarbouxAnalysisWorkflow.run(request, () -> false);
        assertTrue(run.complete()); assertEquals(1, run.integrals().certificates().size());
        String encoded = DarbouxAnalysisJson.encodeEvidence(run);
        assertEquals(run, DarbouxAnalysisJson.decodeEvidence(encoded));
        assertEquals(encoded, DarbouxAnalysisJson.encodeEvidence(DarbouxAnalysisJson.decodeEvidence(encoded)));
        assertTrue(encoded.contains(DarbouxIntegrals.DOMAIN));
        var replay = DarbouxAnalysisWorkflow.verifyIdentities(run, LIMITS, () -> false);
        assertTrue(replay.allValid()); assertFalse(replay.searchCompletenessVerified());
    }

    @Test void spectralDiscoveryAndIntegralConstructionShareOneWorkAllowance() {
        var field = new DarbouxPolynomials.Field(X, Y.scale(ExactRational.integer(2)));
        var request = DarbouxAnalysisRequest.spectral(new DarbouxSpectralSearch.Request(field, 2,
            List.of(new DarbouxPolynomials.Point(ExactRational.ZERO, ExactRational.ZERO))), true, LIMITS);
        var run = DarbouxAnalysisWorkflow.run(request, () -> false);
        assertTrue(run.complete()); assertTrue(run.spectral().certificates().size() > 0);
        assertTrue(run.integrals().certificates().stream().anyMatch(c -> c.form() == DarbouxIntegrals.Form.RATIONAL_PRODUCT));
        assertEquals(run.work(), run.spectral().work() + run.integrals().work());
        assertTrue(DarbouxAnalysisWorkflow.verifyIdentities(DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(run)),
            LIMITS, () -> false).allValid());
    }

    @Test void automaticPointDiscoveryUsesTheSamePortableWorkflowAndReplay() {
        var field = new DarbouxPolynomials.Field(X.subtract(X.pow(2)).scale(ExactRational.parse("3/7")),
            Y.subtract(Y.pow(2)).scale(ExactRational.parse("5/11")));
        var request = DarbouxAnalysisRequest.automatic(field, 1, true, LIMITS);
        var run = DarbouxAnalysisWorkflow.run(DarbouxAnalysisJson.decodeRequest(DarbouxAnalysisJson.encodeRequest(request)), () -> false);
        assertTrue(run.complete()); assertEquals(4, run.spectral().certificates().size());
        assertTrue(run.integrals().certificates().size() > 0);
        assertTrue(DarbouxAnalysisWorkflow.verifyIdentities(DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(run)),
            LIMITS, () -> false).allValid());
        assertTrue(request.singularities().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new DarbouxAnalysisRequest(field, request.operation(), 1, List.of(),
            List.of(new DarbouxPolynomials.Point(ExactRational.ZERO, ExactRational.ZERO)), LIMITS));
    }

    @Test void partialSpectralOutputSurvivesItsLimitAndStillHasReplayableIdentities() {
        var field = new DarbouxPolynomials.Field(X, Y);
        var mathematical = new DarbouxSpectralSearch.Request(field, 2, List.of(new DarbouxPolynomials.Point(ExactRational.ZERO, ExactRational.ZERO)));
        var full = DarbouxSpectralSearch.search(mathematical, LIMITS, () -> false);
        var limited = new IterationLimits(full.work() - 1, LIMITS.maximumTerms(), LIMITS.timeoutMillis());
        var run = DarbouxAnalysisWorkflow.run(DarbouxAnalysisRequest.spectral(mathematical, false, limited), () -> false);
        assertFalse(run.complete()); assertFalse(run.spectral().certificates().isEmpty());
        assertTrue(run.work() <= limited.maximumWork());
        assertEquals(run, DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(run)));
        assertTrue(DarbouxAnalysisWorkflow.verifyIdentities(run, LIMITS, () -> false).allValid());
    }

    @Test void emptyAndCancelledResultsAreStillPortable() {
        var request = DarbouxAnalysisRequest.integrals(new DarbouxIntegrals.Request(predatorPrey().field(), 0, List.of()), LIMITS);
        var empty = DarbouxAnalysisWorkflow.run(request, () -> false);
        assertTrue(empty.complete()); assertEquals(0, empty.verifiedIdentityCount());
        assertEquals(empty, DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(empty)));
        var cancelled = DarbouxAnalysisWorkflow.run(predatorPrey(), () -> true);
        assertEquals("CANCELLED", cancelled.reason()); assertFalse(cancelled.complete());
        assertEquals(cancelled, DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(cancelled)));
    }

    @Test void validHashesDoNotAuthorizeForgedMathematics() {
        var request = predatorPrey(); var run = DarbouxAnalysisWorkflow.run(request, () -> false);
        var good = run.integrals().certificates().getFirst();
        var forged = new DarbouxIntegrals.Certificate(good.source(), good.form(), good.polynomialPart().add(X), good.factors());
        var falseRun = new DarbouxAnalysisRunEvidence(request, null, new DarbouxIntegrals.Result(run.integrals().status(),
            List.of(forged), run.integrals().reason(), run.integrals().work()), run.reason(), run.work());
        var imported = DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(falseRun));
        assertFalse(DarbouxAnalysisWorkflow.verifyIdentities(imported, LIMITS, () -> false).allValid());
        assertEquals("NONZERO_INTEGRAL_DERIVATIVE", DarbouxAnalysisWorkflow.verifyIdentities(imported, LIMITS, () -> false).reason());
        assertTrue(DarbouxAnalysisWorkflow.verifyIdentities(run, new IterationLimits(1, 300_000, 30_000), () -> false).inconclusive());
    }

    @Test void transportRejectsDomainChangesMalformedInputAndMissingFields() {
        String request = DarbouxAnalysisJson.encodeRequest(predatorPrey());
        assertThrows(IllegalArgumentException.class, () -> DarbouxAnalysisJson.decodeRequest(request.replace("\"coefficient\":\"1\"", "\"coefficient\":1")));
        assertThrows(IllegalArgumentException.class, () -> DarbouxAnalysisJson.decodeRequest(request.replace("\"factors\":[", "\"unknown\":true,\"factors\":[")));
        assertThrows(IllegalArgumentException.class, () -> DarbouxAnalysisJson.decodeRequest(request.replace("\"operation\":\"FIRST_INTEGRALS\"", "\"operation\":null")));
        assertThrows(IllegalArgumentException.class, () -> DarbouxAnalysisJson.decodeRequest(request + "{}"));
        String evidence = DarbouxAnalysisJson.encodeEvidence(DarbouxAnalysisWorkflow.run(predatorPrey(), () -> false));
        assertThrows(IllegalArgumentException.class, () -> DarbouxAnalysisJson.decodeEvidence(evidence.replace("\"maximumDegree\":1", "\"maximumDegree\":2")));
        assertThrows(IllegalArgumentException.class, () -> DarbouxAnalysisJson.decodeEvidence(evidence.replace(DarbouxIntegrals.DOMAIN, "all real points")));
    }

    @Test void nestedWorkCannotOverflowAndTheDeclaredBudgetBoundaryStaysInclusive() {
        var limits = new IterationLimits(17, 300_000, 30_000);
        var request = DarbouxAnalysisRequest.spectral(new DarbouxSpectralSearch.Request(predatorPrey().field(), 1, List.of()), true, limits);
        var spectral = spectralWork(11);
        var integrals = integralWork(6);
        var atLimit = new DarbouxAnalysisRunEvidence(request, spectral, integrals, "WORK_LIMIT", 17);
        assertEquals(atLimit, DarbouxAnalysisJson.decodeEvidence(DarbouxAnalysisJson.encodeEvidence(atLimit)));
        assertThrows(IllegalArgumentException.class,
            () -> new DarbouxAnalysisRunEvidence(request, spectral, integrals, "WORK_LIMIT", 16));
        assertThrows(IllegalArgumentException.class,
            () -> new DarbouxAnalysisRunEvidence(request, spectralWork(18), integralWork(0), "WORK_LIMIT", 17));
        assertThrows(IllegalArgumentException.class,
            () -> new DarbouxAnalysisRunEvidence(request, spectralWork(0), integralWork(18), "WORK_LIMIT", 17));
        assertThrows(IllegalArgumentException.class,
            () -> new DarbouxAnalysisRunEvidence(request, spectralWork(Long.MAX_VALUE), integralWork(Long.MAX_VALUE), "WORK_LIMIT", 0));
    }

    private static DarbouxSpectralSearch.Result spectralWork(long work) {
        return new DarbouxSpectralSearch.Result(DarbouxSpectralSearch.Status.INCONCLUSIVE, List.of(), "WORK_LIMIT", work,
            0, 0, 0, 0, 0, List.of());
    }

    private static DarbouxIntegrals.Result integralWork(long work) {
        return new DarbouxIntegrals.Result(DarbouxIntegrals.Status.INCONCLUSIVE, List.of(), "WORK_LIMIT", work);
    }

    static DarbouxAnalysisRequest predatorPrey() {
        var field = new DarbouxPolynomials.Field(X.subtract(X.multiply(Y)), X.multiply(Y).subtract(Y));
        return DarbouxAnalysisRequest.integrals(new DarbouxIntegrals.Request(field, 1, List.of(
            new DarbouxPolynomials.Certificate(field, X, ONE.subtract(Y)),
            new DarbouxPolynomials.Certificate(field, Y, X.subtract(ONE)))), LIMITS);
    }
}
