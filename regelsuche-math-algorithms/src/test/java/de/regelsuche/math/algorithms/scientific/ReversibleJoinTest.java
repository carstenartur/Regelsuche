package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReversibleJoinTest {
    private static EquationCandidateContext data(ToDoubleFunction<double[]> law) {
        var random=new Random(37161);
        double[][] x=new double[96][3];
        double[] y=new double[x.length];
        for (int i=0;i<y.length;i++) {
            for (int j=0;j<3;j++) x[i][j]=random.nextDouble(.7,3);
            y[i]=law.applyAsDouble(x[i]);
        }
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void recover(ToDoubleFunction<double[]> law) {
        var join=new ReversibleJoin(data(law),1_600_000,EquationSearchDeadline.unlimited());
        var result=join.search();
        assertNotNull(result);
        assertTrue(join.checks()>0 && join.spent()<=1_600_000);
        double[] unseen={4.05,3.8,4.7};
        assertEquals(law.applyAsDouble(unseen),result.applyAsDouble(unseen),1e-10);
    }

    @Test void balancesTwoPairsAndPeelsInBothDirections() {
        recover(x->(x[0]+Math.cos(x[1]))/(x[2]+Math.sqrt(x[0])));
        recover(x->x[0]-Math.cos(x[1])*Math.sqrt(x[2])/x[0]);
        recover(x->Math.log(x[2]+x[0]/x[1]));
    }

    @Test void rejectsCollisionAfterBothIndexRows() {
        var c=data(x->x[0]+Math.cos(x[1]));
        var y=c.targets();
        y[8]+=.1;
        var bad=new EquationCandidateContext(c.measurements(),y,List.of(),c.budget());
        var join=new ReversibleJoin(bad,500_000,EquationSearchDeadline.unlimited());
        assertNull(join.search());
        assertTrue(join.checks()>0 && join.spent()<=500_000);
    }

    @Test void respectsCancellationAndTinyGrants() {
        var c=data(x->x[0]*x[1]);
        var deadline=EquationSearchDeadline.unlimited();
        for (long grant:new long[]{0,95,96,450,1570}) {
            var join=new ReversibleJoin(c,grant,deadline);
            assertNull(join.search());
            assertTrue(join.spent()<=grant);
        }
        deadline.cancel();
        var stopped=new ReversibleJoin(c,500_000,deadline);
        assertNull(stopped.search());
        assertEquals(0,stopped.spent());
    }

    @Test void flatZeroAndSmallPortfolioGrantsStayBounded() {
        var c=data(x->0);
        var join=new ReversibleJoin(c,500_000,EquationSearchDeadline.unlimited());
        assertNull(join.search());
        assertEquals(c.observationCount(),join.spent());
        for (long units:new long[]{0,1,1999,400000}) {
            var p=AdaptivePortfolio.reversible(new JointBlockCandidates(),Map.of());
            var e=p.generate(c,units).evidence().orElseThrow();
            assertTrue(e.consumedUnits()<=units);
            assertTrue(e.counters().getOrDefault("joinWork",0L)<=units/25);
        }
    }

    @Test void accountsForJoinInTheSharedLedger() {
        var c=data(x->Math.log(x[1]+Math.sqrt(x[2])*x[0]));
        var p=AdaptivePortfolio.reversible(new JointBlockCandidates(),Map.of());
        var e=p.generate(c,20_000_000).evidence().orElseThrow();
        var counts=e.counters();
        assertEquals(6_000_000L-counts.get("grammar")-counts.get("joint"),counts.get("slack"));
        assertEquals(1L,counts.get("joinAdded"));
        assertTrue(counts.get("joinWork")<=20_000_000/25);
        assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork",
                "profileWork","linkedWork","fmWork","inverseWork","signalWork","joinWork").stream()
                .mapToLong(k->counts.getOrDefault(k,0L)).sum());
    }

    @Test void learnsNegativeScaleAndOffsetBelowDivision() {
        ToDoubleFunction<double[]> law=x->(-.837*(Math.log(x[0])-x[2])+.411)/Math.sqrt(x[1]);
        var join=new ReversibleJoin(data(law),800_000,EquationSearchDeadline.unlimited());
        var result=join.search();
        assertNotNull(result);
        assertTrue(join.affineHit());
        assertTrue(join.spent()<=800_000);
        double[] outside={4.5,3.8,3.7};
        assertEquals(law.applyAsDouble(outside),result.applyAsDouble(outside),1e-10);
    }

    @Test void recoversAffineSubtreeUnderAnInverseTransform() {
        recover(x->Math.log(x[0]+.771*Math.sqrt(x[1])*x[2]+2.319));
        recover(x->Math.sqrt(Math.exp(x[2])+.65*x[0]*x[1]+1.5));
    }

    @Test void threeMatchingPivotsCannotCertifyAnAffineModel() {
        var c=data(x->x[0]-(.923*Math.cos(x[1])*Math.log(x[2])+.84));
        var y=c.targets();
        y[23]+=.05;
        var bad=new EquationCandidateContext(c.measurements(),y,List.of(),c.budget());
        var join=new ReversibleJoin(bad,800_000,EquationSearchDeadline.unlimited());
        assertNull(join.search());
        assertTrue(join.checks()>0);
        assertFalse(join.affineHit());
    }

    @Test void retainsLogarithmicDenominatorChainAfterChargingTheJoin() {
        ToDoubleFunction<double[]> chain=x->{
            double r=1/(1+Math.log(x[0]));
            double q=1/(x[1]+r);
            return .68+.63*r-.42*q+.71/(x[2]+q);
        };
        var c=data(chain);
        var p=AdaptivePortfolio.reversible(new JointBlockCandidates(),Map.of());
        var run=p.generate(c,20_000_000);
        assertTrue(run.evidence().orElseThrow().counters().get("joinWork")>0);
        double[][] outside={{4,2,1.3},{2,3.2,.9},{.8,.7,3.8}};
        assertTrue(run.proposals().stream().anyMatch(f->java.util.Arrays.stream(outside)
                .allMatch(x->Math.abs(f.applyAsDouble(x)-chain.applyAsDouble(x))<1e-8)));
    }
}
