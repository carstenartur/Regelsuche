package de.regelsuche.math.algorithms.design;

import static de.regelsuche.math.algorithms.design.MeasurementDesign.Goal.CHEAPEST_ROBUST;
import static de.regelsuche.math.algorithms.design.MeasurementDesign.Goal.LARGEST_MARGIN;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MeasurementDesignTest {
    static final IterationLimits LIMITS = new IterationLimits(100_000_000, 900_000, 60_000);
    static final ExactRational ZERO = ExactRational.ZERO;
    static final ExactRational ONE = ExactRational.ONE;

    static MeasurementDesign.Report search(MeasurementDesign.Source source, MeasurementDesign.Goal goal,
            int cost, ExactRational error) {
        var request = new MeasurementDesign.Request(goal, cost, error);
        var run = MeasurementDesign.search(source, request, 1_000_000, LIMITS, () -> false);
        assertNotEquals(MeasurementDesign.Status.UNAVAILABLE, run.status(), run.reason());
        var check = MeasurementDesignVerifier.verify(source, request, run, LIMITS, () -> false);
        assertTrue(check.valid(), check.reason());
        return run;
    }

    @Test void weightedCostsPhysicalRowsAndClosedErrorIntervals() {
        var probes = List.of(new MeasurementDesign.Probe("expensive", 5),
            new MeasurementDesign.Probe("left", 1), new MeasurementDesign.Probe("right", 1));
        var source = new MeasurementDesign.Table(probes, List.of(
            row("a", "ok", "x", 1, 0, 0), row("b", "ok", "x", 1, 2, 2),
            row("c", "fault", "x", 7, 0, 2), row("d", "other", "y", 1, 0, 0)));
        var plan = search(source, CHEAPEST_ROBUST, 7, ZERO).plan().orElseThrow();
        assertEquals(List.of(1, 2), plan.probes());
        assertEquals(2, plan.cost());
        assertEquals(5, search(source, CHEAPEST_ROBUST, 7, ONE).plan().orElseThrow().cost());
        var bestGap = search(source, LARGEST_MARGIN, 7, ZERO).plan().orElseThrow();
        assertEquals(5, bestGap.cost());
        assertEquals(Optional.of(ExactRational.integer(6)), bestGap.gap());
        assertEquals(Set.of("ok", "fault"), MeasurementDesign.compatibleClasses(source, "x", plan.probes(),
            List.of(ZERO, ONE), ONE));
        assertEquals(Set.of("fault"), MeasurementDesign.compatibleClasses(source, "x", plan.probes(),
            List.of(ZERO, ExactRational.integer(2)), ZERO));
    }

    @Test void unitCostCoverRetainsExactMarginTieBreakAndBudgetWitness() {
        var probes = List.of(new MeasurementDesign.Probe("first", 1), new MeasurementDesign.Probe("second", 1));
        var two = new MeasurementDesign.Table(probes, List.of(row("a","a","",0,0), row("b","b","",1,5)));
        var strongest = search(two, CHEAPEST_ROBUST, 1, ZERO);
        assertEquals(List.of(1), strongest.plan().orElseThrow().probes());
        assertEquals(Optional.of(ExactRational.integer(5)), strongest.plan().orElseThrow().gap());
        assertEquals(3, strongest.candidates());

        var grid = new MeasurementDesign.Table(probes, List.of(
            row("a","a","",0,0), row("b","b","",0,1), row("c","c","",1,0), row("d","d","",1,1)));
        var tight = search(grid, CHEAPEST_ROBUST, 1, ZERO);
        assertEquals(MeasurementDesign.Status.NO_ROBUST_PLAN, tight.status());
        assertTrue(tight.fullCatalogueAlias().isEmpty());
        assertEquals(2, search(grid, CHEAPEST_ROBUST, 2, ZERO).plan().orElseThrow().cost());
    }

    @Test void rejectedForgedOptimaAndIncompleteRuns() {
        var source = new MeasurementDesign.Table(List.of(new MeasurementDesign.Probe("only", 2)),
            List.of(row("a", "a", "", 1), row("b", "b", "", 9)));
        var request = new MeasurementDesign.Request(CHEAPEST_ROBUST, 2, ZERO);
        var good = search(source, CHEAPEST_ROBUST, 2, ZERO);
        var partial = MeasurementDesign.search(source, request, 1, LIMITS, () -> false);
        assertEquals("CANDIDATE_LIMIT", partial.reason());
        assertTrue(partial.plan().isEmpty());
        assertFalse(MeasurementDesignVerifier.verify(source, request, partial, LIMITS, () -> false).valid());
        var cheap = search(source, CHEAPEST_ROBUST, 0, ZERO);
        var forged = new MeasurementDesign.Report(cheap.status(), cheap.plan(), cheap.fullCatalogueAlias(), good.candidates(), 0, "");
        assertFalse(MeasurementDesignVerifier.verify(source, request, forged, LIMITS, () -> false).valid());
        var forgedCount = new MeasurementDesign.Report(cheap.status(), cheap.plan(), cheap.fullCatalogueAlias(), -1, 0, "");
        assertFalse(MeasurementDesignVerifier.verify(source, request, forgedCount, LIMITS, () -> false).valid());
        var different = new MeasurementDesign.Table(source.probes(), List.of(row("a", "a", "", 1), row("b", "b", "", 8)));
        assertFalse(MeasurementDesignVerifier.verify(different, request, good, LIMITS, () -> false).valid());
        assertEquals("CANCELLED", MeasurementDesign.search(source, request, 10, LIMITS, () -> true).reason());
        assertEquals("TERM_LIMIT", MeasurementDesign.search(source, request, 10,
            new IterationLimits(1000, 1, 5000), () -> false).reason());
        assertEquals("WORK_LIMIT", MeasurementDesign.search(source, request, 10,
            LIMITS.withMaximumWork(1), () -> false).reason());
    }

    @Test void emptyAndUnaffordableProbesAndIntegerPriceBoundary() {
        var prices = List.of(new MeasurementDesign.Probe("a", Integer.MAX_VALUE), new MeasurementDesign.Probe("b", 1));
        var table = new MeasurementDesign.Table(prices, List.of(row("a", "a", "x", 0, 0), row("b", "b", "y", 0, 0)));
        var best = search(table, CHEAPEST_ROBUST, Integer.MAX_VALUE, ONE);
        assertEquals(3, best.candidates());
        assertTrue(best.plan().orElseThrow().gap().isEmpty());
        assertEquals(0, best.plan().orElseThrow().cost());
        var empty = new MeasurementDesign.Table(List.of(), List.of(row("a", "a", ""), row("b", "b", "")));
        assertEquals(MeasurementDesign.Status.NO_ROBUST_PLAN, search(empty, CHEAPEST_ROBUST, 0, ZERO).status());
    }

    private static MeasurementDesign.State row(String name, String target, String baseline, int... values) {
        var readings = new ArrayList<ExactRational>();
        for (int v : values) readings.add(ExactRational.integer(v));
        return new MeasurementDesign.State(name, target, baseline, readings);
    }

    static CertificateWork work() { return new CertificateWork(LIMITS, () -> false); }
}
