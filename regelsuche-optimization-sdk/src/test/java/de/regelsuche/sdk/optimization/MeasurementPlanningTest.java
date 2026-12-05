package de.regelsuche.sdk.optimization;

import de.regelsuche.sdk.optimization.MeasurementPlanning.CalculationStatus;
import de.regelsuche.sdk.optimization.MeasurementPlanning.CoverStatus;
import de.regelsuche.sdk.optimization.MeasurementPlanning.Light;
import de.regelsuche.sdk.optimization.MeasurementPlanning.Ratio;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MeasurementPlanningTest {
    private static final OptimizationBudget LIGHT_BUDGET = new OptimizationBudget(3_000_000, 10_000, 100, 30_000);

    private static BitSet bits(long mask) { return BitSet.valueOf(new long[]{mask}); }

    @Test void reportsCoverBudgetAndUnreachableTargetsSeparately() {
        var sets = List.of(bits(15), bits(19), bits(44));
        var limited = MeasurementPlanning.minimumCover(bits(63), sets, 1);
        assertEquals(CoverStatus.SEARCH_LIMIT, limited.status());
        assertEquals(1, limited.nodes());
        assertEquals(List.of(0, 1, 2), limited.selected());
        assertEquals(limited.greedy(), limited.selected());
        var exact = MeasurementPlanning.minimumCover(bits(63), sets, 100);
        assertEquals(CoverStatus.MINIMUM, exact.status());
        assertEquals(List.of(1, 2), exact.selected());
        assertEquals(CoverStatus.UNCOVERED, MeasurementPlanning.minimumCover(bits(64), sets, 100).status());
        sets.get(1).clear();
        assertEquals(List.of(1, 2), exact.selected());
        assertThrows(UnsupportedOperationException.class, () -> exact.greedy().clear());
    }

    @Test void keepsWideDistancesExactAndTiesStableAcrossLayouts() {
        int[][] rows = {{Integer.MIN_VALUE, 0}, {Integer.MAX_VALUE, 1}};
        var result = MeasurementPlanning.selectColumns(rows, 1, 5);
        assertEquals(List.of(0), result.selected());
        assertEquals(3, result.candidates());
        assertEquals(5, result.work());
        assertEquals(new MeasurementPlanning.ColumnScore(4_294_967_295L, 0, 0, 1), result.score());
        assertEquals(result.score(), MeasurementPlanning.scoreColumns(rows, new int[]{0}));
        assertTrue(result.improves(null));
        assertFalse(result.improves(MeasurementPlanning.selectColumns(rows, 1, 5)));
        assertThrows(IllegalArgumentException.class, () -> MeasurementPlanning.selectColumns(rows, 1, 4));
    }

    @Test void contrastUsesExactNormalizedRatios() {
        int[][] doubledEdge = {{2, -2}, {-2, 2}};
        Ratio contrast = MeasurementPlanning.maximumContrast(doubledEdge, new int[]{1, 0});
        var negativeSigns = new Ratio(BigInteger.valueOf(-2), BigInteger.valueOf(-4));
        assertEquals(negativeSigns, contrast);
        assertEquals(negativeSigns.hashCode(), contrast.hashCode());
        assertEquals("1/2", contrast.toString());
        assertEquals(BigInteger.ONE, contrast.numerator());
        assertEquals(BigInteger.TWO, contrast.denominator());
        assertTrue(contrast.compareTo(MeasurementPlanning.maximumContrast(doubledEdge, new int[]{0})) > 0);
    }

    private static Ratio integer(int value) { return Ratio.decimal(BigDecimal.valueOf(value)); }

    // Six distinct points on the moment curve. Every four augmented direction vectors are independent.
    private static List<Light> lights() {
        return IntStream.rangeClosed(1, 6)
                .mapToObj(i -> Light.decimal("L" + i, BigDecimal.valueOf(i), BigDecimal.valueOf(i * i),
                        BigDecimal.valueOf(i * i * i)))
                .toList();
    }

    @Test void distinguishesProvenInfeasibilityFromCancelledReconstruction() {
        var plan = MeasurementPlanning.selectLights(lights()).best().orElseThrow();
        assertEquals(List.of("L1", "L2", "L3", "L4", "L5", "L6"), plan.lightIds());
        var readings = new ArrayList<>(IntStream.rangeClosed(1, 6)
                .mapToObj(i -> integer(2 + i * i)).toList());
        readings.set(0, integer(1000));
        var complete = MeasurementPlanning.reconstructPhotometry(plan.lights(), readings, integer(0),
                LIGHT_BUDGET, CancellationToken.NONE);
        assertEquals(CalculationStatus.COMPLETE, complete.status());
        var bounds = complete.value().orElseThrow();
        assertEquals(List.of(integer(2), integer(0), integer(1), integer(0)), bounds.lower());
        assertEquals(bounds.lower(), bounds.upper());
        readings.set(1, integer(-1000));
        var impossible = MeasurementPlanning.reconstructPhotometry(plan.lights(), readings, integer(0),
                LIGHT_BUDGET, CancellationToken.NONE);
        assertEquals(CalculationStatus.COMPLETE, impossible.status());
        assertTrue(impossible.value().isEmpty());
        var cancelled = MeasurementPlanning.reconstructPhotometry(plan.lights(), readings, integer(0),
                LIGHT_BUDGET, () -> true);
        assertEquals(CalculationStatus.CANCELLED, cancelled.status());
        assertTrue(cancelled.value().isEmpty());
    }

    @Test void exposesBoundedSearchAndCoversOversizedCataloguesWithoutCopyingThem() {
        var result = MeasurementPlanning.selectLights(lights(), LIGHT_BUDGET, CancellationToken.NONE);
        assertEquals(CalculationStatus.COMPLETE, result.status());
        assertTrue(result.work() > 0);
        var search = result.value().orElseThrow();
        assertEquals(1, search.subsets());
        assertEquals(1, search.robust());
        assertTrue(search.best().orElseThrow().worstInverseInfinityNorm().compareTo(integer(0)) > 0);
        var oversized = java.util.Collections.nCopies(Integer.MAX_VALUE, lights().getFirst());
        var stopped = MeasurementPlanning.selectLights(oversized, LIGHT_BUDGET, CancellationToken.NONE);
        assertEquals(CalculationStatus.LIGHT_CATALOGUE_LIMIT, stopped.status());
        assertTrue(stopped.value().isEmpty());
    }
}
