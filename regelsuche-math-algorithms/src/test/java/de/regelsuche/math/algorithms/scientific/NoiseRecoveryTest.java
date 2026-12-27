package de.regelsuche.math.algorithms.scientific;

import java.util.Random;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NoiseRecoveryTest {
    private final double[][] x=new double[90][2];
    private final double[] y=new double[x.length];
    private final double[] incumbent=new double[x.length];

    private void sample(DoubleBinaryOperator law) {
        var random=new Random(3419);
        for (int i=0;i<x.length;i++) {
            double u=x[i][0]=random.nextDouble(.3,2);
            double v=x[i][1]=random.nextDouble(.4,2);
            y[i]=law.applyAsDouble(u,v)+random.nextGaussian()*1e-4;
            incumbent[i]=u+v;
        }
    }

    private void check(DoubleBinaryOperator law) {
        sample(law);
        var f=NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.unlimited()).orElseThrow();
        for (var point:new double[][]{{3,4},{.1,7},{4.25,.78}})
            assertEquals(law.applyAsDouble(point[0],point[1]),f.applyAsDouble(point),1e-10);
    }

    @Test void noisyProduct() { check((a,b)->a*b); }
    @Test void transformedSum() { check((a,b)->Math.cos(a)+Math.log(b)); }
    @Test void quadraticGrid() { check((a,b)->3.5*a*a-2*a); }
    @Test void isolatedOutlier() {
        sample((a,b)->a*b);
        y[1]+=3;
        var f=NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals(12,f.applyAsDouble(new double[]{3,4}),1e-10);
    }
    @Test void incompatibleReservedRows() {
        sample((a,b)->a*b);
        for (int i=0;i<y.length;i+=3) y[i]+=1;
        assertTrue(NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.unlimited()).isEmpty());
    }
    @Test void incumbentOrCancellation() {
        sample((a,b)->a*b);
        assertTrue(NoiseRecovery.propose(x,y,y,EquationSearchDeadline.unlimited()).isEmpty());
        assertTrue(NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.afterMillis(0)).isEmpty());
        y[4]=Double.NaN;
        assertTrue(NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.unlimited()).isEmpty());
    }
    @Test void indexGrowsWithoutChangingOrder() {
        var index=new SignatureIndex<Integer>();
        for (int i=-9000;i<9000;i++) index.bucket(i).add(i);
        for (int i=-9000;i<9000;i++) assertEquals(i,index.get(i).getFirst());
        assertNull(index.get(9000));
    }

    @Test void dispersedErrorsWidenTheTolerance() {
        sample((a,b)->a*b);
        var random=new Random(19);
        for (int i=0;i<y.length;i++) {
            double truth=x[i][0]*x[i][1];
            y[i]=truth+.08*random.nextGaussian();
            incumbent[i]=truth+.08*random.nextGaussian();
        }
        var f=NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals(12,f.applyAsDouble(new double[]{3,4}),1e-10);
    }

    @Test void noVariationOrUnequalLengths() {
        sample((a,b)->3);
        java.util.Arrays.fill(y,3);
        assertTrue(NoiseRecovery.propose(x,y,incumbent,EquationSearchDeadline.unlimited()).isEmpty());
        assertThrows(IllegalArgumentException.class,
                ()->NoiseRecovery.propose(x,y,new double[1],EquationSearchDeadline.unlimited()));
    }
}
