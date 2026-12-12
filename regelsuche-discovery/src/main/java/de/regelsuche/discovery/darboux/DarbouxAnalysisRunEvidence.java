package de.regelsuche.discovery.darboux;

import de.regelsuche.math.algorithms.dynamics.DarbouxIntegrals;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxSpectralSearch;
import java.util.Objects;

/** Whole-run transport claims; explicit identity replay is required to establish mathematical validity. */
public record DarbouxAnalysisRunEvidence(DarbouxAnalysisRequest request, DarbouxSpectralSearch.Result spectral,
        DarbouxIntegrals.Result integrals, String reason, long work) {
    public static final String SCHEMA = "regelsuche.darboux-analysis-run/v1";
    public DarbouxAnalysisRunEvidence {
        Objects.requireNonNull(request);
        validateRunAccounting(request, reason, work);
        validateOperation(request.operation(), spectral, integrals);
        long spectralWork = validateSpectral(request, spectral);
        long integralWork = validateIntegrals(request, integrals);
        if (spectralWork > work || integralWork > work - spectralWork)
            throw new IllegalArgumentException("DARBOUX_NESTED_WORK_EXCEEDS_TOTAL");
        if (retainedCells(spectral, integrals) > request.limits().maximumTerms())
            throw new IllegalArgumentException("DARBOUX_ANALYSIS_EVIDENCE_TERM_LIMIT");
    }

    private static void validateRunAccounting(DarbouxAnalysisRequest request, String reason, long work) {
        if (reason == null || !reason.matches("[A-Z_]{1,128}") || work < 0 || work > request.limits().maximumWork())
            throw new IllegalArgumentException("INVALID_DARBOUX_ANALYSIS_ACCOUNTING");
    }

    private static void validateOperation(DarbouxAnalysisRequest.Operation operation,
            DarbouxSpectralSearch.Result spectral, DarbouxIntegrals.Result integrals) {
        if (operation == DarbouxAnalysisRequest.Operation.FIRST_INTEGRALS && spectral != null
                || !operation.constructsIntegrals() && integrals != null)
            throw new IllegalArgumentException("DARBOUX_ANALYSIS_OPERATION_MISMATCH");
    }

    /** Validate the optional child and return its declared contribution to total work. */
    private static long validateSpectral(DarbouxAnalysisRequest request, DarbouxSpectralSearch.Result spectral) {
        if (spectral == null) return 0;
        validateSpectralRank(spectral);
        validateSpectralCounters(spectral, request.limits().maximumWork());
        for (var certificate : spectral.certificates()) if (!request.field().equals(certificate.source())
                || certificate.polynomial().totalDegree() > request.maximumDegree())
            throw new IllegalArgumentException("DARBOUX_SPECTRAL_SOURCE_MISMATCH");
        return spectral.work();
    }

    private static void validateSpectralRank(DarbouxSpectralSearch.Result spectral) {
        if (spectral.cofactorSupportSize() < 0 || spectral.cofactorSupportSize() > 45
                || spectral.interpolationRank() < 0 || spectral.interpolationRank() > spectral.cofactorSupportSize()
                || spectral.status() == DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS
                    && spectral.interpolationRank() != spectral.cofactorSupportSize())
            throw new IllegalArgumentException("INVALID_DARBOUX_SPECTRAL_ACCOUNTING");
    }

    private static void validateSpectralCounters(DarbouxSpectralSearch.Result spectral, long maximumWork) {
        if (spectral.work() < 0 || spectral.work() > maximumWork || spectral.spectralAssignments() < 0
                || spectral.spectralRejections() < 0 || spectral.linearSolves() < 0
                || spectral.spectralRejections() > spectral.spectralAssignments()
                || spectral.linearSolves() > spectral.spectralAssignments() - spectral.spectralRejections())
            throw new IllegalArgumentException("INVALID_DARBOUX_SPECTRAL_ACCOUNTING");
    }

    /** Validate the optional child and return its declared contribution to total work. */
    private static long validateIntegrals(DarbouxAnalysisRequest request, DarbouxIntegrals.Result integrals) {
        if (integrals == null) return 0;
        if (integrals.work() < 0 || integrals.work() > request.limits().maximumWork())
            throw new IllegalArgumentException("INVALID_DARBOUX_INTEGRAL_ACCOUNTING");
        for (var certificate : integrals.certificates()) if (!request.field().equals(certificate.source())
                || certificate.polynomialPart().totalDegree() > request.maximumDegree())
            throw new IllegalArgumentException("DARBOUX_INTEGRAL_SOURCE_MISMATCH");
        return integrals.work();
    }

    public boolean complete() {
        return "DECLARED_DARBOUX_ANALYSIS_COMPLETE".equals(reason)
            && (request.operation() == DarbouxAnalysisRequest.Operation.FIRST_INTEGRALS || spectral != null
                && spectral.status() == DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS)
            && (!request.operation().constructsIntegrals() || integrals != null
                && integrals.status() == DarbouxIntegrals.Status.COMPLETE_FOR_DECLARED_ANSATZ);
    }
    public int verifiedIdentityCount() {
        return (spectral == null ? 0 : spectral.certificates().size()) + (integrals == null ? 0 : integrals.certificates().size());
    }
    static long retainedCells(DarbouxSpectralSearch.Result spectral, DarbouxIntegrals.Result integrals) {
        long count = 0;
        if (spectral != null) for (var c : spectral.certificates()) count += 1L + c.polynomial().termCount() + c.cofactor().termCount();
        if (integrals != null) for (var c : integrals.certificates()) {
            count += 1L + c.polynomialPart().termCount();
            for (var factor : c.factors()) count += 1L + factor.factor().termCount();
        }
        return count;
    }
}
