package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class LinkedDenominatorsTest {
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
        var search=new LinkedDenominators(data(13,f),420000,EquationSearchDeadline.unlimited());
        var formula=search.search().getFirst();
        assertTrue(search.used()<=420000);
        for (var x:data(23,f).measurements()) {
            x[1]+=1;
            assertEquals(f.applyAsDouble(x),formula.applyAsDouble(x),1e-8);
        }
    }

    @Test void jointlySolvesFreeOuterDenominator() {
        recover(x->{
            double r=1/(1+x[2]),v=x[0];
            return (.42-.55*r+.31*v+.1*r*v)/(1+.32*r+.63*v);
        });
    }

    @Test void sharesOneReciprocalAcrossTwoBranches() {
        recover(x->{
            double r=1/(1+x[1]);
            return .34+.72*r-.47/(x[2]+r)+.52/(x[0]+r);
        });
    }

    @Test void reusesSuccessiveReciprocals() {
        recover(x->{
            double r=1/(1+x[0]),q=1/(x[2]+r);
            return .43-.27*r+.87*q+.51/(x[1]+q);
        });
    }

    @Test void handlesSingularAndCancelledProblems() {
        var context=new EquationCandidateContext(new double[32][2],new double[32],List.of(),EquationCandidateBudget.standard());
        var search=new LinkedDenominators(context,50000,EquationSearchDeadline.unlimited());
        assertTrue(search.search().isEmpty());
        assertTrue(search.rejected()>0);
        var stop=new LinkedDenominators(context,50000,EquationSearchDeadline.afterMillis(0));
        assertTrue(stop.search().isEmpty());
        assertEquals(0,stop.used());
    }

    @Test void includesEveryStageInTheSameLedger() {
        var c=data(31,x->x[0]+x[1]);
        for (long limit:new long[]{0,5,5000,20000000}) {
            var p=AdaptivePortfolio.linked(new JointBlockCandidates(),Map.of());
            var e=p.generate(c,limit).evidence().orElseThrow();
            assertTrue(e.consumedUnits()<=limit);
            assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork","profileWork","linkedWork")
                    .stream().mapToLong(k->e.counters().get(k)).sum());
        }
    }
}
