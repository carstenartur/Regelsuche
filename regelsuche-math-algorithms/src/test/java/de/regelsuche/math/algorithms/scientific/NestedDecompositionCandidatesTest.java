package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class NestedDecompositionCandidatesTest {
    private static EquationCandidateContext data(ToDoubleFunction<double[]> law) {
        var random = new Random(27615);
        double[][] x = new double[128][3];
        for (var row : x) Arrays.setAll(row, j -> random.nextDouble() - .5);
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        return new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
    }

    private static void extrapolates(ToDoubleFunction<double[]> law) {
        extrapolates(new NestedDecompositionCandidates(), law);
    }

    private static void extrapolates(NestedDecompositionCandidates provider, ToDoubleFunction<double[]> law) {
        var c = data(law);
        var proposals = provider.propose(c);
        var test = new ArrayList<double[]>();
        for (int i = 0; i < 13; i++) test.add(new double[]{.6+.03*i, .4-.07*i, .15*i-.8});
        assertTrue(proposals.stream().anyMatch(f -> f.portableTree().isPresent() && test.stream()
                .allMatch(row -> Math.abs(f.applyAsDouble(row)-law.applyAsDouble(row)) < 1e-7)));
    }

    @Test void enumeratedChainsKeepIntermediateNonlinearResponses() {
        var provider = NestedDecompositionCandidates.chains(7);
        extrapolates(provider, r -> Math.sin(Math.tanh(Math.atan(Math.sin(.3*r[0]+.2*r[1]*r[2])))));
        var c = data(r -> Math.cos(3*r[1]));
        var generation = provider.generate(c, 1024);
        assertTrue(generation.evidence().orElseThrow().consumedUnits() <= 1024);
        assertEquals("GENERATION_LIMIT",generation.evidence().orElseThrow().status());
    }

    @Test void nestedResponseAndCrossTerm() {
        extrapolates(r -> Math.exp(Math.sin(.3*r[0]+.2*r[1]*r[2])));
    }

    @Test void independentBranches() {
        extrapolates(r -> Math.log(2+.7*Math.sin(r[0])*Math.cos(r[1])+.2*r[2]));
    }

    @Test void rationalBlockRebuildsTheRoot() {
        extrapolates(r -> Math.sqrt((2+.4*r[0]+.2*r[2])/(2+.3*r[1])));
    }

    @Test void allFitRowsAreCheckedAfterScreening() {
        var c = data(r -> Math.sin(.4*r[0]+.2*r[1]));
        double[] y = c.targets();
        y[127] += 5;
        var corrupted = new EquationCandidateContext(c.measurements(), y, List.of(), c.budget());
        var provider = new NestedDecompositionCandidates();
        assertFalse(provider.propose(c).isEmpty());
        assertTrue(provider.propose(corrupted).isEmpty());
    }

    @Test void depthZeroAndSingularColumns() {
        var provider = new NestedDecompositionCandidates(new NestedDecompositionCandidates.Limits(0,1,1,false,false,false));
        double[][] x = data(r -> 0).measurements();
        for (var row : x) row[2] = row[0];
        var y = Arrays.stream(x).mapToDouble(r -> 2+r[0]*r[1]).toArray();
        var c = new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
        assertFalse(provider.propose(c).isEmpty());
        assertTrue(provider.propose(data(r -> Math.exp(Math.sin(.3*r[0]+.2*r[1]*r[2])))).isEmpty());
    }

    @Test void stateAndWorkLimitsAreSharedByBothBeams() {
        var c = data(r -> Math.cos(5*r[0]*r[2]));
        var provider = new NestedDecompositionCandidates(new NestedDecompositionCandidates.Limits(30,8,12,true,true,true));
        var limited = provider.generate(c, 500000).evidence().orElseThrow();
        assertTrue(limited.counters().get("visited") <= 12);
        assertEquals("STATE_LIMIT",limited.status());
        var tiny = provider.generate(c,32).evidence().orElseThrow();
        assertTrue(tiny.consumedUnits() <= 32);
        assertEquals("GENERATION_LIMIT",tiny.status());
        var deadline = EquationSearchDeadline.unlimited();
        deadline.cancel();
        assertEquals("CANCELLED",provider.generate(c,500000,deadline).evidence().orElseThrow().status());
        assertThrows(IllegalArgumentException.class,
                () -> new NestedDecompositionCandidates.Limits(31,1,1,false,false,false));
    }
}
