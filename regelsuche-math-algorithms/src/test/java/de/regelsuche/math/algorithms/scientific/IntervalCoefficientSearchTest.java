package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.RecoveryComparison.RecoveryIntervalAudit;
import java.util.List;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

class IntervalCoefficientSearchTest {
    private final IntervalCoefficientSearch search=new IntervalCoefficientSearch();
    private final double[][] x=IntStream.range(0,60)
            .mapToObj(i->new double[]{.03*i,.5+Math.cos(i*.73)}).toArray(double[][]::new);
    private static EquationSearchDeadline open(){return EquationSearchDeadline.unlimited();}
    @Test void boundedFraction() {
        var e=new IntervalCoefficientSearch.Estimate(4./13+1e-8,2e-8);
        assertTrue(e.rational(12).isEmpty());
        assertEquals(4./13,e.rational(13).orElseThrow().applyAsDouble(x[0]),1e-15);
        assertTrue(new IntervalCoefficientSearch.Estimate(.6,.1).rational(8).isEmpty());
    }
    @Test void nonidentifiableColumns() {
        double[] a={1,2,3,4,5,6};
        assertNull(IntervalCoefficientSearch.solve(new double[][]{a,a},a));
    }
    @Test void mixedTerms() {
        var product=input(0).multiply(input(1));
        var truth=product.multiply(literal(3./7)).add(input(1).multiply(literal(2)));
        var seed=product.multiply(literal(.42857151)).add(input(1).multiply(literal(1.99999997)));
        var y=Arrays.stream(x).mapToDouble(truth).toArray();
        var result=search.refine(x,y,seed,List.of(seed),open()).orElseThrow();
        assertEquals("interval",result.source());
        assertArrayEquals(y,Arrays.stream(x).mapToDouble(result.formula()).toArray(),1e-13);
        y[4]+=.005;
        assertTrue(search.refine(x,y,seed,List.of(seed),open()).isEmpty());
    }
    @Test void neverTurnNoiseIntoCertainty() {
        var f=input(0).multiply(input(1)).add(literal(.11452563));
        var y=Arrays.stream(x).mapToDouble(f).toArray();
        for(int i=0;i<y.length;i++)y[i]+=.00001*Math.sin(i);
        assertTrue(search.refine(x,y,f,List.of(),open()).isEmpty());
    }
    @Test void gatedNonlinearFit() {
        var f=input(0).multiply(literal(1.45)).add(literal(.31)).sin();
        var truth=input(0).multiply(literal(1.5)).add(literal(.25)).sin();
        var y=Arrays.stream(x).mapToDouble(truth).toArray();
        assertEquals("nonlinear",search.refine(x,y,f,List.of(f),open()).orElseThrow().source());
        assertTrue(search.refine(x,y,f,List.of(f),EquationSearchDeadline.afterMillis(0)).isEmpty());
    }
    @Test void preserveIllConditionedExponent() {
        var a=input(0).abs().multiply(literal(3123.1415999));
        var f=a.add(a).add(a).subtract(a).subtract(a).subtract(a).exp();
        assertTrue(search.refine(x,Arrays.stream(x).mapToDouble(f).toArray(),f,List.of(),open()).isEmpty());
    }
    @Test void requireBothDisproofs() {
        var audit=new RecoveryIntervalAudit();
        var zero=new RecoveryIntervalAudit.Bounds(java.math.BigDecimal.ZERO,java.math.BigDecimal.ZERO);
        var one=new RecoveryIntervalAudit.Bounds(java.math.BigDecimal.ONE,java.math.BigDecimal.ONE);
        audit.observe(zero,one);
        audit.observe(one,one);
        assertTrue(audit.excludesOffset());
        assertFalse(audit.disproved());
        audit.observeZeroMismatch(one);
        assertTrue(audit.disproved());
        assertEquals(3,audit.count());
    }
    @Test void uncertaintyIsNotEvidence() {
        var audit=new RecoveryIntervalAudit();
        audit.observeDifference(new RecoveryIntervalAudit.Bounds(java.math.BigDecimal.ZERO,java.math.BigDecimal.ONE));
        assertFalse(audit.disproved());
        assertThrows(IllegalArgumentException.class,()->new RecoveryIntervalAudit.Bounds(
            java.math.BigDecimal.ONE,java.math.BigDecimal.ZERO));
    }
}
