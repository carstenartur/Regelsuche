package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

class StageLedgerTest {
    private final ScientificFormula x=input(0),y=input(1);
    private final double[][] data=IntStream.range(0,60).mapToObj(i->new double[]{.05*i,.8+Math.sin(.73*i)}).toArray(double[][]::new);
    private double[] target(ScientificFormula f){return Arrays.stream(data).mapToDouble(f).toArray();}
    @Test void resume() {
        var clock=new AtomicLong();
        var stages=new StageLedger<Integer>();
        stages.add("first",()->1);
        stages.add("second",()->2);
        assertFalse(stages.resume(clock::incrementAndGet,3,2,""));
        assertEquals(1,stages.last());
        assertTrue(stages.resume(clock::incrementAndGet,9,2,""));
        assertEquals(2,stages.last());
        assertEquals(2,stages.entries().size());
    }
    @Test void interruptedStepIsRetried() {
        var clock=new AtomicLong();
        var stages=new StageLedger<Integer>();
        stages.add("a",()->{clock.addAndGet(4);return 1;});
        assertFalse(stages.resume(clock::get,3,1,""));
        assertNull(stages.last());
        assertTrue(stages.resume(clock::get,9,1,""));
        assertEquals(8,stages.spent());
    }
    @Test void ablation() {
        var stages=new StageLedger<Integer>();
        stages.add("a",()->12);stages.add("b",()->44);
        stages.restore(List.of(new StageLedger.Entry<>("a",12,111)));
        assertTrue(stages.resume(()->0,5,2,"b"));
        assertEquals(12,stages.last());
    }
    @Test void nestedCoefficients() {
        var seed=x.multiply(literal(1.95)).add(literal(.29)).sin().multiply(literal(2.98)).add(literal(.51));
        var exact=x.multiply(literal(2)).add(literal(.3)).sin().multiply(literal(3)).add(literal(.5));
        var f=JointTreeFit.fit(seed,data,target(exact),EquationSearchDeadline.unlimited());
        assertTrue(TransformSearch.matches(f,data,target(exact)));
    }
    @Test void frozenExponent() {
        var seed=x.multiply(literal(1.95)).pow(literal(2));
        var f=JointTreeFit.fit(seed,data,target(x.multiply(literal(2)).pow(literal(2))),EquationSearchDeadline.unlimited());
        assertTrue(f.expression().endsWith("**2.0)"));
    }
    @Test void regions() {
        var clock=EquationSearchDeadline.unlimited();
        var a=RegionalLaws.estimate(data,target(x.multiply(x).add(y)),0,1,clock);
        assertEquals(3,a.regions());assertTrue(a.additive()<a.product());
        var b=RegionalLaws.estimate(data,target(x.multiply(y)),0,1,clock);
        assertEquals(3,b.regions());assertTrue(b.additive()>b.product());
    }
    @Test void exponentialTrend() {
        var series=IntStream.range(0,10).mapToObj(i->new double[]{i}).toArray(double[][]::new);
        var f=literal(3).pow(x).add(literal(2).multiply(x)).add(literal(6));
        var obs=Arrays.stream(series).mapToDouble(f).toArray();
        assertTrue(TransformSearch.matches(RegionalLaws.exponential(series,obs,0),series,obs));
    }
    @Test void harmonic() {
        var f=x.multiply(literal(3)).sin().add(x.multiply(literal(3)).cos());
        assertTrue(TransformSearch.matches(RegionalLaws.oscillator(data,target(f),0),data,target(f)));
    }
    @Test void learnedOrder() {
        var p=new LearnedSearchPolicy(8871);
        assertEquals(6,p.support().size());
        assertEquals(6,new HashSet<>(p.order(data,target(x.add(y)))).size());
    }
    @Test void cancel() {
        var clock=EquationSearchDeadline.unlimited();clock.cancel();
        assertSame(x,JointTreeFit.fit(x,data,target(x),clock));
        assertEquals(0,RegionalLaws.estimate(data,target(x),0,1,clock).regions());
    }
}
