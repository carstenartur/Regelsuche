package de.regelsuche.discovery.darboux;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.dynamics.DarbouxIntegralVerifier;
import de.regelsuche.math.algorithms.dynamics.DarbouxIntegrals;
import de.regelsuche.math.algorithms.dynamics.DarbouxSpectralSearch;
import de.regelsuche.math.algorithms.dynamics.DarbouxVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Composes exact kernels under one total allowance; transport and platform layers contain no polynomial solver. */
public final class DarbouxAnalysisWorkflow {
    private DarbouxAnalysisWorkflow() { }
    public static DarbouxAnalysisRunEvidence run(DarbouxAnalysisRequest request, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        var work = new CertificateWork(request.limits(), cancellation);
        DarbouxSpectralSearch.Result spectral = null;
        DarbouxIntegrals.Result integrals = null;
        String reason = "DECLARED_DARBOUX_ANALYSIS_COMPLETE";
        try {
            if (request.operation() != DarbouxAnalysisRequest.Operation.FIRST_INTEGRALS) {
                spectral = request.operation().automatic()
                    ? DarbouxSpectralSearch.searchAutomatically(request.field(), request.maximumDegree(), work.remainingLimits(), cancellation)
                    : DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(request.field(), request.maximumDegree(),
                        request.singularities()), work.remainingLimits(), cancellation);
                work.chargeCompleted(spectral.work());
                if (spectral.status() == DarbouxSpectralSearch.Status.INCONCLUSIVE) reason = spectral.reason();
            }
            if (request.operation().constructsIntegrals()) {
                var factors = spectral == null ? request.factors() : spectral.certificates();
                if (factors.size() > DarbouxIntegrals.MAX_FACTORS) throw new CertificateWork.Stop("INTEGRAL_FACTOR_LIMIT");
                integrals = DarbouxIntegrals.synthesize(new DarbouxIntegrals.Request(request.field(), request.maximumDegree(), factors),
                    work.remainingLimits(DarbouxAnalysisRunEvidence.retainedCells(spectral, null)), cancellation);
                work.chargeCompleted(integrals.work());
                if (integrals.status() == DarbouxIntegrals.Status.INCONCLUSIVE) reason = integrals.reason();
            }
        } catch (CertificateWork.Stop stop) { reason = stop.getMessage(); }
        return new DarbouxAnalysisRunEvidence(request, spectral, integrals, reason, work.used());
    }

    /** Replays all identities under one allowance; does not establish a producer's completeness or attribution. */
    public static IdentityReplay verifyIdentities(DarbouxAnalysisRunEvidence evidence, IterationLimits limits,
            BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        int verified = 0;
        long retained = DarbouxAnalysisRunEvidence.retainedCells(evidence.spectral(), evidence.integrals());
        try {
            work.cells(retained);
            if (evidence.spectral() != null) for (var certificate : evidence.spectral().certificates()) {
                var check = DarbouxVerifier.verify(evidence.request().field(), certificate, work.remainingLimits(retained), cancellation);
                work.chargeCompleted(check.work());
                if (!check.valid()) return new IdentityReplay(false, verified, check.inconclusive(), check.reason(), work.used());
                verified++;
            }
            if (evidence.integrals() != null) for (var certificate : evidence.integrals().certificates()) {
                var check = DarbouxIntegralVerifier.verify(evidence.request().field(), certificate, work.remainingLimits(retained), cancellation);
                work.chargeCompleted(check.work());
                if (!check.valid()) return new IdentityReplay(false, verified, check.inconclusive(), check.reason(), work.used());
                verified++;
            }
            return new IdentityReplay(true, verified, false, "ALL_RETAINED_IDENTITIES_VALID", work.used());
        } catch (CertificateWork.Stop stop) { return new IdentityReplay(false, verified, true, stop.getMessage(), work.used()); }
    }
    public record IdentityReplay(boolean allValid, int verifiedIdentities, boolean inconclusive, String reason, long work) {
        public boolean searchCompletenessVerified() { return false; }
    }
}
