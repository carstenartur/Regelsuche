package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.function.BooleanSupplier;

/** Exact planar invariant discovery; all mathematics and verification remain in the shared kernel. */
public final class DarbouxDiscovery {
    private DarbouxDiscovery() {}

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
