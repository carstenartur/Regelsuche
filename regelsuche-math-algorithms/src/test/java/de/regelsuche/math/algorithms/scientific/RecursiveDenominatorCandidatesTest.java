package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RecursiveDenominatorCandidatesTest {
    private static double target(double[] row,int depth) {
        double u=Math.sin(row[0]), v=Math.sqrt(row[1]), h=v;
        for (int j=1;j<depth;j++) h=v/(1+h*h);
        return (.3+.74*u-.16*v)/(1+.23*(depth==0 ? u*v : u/(1+h*h))+.31*Math.cos(row[2]));
    }

    private static EquationCandidateContext data(int depth) {
        var random=new Random(91278);
        var x=new double[120][3];
        for (var r:x) Arrays.setAll(r,j -> .25+random.nextDouble());
        var y=Arrays.stream(x).mapToDouble(r -> target(r,depth)).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    @Test void transformsThreeVariablesAndRecursesIntoTheDivisor() {
        for (int d=0;d<=2;d++) {
            var g=new RecursiveDenominatorCandidates().generate(data(d));
            assertEquals(1,g.proposals().size(),"depth "+d);
            var c=data(d);
            var fit=ScientificFormulaFit.fit(g.proposals().getFirst(),c.measurements(),c.targets(),c.budget());
            assertTrue(fit.model().isPresent(),fit.status().name());
            assertTrue(g.evidence().orElseThrow().consumedUnits()<=4_000_000);
            for (var r:new double[][]{{.1,1.43,.93},{1.6,.15,1.5}}) {
                assertEquals(target(r,d),g.proposals().getFirst().applyAsDouble(r),1e-8);
            }
        }
    }

    @Test void refusesShortSamplesAndObeysGrants() {
        var p=new RecursiveDenominatorCandidates();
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
