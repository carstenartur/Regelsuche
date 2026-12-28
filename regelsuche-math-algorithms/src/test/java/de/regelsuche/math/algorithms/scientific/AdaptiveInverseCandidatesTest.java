package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AdaptiveInverseCandidatesTest {
    private static double target(double[] r,int mode) {
        double t=.4+.37*Math.log(r[0])-.28*Math.sqrt(r[1]),h=5*r[0]-6*r[1]+.3;
        return switch(mode) {
            case 0 -> Math.cos(r[2])+Math.exp(t);
            case 1 -> Math.sin(r[2])*Math.tanh(t);
            case 2 -> Math.sin(h);
            case 3 -> Math.cos(h);
            case 4 -> h*h;
            default -> Math.exp(t);
        };
    }

    private static EquationCandidateContext data(int mode) {
        var random=new Random(731);
        var x=new double[120][3];
        for (var r:x) Arrays.setAll(r,j -> .25+random.nextDouble());
        var y=Arrays.stream(x).mapToDouble(r -> target(r,mode)).toArray();
        if (mode==5) for (int i=0;i<y.length;i++) y[i]+=random.nextGaussian()*1e-4;
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    @Test void restoresTransformedSiblingsAndMultipleBranches() {
        for (int mode=0;mode<5;mode++) {
            var c=data(mode);
            var g=new AdaptiveInverseCandidates().generate(c);
            assertEquals(1,g.proposals().size(),"mode "+mode);
            var f=g.proposals().getFirst();
            assertTrue(ScientificFormulaFit.fit(f,c.measurements(),c.targets(),c.budget()).model().isPresent());
            for (var r:new double[][]{{.19,1.52,1.27},{1.6,.15,1.5}}) {
                assertEquals(target(r,mode),f.applyAsDouble(r),1e-8,"mode "+mode);
            }
        }
    }

    @Test void reusesOnlyLocalStatisticsAndRefinesNoisyTargets() {
        var provider=new AdaptiveInverseCandidates();
        var g=provider.generate(data(5));
        var counters=g.evidence().orElseThrow().counters();
        assertTrue(counters.get("reused")>0);
        assertTrue(counters.get("refined")>0);
        assertEquals(1,g.proposals().size());
        var r=new double[]{.8,.7,1.14};
        assertEquals(target(r,5),g.proposals().getFirst().applyAsDouble(r),.001);
        provider.generate(data(2));
        assertEquals(g.proposals().getFirst().expression(),provider.propose(data(5)).getFirst().expression());
    }

    @Test void degenerateInputsDoNotInventSolutions() {
        var c=data(5);
        var d=new EquationCandidateContext(new double[120][3],c.targets(),List.of(),c.budget());
        assertTrue(new AdaptiveInverseCandidates().propose(d).isEmpty());
    }

    @Test void refusesShortSamplesAndObeysGrants() {
        var p=new AdaptiveInverseCandidates();
        assertTrue(p.propose(new EquationCandidateContext(new double[8][1],new double[8],List.of(),
                EquationCandidateBudget.standard())).isEmpty());
        for (long limit:new long[]{0,5,1111}) {
            var g=p.generate(data(1),limit);
            assertTrue(g.proposals().isEmpty());
            assertTrue(g.evidence().orElseThrow().consumedUnits()<=limit);
        }
        var e=p.generate(data(1),10000,EquationSearchDeadline.afterMillis(0)).evidence().orElseThrow();
        assertEquals("CANCELLED",e.status());
        assertEquals(0,e.consumedUnits());
    }

    @Test void nearAnchorsRecoverHighFrequencyWithoutIncreasingBranchCount() {
        var x=new double[120][2];
        var random=new Random(4711);
        for (var r:x) Arrays.setAll(r,j->(random.nextDouble()-.5)*.24);
        x[0]=new double[]{0,0};
        x[5]=new double[]{1,0};
        x[10]=new double[]{0,1};
        x[15]=new double[]{.25,0};
        x[20]=new double[]{0,.25};
        var y=Arrays.stream(x).mapToDouble(r->Math.sin(.2+32*r[0]-28*r[1])).toArray();
        var c=new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
        var dual=AdaptiveInverseCandidates.dualAnchors();
        var run=dual.generate(c,100_000);
        var f=run.proposals().getFirst();
        assertEquals(Math.sin(.2+32*.74-28*.17),f.applyAsDouble(new double[]{.74,.17}),1e-8);
        assertTrue(run.evidence().orElseThrow().counters().get("lifts")<=396);
        assertTrue(dual.generate(c,5_000).proposals().isEmpty());
        assertEquals("adaptive_inverse_v1",new AdaptiveInverseCandidates().id());
        assertNotEquals(new AdaptiveInverseCandidates().id(),dual.id());
    }

    @Test void collinearPairsAndCancellationRespectTheGrant() {
        var x=new double[48][2];
        for (int i=0;i<x.length;i++) x[i]=new double[]{i,2*i};
        var c=new EquationCandidateContext(x,Arrays.stream(x).mapToDouble(r->Math.sin(r[0])).toArray(),
                List.of(),EquationCandidateBudget.standard());
        var dual=AdaptiveInverseCandidates.dualAnchors();
        var e=dual.generate(c,8_000).evidence().orElseThrow();
        assertEquals(0L,e.counters().get("lifts").longValue());
        assertTrue(e.consumedUnits()<=8_000);
        assertEquals("CANCELLED",dual.generate(c,8_000,EquationSearchDeadline.afterMillis(0))
                .evidence().orElseThrow().status());
    }

    @Test void nestedPhaseRefinesNoisySamplesWithoutChangingRawObservations() {
        var random=new Random(318);
        double[][] x=new double[120][2];
        for (var r:x) Arrays.setAll(r,j->random.nextDouble(-1,1));
        for (double noise:new double[]{0,1e-4}) {
            double[] y=Arrays.stream(x).mapToDouble(r->Math.sin(.21+4.2*r[0]-5.1*Math.sin(r[1]))
                    +noise*random.nextGaussian()).toArray();
            double[] original=y.clone();
            var c=new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
            var provider=AdaptiveInverseCandidates.nestedPhase();
            var run=provider.generate(c,900_000);
            var f=run.proposals().getFirst();
            assertTrue(run.evidence().orElseThrow().consumedUnits()<=900_000);
            for (double[] r:new double[][]{{.41,-.5},{-.8,.2},{.2,.9}}) {
                assertEquals(Math.sin(.21+4.2*r[0]-5.1*Math.sin(r[1])),f.applyAsDouble(r),1e-8+4*noise);
            }
            assertArrayEquals(original,y);
            assertTrue(provider.generate(c,0).proposals().isEmpty());
            assertEquals("CANCELLED",provider.generate(c,900_000,EquationSearchDeadline.afterMillis(0))
                    .evidence().orElseThrow().status());
        }
    }
}
