package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class ValidationGuidedSearchTest {
    private final ValidationGuidedSearch solver = new ValidationGuidedSearch();
    private final double[][] x = IntStream.range(0, 40)
            .mapToObj(i -> new double[] {i * .17, Math.cos(i * .49)}).toArray(double[][]::new);
    private double[] values(ScientificFormula f) {
        return java.util.Arrays.stream(x).mapToDouble(f).toArray();
    }

    @Test void constants() {
        for (double v : new double[]{Math.PI/2, -Math.E, Math.sqrt(7), Math.log(11), 2./3}) {
            var f = ValidationGuidedSearch.normalize(v);
            assertTrue(f.boundedOperationCount()>0);
            assertEquals(v,f.applyAsDouble(x[0]),1e-14);
        }
        assertEquals(0, ValidationGuidedSearch.normalize(3.14159).boundedOperationCount());
    }
    @Test void identities() {
        var a = input(0).multiply(literal(3));
        var b = input(1);
        for(var f : List.of(a.add(b).sin(),a.subtract(b).cos(),a.cos().multiply(b.sin()),
                a.sin().multiply(b.sin()),a.cos().multiply(b.cos()),a.sin().multiply(b.cos()))) {
            var expanded = ValidationGuidedSearch.rewrite(f.tree(),2,true);
            assertNotEquals(f.tree(),expanded.tree());
            assertArrayEquals(values(f),values(expanded),1e-13);
        }
    }
    @Test void bounds() {
        var a = input(0);
        for (int n : new int[]{0,16}) {
            var result = solver.refine(x,values(a.sin()),a,List.of(a),n,
                    n==0?EquationSearchDeadline.unlimited():EquationSearchDeadline.afterMillis(0));
            assertEquals(0,result.attempts());
            assertTrue(result.proposal().isEmpty());
        }
    }
    @Test void structuralFit() {
        var a = input(0);
        var b = input(1);
        var y = values(a.add(b).multiply(literal(3)).add(literal(2)));
        var result = solver.refine(x,y,a,List.of(a,b),16,EquationSearchDeadline.unlimited());
        assertTrue(result.attempts()<=16);
        assertTrue(result.transfers()>0 && result.refits()>0);
        assertArrayEquals(y,values(result.proposal().orElseThrow()),1e-10);
    }
    @Test void repeatedLevelsDoNotJustifyExtraOperations() {
        var f = input(0).multiply(literal(Math.log(3))).exp();
        var rows = IntStream.range(0, 60).mapToObj(i -> new double[]{i % 3}).toArray(double[][]::new);
        var targets = java.util.Arrays.stream(rows).mapToDouble(f).toArray();
        var result = solver.refine(rows, targets, f, List.of(), 16, EquationSearchDeadline.unlimited());
        assertTrue(result.proposal().isEmpty());
    }

    @Test void protectExact() {
        var a = input(0).sin();
        assertTrue(solver.refine(x,values(a),a,List.of(input(1)),16,
                EquationSearchDeadline.unlimited()).proposal().isEmpty());
    }
    @Test void residualNoise() {
        var a = input(0);
        var y = values(a);
        for(int i=0;i<y.length;i++) y[i]+=.01*Math.sin(i);
        var r = solver.refine(x,y,a,List.of(input(1)),16,EquationSearchDeadline.unlimited());
        assertTrue(r.noise()>0);
        assertTrue(r.proposal().isEmpty());
    }
}
