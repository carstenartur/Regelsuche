package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InverseCompositionCandidatesTest {
    private static final EquationCandidateBudget WIDE=new EquationCandidateBudget(
            768,96,24,18,20,20_000_000,32,6,4721);
    private final InverseCompositionCandidates provider=new InverseCompositionCandidates();

    private static EquationCandidateContext series(DoubleUnaryOperator law,boolean product,boolean noise) {
        Random random=new Random(381);
        double[][] x=new double[252][];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            double t=4*((i*97)%252+random.nextDouble(-.2,.2))/252;
            double v=random.nextDouble(1,3);
            x[i]=product ? new double[]{t/v,v} : new double[]{t};
            y[i]=law.applyAsDouble(t)+(noise ? random.nextGaussian()*.03:0);
        }
        return new EquationCandidateContext(x,y,List.of(),WIDE);
    }
    private void extrapolate(DoubleUnaryOperator law,boolean product,String counter,long minimum) {
        var c=series(law,product,false);
        var g=provider.generate(c,4_000_000);
        var info=g.evidence().orElseThrow();
        assertTrue(info.consumedUnits()<=4_000_000);
        assertTrue(info.counters().get(counter)>=minimum,info.toString());
        var f=g.proposals().getFirst();
        assertTrue(f.portableTree().isPresent());
        for (int i=0;i<60;i++) {
            double t=4+i/60.;
            assertEquals(law.applyAsDouble(t),f.applyAsDouble(product?new double[]{t/2,2}:new double[]{t}),1e-6);
        }
    }
    @Test void threeModulations() {
        extrapolate(t->Math.cos(34*t+.3+1.1*Math.sin(7*t-.6+.52*Math.sin(4*t+.3+.35*Math.sin(2.5*t-.1)))),
                false,"layers",3);
    }
    @Test void twoIndependentModulatedCarriers() {
        extrapolate(t->Math.cos(34*t+.3+1.1*Math.sin(7*t-.6))+.73*Math.cos(65*t+.3+.67*Math.sin(4*t-.1)),
                false,"pairs",1);
    }
    @Test void nonlinearCoordinate() {
        extrapolate(t->Math.cos(34*t+.3+1.1*Math.sin(7*t-.6)),true,"phase",1);
    }
    @Test void inverseCompositionOnProductSurface() {
        var random=new Random(309);
        double[][] x=new double[200][2];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            double a=x[i][0]=random.nextDouble(-2,2);
            double b=x[i][1]=random.nextDouble(-1,1);
            y[i]=Math.tanh(Math.exp(.14*a*b+.24*b-.1));
        }
        var c=new EquationCandidateContext(x,y,List.of(),WIDE);
        var result=provider.generate(c,4_000_000);
        assertTrue(result.evidence().orElseThrow().counters().get("layers")>=2);
        assertEquals(Math.tanh(Math.exp(.14*3*.7+.24*.7-.1)),
                result.proposals().getFirst().applyAsDouble(new double[]{3,.7}),1e-7);
        assertArrayEquals(y,c.targets());
    }
    @Test void noisyPhaseReportsUncertainty() {
        var c=series(t->Math.cos(34*t+Math.sin(7*t)),false,true);
        var evidence=provider.generate(c).evidence().orElseThrow();
        assertTrue(evidence.counters().get("downweighted")>0);
        assertTrue(evidence.counters().get("phaseMadMicrorad")>0);
    }
    @Test void cancellationAndSmallGrants() {
        var c=series(Math::sin,false,false);
        var deadline=EquationSearchDeadline.unlimited();
        deadline.cancel();
        var stopped=provider.generate(c,4_000_000,deadline);
        assertTrue(stopped.proposals().isEmpty());
        assertEquals(0,stopped.evidence().orElseThrow().consumedUnits());
        for (long grant:new long[]{0,1,1000,25000,300000}) {
            var g=provider.generate(c,grant);
            assertTrue(g.evidence().orElseThrow().consumedUnits()<=grant);
        }
        assertThrows(IllegalArgumentException.class,()->provider.generate(c,-1));
    }

    @Test void threeInverseLayersAndNonlinearPhaseSurface() {
        var random=new Random(846692);
        double[][] x=new double[252][2];
        double[] y=new double[x.length],z=new double[x.length];
        for (int i=0;i<x.length;i++) {
            double t=x[i][0]=4.*i/x.length;
            double v=x[i][1]=random.nextDouble(-1,1);
            y[i]=Math.atan(Math.tanh(Math.exp(.14*t*v+.24*v-.1)));
            z[i]=Math.cos(34*t+.3+.17*t*v+.4*v*v);
        }
        var a=provider.generate(new EquationCandidateContext(x,y,List.of(),WIDE),1_800_000);
        var b=provider.generate(new EquationCandidateContext(x,z,List.of(),WIDE),1_800_000);
        assertTrue(a.evidence().orElseThrow().counters().get("layers")>=3);
        for (int i=0;i<32;i++) {
            double t=4+i/32.,v=random.nextDouble(-1,1);
            assertEquals(Math.atan(Math.tanh(Math.exp(.14*t*v+.24*v-.1))),
                    a.proposals().getFirst().applyAsDouble(new double[]{t,v}),1e-7);
            assertEquals(Math.cos(34*t+.3+.17*t*v+.4*v*v),
                    b.proposals().getFirst().applyAsDouble(new double[]{t,v}),1e-7);
        }
    }

    @Test void noValidationLeakFromShortScreen() {
        double[][] x=new double[128][1];
        double[] y=new double[128];
        for (int i=0;i<128;i++) {
            x[i][0]=i/128.;
            y[i]=i%4==0 ? Math.exp(x[i][0]) : Math.sin(i*1.95);
        }
        var g=provider.generate(new EquationCandidateContext(x,y,List.of(),WIDE),500_000);
        assertTrue(g.proposals().isEmpty());
    }

    @Test void bothPortfolioModesConserveTheGlobalGrant() {
        var c=series(t->Math.cos(34*t+Math.sin(7*t)),false,false);
        for (boolean reserved:new boolean[]{false,true}) {
            for (long grant:new long[]{0,1,1999,400000,20000000}) {
                var learned=new JointBlockCandidates();
                var p=reserved ? AdaptivePortfolio.recursiveModulated(learned,java.util.Map.of(),true)
                               : AdaptivePortfolio.recursiveModulated(learned,java.util.Map.of());
                var e=p.generate(c,grant).evidence().orElseThrow();
                assertEquals(reserved?grant*9/100:0,e.counters().get("inverseReserve"));
                assertTrue(e.consumedUnits()<=grant);
                assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork",
                    "profileWork","linkedWork","fmWork","inverseWork").stream()
                    .mapToLong(k->e.counters().getOrDefault(k,0L)).sum());
            }
        }
    }
}
