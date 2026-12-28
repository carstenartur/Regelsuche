package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.AdaptiveDiscovery.PowerCanonicalizer;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

class AdaptiveDiscoveryTest {
    private final ScientificFormula x=input(0),y=input(1);
    private final double[][] data=new SplittableRandom(103).doubles(160,.2,1.8)
        .collect(ArrayList<Double>::new,ArrayList::add,ArrayList::addAll).stream()
        .limit(80).map(u->new double[]{u,1+Math.sin(173*u)*.8}).toArray(double[][]::new);
    private final AdaptiveDiscovery search=new AdaptiveDiscovery(List.of(
        new SubtreeGrammar(List.of(x.sqrt().add(literal(1)),x.sqrt().add(literal(2))),2),
        new SubtreeGrammar(List.of(x.sin().add(literal(1)),x.sin().add(literal(2))),2)));
    private double[] target(ScientificFormula f) {return Arrays.stream(data).mapToDouble(f).toArray();}
    @Test void commonLog() {
        var c=literal(3).log();
        var model=c.multiply(x).add(c.divide(literal(2)).multiply(x.multiply(x))).exp();
        var normalized=PowerCanonicalizer.canonical(model,1).orElseThrow();
        assertFalse(normalized.expression().contains("log"));
        assertTrue(TransformSearch.matches(normalized,data,target(model)));
    }
    @Test void noGuess() {
        assertTrue(PowerCanonicalizer.canonical(x.multiply(literal(.69314718)).exp(),1).isEmpty());
        assertTrue(PowerCanonicalizer.canonical(literal(2).log().add(literal(3).log()).exp(),1).isEmpty());
    }
    @Test void mixedDerivative() {
        var model=x.multiply(x).multiply(y).multiply(literal(3)).add(x.multiply(y));
        var e=LocalDifferential.estimate(data,target(model),0,1,0,EquationSearchDeadline.unlimited());
        assertEquals(6,e.dxxy(),1e-8);
        assertEquals(6*data[0][0]+1,e.dxy(),1e-8);
        assertTrue(e.productError()<1e-9);
    }
    @Test void weightedOutlier() {
        var obs=target(x.multiply(y));
        obs[40]+=1;
        var e=LocalDifferential.estimate(data,obs,0,1,0,EquationSearchDeadline.unlimited());
        assertEquals(1,e.dxy(),.1);
    }
    @Test void singular() {
        assertNull(LocalDifferential.estimate(new double[32][2],new double[32],0,1,0,EquationSearchDeadline.unlimited()));
    }
    @Test void sumAcrossGrammars() {
        var obs=target(x.sqrt().multiply(literal(2)).add(y.sin()).subtract(literal(3)));
        var s=search.start(data,obs,null);
        var f=s.resume(()->0,1,500).orElseThrow();
        assertTrue(TransformSearch.matches(f.formula(),data,obs));
        assertEquals("sum-mixed",f.source());
    }
    @Test void productAcrossGrammars() {
        var obs=target(y.sqrt().multiply(x.sin()).add(literal(4)));
        var s=search.start(data,obs,null);
        var f=s.resume(()->0,1,500).orElseThrow();
        assertTrue(TransformSearch.matches(f.formula(),data,obs));
        assertEquals("product-mixed",f.source());
    }
    @Test void expiredAndResumed() {
        var s=search.start(data,target(x.multiply(y)),null);
        assertTrue(s.resume(()->5,5,50).isEmpty());
        assertEquals(0,s.attempts());
        s.resume(()->1,5,4);
        assertEquals(4,s.attempts());
        var saved=s.best().orElseThrow();
        assertSame(saved,s.resume(()->5,5,1).orElseThrow());
        s.resume(()->1,5,500);
        assertTrue(s.complete());
    }
    @Test void rejectLate() {
        var s=search.start(data,target(x.add(y)),null);
        var clock=new AtomicLong();
        s.resume(clock::incrementAndGet,3,200);
        assertTrue(s.best().isEmpty());
        assertTrue(s.resume(()->0,2,500).isPresent());
    }
    @Test void repeatedRows() {
        var s=search.start(new double[40][1],new double[40],null);
        assertTrue(s.resume(()->1,2,200).isEmpty());
    }
    @Test void discreteAffine() {
        var u=new double[30][1];var v=new double[30];
        for(int i=0;i<30;i++){u[i][0]=i%6;v[i]=3*Math.pow(5,i%6)+2;}
        var s=search.start(u,v,null);
        var result=s.resume(()->1,2,300).orElseThrow();
        assertEquals(46877,result.formula().applyAsDouble(new double[]{6}));
    }
    @Test void validationRow() {
        var obs=target(x.add(y));obs[4]+=1;
        assertTrue(search.start(data,obs,null).resume(()->1,2,300).isEmpty());
    }
}
