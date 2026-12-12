package de.regelsuche.discovery.darboux;

import de.regelsuche.math.algorithms.dynamics.DarbouxIntegrals;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.dynamics.DarbouxSpectralSearch;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.List;
import java.util.Objects;

/** Exact declared fields and factors; measured trajectories are not implicitly rationalized. */
public record DarbouxAnalysisRequest(DarbouxPolynomials.Field field, Operation operation, int maximumDegree,
        List<DarbouxPolynomials.Certificate> factors, List<DarbouxPolynomials.Point> singularities, IterationLimits limits) {
    public enum Operation {
        FIRST_INTEGRALS, SPECTRAL_COFACTORS, SPECTRAL_FIRST_INTEGRALS,
        AUTOMATIC_SPECTRAL_COFACTORS, AUTOMATIC_SPECTRAL_FIRST_INTEGRALS;
        public boolean automatic() { return this == AUTOMATIC_SPECTRAL_COFACTORS || this == AUTOMATIC_SPECTRAL_FIRST_INTEGRALS; }
        public boolean constructsIntegrals() { return this != SPECTRAL_COFACTORS && this != AUTOMATIC_SPECTRAL_COFACTORS; }
    }
    public DarbouxAnalysisRequest {
        Objects.requireNonNull(field); Objects.requireNonNull(operation); Objects.requireNonNull(limits);
        factors = List.copyOf(factors); singularities = List.copyOf(singularities);
        if (limits.maximumWork() > DarbouxRequest.MAXIMUM_WORK || limits.maximumTerms() > DarbouxRequest.MAXIMUM_TERMS
                || limits.timeoutMillis() > DarbouxRequest.MAXIMUM_TIMEOUT_MILLIS)
            throw new IllegalArgumentException("DARBOUX_PORTABLE_LIMIT");
        for (var variable : field.dx().ring().variables()) if (!variable.id().matches("[A-Za-z][A-Za-z0-9_]{0,63}"))
            throw new IllegalArgumentException("DARBOUX_VARIABLE_IDENTIFIER");
        if (operation == Operation.FIRST_INTEGRALS) {
            new DarbouxIntegrals.Request(field, maximumDegree, factors);
            if (!singularities.isEmpty()) throw new IllegalArgumentException("INTEGRALS_REQUIRE_NO_SPECTRAL_POINTS");
        } else {
            new DarbouxSpectralSearch.Request(field, maximumDegree, singularities);
            if (!factors.isEmpty()) throw new IllegalArgumentException("SPECTRAL_FACTORS_ARE_DISCOVERED");
            if (operation.automatic() && !singularities.isEmpty()) throw new IllegalArgumentException("AUTOMATIC_SINGULARITIES_REQUIRE_EMPTY_LIST");
        }
    }
    public static DarbouxAnalysisRequest integrals(DarbouxIntegrals.Request request, IterationLimits limits) {
        return new DarbouxAnalysisRequest(request.field(), Operation.FIRST_INTEGRALS, request.maximumPolynomialDegree(),
            request.factors(), List.of(), limits);
    }
    public static DarbouxAnalysisRequest spectral(DarbouxSpectralSearch.Request request, boolean constructIntegrals,
            IterationLimits limits) {
        return new DarbouxAnalysisRequest(request.field(), constructIntegrals ? Operation.SPECTRAL_FIRST_INTEGRALS
            : Operation.SPECTRAL_COFACTORS, request.maximumDegree(), List.of(), request.singularities(), limits);
    }
    public static DarbouxAnalysisRequest automatic(DarbouxPolynomials.Field field, int maximumDegree,
            boolean constructIntegrals, IterationLimits limits) {
        return new DarbouxAnalysisRequest(field, constructIntegrals ? Operation.AUTOMATIC_SPECTRAL_FIRST_INTEGRALS
            : Operation.AUTOMATIC_SPECTRAL_COFACTORS, maximumDegree, List.of(), List.of(), limits);
    }
}
