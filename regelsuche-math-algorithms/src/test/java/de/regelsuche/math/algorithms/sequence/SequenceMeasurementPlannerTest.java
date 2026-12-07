package de.regelsuche.math.algorithms.sequence;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.sequence.SequenceMeasurementPlanner.*;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SequenceMeasurementPlannerTest {
    private final List<RationalRecurrences.Sample> sites =
            List.of(new RationalRecurrences.Sample(BigInteger.ZERO, 0, List.of()));
    private final Query first = new Query(0, 2, 3);
    private final Query cheaper = new Query(0, 3, 1);
    private final Reference one = new Reference((i, s, steps, bits) -> Optional.of(BigInteger.ONE), false);

    @Test void minimizesWorstPartitionThenCostAndChargesForEachForecast() {
        var other = new Reference((i, s, steps, bits) -> Optional.of(BigInteger.TWO), false);
        var candidates = new Candidates(List.of(), List.of(), List.of(one, other));
        var result = SequenceMeasurementPlanner.choose(sites, candidates, List.of(first, cheaper), new Limits(3, 6, 14, 100));
        assertEquals(cheaper, result.selected().orElseThrow().query());
        assertEquals(1, result.selected().orElseThrow().worstRemaining().orElseThrow());
        assertEquals(14, result.steps());
        var limited = SequenceMeasurementPlanner.choose(sites, candidates, List.of(first, cheaper), new Limits(3, 6, 13, 100));
        assertEquals(Status.LIMIT_REACHED, limited.status());
        assertEquals(List.of(result.evaluated().getFirst()), limited.evaluated());
        assertEquals(10, limited.steps());
    }

    @Test void pendingReferencePreservesPositionAndCostsNoForecastSteps() {
        var pending = new Reference((i, s, steps, bits) -> { throw new AssertionError(); }, true);
        var result = SequenceMeasurementPlanner.choose(sites, new Candidates(List.of(), List.of(), List.of(one, pending)),
                List.of(first), new Limits(3, 3, 3, 100));
        assertEquals(3L, result.steps());
        var row = result.evaluated().getFirst();
        assertEquals(QueryStatus.MISSING_PREDICTION, row.status());
        assertEquals(List.of(new Hypothesis(Origin.REFERENCE, 1)), row.missing());
        assertTrue(result.selected().isEmpty());
    }
}
