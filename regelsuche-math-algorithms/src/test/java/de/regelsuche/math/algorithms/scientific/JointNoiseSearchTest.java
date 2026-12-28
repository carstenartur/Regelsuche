package de.regelsuche.math.algorithms.scientific;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JointNoiseSearchTest {
    private final double[][] x=new double[180][3];
    private final double[] y=new double[x.length],prior=new double[x.length];

    JointNoiseSearchTest() {
        var r=new Random(84621);
        for (int i=0;i<x.length;i++) {
            for (int j=0;j<3;j++) x[i][j]=r.nextDouble(.2,4);
            y[i]=law(x[i])+.55*r.nextGaussian();
        }
    }

    private static double law(double[] t) {
        return 2.37*t[0]*t[1]-3.46*Math.cos(t[2])+4.18;
    }

    @Test void recoverBranchesAndOffset() {
        var f=JointNoiseSearch.fit(x,y,prior,EquationSearchDeadline.unlimited());
        assertNotNull(f);
        for (var t:new double[][]{{2,3,1},{.2,2,3},{1,1,1}})
            assertEquals(law(t),f.applyAsDouble(t),.6);
    }
    @Test void rejectOnReserve() {
        for (int i=0;i<x.length;i+=3) y[i]=0;
        assertNull(JointNoiseSearch.fit(x,y,prior,EquationSearchDeadline.unlimited()));
    }
    @Test void protectExact() {
        assertNull(JointNoiseSearch.fit(x,y,y,EquationSearchDeadline.unlimited()));
    }
    @Test void cancellationAndDegeneracy() {
        assertNull(JointNoiseSearch.fit(x,y,prior,EquationSearchDeadline.afterMillis(0)));
        for (var row:x) java.util.Arrays.fill(row,1);
        assertNull(JointNoiseSearch.fit(x,y,prior,EquationSearchDeadline.unlimited()));
    }

    @Test void competingBranchesDoNotSurviveResampling() {
        var random=new Random(646);
        int k=0;
        for (int i=0;i<x.length;i++) {
            double a=random.nextDouble(1,4);
            x[i][0]=a;
            x[i][1]=a+random.nextDouble(-.18,.18);
            int fold=i%3==0 ? 4 : k++%5;
            double signal=fold<2 ? a : fold<4 ? x[i][1] : .5*(a+x[i][1]);
            y[i]=3*signal+2*x[i][2]+1+.02*random.nextGaussian();
        }
        assertNull(JointNoiseSearch.fit(x,y,prior,EquationSearchDeadline.unlimited()));
    }

    @Test void extrapolationAcrossPoleIsRejected() {
        var random=new Random(321);
        for (int i=0;i<x.length;i++) {
            x[i][0]=.05+2.0*i/x.length;
            y[i]=1/x[i][0]+2*x[i][1]+.02*random.nextGaussian();
        }
        assertNull(JointNoiseSearch.fit(x,y,prior,EquationSearchDeadline.unlimited()));
    }
}
