package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SignalAllocationTest {
    private static final long LIMIT=20_000_000;
    private static EquationCandidateContext context(double[][] x,double[] y) {
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }
    private static EquationCandidateContext graph(double cycles,boolean product) {
        var random=new Random(731);
        double[][] x=new double[240][];
        double[] y=new double[x.length];
        for (int i=0;i<y.length;i++) {
            double t=((97*i)%240+random.nextDouble(-.2,.2))/240;
            double v=random.nextDouble(1,3);
            x[i]=product ? new double[]{t/v,v} : new double[]{t};
            y[i]=cycles==0 ? 2*t-1 : Math.sin(cycles*2*Math.PI*t);
        }
        return context(x,y);
    }
    private static SignalAllocation probe(EquationCandidateContext c) {
        return SignalAllocation.probe(c,LIMIT,EquationSearchDeadline.unlimited());
    }
    @Test void measuresContinuityAndDoesNotReserveOnTrends() {
        assertEquals(0,probe(graph(0,false)).reserve());
        var slow=probe(graph(10,false));
        var fast=probe(graph(34,false));
        assertTrue(slow.reserve()>=LIMIT*4/100);
        assertTrue(fast.reserve()>slow.reserve());
        assertTrue(fast.reserve()<=LIMIT*9/100);
        assertTrue(probe(graph(16,true)).crossings()>20);
    }
    @Test void rapidCrossingsAloneDoNotDisplaceOtherSearches() {
        var ambiguous=probe(graph(42,false));
        assertTrue(ambiguous.crossings()>7);
        assertEquals(0,ambiguous.reserve());
        assertTrue(ambiguous.spent()>0);
    }
    @Test void rejectsNoiseConstantsAndAmbiguousCoordinates() {
        var random=new Random(911);
        var c=graph(10,false);
        double[][] x=c.measurements();
        assertEquals(0,probe(context(x,new double[x.length])).reserve());
        assertEquals(0,probe(context(x,random.doubles(x.length,-1,1).toArray())).reserve());
        for (var row:x) row[0]=1;
        assertEquals(0,probe(context(x,c.targets())).reserve());
    }
    @Test void completeFittingReplayIsMandatoryForEarlyInverse() {
        var random=new Random(197);
        double[][] x=new double[200][2];
        double[] y=new double[x.length];
        for (int i=0;i<y.length;i++) {
            x[i][0]=random.nextDouble(-2,2);
            x[i][1]=random.nextDouble(-1,1);
            y[i]=Math.atan(Math.tanh(Math.exp(.14*x[i][0]*x[i][1]+.3*x[i][1]+.12)));
        }
        var signal=probe(context(x,y));
        assertNotNull(signal.exact());
        assertTrue(signal.spent()<=LIMIT/200);
        assertEquals(Math.atan(Math.tanh(Math.exp(.14*3*.7+.3*.7+.12))),
                signal.exact().applyAsDouble(new double[]{3,.7}),1e-8);
        y[1]+=.15;
        assertNull(probe(context(x,y)).exact());
    }
    @Test void chargesProbeAndAllStagesToOneGrant() {
        for (var c:List.of(graph(11,false),graph(0,false))) {
            for (long units:new long[]{0,1,1999,400000,20000000}) {
                var p=AdaptivePortfolio.signalAware(new JointBlockCandidates(),Map.of());
                var e=p.generate(c,units).evidence().orElseThrow();
                var counts=e.counters();
                assertEquals(units/200,counts.get("signalWork")+e.limits().get("reserve"));
                assertTrue(e.consumedUnits()<=units);
                assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork",
                    "profileWork","linkedWork","fmWork","inverseWork","signalWork").stream()
                    .mapToLong(k->counts.getOrDefault(k,0L)).sum());
            }
        }
    }
    @Test void cancelledOrInsufficientGrantNeverStartsProbe() {
        var deadline=EquationSearchDeadline.unlimited();
        deadline.cancel();
        var c=graph(12,false);
        assertEquals(0,SignalAllocation.probe(c,LIMIT,deadline).spent());
        assertEquals(0,SignalAllocation.probe(c,100,EquationSearchDeadline.unlimited()).spent());
    }
}
