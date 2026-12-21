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
            assertTrue(e.counters().getOrDefault("joinWork",0L)<=units/40);
        }
    }

    @Test void accountsForJoinInTheSharedLedger() {
        var c=data(x->Math.log(x[1]+Math.sqrt(x[2])*x[0]));
        var p=AdaptivePortfolio.reversible(new JointBlockCandidates(),Map.of());
        var e=p.generate(c,20_000_000).evidence().orElseThrow();
        var counts=e.counters();
        assertEquals(1L,counts.get("joinAdded"));
        assertTrue(counts.get("joinWork")<=20_000_000/40);
        assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork",
                "profileWork","linkedWork","fmWork","inverseWork","signalWork","joinWork").stream()
                .mapToLong(k->counts.getOrDefault(k,0L)).sum());
    }
}
