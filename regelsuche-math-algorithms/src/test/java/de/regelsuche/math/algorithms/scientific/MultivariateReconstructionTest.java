package de.regelsuche.math.algorithms.scientific;

import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MultivariateReconstructionTest {
    private final double[][] x=new double[48][3];
    private final double[] y=new double[x.length];
    private final double[] prior=new double[x.length];

    private void sample(ToDoubleFunction<double[]> law) {
        var random=new Random(81346);
        for (int i=0;i<y.length;i++) {
            for (int j=0;j<3;j++) x[i][j]=random.nextDouble(.3,2.1);
            y[i]=law.applyAsDouble(x[i]);
        }
    }

    private MultivariateReconstruction.Proposal run() {
        return MultivariateReconstruction.reconstruct(x,y,prior,"",EquationSearchDeadline.unlimited());
    }

    private void check(ToDoubleFunction<double[]> law) {
        sample(law);
        var f=run().formula();
        assertNotNull(f);
        for (var point:new double[][]{{3,4,7},{.15,7,3},{4.25,.78,.55}})
            assertEquals(law.applyAsDouble(point),f.applyAsDouble(point),1e-8);
    }

    @Test void acrossThreeColumns() {
        check(t->Math.log(t[1])*Math.exp(t[0]+t[2]));
    }
    @Test void freeWeightsAndConstant() {
        check(t->2.5*Math.sin(t[1])-1.25*t[2]+3);
        assertEquals("weighted",run().stage());
    }
    @Test void jointPowers() {
        check(t->3*Math.sqrt(t[0])*t[2]*t[2]/t[1]);
        assertEquals("powers",run().stage());
    }
    @Test void threeVariableRoot() {
        check(t->Math.sqrt(t[1]+t[0]*t[2]));
    }
    @Test void rejectFalseSignature() {
        sample(t->Math.sqrt(t[1])+t[0]);
        y[y.length-1]+=1;
        assertNull(run().formula());
    }
    @Test void noCancelledInputs() {
        sample(t->1-Math.sqrt(t[0]));
        assertNull(run().formula());
    }
    @Test void discreteCoordinates() {
        for (int i=0;i<y.length;i++) {
            x[i][0]=i%9+1;
            x[i][1]=i%7+1;
            x[i][2]=i%5+1;
            y[i]=x[i][0]*x[i][1]+x[i][2];
        }
        assertNotNull(run().formula());
    }
    @Test void protectExactAndRespectCancellation() {
        sample(t->Math.log(t[0])+t[2]);
        assertNull(MultivariateReconstruction.reconstruct(x,y,y,"",EquationSearchDeadline.unlimited()).formula());
        assertNull(MultivariateReconstruction.reconstruct(x,y,prior,"",EquationSearchDeadline.afterMillis(0)).formula());
        y[2]=Double.NaN;
        assertNull(run().formula());
    }
    @Test void signedCoordinateOutsideBox() {
        sample(t->{t[1]=-t[1];return t[2]-Math.sqrt(t[0])/t[1];});
        var f=run().formula();
        assertNotNull(f);
        assertEquals(2,f.applyAsDouble(new double[]{4,2,3}),1e-10);
    }
    @Test void noFalseNegativesInIndex() {
        var index=new SignatureIndex<Integer>();
        var random=new Random(2142);
        for (int i=0;i<10000;i++) {
            long key=random.nextLong();
            index.bucket(key).add(i);
            for (int delta=-1;delta<=1;delta++) assertTrue(index.mayContainNeighbour(key+delta));
        }
        for (long key:new long[]{Long.MIN_VALUE,Long.MAX_VALUE,0,-1}) {
            index.bucket(key).add(1);
            assertTrue(index.mayContainNeighbour(key-1));
            assertTrue(index.mayContainNeighbour(key+1));
        }
    }
}
