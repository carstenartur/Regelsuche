package de.regelsuche.math.algorithms.scientific;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResidualSearchTest {
    private final double[][] x=new double[30][3];
    private final double[] y=new double[30],prior=new double[30];
    ResidualSearchTest() {
        var random=new java.util.Random(8352);
        for (int i=0;i<30;i++) {
            x[i][0]=i;
            x[i][1]=random.nextInt(1,10);
            x[i][2]=random.nextInt(1,10);
        }
    }

    private ResidualSearch.Proposal run() {
        return ResidualSearch.find(x,y,prior,"",EquationSearchDeadline.unlimited());
    }
    @Test void rationalPolynomial() {
        for (int i=0;i<30;i++) y[i]=i*(i+1)/2;
        assertEquals("normalized",run().stage());
        assertEquals(55,run().formula().applyAsDouble(new double[]{-11,1,1}));
    }
    @Test void residualProductAndSum() {
        for (int i=0;i<30;i++) y[i]=i+x[i][1]*x[i][2];
        assertEquals("residual",run().stage());
        assertEquals(17,run().formula().applyAsDouble(new double[]{2,3,5}));
    }
    @Test void replayEveryRow() {
        for (int i=0;i<30;i++) y[i]=i*i;
        y[29]+=1;
        assertNull(run());
        assertNull(ResidualSearch.find(x,y,prior,"",EquationSearchDeadline.afterMillis(0)));
    }
}
