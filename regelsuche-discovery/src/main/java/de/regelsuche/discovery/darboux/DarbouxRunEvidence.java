package de.regelsuche.discovery.darboux;

import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.List;
import java.util.Objects;

/**
 * Complete record of one bounded invocation, including empty and partial output.
 * Decoding this record establishes transport integrity, not mathematical validity or trusted authorship.
 */
public record DarbouxRunEvidence(DarbouxRequest request, DarbouxPolynomials.Result result) {
    public static final String SCHEMA = "regelsuche.darboux-run/v1";
    public static final String IDENTITY_SCOPE = "exact identity in the declared rational field; no measured-physics claim";
    public static final String VERIFICATION = "DarbouxVerifier: original-field polynomial residual, inside shared kernel budget";

    public DarbouxRunEvidence {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(result.status(), "status");
        validateAccounting(request, result);
        validateCompleteness(request, result);
        validateCertificates(request, result.certificates());
    }

    /** The kernel's bounded search status, distinct from validity of each retained identity. */
    public boolean complete() { return result.status() != DarbouxPolynomials.Status.INCONCLUSIVE; }
    public List<DarbouxPolynomials.Certificate> certificates() { return result.certificates(); }

    private static void validateAccounting(DarbouxRequest request, DarbouxPolynomials.Result result) {
        if (result.reason() == null || !result.reason().matches("[A-Z_]{1,128}")
                || result.work() < 0 || result.work() > request.limits().maximumWork()
                || result.cofactorSupportSize() < 0 || result.cofactorSupportSize() > 45
                || result.cofactorCandidates() < 0 || result.spectralRejections() < 0 || result.linearSolves() < 0
                || result.spectralRejections() > result.cofactorCandidates()
                || result.linearSolves() > result.cofactorCandidates() - result.spectralRejections())
            throw new IllegalArgumentException("INVALID_DARBOUX_RUN_ACCOUNTING");
    }

    private static void validateCompleteness(DarbouxRequest request, DarbouxPolynomials.Result result) {
        boolean grid = request.operation() == DarbouxRequest.Operation.COFACTOR_GRID;
        if (result.status() != DarbouxPolynomials.Status.INCONCLUSIVE
                && result.status() != (grid ? DarbouxPolynomials.Status.COMPLETE_FOR_GRID
                    : DarbouxPolynomials.Status.COMPLETE_FOR_PRESCRIPTION))
            throw new IllegalArgumentException("DARBOUX_COMPLETENESS_DOMAIN_MISMATCH");
    }

    private static void validateCertificates(DarbouxRequest request, List<DarbouxPolynomials.Certificate> certificates) {
        long retained = 0;
        for (var certificate : certificates) {
            validateCertificateDomain(request, certificate);
            validateCofactor(request, certificate);
            retained += 1L + certificate.polynomial().termCount() + certificate.cofactor().termCount();
        }
        if (retained > Math.min(1_000_000, request.limits().maximumTerms()))
            throw new IllegalArgumentException("DARBOUX_EVIDENCE_TERM_LIMIT");
    }

    private static void validateCertificateDomain(DarbouxRequest request, DarbouxPolynomials.Certificate certificate) {
        if (!request.field().equals(certificate.source())
                || !request.field().dx().ring().equals(certificate.polynomial().ring())
                || !request.field().dx().ring().equals(certificate.cofactor().ring())
                || certificate.polynomial().isZero()
                || certificate.polynomial().totalDegree() > request.maximumDegree()
                || certificate.cofactor().totalDegree() > DarbouxPolynomials.MAX_DEGREE
                || oversized(certificate.polynomial()) || oversized(certificate.cofactor()))
            throw new IllegalArgumentException("DARBOUX_CERTIFICATE_DOMAIN_MISMATCH");
    }

    private static void validateCofactor(DarbouxRequest request, DarbouxPolynomials.Certificate certificate) {
        boolean grid = request.operation() == DarbouxRequest.Operation.COFACTOR_GRID;
        if (request.operation() == DarbouxRequest.Operation.PRESCRIBED_COFACTOR
                && !request.prescribedCofactor().equals(certificate.cofactor())
                || request.operation() == DarbouxRequest.Operation.FIRST_INTEGRALS && !certificate.cofactor().isZero()
                || grid && !request.coefficientGrid().containsAll(certificate.cofactor().terms().values()))
            throw new IllegalArgumentException("DARBOUX_CERTIFICATE_COFACTOR_MISMATCH");
    }

    private static boolean oversized(de.regelsuche.polynomial.SparsePolynomial<de.regelsuche.scalar.ExactRational> polynomial) {
        return polynomial.terms().values().stream().anyMatch(value ->
            Math.max(value.numerator().abs().bitLength(), value.denominator().bitLength()) > IterationLimits.MAX_RUNTIME_BITS);
    }
}
