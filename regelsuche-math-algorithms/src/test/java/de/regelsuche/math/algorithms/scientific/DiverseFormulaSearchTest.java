package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class DiverseFormulaSearchTest {
    private final DiverseFormulaSearch solver = new DiverseFormulaSearch();
    private final double[][] x = IntStream.range(0, 40)
            .mapToObj(i -> new double[] {i * .17, Math.cos(i * .49)}).toArray(double[][]::new);
    private double[] values(ScientificFormula f) {
        return java.util.Arrays.stream(x).mapToDouble(f).toArray();
    }

    @Test void transferCombinesDistinctSeeds() {
        var a = input(0).sin();
        var b = input(1).cos();
        var y = values(a.add(b));
        var seeds = List.of(a, b);
        var shared = solver.search(x, y, values(a), 6, seeds, 64, true, EquationSearchDeadline.unlimited());
        var local = solver.search(x, y, values(a), 6, seeds, 64, false, EquationSearchDeadline.unlimited());
        assertEquals(64, shared.evaluated());
        assertTrue(shared.transfers() > 0);
        assertEquals(0, local.transfers());
        assertTrue(local.proposal().isEmpty());
        assertTrue(shared.structures() >= 2);
        assertTrue(shared.frontierSize() >= 2);
        assertArrayEquals(y, values(shared.proposal().orElseThrow()), 1e-14);
    }

    @Test void phaseSignsAndOrder() {
        for (int k = -4; k <= 4; k++) {
            if (k == 0) continue;
            var a = input(0);
            var b = literal(k * Math.PI / 2);
            for (var angle : List.of(b.add(a), a.subtract(b), b.subtract(a))) {
                for (var f : List.of(angle.sin(), angle.cos())) {
                    var y = values(f);
                    var proposal = solver.search(x, y, y, f.boundedOperationCount(), List.of(f), 4, true,
                            EquationSearchDeadline.unlimited()).proposal();
                    proposal.ifPresent(g -> assertArrayEquals(y, values(g), 1e-13));
                }
            }
        }
        var seed = literal(Math.PI / 2).add(input(0)).sin();
        assertEquals("cos(x0)", solver.search(x, values(seed), values(seed), 2, List.of(seed), 4, true,
                EquationSearchDeadline.unlimited()).proposal().orElseThrow().expression());
    }

    @Test void outlierCannotBeHiddenByRobustLoss() {
        var f = input(0).sin();
        var y = values(f);
        y[0] += .1;
        var r = solver.search(x, y, values(input(0)), 4, List.of(f), 10, true,
                EquationSearchDeadline.unlimited());
        assertTrue(r.proposal().isEmpty());
        assertTrue(r.residualScale() > 0);
    }

    @Test void denyInvalidBudgetAndRespectCancellation() {
        var f = input(0);
        var y = values(f);
        var d = EquationSearchDeadline.unlimited();
        assertThrows(IllegalArgumentException.class, () -> solver.search(x,y,y,2,List.of(f),-1,true,d));
        assertEquals(0, solver.search(x,y,y,2,List.of(f),0,true,d).evaluated());
        d.cancel();
        assertEquals(0, solver.search(x,y,y,2,List.of(f),12,true,d).evaluated());
    }

    @Test void zeroDivisorAndDuplicatesAreSafe() {
        var r = solver.search(x, values(input(1)), values(input(0)), 4,
                List.of(input(0), input(0), literal(0)), 48, true, EquationSearchDeadline.unlimited());
        assertTrue(r.proposal().isEmpty());
        assertTrue(r.transfers() > 0);
        assertEquals(48, r.evaluated());
    }
}
