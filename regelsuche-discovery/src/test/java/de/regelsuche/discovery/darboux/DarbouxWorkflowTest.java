package de.regelsuche.discovery.darboux;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.discovery.domain.DomainDiscoveryRunner;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxVerifier;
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
import static org.junit.jupiter.api.Assertions.*;

class DarbouxWorkflowTest {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
        List.of(new PolynomialVariable("x"), new PolynomialVariable("y")),
        PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
    private static final SparsePolynomial<ExactRational> X = new SparsePolynomial<>(RING,
        Map.of(Monomial.of(1, 0), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> Y = new SparsePolynomial<>(RING,
        Map.of(Monomial.of(0, 1), ExactRational.ONE));
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 30_000, 30_000);

    @Test void exactOscillatorIdentityHasCompletePortableEvidence() {
        var request = DarbouxRequest.firstIntegrals(new DarbouxPolynomials.Field(Y, X.negate()), 2, LIMITS);
        var run = DarbouxWorkflow.discover(request, () -> false);
        assertTrue(run.complete());
        assertEquals(1, run.certificates().size());
        assertEquals(X.pow(2).add(Y.pow(2)), run.certificates().getFirst().polynomial());
        assertTrue(DarbouxVerifier.verify(request.field(), run.certificates().getFirst(), LIMITS, () -> false).valid());
        assertEquals(DarbouxPolynomials.firstIntegrals(request.field(), 2, LIMITS, () -> false), run.result());
        assertEquals(request, DarbouxJson.decodeRequest(DarbouxJson.encodeRequest(request)));
        String encoded = DarbouxJson.encodeEvidence(run);
        assertEquals(run, DarbouxJson.decodeEvidence(encoded));
        assertEquals(encoded, DarbouxJson.encodeEvidence(DarbouxJson.decodeEvidence(encoded)));
        assertThrows(IllegalArgumentException.class,
            () -> DarbouxJson.decodeEvidence(encoded.replace("\"maximumDegree\":2", "\"maximumDegree\":3")));
        assertThrows(IllegalArgumentException.class,
            () -> DarbouxJson.decodeEvidence(encoded.replace("\"coefficient\":\"-1\"", "\"coefficient\":\"-2\"")));
    }

    @Test void prescribedAndInverseFactorOperationsDelegateTheExistingMathematics() {
        var field = new DarbouxPolynomials.Field(X, Y.scale(ExactRational.integer(2)));
        var cofactor = SparsePolynomial.constant(RING, ExactRational.integer(2));
        var prescribed = DarbouxRequest.prescribed(new DarbouxPolynomials.Prescription(field, cofactor, 2), LIMITS);
        var run = DarbouxWorkflow.discover(prescribed, () -> false);
        assertEquals(java.util.Set.of(X.pow(2), Y), run.certificates().stream()
            .map(DarbouxPolynomials.Certificate::polynomial).collect(java.util.stream.Collectors.toSet()));
        assertEquals(run, DarbouxJson.decodeEvidence(DarbouxJson.encodeEvidence(run)));
        var predatorPrey = new DarbouxPolynomials.Field(X.subtract(X.multiply(Y)), X.multiply(Y).subtract(Y));
        var inverse = DarbouxWorkflow.discover(DarbouxRequest.inverseIntegratingFactors(predatorPrey, 2, LIMITS), () -> false);
        assertEquals(X.multiply(Y), inverse.certificates().getFirst().polynomial());
        assertEquals(X.subtract(Y), inverse.certificates().getFirst().cofactor());
        assertTrue(DarbouxWorkflow.verifyIdentities(inverse, LIMITS, () -> false).allValid());
    }

    @Test void validTransportHashCannotReplaceIndependentMathematicalReplay() {
        var request = DarbouxRequest.firstIntegrals(new DarbouxPolynomials.Field(Y, X.negate()), 2, LIMITS);
        var original = DarbouxWorkflow.discover(request, () -> false);
        var wrong = new DarbouxPolynomials.Certificate(request.field(), X.pow(2).subtract(Y.pow(2)),
            SparsePolynomial.zero(RING));
        var result = original.result();
        var forged = new DarbouxRunEvidence(request, new DarbouxPolynomials.Result(result.status(), List.of(wrong),
            result.reason(), result.work(), result.cofactorSupportSize(), result.cofactorCandidates(),
            result.spectralRejections(), result.linearSolves()));
        var imported = DarbouxJson.decodeEvidence(DarbouxJson.encodeEvidence(forged));
        var checked = DarbouxWorkflow.verifyIdentities(imported, LIMITS, () -> false);
        assertFalse(checked.allValid());
        assertFalse(checked.inconclusive());
        assertEquals("NONZERO_POLYNOMIAL_RESIDUAL", checked.reason());
        assertFalse(checked.searchCompletenessVerified());
    }

    @Test void finiteGridAndEmptyResultsRetainTheirDeclaredDomain() {
        var field = new DarbouxPolynomials.Field(Y, X.negate());
        var search = new DarbouxPolynomials.Search(field, 1,
            List.of(ExactRational.ZERO, ExactRational.ONE), List.of(), DarbouxPolynomials.Pruning.NONE);
        var run = DarbouxWorkflow.discover(DarbouxRequest.search(search, LIMITS), () -> false);
        assertTrue(run.complete());
        assertTrue(run.certificates().isEmpty());
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_GRID, run.result().status());
        String encoded = DarbouxJson.encodeEvidence(run);
        assertEquals(search.coefficientGrid(), DarbouxJson.decodeEvidence(encoded).request().coefficientGrid());
        assertThrows(IllegalArgumentException.class,
            () -> DarbouxJson.decodeEvidence(encoded.replace("\"coefficientGrid\":[\"0\",\"1\"]",
                "\"coefficientGrid\":[\"0\",\"2\"]")));
        var domain = new DarbouxDiscoveryDomain();
        var result = new DomainDiscoveryRunner().run("empty-grid", domain,
            DiscoveryDomain.DiscoverySeed.create("empty", domain.domainId(), DarbouxJson.encodeRequest(run.request()), "test"),
            new DiscoveryDomain.DiscoveryBudget(0, 1, 1, 1, 1, 1));
        assertEquals(run, DarbouxJson.decodeEvidence(result.evidence().domainEvidence().properties().get("darbouxRun")));
        assertTrue(result.selectedCertificate().isEmpty());
    }

