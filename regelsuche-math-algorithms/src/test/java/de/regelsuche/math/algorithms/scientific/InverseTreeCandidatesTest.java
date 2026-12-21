package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class InverseTreeCandidatesTest {
    private static double target(double[] r,int mode) {
        double u=Math.sin(r[0]),v=Math.sqrt(r[1]),t=.27+.46*u-.21*v+.35*u*v;
        return switch(mode) {
            case 0 -> Math.exp(Math.tanh(t));
            case 1 -> r[2]*Math.atan(t);
            case 2 -> Math.sin(t)/r[2];
            case 3 -> Math.sin(9*r[0]+7*r[1]);
            default -> t;
        };
    }

    private static EquationCandidateContext data(int mode) {
        var random=new Random(731);
        var x=new double[120][3];
        for (var r:x) Arrays.setAll(r,j -> .25+random.nextDouble());
        var y=Arrays.stream(x).mapToDouble(r -> target(r,mode)).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    @Test void restoresNestedAndSiblingPathsInForwardOrder() {
        for (int mode:new int[]{0,1,2,4}) {
            var c=data(mode);
            var g=new InverseTreeCandidates().generate(c);
            assertEquals(1,g.proposals().size(),"mode "+mode);
            assertEquals(mode==4 ? 0L : 2L,g.evidence().orElseThrow().counters().get("steps"));
            var f=g.proposals().getFirst();
            assertTrue(ScientificFormulaFit.fit(f,c.measurements(),c.targets(),c.budget()).model().isPresent());
            for (var r:new double[][]{{.19,1.52,1.27},{1.6,.15,1.5}}) {
                assertEquals(target(r,mode),f.applyAsDouble(r),1e-8);
            }
        }
    }

    @Test void forwardChecksCatchUnseenRowsAndAmbiguousBranches() {
        assertTrue(new InverseTreeCandidates().propose(data(3)).isEmpty());
        var c=data(0);
        var y=c.targets().clone();
        y[119]=-3;
        assertTrue(new InverseTreeCandidates().propose(
                new EquationCandidateContext(c.measurements(),y,List.of(),c.budget())).isEmpty());
        assertTrue(new InverseTreeCandidates(false,true).propose(c).isEmpty());
    }

    @Test void refusesShortSamplesAndObeysGrants() {
        var p=new InverseTreeCandidates();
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
}
