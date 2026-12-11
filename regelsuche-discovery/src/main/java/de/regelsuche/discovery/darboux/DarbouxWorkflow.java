package de.regelsuche.discovery.darboux;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Composition of the existing exact solver and verifier; no polynomial mathematics is duplicated here. */
public final class DarbouxWorkflow {
    private DarbouxWorkflow() { }

    /** Every emitted certificate has already passed DarbouxVerifier within the kernel's single allowance. */
    public static DarbouxRunEvidence discover(DarbouxRequest request, BooleanSupplier cancellation) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(cancellation, "cancellation");
        var result = switch (request.operation()) {
            case PRESCRIBED_COFACTOR -> DarbouxPolynomials.solve(new DarbouxPolynomials.Prescription(request.field(),
                request.prescribedCofactor(), request.maximumDegree()), request.limits(), cancellation);
            case FIRST_INTEGRALS -> DarbouxPolynomials.firstIntegrals(request.field(), request.maximumDegree(), request.limits(), cancellation);
            case INVERSE_INTEGRATING_FACTORS -> DarbouxPolynomials.inverseIntegratingFactors(request.field(), request.maximumDegree(),
                request.limits(), cancellation);
            case COFACTOR_GRID -> DarbouxPolynomials.search(new DarbouxPolynomials.Search(request.field(), request.maximumDegree(),
                request.coefficientGrid(), request.singularities(), request.pruning()), request.limits(), cancellation);
        };
        return new DarbouxRunEvidence(request, result);
    }

    /**
     * A separate, explicitly budgeted replay of imported identities. The allowance is shared across
     * all certificates, including retained output cells. This checks no search-completeness claim.
     */
    public static IdentityReplay verifyIdentities(DarbouxRunEvidence evidence, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(evidence, "evidence");
        var work = new CertificateWork(limits, cancellation);
        int verified = 0;
        long retained = 0;
        for (var certificate : evidence.certificates())
            retained += 1L + certificate.polynomial().termCount() + certificate.cofactor().termCount();
        try {
            work.cells(retained);
            for (var certificate : evidence.certificates()) {
                var check = DarbouxVerifier.verify(evidence.request().field(), certificate,
                    work.remainingLimits(retained), cancellation);
                work.chargeCompleted(check.work());
                if (!check.valid()) return new IdentityReplay(false, verified, check.inconclusive(), check.reason(), work.used());
                verified++;
                work.charge(0);
            }
            return new IdentityReplay(true, verified, false, "ALL_RETAINED_IDENTITIES_VALID", work.used());
        } catch (CertificateWork.Stop stop) {
            return new IdentityReplay(false, verified, true, stop.getMessage(), work.used());
        }
    }

    public record IdentityReplay(boolean allValid, int verifiedCertificates, boolean inconclusive, String reason, long work) {
        public boolean searchCompletenessVerified() { return false; }
    }
}
