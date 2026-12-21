package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class ProfiledRatiosTest {
    private static EquationCandidateContext data(int seed,ToDoubleFunction<double[]> f) {
        var random=new Random(seed);
        double[][] x=new double[64][3];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            for (int j=0;j<x[i].length;j++) x[i][j]=random.nextDouble(.4,1.3);
            y[i]=f.applyAsDouble(x[i]);
        }
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void recover(ToDoubleFunction<double[]> f) {
        var s=new ProfiledRatios(data(38,f),3_500_000,EquationSearchDeadline.unlimited());
        var result=s.search();
        assertFalse(result.isEmpty());
        for (var row:data(11,f).measurements()) {
            row[0]+=.8;
            assertEquals(f.applyAsDouble(row),result.getFirst().applyAsDouble(row),1e-7);
        }
        assertTrue(s.used()<=3_500_000);
    }

    @Test void continuousFrequency() {
        recover(row->{
            double a=Math.sin(1.37*row[0]),b=row[2];
            return (.5+.8*a-.3*b+.7*a*b)/(1+.3*a-.12*b);
        });
    }

    @Test void growsThirdDenominatorBlock() {
        recover(row->{
            double a=row[0],b=row[1],z=row[2];
            return (.5+.8*a-.3*b+.7*a*b)/(1+.3*a-.12*b+.4*Math.sqrt(z+Math.sin(z)));
        });
    }

    @Test void robustPassesAreCharged() {
        var r=new Random(725);
        var c=data(31,row->Math.sin(row[0])+row[1]+.0001*r.nextGaussian());
        var s=new ProfiledRatios(c,2_000_000,EquationSearchDeadline.unlimited());
        s.search();
        assertTrue(s.robust()>0);
        assertTrue(s.used()<=2_000_000);
    }

    @Test void holdsOutEntireIntervals() {
        var x=new double[100][1];
        for (int i=0;i<x.length;i++) x[i][0]=i;
        var tails=IntervalSelection.tails(x);
        assertEquals(2,tails.size());
        for (var tail:tails) for (int i:tail) for (int j:ValidationDesign.split(x)[0])
            assertTrue(tail==tails.getFirst() ? i<j : i>j);
        assertTrue(IntervalSelection.tails(new double[32][2]).isEmpty());
    }

    @Test void honoursBudgetsAndCancellation() {
        var c=data(31,row->Math.sin(row[0])+row[1]);
        for (long grant:new long[]{0,5,5000,20000000}) {
            var p=AdaptivePortfolio.profiled(new JointBlockCandidates(),Map.of());
            var e=p.generate(c,grant).evidence().orElseThrow();
            assertTrue(e.consumedUnits()<=grant);
            assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork","profileWork")
                    .stream().mapToLong(k->e.counters().get(k)).sum());
        }
        var s=new ProfiledRatios(c,50000,EquationSearchDeadline.afterMillis(0));
        assertTrue(s.search().isEmpty());
        assertEquals(0,s.used());
    }

    @Test void rejectsZeroResponse() {
        var s=new ProfiledRatios(data(1,row->0),2000000,EquationSearchDeadline.unlimited());
        assertTrue(s.search().isEmpty());
        assertEquals(0,s.trials());
    }
    @Test void switchesOnlyWhenWorstTailImproves() {
        var x=new double[100][1];
        var y=new double[100];
        for (int i=0;i<x.length;i++) x[i][0]=i;
        var a=new RankedEquation(new EquationModel("a","left",1,0,row->row[0]<6 ? 1 : 0),.01,.01,0);
        var b=new RankedEquation(new EquationModel("b","flat",1,0,row->.8),.011,.011,0);
        var result=new EquationSearchResult(1,76,12,12,List.of(a,b),java.util.Optional.empty(),
                java.util.Optional.of(a),List.of(),List.of(),List.of(),java.util.Optional.empty(),List.of());
        var decision=IntervalSelection.select(result,x,y);
        assertSame(b.model(),decision.selected());
        assertTrue(decision.checks()>0);
        for (int i=0;i<6;i++) y[i]=1;
        assertSame(a.model(),IntervalSelection.select(result,x,y).selected());
    }

    @Test void visitsComplementaryPairForEveryColumnOrder() {
        for (int first=0;first<3;first++) {
            for (int second=0;second<3;second++) {
                if (first==second) continue;
                int j=first,k=second;
                recover(row->{
                    double a=row[j],b=row[k],z=row[3-j-k];
                    return (.5+.8*a-.3*b+.7*a*b)/(1+.3*a-.12*b+.4*Math.sqrt(z+Math.sin(z)));
                });
            }
        }
    }
}
