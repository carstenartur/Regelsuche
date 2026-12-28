package de.regelsuche.math.algorithms.scientific;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AffineNoiseFitTest {
    private final double[][] x=new double[180][2];
    private final double[] y=new double[x.length];
    private final double[] prior=new double[x.length];

    private void sample(double a,double b,double offset) {
        var random=new Random(2158);
        for (int i=0;i<y.length;i++) {
            double u=x[i][0]=random.nextDouble(-2,2);
            double v=x[i][1]=random.nextDouble(-2,2);
            double truth=a*u+b*v+offset;
            y[i]=truth+.25*random.nextGaussian();
            prior[i]=truth+.22*random.nextGaussian();
        }
    }

    private ScientificFormula recover() {
        return NoiseRecovery.proposeWithCoefficients(x,y,prior,EquationSearchDeadline.unlimited()).orElseThrow();
    }

    @Test void jointlyEstimatesSlopeAndIntercept() {
        sample(2.731,0,1.413);
        var f=recover();
        assertEquals(1.413,f.applyAsDouble(new double[]{0,0}),.12);
        assertEquals(2.731*3+1.413,f.applyAsDouble(new double[]{3,-2}),.25);
    }

    @Test void twoCoordinatesAndIntercept() {
        sample(1.5,-2,3);
        var f=recover();
        assertEquals(3,f.applyAsDouble(new double[]{0,0}),.12);
        assertEquals(10,f.applyAsDouble(new double[]{2,-2}),.3);
    }

    @Test void refusesContradictoryHoldout() {
        sample(1.5,-2,3);
        for (int i=0;i<y.length;i+=3) y[i]+=20;
        assertTrue(NoiseRecovery.proposeWithCoefficients(x,y,prior,EquationSearchDeadline.unlimited()).isEmpty());
    }

    @Test void keepProportionalIncumbent() {
        sample(3.2,0,0);
        for (int i=0;i<y.length;i++) prior[i]=3.21*x[i][0];
        assertNull(new AffineNoiseFit(x,y,prior,4,.05,EquationSearchDeadline.unlimited()).search());
    }

    @Test void cancellationAndDegeneracy() {
        sample(3.2,0,1.2);
        assertTrue(NoiseRecovery.proposeWithCoefficients(x,y,prior,EquationSearchDeadline.afterMillis(0)).isEmpty());
        for (var point:x) java.util.Arrays.fill(point,0);
        assertNull(new AffineNoiseFit(x,y,prior,4,.05,EquationSearchDeadline.unlimited()).search());
    }

    @Test void preservesMultivariatePowerLaw() {
        sample(2,1,1);
        for (int i=0;i<y.length;i++) prior[i]=.63*x[i][0]*x[i][1]*x[i][1];
        var fit=new AffineNoiseFit(x,y,prior,4,.05,EquationSearchDeadline.unlimited());
        assertTrue(fit.powerLawMagnitude());
        prior[4]+=.005;
        assertFalse(fit.powerLawMagnitude());
    }
}
