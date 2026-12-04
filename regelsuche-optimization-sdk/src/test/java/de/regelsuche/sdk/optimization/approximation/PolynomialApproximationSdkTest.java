package de.regelsuche.sdk.optimization.approximation;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.approximation.PolynomialApproximationSearch;
import de.regelsuche.math.algorithms.approximation.RationalHornerPlan;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialApproximationSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 100, 30_000);

    @Test void searchesChecksPreparesAndExecutesWithCallerBudgets() {
        var matrix = List.of(List.of(q(2), q(7)), List.of(q(0), q(2)));
        var source = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix),
            new PolynomialApproximationSearch.Polynomial(List.of(q(0), q(0), q(0), q(1))), q(0));
        var grammar = new PolynomialApproximationSearch.SearchSpace(1, List.of(q(-16), q(0), q(12)), false, false, 0);
        var result = PolynomialApproximationSdk.search(source, grammar, BUDGET, CancellationToken.NONE);
        assertTrue(result.improved());
        assertTrue(PolynomialApproximationSdk.verify(source, result.certificate().orElseThrow(), BUDGET, CancellationToken.NONE).valid());
        var plan = PolynomialApproximationSdk.prepare(source, result.certificate().orElseThrow(), BUDGET, CancellationToken.NONE).plan().orElseThrow();
        var applied = PolynomialApproximationSdk.apply(plan, matrix, List.of(q(3), q(-2)), BUDGET, CancellationToken.NONE);
        assertEquals(List.of(q(-144), q(-16)), applied.value().orElseThrow());
        assertEquals(RationalHornerPlan.Status.UNAVAILABLE,
            PolynomialApproximationSdk.apply(plan, matrix, List.of(q(3), q(-2)), BUDGET, () -> true).status());
        var tiny = new OptimizationBudget(20_000_000, 100_000, 1, 30_000);
        var partial = PolynomialApproximationSdk.search(source, grammar, tiny, CancellationToken.NONE);
        assertEquals("CANDIDATE_LIMIT", partial.reason());
        assertFalse(partial.improved());
        assertEquals(PolynomialApproximationSearch.Status.BEST_SO_FAR, partial.status());
    }

    private static ExactRational q(long value) { return ExactRational.integer(value); }
}
