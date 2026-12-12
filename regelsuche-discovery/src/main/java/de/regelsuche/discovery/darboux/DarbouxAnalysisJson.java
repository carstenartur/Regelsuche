package de.regelsuche.discovery.darboux;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.dynamics.DarbouxIntegrals;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxSpectralSearch;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.scalar.ExactRational;
import java.io.IOException;
import java.util.List;

/** Closed canonical transport for exact analysis; hashes establish integrity, never mathematical truth. */
public final class DarbouxAnalysisJson {
    public static final String REQUEST_SCHEMA = "regelsuche.darboux-analysis-request/v1";
    private static final ObjectMapper JSON = DarbouxJson.JSON.copy().disable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES);
    private DarbouxAnalysisJson() { }

    public static String encodeRequest(DarbouxAnalysisRequest request) {
        String text = DarbouxJson.canonical(document(request));
        DarbouxJson.requireSize(text, DarbouxJson.MAX_REQUEST_CHARACTERS);
        return text;
    }
    public static String requestHash(DarbouxAnalysisRequest request) { return DarbouxJson.contentHash(encodeRequest(request)); }
    public static DarbouxAnalysisRequest decodeRequest(String payload) {
        DarbouxJson.requireSize(payload, DarbouxJson.MAX_REQUEST_CHARACTERS);
        try { return request(JSON.readValue(payload, RequestDocument.class)); }
        catch (IOException | RuntimeException invalid) { throw new IllegalArgumentException("INVALID_DARBOUX_ANALYSIS_REQUEST", invalid); }
    }
    public static String encodeEvidence(DarbouxAnalysisRunEvidence evidence) {
        var body = body(evidence);
        return DarbouxJson.canonical(new Envelope(body, DarbouxJson.contentHash(DarbouxJson.canonical(body))));
    }
    public static DarbouxAnalysisRunEvidence decodeEvidence(String payload) {
        DarbouxJson.requireSize(payload, DarbouxJson.MAX_EVIDENCE_CHARACTERS);
        try {
            var envelope = JSON.readValue(payload, Envelope.class); var body = envelope.body();
            if (!DarbouxAnalysisRunEvidence.SCHEMA.equals(body.schema()) || !DarbouxIntegrals.DOMAIN.equals(body.integralDomain())
                    || !DarbouxRunEvidence.IDENTITY_SCOPE.equals(body.identityScope()))
                throw new IllegalArgumentException("INVALID_DARBOUX_ANALYSIS_SCHEMA");
            var request = request(body.request());
            if (!requestHash(request).equals(body.requestHash())) throw new IllegalArgumentException("DARBOUX_ANALYSIS_REQUEST_HASH");
            var result = new DarbouxAnalysisRunEvidence(request, spectral(body.spectral(), request), integrals(body.integrals(), request),
                body.reason(), body.work());
            if (result.complete() != body.complete() || !DarbouxJson.contentHash(DarbouxJson.canonical(body(result))).equals(envelope.hash()))
                throw new IllegalArgumentException("DARBOUX_ANALYSIS_RESULT_HASH");
            return result;
        } catch (IOException | RuntimeException invalid) { throw new IllegalArgumentException("INVALID_DARBOUX_ANALYSIS_EVIDENCE", invalid); }
    }

    private static RequestDocument document(DarbouxAnalysisRequest request) {
        var ring = request.field().dx().ring();
        return new RequestDocument(REQUEST_SCHEMA, new DarbouxJson.FieldDocument(new DarbouxJson.RingDocument("Q",
            ring.variables().stream().map(PolynomialVariable::id).toList(), ring.monomialOrder()), DarbouxJson.terms(request.field().dx()),
            DarbouxJson.terms(request.field().dy())), request.operation(), request.maximumDegree(),
            request.factors().stream().map(DarbouxAnalysisJson::factor).toList(), points(request.singularities()), request.limits());
    }
    private static DarbouxAnalysisRequest request(RequestDocument document) {
        if (!REQUEST_SCHEMA.equals(document.schema()) || !"Q".equals(document.field().ring().coefficientDomain())
                || document.field().ring().variables().size() != 2 || document.factors().size() > DarbouxIntegrals.MAX_FACTORS
                || document.singularities().size() > 32) throw new IllegalArgumentException("DARBOUX_ANALYSIS_INPUT_DOMAIN");
        var ring = new PolynomialRing<>(ExactRationalField.INSTANCE,
            document.field().ring().variables().stream().map(PolynomialVariable::new).toList(), document.field().ring().monomialOrder());
        var field = new DarbouxPolynomials.Field(DarbouxJson.polynomial(document.field().dx(), ring, DarbouxPolynomials.MAX_INPUT_BITS),
            DarbouxJson.polynomial(document.field().dy(), ring, DarbouxPolynomials.MAX_INPUT_BITS));
        return new DarbouxAnalysisRequest(field, document.operation(), document.maximumDegree(),
            document.factors().stream().map(d -> factor(d, field)).toList(), points(document.singularities()), document.limits());
    }
    private static Body body(DarbouxAnalysisRunEvidence evidence) {
        var s = evidence.spectral(); var i = evidence.integrals();
        var spectral = s == null ? null : new SpectralDocument(s.status(), s.reason(), s.work(), s.cofactorSupportSize(), s.interpolationRank(),
            s.spectralAssignments(), s.spectralRejections(), s.linearSolves(), points(s.interpolationPoints()),
            s.certificates().stream().map(DarbouxAnalysisJson::factor).toList());
        var integrals = i == null ? null : new IntegralDocument(i.status(), i.reason(), i.work(), i.certificates().stream().map(c ->
            new IntegralCertificateDocument(c.form(), DarbouxJson.terms(c.polynomialPart()), c.factors().stream().map(t ->
                new FactorTermDocument(DarbouxJson.terms(t.factor()), t.coefficient().toString())).toList())).toList());
        return new Body(DarbouxAnalysisRunEvidence.SCHEMA, requestHash(evidence.request()), document(evidence.request()), spectral, integrals,
            evidence.reason(), evidence.work(), evidence.complete(), DarbouxIntegrals.DOMAIN, DarbouxRunEvidence.IDENTITY_SCOPE);
    }
    private static DarbouxSpectralSearch.Result spectral(SpectralDocument document, DarbouxAnalysisRequest request) {
        if (document == null) return null;
        if (document.certificates().size() > request.limits().maximumTerms() || document.interpolationPoints().size() > 32)
            throw new IllegalArgumentException("DARBOUX_SPECTRAL_EVIDENCE_LIMIT");
        return new DarbouxSpectralSearch.Result(document.status(), document.certificates().stream().map(d -> factor(d, request.field())).toList(),
            document.reason(), document.work(), document.supportSize(), document.rank(), document.assignments(), document.rejections(),
            document.solves(), points(document.interpolationPoints()));
    }
    private static DarbouxIntegrals.Result integrals(IntegralDocument document, DarbouxAnalysisRequest request) {
        if (document == null) return null;
        if (document.certificates().size() > request.limits().maximumTerms()) throw new IllegalArgumentException("DARBOUX_INTEGRAL_EVIDENCE_LIMIT");
        var ring = request.field().dx().ring();
        var certificates = document.certificates().stream().map(c -> {
            if (c.factors().size() > DarbouxIntegrals.MAX_FACTORS) throw new IllegalArgumentException("DARBOUX_INTEGRAL_FACTOR_LIMIT");
            return new DarbouxIntegrals.Certificate(request.field(), c.form(), DarbouxJson.polynomial(c.polynomial(), ring, IterationLimits.MAX_RUNTIME_BITS),
                c.factors().stream().map(t -> new DarbouxIntegrals.FactorTerm(DarbouxJson.polynomial(t.factor(), ring, IterationLimits.MAX_RUNTIME_BITS),
                    DarbouxJson.rational(t.coefficient(), IterationLimits.MAX_RUNTIME_BITS))).toList());
        }).toList();
        return new DarbouxIntegrals.Result(document.status(), certificates, document.reason(), document.work());
    }
    private static DarbouxJson.CertificateDocument factor(DarbouxPolynomials.Certificate factor) {
        return new DarbouxJson.CertificateDocument(DarbouxJson.terms(factor.polynomial()), DarbouxJson.terms(factor.cofactor()));
    }
    private static DarbouxPolynomials.Certificate factor(DarbouxJson.CertificateDocument document, DarbouxPolynomials.Field field) {
        return new DarbouxPolynomials.Certificate(field, DarbouxJson.polynomial(document.polynomial(), field.dx().ring(), IterationLimits.MAX_RUNTIME_BITS),
            DarbouxJson.polynomial(document.cofactor(), field.dx().ring(), IterationLimits.MAX_RUNTIME_BITS));
    }
    private static List<DarbouxJson.PointDocument> points(java.util.Collection<DarbouxPolynomials.Point> points) {
        return points.stream().map(p -> new DarbouxJson.PointDocument(p.x().toString(), p.y().toString())).toList();
    }
    private static List<DarbouxPolynomials.Point> points(List<DarbouxJson.PointDocument> points) {
        return points.stream().map(p -> new DarbouxPolynomials.Point(DarbouxJson.rational(p.x(), DarbouxPolynomials.MAX_INPUT_BITS),
            DarbouxJson.rational(p.y(), DarbouxPolynomials.MAX_INPUT_BITS))).toList();
    }
    private record RequestDocument(String schema, DarbouxJson.FieldDocument field, DarbouxAnalysisRequest.Operation operation,
        int maximumDegree, List<DarbouxJson.CertificateDocument> factors, List<DarbouxJson.PointDocument> singularities, IterationLimits limits) { }
    private record SpectralDocument(DarbouxSpectralSearch.Status status, String reason, long work, int supportSize, int rank,
        long assignments, long rejections, long solves, List<DarbouxJson.PointDocument> interpolationPoints,
        List<DarbouxJson.CertificateDocument> certificates) { }
    private record FactorTermDocument(List<DarbouxJson.TermDocument> factor, String coefficient) { }
    private record IntegralCertificateDocument(DarbouxIntegrals.Form form, List<DarbouxJson.TermDocument> polynomial,
        List<FactorTermDocument> factors) { }
    private record IntegralDocument(DarbouxIntegrals.Status status, String reason, long work, List<IntegralCertificateDocument> certificates) { }
    private record Body(String schema, String requestHash, RequestDocument request, SpectralDocument spectral, IntegralDocument integrals,
        String reason, long work, boolean complete, String integralDomain, String identityScope) { }
    private record Envelope(Body body, String hash) { }
}
