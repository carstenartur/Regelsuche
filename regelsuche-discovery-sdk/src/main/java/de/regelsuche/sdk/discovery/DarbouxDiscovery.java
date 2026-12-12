package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.darboux.DarbouxDiscoveryDomain;
import de.regelsuche.discovery.darboux.DarbouxAnalysisDomain;
import de.regelsuche.discovery.darboux.DarbouxAnalysisJson;
import de.regelsuche.discovery.darboux.DarbouxAnalysisRequest;
import de.regelsuche.discovery.darboux.DarbouxAnalysisRunEvidence;
import de.regelsuche.discovery.darboux.DarbouxAnalysisWorkflow;
import de.regelsuche.discovery.darboux.DarbouxJson;
import de.regelsuche.discovery.darboux.DarbouxRequest;
import de.regelsuche.discovery.darboux.DarbouxRunEvidence;
import de.regelsuche.discovery.darboux.DarbouxWorkflow;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.function.BooleanSupplier;

/** Exact planar invariant discovery; all mathematics and verification remain in the shared kernel. */
public final class DarbouxDiscovery {
    private DarbouxDiscovery() {}

    public static DarbouxAnalysisRunEvidence analyze(DarbouxAnalysisRequest request, BooleanSupplier cancellation) {
        return DarbouxAnalysisWorkflow.run(request, cancellation);
    }

    public static DarbouxAnalysisWorkflow.IdentityReplay verifyIdentities(DarbouxAnalysisRunEvidence evidence,
            IterationLimits limits, BooleanSupplier cancellation) {
        return DarbouxAnalysisWorkflow.verifyIdentities(evidence, limits, cancellation);
    }

    public static TypedDiscoveryDomain<DarbouxAnalysisRequest, DarbouxAnalysisDomain.State,
            DarbouxAnalysisDomain.Candidate, DarbouxAnalysisRunEvidence> analysisDomain(BooleanSupplier cancellation) {
        return TypedDiscoveryDomain.of(new DarbouxAnalysisDomain(cancellation), DarbouxDomainProvider.analysisInputCodec());
    }

    public static DarbouxAnalysisRunEvidence analysisEvidence(DiscoveryRun<?, ?> run) {
        String encoded = run.evidence().domainEvidence().properties().get("darbouxAnalysisRun");
        if (encoded == null) throw new IllegalArgumentException("DARBOUX_ANALYSIS_EVIDENCE_REQUIRED");
        return DarbouxAnalysisJson.decodeEvidence(encoded);
    }

    /** Typed opt-in binding to the ordinary domain runner. Mathematical limits are part of the request. */
    public static TypedDiscoveryDomain<DarbouxRequest, DarbouxDiscoveryDomain.State,
            DarbouxDiscoveryDomain.Candidate, DarbouxRunEvidence> domain() {
        return domain(() -> false);
    }

    public static TypedDiscoveryDomain<DarbouxRequest, DarbouxDiscoveryDomain.State,
            DarbouxDiscoveryDomain.Candidate, DarbouxRunEvidence> domain(BooleanSupplier cancellation) {
        return TypedDiscoveryDomain.of(new DarbouxDiscoveryDomain(cancellation), DarbouxDomainProvider.inputCodec());
    }

    /** Runs one exact mathematical request, retaining all independently verified partial certificates. */
    public static DarbouxRunEvidence discover(DarbouxRequest request, BooleanSupplier cancellation) {
        return DarbouxWorkflow.discover(request, cancellation);
    }

    /** Imports the whole-run payload even when the ordinary runner has no selected certificate. */
    public static DarbouxRunEvidence evidence(DiscoveryRun<?, ?> run) {
        String encoded = run.evidence().domainEvidence().properties().get("darbouxRun");
        if (encoded == null) throw new IllegalArgumentException("DARBOUX_RUN_EVIDENCE_REQUIRED");
        return DarbouxJson.decodeEvidence(encoded);
    }

    /** Explicit independent replay shares one allowance across all retained identities; it does not prove completeness. */
    public static DarbouxWorkflow.IdentityReplay verifyIdentities(DarbouxRunEvidence evidence, IterationLimits limits,
            BooleanSupplier cancellation) {
        return DarbouxWorkflow.verifyIdentities(evidence, limits, cancellation);
    }

    public static DarbouxPolynomials.Result search(DarbouxPolynomials.Search request, IterationLimits limits,
                                                    BooleanSupplier cancellation) {
        return DarbouxPolynomials.search(request, limits, cancellation);
    }

    public static DarbouxPolynomials.Result solve(DarbouxPolynomials.Prescription request, IterationLimits limits,
                                                   BooleanSupplier cancellation) {
        return DarbouxPolynomials.solve(request, limits, cancellation);
    }

    public static DarbouxPolynomials.Result firstIntegrals(DarbouxPolynomials.Field field, int maximumDegree,
                                                           IterationLimits limits, BooleanSupplier cancellation) {
        return DarbouxPolynomials.firstIntegrals(field, maximumDegree, limits, cancellation);
    }

    public static DarbouxPolynomials.Result inverseIntegratingFactors(DarbouxPolynomials.Field field,
            int maximumDegree, IterationLimits limits, BooleanSupplier cancellation) {
        return DarbouxPolynomials.inverseIntegratingFactors(field, maximumDegree, limits, cancellation);
    }

    public static DarbouxVerifier.Verification verify(DarbouxPolynomials.Field field,
            DarbouxPolynomials.Certificate certificate, IterationLimits limits, BooleanSupplier cancellation) {
        return DarbouxVerifier.verify(field, certificate, limits, cancellation);
    }
}
