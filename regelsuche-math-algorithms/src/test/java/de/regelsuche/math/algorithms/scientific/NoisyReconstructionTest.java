package de.regelsuche.math.algorithms.scientific;

import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NoisyReconstructionTest {
    private final double[][] x=new double[90][3];
    private final double[] y=new double[x.length],prior=new double[x.length];

    private void sample(ToDoubleFunction<double[]> law,double noise) {
        var random=new Random(58264);
        for (int i=0;i<y.length;i++) {
            for (int j=0;j<3;j++) x[i][j]=random.nextDouble(.25,2.4);
            y[i]=law.applyAsDouble(x[i])+noise*random.nextGaussian();
        }
    }

    private ScientificFormula search() {
        return NoisyReconstruction.search(x,y,prior,EquationSearchDeadline.unlimited());
    }

    private void check(ToDoubleFunction<double[]> law,double noise) {
        sample(law,noise);
        var f=search();
        assertNotNull(f);
        for (var point:new double[][]{{3,4,7},{.15,7,3},{4.25,.78,.55}})
            assertEquals(law.applyAsDouble(point),f.applyAsDouble(point),1e-10);
    }

    @Test void threeColumns() {
        check(t->Math.cos(t[1])*(t[0]+t[2]),.002);
    }
    @Test void outerFunction() {
        check(t->Math.sin(t[1]*t[2]),.0002);
    }
    @Test void strongNoise() {
        check(t->t[2]+t[1]*t[0],.25);
    }
    @Test void reserveVeto() {
        sample(t->t[0]*t[1]+t[2],.001);
        for (int i=0;i<y.length;i+=3) y[i]=0;
        assertNull(search());
    }
    @Test void doNotReplaceAccuratePrior() {
        sample(t->t[0]*t[1]+t[2],.25);
        for (int i=0;i<y.length;i++) prior[i]=x[i][0]*x[i][1]+x[i][2];
        assertNull(search());
    }
    @Test void rejectBadInputAndStop() {
        sample(t->Math.sin(t[0]+t[2]),.001);
        assertNull(NoisyReconstruction.search(x,y,prior,EquationSearchDeadline.afterMillis(0)));
        x[7][0]=Double.NaN;
        assertNull(search());
        assertThrows(IllegalArgumentException.class,()->NoisyReconstruction.search(x,y,new double[1],
                EquationSearchDeadline.unlimited()));
    }
    @Test void publicPassPreservesExistingProposal() {
        sample(t->t[0]+t[1],0);
        var d=EquationSearchDeadline.unlimited();
        var old=MultivariateReconstruction.propose(x,y,prior,"",d).orElseThrow();
        assertEquals(old.expression(),NoisyReconstruction.propose(x,y,prior,"",d).orElseThrow().expression());
    }
}
