package de.regelsuche.sdk.optimization.positivity;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class FiniteSpectralGapSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(1_000_000, 10_000, 3, 10_000);

    @Test
    void exposesFiniteRankAndChecksCallerSources() {
        var zero = ExactRational.ZERO;
        var one = ExactRational.ONE;
        var matrix = List.of(List.of(zero, zero), List.of(zero, ExactRational.integer(3)));
        var source = new FiniteSpectralGap.Problem(matrix, one);
        var result = FiniteSpectralGapSdk.certify(source, BUDGET, CancellationToken.NONE);
        assertEquals(FiniteSpectralGap.Status.VERIFIED, result.status());
        var checked = FiniteSpectralGapSdk.verify(source, result.certificate().orElseThrow(), BUDGET, CancellationToken.NONE);
        assertTrue(checked.valid());
        assertEquals(1, checked.positiveEigenvalues().orElseThrow());
        assertEquals(1, checked.zeroEigenvalues().orElseThrow());
        var search = FiniteSpectralGapSdk.search(matrix, List.of(one, ExactRational.integer(2), ExactRational.integer(3)), BUDGET, CancellationToken.NONE);
        assertEquals(ExactRational.integer(3), search.certificate().orElseThrow().source().gap());
        var cancelled = FiniteSpectralGapSdk.certify(source, BUDGET, () -> true);
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE, cancelled.status());
    }

    @Test
    void candidateLimitCannotSilentlyDiscardTheRestOfTheRequestedSearch() {
        var matrix = List.of(List.of(ExactRational.integer(3)));
        var budget = new OptimizationBudget(1_000_000, 10_000, 1, 10_000);
        var result = FiniteSpectralGapSdk.search(matrix, List.of(ExactRational.ONE, ExactRational.integer(3)), budget, CancellationToken.NONE);
        assertEquals(FiniteSpectralGap.Status.UNAVAILABLE, result.status());
        assertEquals("CANDIDATE_LIMIT", result.reason());
        assertEquals(1, result.candidatesChecked());
        assertTrue(result.certificate().isEmpty());
    }
}