    @Test void limitedPartialBasisRemainsVerifiedAndNeverBecomesComplete() {
        var zero = SparsePolynomial.<ExactRational>zero(RING);
        var request = DarbouxRequest.firstIntegrals(new DarbouxPolynomials.Field(zero, zero), 2, LIMITS);
        var full = DarbouxWorkflow.discover(request, () -> false);
        var limited = DarbouxWorkflow.discover(request.withLimits(LIMITS.withMaximumWork(full.result().work() - 1)), () -> false);
        assertFalse(limited.complete());
        assertFalse(limited.certificates().isEmpty());
        assertTrue(limited.certificates().size() < full.certificates().size());
        assertTrue(limited.result().work() <= limited.request().limits().maximumWork());
        for (var certificate : limited.certificates())
            assertTrue(DarbouxVerifier.verify(request.field(), certificate, LIMITS, () -> false).valid());
        assertEquals(limited, DarbouxJson.decodeEvidence(DarbouxJson.encodeEvidence(limited)));
        var domain = new DarbouxDiscoveryDomain();
        var result = new DomainDiscoveryRunner().run("partial", domain,
            DiscoveryDomain.DiscoverySeed.create("partial", domain.domainId(), DarbouxJson.encodeRequest(limited.request()), "test"),
            new DiscoveryDomain.DiscoveryBudget(0, 1, 1, 1, 1, 1));
        assertEquals("INCONCLUSIVE", result.evidence().outcome().name());
        assertFalse(DarbouxJson.decodeEvidence(result.evidence().domainEvidence().properties().get("darbouxRun"))
            .certificates().isEmpty());
    }

    @Test void cancellationAndReplayShareOneBudgetForAllCertificates() {
        var zero = SparsePolynomial.<ExactRational>zero(RING);
        var request = DarbouxRequest.firstIntegrals(new DarbouxPolynomials.Field(zero, zero), 2, LIMITS);
        var cancelled = DarbouxWorkflow.discover(request, () -> true);
        assertFalse(cancelled.complete());
        assertEquals("CANCELLED", cancelled.result().reason());
        assertEquals(0, cancelled.result().work());
        var full = DarbouxWorkflow.discover(request, () -> false);
        var replay = DarbouxWorkflow.verifyIdentities(full, LIMITS, () -> false);
        assertTrue(replay.allValid());
        assertEquals(full.certificates().size(), replay.verifiedCertificates());
        var bounded = DarbouxWorkflow.verifyIdentities(full, LIMITS.withMaximumWork(replay.work() - 1), () -> false);
        assertFalse(bounded.allValid());
        assertTrue(bounded.verifiedCertificates() > 0);
        assertTrue(bounded.work() <= replay.work() - 1);
        assertEquals("WORK_LIMIT", bounded.reason());
        assertFalse(bounded.searchCompletenessVerified());
        assertEquals("CANCELLED", DarbouxWorkflow.verifyIdentities(full, LIMITS, () -> true).reason());
    }

    @Test void malformedInexactAndUnboundedTransportIsRejected() {
        String encoded = DarbouxJson.encodeRequest(DarbouxRequest.firstIntegrals(new DarbouxPolynomials.Field(Y, X.negate()), 2, LIMITS));
        for (String invalid : List.of("null", encoded + "{}", encoded.replace("\"1\"", "1.0"),
                encoded.replace("\"1\"", "\"0.1\""), encoded.replace("FIRST_INTEGRALS", "java.lang.Runtime"),
                encoded.replace("\"maximumDegree\":2", "\"maximumDegree\":2.1"),
                encoded.replace("\"maximumDegree\":2", "\"maximumDegree\":2,\"maximumDegree\":3"),
                encoded.replace("\"maximumDegree\":2", "\"maximumDegree\":2,\"unrecognized\":true"),
                " ".repeat(DarbouxJson.MAX_REQUEST_CHARACTERS + 1))) {
            assertThrows(IllegalArgumentException.class, () -> DarbouxJson.decodeRequest(invalid));
        }
        var field = new DarbouxPolynomials.Field(Y, X.negate());
        for (var limits : List.of(new IterationLimits(DarbouxRequest.MAXIMUM_WORK + 1, 100, 100),
                new IterationLimits(100, DarbouxRequest.MAXIMUM_TERMS + 1, 100),
                new IterationLimits(100, 100, DarbouxRequest.MAXIMUM_TIMEOUT_MILLIS + 1)))
            assertThrows(IllegalArgumentException.class, () -> DarbouxRequest.firstIntegrals(field, 2, limits));
        var invalidPoint = new DarbouxPolynomials.Point(ExactRational.ONE, ExactRational.ZERO);
        var request = DarbouxRequest.search(new DarbouxPolynomials.Search(field, 2, List.of(ExactRational.ZERO),
            List.of(invalidPoint), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES), LIMITS);
        assertThrows(IllegalArgumentException.class, () -> DarbouxWorkflow.discover(request, () -> false));
    }
}
