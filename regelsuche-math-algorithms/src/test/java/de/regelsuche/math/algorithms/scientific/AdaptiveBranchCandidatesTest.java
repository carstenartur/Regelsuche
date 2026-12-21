package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class AdaptiveBranchCandidatesTest {
    private static EquationCandidateContext data(ToDoubleFunction<double[]> function) {
        var random = new Random(7102);
        var x = new double[128][2];
        for (var r : x) Arrays.setAll(r,j -> .3+random.nextDouble());
        var y = Arrays.stream(x).mapToDouble(function).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void recover(ToDoubleFunction<double[]> function) {
        var g = new AdaptiveBranchCandidates().generate(data(function));
        var counters = g.evidence().orElseThrow().counters();
        assertEquals(1L,counters.get("pairHit"));
        assertEquals(0L,counters.get("branches"));
        assertEquals(0L,counters.get("shifted"));
        for (var r : new double[][]{{.24,1.42},{1.6,.15},{.8,.9}}) {
            assertEquals(function.applyAsDouble(r),g.proposals().getFirst().applyAsDouble(r),1e-8);
        }
    }

    @Test void solvesTransformedQuotient() {
        recover(r -> (.7+Math.log(r[0])-.4*Math.sin(r[1]))/(1+.08*Math.log(r[0])+.6*Math.sin(r[1])));
    }

    @Test void solvesTransformedInteraction() {
        recover(r -> .8*Math.cos(r[0])*Math.log(r[1])+Math.log(r[1])+.4*Math.pow(Math.cos(r[0]),2));
    }

    @Test void transfersWorkFromPoorParentsAndConservesUnits() {
        var c = data(r -> Math.sin(134*r[0]+23*r[1]));
        var g = new AdaptiveBranchCandidates().generate(c);
        var e = g.evidence().orElseThrow();
        var v = e.counters();
        assertEquals(1L,v.get("deferred"));
        assertTrue(v.get("shifted")>0);
        assertEquals(e.consumedUnits(),v.get("pairs")+v.get("branches")+v.get("shifted"));
        assertTrue(e.consumedUnits()<=e.assignedUnits());
        assertTrue(g.proposals().isEmpty());
    }

    @Test void tinyBudgetsAndCancellationAreRespected() {
        var c = data(r -> Math.sin(r[0]*r[1]));
        var provider = new AdaptiveBranchCandidates();
        for (long limit : new long[]{0,1,123,10000}) {
            var g = provider.generate(c,limit);
            assertTrue(g.proposals().isEmpty());
            assertTrue(g.evidence().orElseThrow().consumedUnits()<=limit);
        }
        var g = provider.generate(c,50000,EquationSearchDeadline.afterMillis(0));
        assertEquals("CANCELLED",g.evidence().orElseThrow().status());
        assertEquals(0,g.evidence().orElseThrow().consumedUnits());
    }
}
