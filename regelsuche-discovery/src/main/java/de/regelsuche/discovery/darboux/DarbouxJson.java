package de.regelsuche.discovery.darboux;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.type.LogicalType;
import de.regelsuche.discovery.domain.DiscoveryDomain.CanonicalCodec;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.io.IOException;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Closed exact JSON transport. Hashes bind the entire declared domain, not only discovered identities. */
public final class DarbouxJson {
    public static final String REQUEST_SCHEMA = "regelsuche.darboux-request/v1";
    public static final int MAX_REQUEST_CHARACTERS = 262_144;
    public static final int MAX_EVIDENCE_CHARACTERS = 16_777_216;
    private static final JsonMapper JSON = JsonMapper.builder(JsonFactory.builder()
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(24).maxNumberLength(20)
            .maxStringLength(40_000).build()).enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
        .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
        .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
        .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS).build();
    static {
        JSON.coercionConfigFor(LogicalType.Textual).setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
            .setCoercion(CoercionInputShape.Float, CoercionAction.Fail).setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
    }
    private static final CanonicalCodec<String> HASH = new CanonicalCodec<>() {
        @Override public String id() { return "darboux-canonical-json/v1"; }
        @Override public String canonicalForm(String value) { return value; }
    };
    private DarbouxJson() { }

    public static String encodeRequest(DarbouxRequest request) {
        String encoded = canonical(requestDocument(request));
        requireSize(encoded, MAX_REQUEST_CHARACTERS);
        return encoded;
    }

    public static DarbouxRequest decodeRequest(String payload) {
        requireSize(payload, MAX_REQUEST_CHARACTERS);
        try { return request(JSON.readValue(payload, RequestDocument.class)); }
        catch (IOException | RuntimeException invalid) { throw new IllegalArgumentException("INVALID_DARBOUX_REQUEST", invalid); }
    }

    public static String requestHash(DarbouxRequest request) { return HASH.contentHash(encodeRequest(request)); }

    /** Exports every retained certificate even when a later resource stop made the search incomplete. */
    public static String encodeEvidence(DarbouxRunEvidence evidence) {
        var body = body(evidence);
        return canonical(new Envelope(body, HASH.contentHash(canonical(body))));
    }

    /**
     * Bounded import verifies structural consistency and content hashes. Hashes are not signatures;
     * callers must replay identities or authenticate producer provenance before trusting the claims.
     */
    public static DarbouxRunEvidence decodeEvidence(String payload) {
        requireSize(payload, MAX_EVIDENCE_CHARACTERS);
        try {
            var envelope = JSON.readValue(payload, Envelope.class);
            var body = envelope.body();
            if (!DarbouxRunEvidence.SCHEMA.equals(body.schema())
                    || !DarbouxRunEvidence.IDENTITY_SCOPE.equals(body.identityScope())
                    || !DarbouxRunEvidence.VERIFICATION.equals(body.verification()))
                throw new IllegalArgumentException("INVALID_DARBOUX_EVIDENCE_SCHEMA");
            var request = request(body.request());
            if (!requestHash(request).equals(body.requestHash()))
                throw new IllegalArgumentException("DARBOUX_REQUEST_HASH_MISMATCH");
            var result = body.result();
            if (result.certificates().size() > Math.min(1_000_000, request.limits().maximumTerms()))
                throw new IllegalArgumentException("DARBOUX_CERTIFICATE_COUNT_LIMIT");
            var certificates = result.certificates().stream().map(c -> new DarbouxPolynomials.Certificate(request.field(),
                polynomial(c.polynomial(), request.field().dx().ring(), IterationLimits.MAX_RUNTIME_BITS),
                polynomial(c.cofactor(), request.field().dx().ring(), IterationLimits.MAX_RUNTIME_BITS))).toList();
            var run = new DarbouxRunEvidence(request, new DarbouxPolynomials.Result(result.status(), certificates,
                result.reason(), result.mathematicalWork(), result.cofactorSupportSize(), result.cofactorCandidates(),
                result.spectralRejections(), result.linearSolves()));
            if (run.complete() != body.searchComplete()
                    || !HASH.contentHash(canonical(body(run))).equals(envelope.contentHash()))
                throw new IllegalArgumentException("DARBOUX_RUN_HASH_MISMATCH");
            return run;
        } catch (IOException | RuntimeException invalid) {
            throw new IllegalArgumentException("INVALID_DARBOUX_EVIDENCE", invalid);
        }
    }

    private static Body body(DarbouxRunEvidence evidence) {
        var result = evidence.result();
        var certificates = evidence.certificates().stream()
            .map(c -> new CertificateDocument(terms(c.polynomial()), terms(c.cofactor()))).toList();
        return new Body(DarbouxRunEvidence.SCHEMA, requestHash(evidence.request()), requestDocument(evidence.request()),
            new ResultDocument(result.status(), result.reason(), result.work(), result.cofactorSupportSize(),
                result.cofactorCandidates(), result.spectralRejections(), result.linearSolves(), certificates),
            evidence.complete(), DarbouxRunEvidence.IDENTITY_SCOPE, DarbouxRunEvidence.VERIFICATION);
    }

    private static RequestDocument requestDocument(DarbouxRequest request) {
        var ring = request.field().dx().ring();
        return new RequestDocument(REQUEST_SCHEMA,
            new FieldDocument(new RingDocument("Q", ring.variables().stream().map(PolynomialVariable::id).toList(),
                ring.monomialOrder()), terms(request.field().dx()), terms(request.field().dy())),
            request.operation(), request.maximumDegree(), terms(request.prescribedCofactor()),
            request.coefficientGrid().stream().map(ExactRational::toString).toList(),
            request.singularities().stream().map(p -> new PointDocument(p.x().toString(), p.y().toString())).toList(),
            request.pruning(), request.limits());
    }

    private static DarbouxRequest request(RequestDocument document) {
        if (!REQUEST_SCHEMA.equals(document.schema()) || !"Q".equals(document.field().ring().coefficientDomain()))
            throw new IllegalArgumentException("INVALID_DARBOUX_REQUEST_SCHEMA_OR_RING");
        var ringData = document.field().ring();
        if (ringData.variables().size() != 2 || document.coefficientGrid().size() > 33 || document.singularities().size() > 32)
            throw new IllegalArgumentException("DARBOUX_INPUT_COLLECTION_LIMIT");
        var ring = new PolynomialRing<>(ExactRationalField.INSTANCE,
            ringData.variables().stream().map(PolynomialVariable::new).toList(), ringData.monomialOrder());
        var field = new DarbouxPolynomials.Field(polynomial(document.field().dx(), ring, DarbouxPolynomials.MAX_INPUT_BITS),
            polynomial(document.field().dy(), ring, DarbouxPolynomials.MAX_INPUT_BITS));
        return new DarbouxRequest(field, document.operation(), document.maximumDegree(),
            polynomial(document.prescribedCofactor(), ring, DarbouxPolynomials.MAX_COFACTOR_BITS),
            document.coefficientGrid().stream().map(q -> rational(q, DarbouxPolynomials.MAX_INPUT_BITS)).toList(),
            document.singularities().stream().map(p -> new DarbouxPolynomials.Point(
                rational(p.x(), DarbouxPolynomials.MAX_INPUT_BITS), rational(p.y(), DarbouxPolynomials.MAX_INPUT_BITS))).toList(),
            document.pruning(), document.limits());
    }

    private static List<TermDocument> terms(SparsePolynomial<ExactRational> polynomial) {
        return polynomial.terms().entrySet().stream().map(term -> new TermDocument(term.getKey().exponent(0),
            term.getKey().exponent(1), term.getValue().toString())).toList();
    }

    private static SparsePolynomial<ExactRational> polynomial(List<TermDocument> terms, PolynomialRing<ExactRational> ring,
            int maximumBits) {
        if (terms.size() > 45) throw new IllegalArgumentException("DARBOUX_POLYNOMIAL_TERM_LIMIT");
        Map<Monomial, ExactRational> coefficients = new TreeMap<>(ring.monomialComparator());
        for (var term : terms) {
            if (term.xPower() < 0 || term.yPower() < 0 || term.xPower() > DarbouxPolynomials.MAX_DEGREE
                    || term.yPower() > DarbouxPolynomials.MAX_DEGREE - term.xPower())
                throw new IllegalArgumentException("DARBOUX_POLYNOMIAL_DEGREE_LIMIT");
            var coefficient = rational(term.coefficient(), maximumBits);
            if (coefficient.isZero() || coefficients.put(Monomial.of(term.xPower(), term.yPower()), coefficient) != null)
                throw new IllegalArgumentException("DARBOUX_ZERO_OR_DUPLICATE_TERM");
        }
        return new SparsePolynomial<>(ring, coefficients);
    }

    private static ExactRational rational(String text, int maximumBits) {
        // Check before BigInteger construction and gcd; decimal/exponent input is intentionally unsupported.
        int maximumCharacters = 2 * (int) Math.ceil(maximumBits * 0.302) + 3;
        if (text == null || text.length() > maximumCharacters || !text.matches("-?(0|[1-9][0-9]*)(/[1-9][0-9]*)?"))
            throw new IllegalArgumentException("DARBOUX_REQUIRES_EXACT_RATIONAL_STRING");
        int slash = text.indexOf('/');
        var numerator = new BigInteger(slash < 0 ? text : text.substring(0, slash));
        var denominator = slash < 0 ? BigInteger.ONE : new BigInteger(text.substring(slash + 1));
        if (Math.max(numerator.abs().bitLength(), denominator.bitLength()) > maximumBits)
            throw new IllegalArgumentException("DARBOUX_RATIONAL_BIT_LIMIT");
        return new ExactRational(numerator, denominator);
    }

    private static String canonical(Object value) {
        try { return JSON.writeValueAsString(value); }
        catch (IOException invalid) { throw new IllegalArgumentException("INVALID_DARBOUX_TRANSPORT", invalid); }
    }
    private static void requireSize(String payload, int maximum) {
        if (payload == null || payload.length() > maximum) throw new IllegalArgumentException("DARBOUX_PAYLOAD_LIMIT");
    }

    private record RingDocument(String coefficientDomain, List<String> variables, PolynomialRing.MonomialOrder monomialOrder) { }
    private record TermDocument(int xPower, int yPower, String coefficient) { }
    private record PointDocument(String x, String y) { }
    private record FieldDocument(RingDocument ring, List<TermDocument> dx, List<TermDocument> dy) { }
    private record RequestDocument(String schema, FieldDocument field, DarbouxRequest.Operation operation, int maximumDegree,
        List<TermDocument> prescribedCofactor, List<String> coefficientGrid, List<PointDocument> singularities,
        DarbouxPolynomials.Pruning pruning, IterationLimits limits) { }
    private record CertificateDocument(List<TermDocument> polynomial, List<TermDocument> cofactor) { }
    private record ResultDocument(DarbouxPolynomials.Status status, String reason, long mathematicalWork,
        int cofactorSupportSize, long cofactorCandidates, long spectralRejections, long linearSolves,
        List<CertificateDocument> certificates) { }
    private record Body(String schema, String requestHash, RequestDocument request, ResultDocument result,
        boolean searchComplete, String identityScope, String verification) { }
    private record Envelope(Body body, String contentHash) { }
}
