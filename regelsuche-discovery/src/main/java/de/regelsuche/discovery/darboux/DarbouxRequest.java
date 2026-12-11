package de.regelsuche.discovery.darboux;

import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Objects;

/** An exact, finite mathematical request; coefficients are not inferred from measurements. */
public record DarbouxRequest(DarbouxPolynomials.Field field, Operation operation, int maximumDegree,
        SparsePolynomial<ExactRational> prescribedCofactor, List<ExactRational> coefficientGrid,
        List<DarbouxPolynomials.Point> singularities, DarbouxPolynomials.Pruning pruning, IterationLimits limits) {
    public static final long MAXIMUM_WORK = 50_000_000;
    public static final int MAXIMUM_TERMS = 1_000_000;
    public static final long MAXIMUM_TIMEOUT_MILLIS = 60_000;
    public enum Operation { PRESCRIBED_COFACTOR, FIRST_INTEGRALS, INVERSE_INTEGRATING_FACTORS, COFACTOR_GRID }

    public DarbouxRequest {
        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(pruning, "pruning");
        Objects.requireNonNull(limits, "limits");
        if (limits.maximumWork() > MAXIMUM_WORK || limits.maximumTerms() > MAXIMUM_TERMS
                || limits.timeoutMillis() > MAXIMUM_TIMEOUT_MILLIS)
            throw new IllegalArgumentException("DARBOUX_PORTABLE_LIMIT");
        coefficientGrid = List.copyOf(coefficientGrid);
        singularities = List.copyOf(singularities);
        // Reuse the kernel's degree, rational coefficient and ring admission checks.
        new DarbouxPolynomials.Prescription(field, prescribedCofactor, maximumDegree);
        for (var variable : field.dx().ring().variables()) {
            if (!variable.id().matches("[A-Za-z][A-Za-z0-9_]{0,63}"))
                throw new IllegalArgumentException("DARBOUX_VARIABLE_IDENTIFIER");
        }
        if (operation == Operation.COFACTOR_GRID) {
            new DarbouxPolynomials.Search(field, maximumDegree, coefficientGrid, singularities, pruning);
        } else if (!coefficientGrid.isEmpty() || !singularities.isEmpty() || pruning != DarbouxPolynomials.Pruning.NONE) {
            throw new IllegalArgumentException("DARBOUX_GRID_OPTIONS_REQUIRE_GRID_OPERATION");
        }
        if (operation != Operation.PRESCRIBED_COFACTOR && !prescribedCofactor.isZero())
            throw new IllegalArgumentException("DARBOUX_COFACTOR_REQUIRES_PRESCRIBED_OPERATION");
    }

    public static DarbouxRequest prescribed(DarbouxPolynomials.Prescription request, IterationLimits limits) {
        return new DarbouxRequest(request.field(), Operation.PRESCRIBED_COFACTOR, request.maximumDegree(),
            request.cofactor(), List.of(), List.of(), DarbouxPolynomials.Pruning.NONE, limits);
    }

    public static DarbouxRequest firstIntegrals(DarbouxPolynomials.Field field, int maximumDegree, IterationLimits limits) {
        return fixed(field, Operation.FIRST_INTEGRALS, maximumDegree, limits);
    }

    public static DarbouxRequest inverseIntegratingFactors(DarbouxPolynomials.Field field, int maximumDegree,
            IterationLimits limits) {
        return fixed(field, Operation.INVERSE_INTEGRATING_FACTORS, maximumDegree, limits);
    }

    public static DarbouxRequest search(DarbouxPolynomials.Search request, IterationLimits limits) {
        return new DarbouxRequest(request.field(), Operation.COFACTOR_GRID, request.maximumDegree(),
            SparsePolynomial.zero(request.field().dx().ring()), request.coefficientGrid(), request.singularities(),
            request.pruning(), limits);
    }

    public DarbouxRequest withLimits(IterationLimits replacement) {
        return new DarbouxRequest(field, operation, maximumDegree, prescribedCofactor, coefficientGrid, singularities,
            pruning, replacement);
    }

    private static DarbouxRequest fixed(DarbouxPolynomials.Field field, Operation operation, int degree,
            IterationLimits limits) {
        return new DarbouxRequest(field, operation, degree, SparsePolynomial.zero(field.dx().ring()),
            List.of(), List.of(), DarbouxPolynomials.Pruning.NONE, limits);
    }
}
