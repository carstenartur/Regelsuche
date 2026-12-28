package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.InvariantSearch.DiscreteSupport;
import de.regelsuche.math.algorithms.scientific.InvariantSearch.DomainEquivalence;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.InvariantSearch.DomainEquivalence.Sign.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class InvariantSearchTest {
    private final ScientificFormula x=input(0), y=input(1);
    private final double[][] data=IntStream.range(0,60).mapToObj(i->new double[]{.1+.012*i}).toArray(double[][]::new);
    private final InvariantSearch search=new InvariantSearch(new SubtreeGrammar(List.of(),2));

    @Test void signIsExplicit() {
        var unknown=new DomainEquivalence(UNKNOWN);
        var square=x.multiply(x).sqrt();
        assertFalse(unknown.provenEqual(square,x));
        assertTrue(unknown.provenEqual(square,x.abs()));
        assertTrue(new DomainEquivalence(NONNEGATIVE).provenEqual(square,x));
        assertEquals(2,new DomainEquivalence(NEGATIVE).normal(square).applyAsDouble(new double[]{-2}));
    }
    @Test void cancellationExcludesZero() {
        assertFalse(new DomainEquivalence(NONNEGATIVE).provenEqual(x.divide(x),literal(1)));
        assertTrue(new DomainEquivalence(POSITIVE).provenEqual(x.divide(x),literal(1)));
        assertFalse(new DomainEquivalence(NONNEGATIVE).provenEqual(x.log().exp(),x));
    }
    @Test void nestedIdentity() {
        assertTrue(new DomainEquivalence(UNKNOWN).provenEqual(x.sin().exp().log().cos(),x.sin().cos()));
    }
    @Test void supportAcrossTrees() {
        var shared=x.divide(y.add(literal(1)));
        var g=new SubtreeGrammar(List.of(shared.sin(),shared.exp()),2);
        var terms=g.instantiate(2,32);
        assertTrue(terms.stream().anyMatch(t->t.tree().equals(shared.tree())));
        assertTrue(terms.stream().anyMatch(t->t.tree().equals(y.divide(x.add(literal(1))).tree())));
        assertTrue(new SubtreeGrammar(List.of(shared,shared),2).instantiate(2,8).isEmpty());
    }
    @Test void finiteDifferencesIgnoreRepeatedPoints() {
        var u=new double[]{0,0,1,2,3,4,5,6};
        assertEquals(0,InvariantSearch.variation(u,new double[]{2,2,4,6,8,10,12,14}),1e-14);
        assertTrue(Double.isInfinite(InvariantSearch.variation(new double[8],u)));
    }
    @Test void nestedInverse() {
        var target=x.multiply(literal(2)).add(literal(1)).sqrt().tanh();
        var result=search.refine(data,Arrays.stream(data).mapToDouble(target).toArray(),null,EquationSearchDeadline.unlimited());
        assertTrue(result.isPresent());
        assertEquals(target.applyAsDouble(new double[]{1.5}),result.get().formula().applyAsDouble(new double[]{1.5}),1e-12);
    }
    @Test void noisyFit() {
        double[] obs=new double[data.length];
        for(int i=0;i<obs.length;i++)obs[i]=2*data[i][0]+1+1e-5*Math.cos(i);
        var f=search.refine(data,obs,literal(0),EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals(5,f.formula().applyAsDouble(new double[]{2}),1e-12);
    }
    @Test void reserveRejectsWrongTrend() {
        double[] obs=new double[data.length];
        for(int i=0;i<obs.length;i++)obs[i]=i%5==4?0:2*data[i][0]+1;
        assertTrue(search.refine(data,obs,literal(0),EquationSearchDeadline.unlimited()).isEmpty());
    }
    @Test void identicalAxesAreAmbiguous() {
        double[][] a={{2,2},{3,3},{4,4},{2,2}};
        assertTrue(DiscreteSupport.find(a,new double[]{16,81,256,16},EquationSearchDeadline.unlimited()).ambiguous());
    }
    @Test void repetitionsAreNotEvidence() {
        assertNull(DiscreteSupport.find(new double[][]{{3},{3},{3}},new double[]{27,27,27},
            EquationSearchDeadline.unlimited()).formula());
    }
    @Test void sumOfPowers() {
        double[][] a={{1},{2},{3},{4}};
        var result=DiscreteSupport.find(a,new double[]{10,58,370,2482},EquationSearchDeadline.unlimited());
        assertEquals(17050,result.formula().applyAsDouble(new double[]{5}));
    }
    @Test void stopped() {
        var t=EquationSearchDeadline.unlimited();t.cancel();
        assertTrue(search.refine(data,new double[data.length],null,t).isEmpty());
    }
}
