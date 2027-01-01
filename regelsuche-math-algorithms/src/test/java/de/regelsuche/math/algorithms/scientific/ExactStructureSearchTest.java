package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class ExactStructureSearchTest {
    private static final double[][] X=IntStream.range(0,64)
            .mapToObj(i->new double[]{.01+i/40.}).toArray(double[][]::new);
    private static double[] values(ScientificFormula f) {
        return Arrays.stream(X).mapToDouble(f).toArray();
    }

    @Test void algebraicNumbers() {
        for(double v:new double[]{(1+Math.sqrt(5))/2, Math.PI/Math.sqrt(2),
                -Math.log(3)/Math.log(10),Math.sqrt(3)+Math.PI}) {
            var f=ExactStructureSearch.recognize(v);
            assertTrue(f.boundedOperationCount()>0);
            assertEquals(v,f.applyAsDouble(X[0]),2e-14);
        }
        assertEquals(0,ExactStructureSearch.recognize(1.618034).boundedOperationCount());
    }
    @Test void positiveBase() {
        var f=input(0).exp().pow(literal(Math.log(7)));
        var g=ExactStructureSearch.rewrite(f.tree(),1,ExactStructureSearch.ALL);
        assertTrue(g.expression().contains("7.0**"));
        assertArrayEquals(values(f),values(g),1e-12);
    }
    @Test void logarithmicScale() {
        var f=literal(1/Math.log(10)).multiply(input(0).log());
        var g=ExactStructureSearch.rewrite(f.tree(),1,ExactStructureSearch.ALL);
        assertTrue(g.expression().contains("log(10.0)"));
        assertArrayEquals(values(f),values(g),1e-13);
    }
    @Test void retainsRealDomain() {
        var f=input(0).log().exp();
        var g=ExactStructureSearch.rewrite(f.tree(),1,ExactStructureSearch.ALL);
        assertTrue(Double.isNaN(g.applyAsDouble(new double[]{-3})));
    }
    @Test void fitsFrequencyAndPhase() {
        var a=input(0).multiply(literal(1.45)).add(literal(.31)).sin();
        var b=input(0).multiply(literal(1.5)).add(literal(.25)).sin();
        var g=ExactStructureSearch.fit(a,X,values(b),EquationSearchDeadline.unlimited());
        assertArrayEquals(values(b),values(g),1e-10);
        var y=values(b);
        for(int i=4;i<y.length;i+=5)y[i]+=1;
        assertTrue(new ExactStructureSearch().refine(X,y,a,List.of(a),new ExactStructureSearch.Options(false,false,true),
                EquationSearchDeadline.unlimited()).isEmpty());
    }
    @Test void respectsDeadline() {
        var f=literal(Math.PI).multiply(input(0));
        assertTrue(new ExactStructureSearch().refine(X,values(f),f,List.of(f),ExactStructureSearch.ALL,
                EquationSearchDeadline.afterMillis(0)).isEmpty());
    }
    @Test void pairedAuditCountsOverlaps() {
        var a=new RecoveryComparison.Outcome(true,false);
        var b=new RecoveryComparison.Outcome(false,true);
        var c=new RecoveryComparison.Outcome(true,true);
        var control=java.util.Map.of("a",a,"b",b,"c",c);
        var candidate=java.util.Map.of("a",b,"b",a,"c",c);
        var delta=RecoveryComparison.compare(control,candidate);
        assertEquals(java.util.Set.of("a"),delta.lost());
        assertEquals(java.util.Set.of("b"),delta.gained());
        assertEquals(java.util.Set.of("a"),delta.numericOnly());
        assertEquals(java.util.Set.of("b"),delta.symbolicOnly());
        assertEquals(1,delta.both());
        assertThrows(IllegalArgumentException.class,
                ()->RecoveryComparison.compare(control,java.util.Map.of("a",b)));
    }
    @Test void negativeExponent() {
        var f=literal(-Math.log(3)).multiply(input(0)).exp();
        var g=ExactStructureSearch.rewrite(f.tree(),1,ExactStructureSearch.ALL);
        assertArrayEquals(values(f),values(g),1e-14);
    }
    @Test void jointImprovementSurvivesHoldout() {
        var a=input(0).multiply(literal(1.45)).add(literal(.31)).sin();
        var b=input(0).multiply(literal(1.5)).add(literal(.25)).sin();
        var p=new ExactStructureSearch().refine(X,values(b),a,List.of(a),
                new ExactStructureSearch.Options(false,false,true),
                EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals("joint",p.source());
        assertArrayEquals(values(b),values(p.formula()),1e-11);
    }
    @Test void preserveMeasuredDecimal() {
        for(double v:new double[]{24.3,1.57,Math.nextDown(.34),-3.03})
            assertEquals(0,ExactStructureSearch.recognize(v).boundedOperationCount());
    }
    @Test void integerGridProjection() {
        var x=IntStream.range(1,21).mapToObj(i->new double[]{i}).toArray(double[][]::new);
        var original=literal(1.0e-7).add(input(0).multiply(literal(1.999999999)));
        var y=Arrays.stream(x).mapToDouble(r->2*r[0]).toArray();
        y[8]=Math.nextUp(y[8]);
        var p=new ExactStructureSearch().refine(x,y,original,List.of(original),
                ExactStructureSearch.ALL,EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals("revisit",p.source());
        assertEquals(80,p.formula().applyAsDouble(new double[]{40}),1e-14);
    }
    @Test void tinyRealOffsetSurvives() {
        var a=literal(1.3e-9).add(input(0));
        assertTrue(new ExactStructureSearch().refine(X,values(a),a,List.of(a),
                ExactStructureSearch.ALL,EquationSearchDeadline.unlimited()).isEmpty());
    }
    @Test void integerPowerAfterFittingRoundoff() {
        var f=input(0).multiply(literal(Math.log(2)-5e-14)).exp();
        var proposal=new ExactStructureSearch().refine(X,values(f),f,List.of(),
                ExactStructureSearch.ALL,EquationSearchDeadline.unlimited()).orElseThrow();
        assertTrue(proposal.formula().expression().contains("2.0**"));
        assertArrayEquals(values(f),values(proposal.formula()),1e-12);
    }
}
