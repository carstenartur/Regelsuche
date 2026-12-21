package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class SharedRatioSearchTest {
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
        var s=new SharedRatioSearch(data(38,f),7_000_000,EquationSearchDeadline.unlimited());
        var result=s.search();
        assertFalse(result.isEmpty());
        for (var row:data(11,f).measurements()) {
            row[0]+=1;
            assertEquals(f.applyAsDouble(row),result.getFirst().applyAsDouble(row),1e-7);
        }
        assertTrue(s.remaining()>=0);
    }

    @Test void jointlyFitsSharedTransformedBlocks() {
        recover(row->{
            double a=Math.sin(row[0]),b=Math.sqrt(row[2]);
            return (.5+.8*a-.3*b+.7*a*b)/(1+.3*a-.12*b);
        });
    }

    @Test void sharesDiscreteFrequencyAcrossNumeratorAndDenominator() {
        recover(row->{
            double a=Math.cos(2*row[0]),b=row[1];
            return (.25-.8*a+.2*b+.5*a*b)/(1-.15*a+.3*b);
        });
    }

    @Test void restoresThirdInputAndNestedOperator() {
        recover(row->Math.cos(Math.log(row[0]/(row[1]*row[2]))));
    }

    @Test void reconstructsShiftedRadical() {
        recover(row->(row[0]+Math.cos(row[0]))*Math.sqrt(.7+.9*row[0]));
    }

    @Test void usesDistinctGridPoints() {
        double[][] x=new double[32][1];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            double v=x[i][0]=200+i%16;
            y[i]=v*v*v-7*v+3;
        }
        var c=new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
        var s=new SharedRatioSearch(c,200000,EquationSearchDeadline.unlimited());
        var f=s.search().getFirst();
        assertEquals("grid",s.source());
        assertEquals(300.0*300*300-7*300+3,f.applyAsDouble(new double[]{300}),1e-6);
    }

    @Test void handlesNearlyCollinearAndDependentColumns() {
        var d=EquationSearchDeadline.unlimited();
        double[] x={1,1.0000000001,1.0000000002,1.0000000003};
        double[] y={3,3.0000000002,3.0000000004,3.0000000006};
        assertArrayEquals(new double[]{1,2},PreciseProjection.solve(new double[][]{{1,1,1,1},x},y,d),1e-9);
        assertNull(PreciseProjection.solve(new double[][]{x,x},y,d));
    }

    @Test void honoursGenerationAndTimeLimits() {
        var c=data(31,row->Math.sin(row[0])+row[1]);
        for (long grant:new long[]{0,5,5000,20000000}) {
            var p=new AdaptivePortfolio(new JointBlockCandidates(),Map.of(),true,true,true);
            var e=p.generate(c,grant).evidence().orElseThrow();
            assertTrue(e.consumedUnits()<=grant*9/10);
            assertEquals(e.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork")
                    .stream().mapToLong(k->e.counters().get(k)).sum());
        }
        var s=new SharedRatioSearch(c,50000,EquationSearchDeadline.afterMillis(0));
        assertTrue(s.search().isEmpty());
        assertEquals(50000,s.remaining());
    }
}
