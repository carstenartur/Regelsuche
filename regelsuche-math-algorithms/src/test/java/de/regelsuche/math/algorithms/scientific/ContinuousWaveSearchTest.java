package de.regelsuche.math.algorithms.scientific;

import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContinuousWaveSearchTest {
    private static void recover(int dim, ToDoubleFunction<double[]> f) {
        Random random = new Random(775);
        double[][] x = new double[96][dim];
        double[] y = new double[x.length], prior = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < dim; j++) x[i][j] = random.nextDouble()*4;
            y[i] = f.applyAsDouble(x[i]);
        }
        var engine = new ContinuousWaveSearch();
        assertNull(engine.propose(x,y,prior,"0",EquationSearchDeadline.afterMillis(0)));
        var fit = engine.propose(x,y,prior,"0",EquationSearchDeadline.afterMillis(1000));
        assertNotNull(fit);
        for (int i = 0; i < 30; i++) {
            double[] row = random.doubles(dim,-1,5).toArray();
            assertEquals(f.applyAsDouble(row),fit.formula().applyAsDouble(row),1e-8);
        }
    }
    @Test void freeAmplitudePhaseOffset() {
        recover(1,x -> 2.43*Math.sin(6.7194*x[0]-.371)+.68);
    }
    @Test void oblique() {
        recover(2,x -> 3*Math.cos(5.41*x[0]-3.782*x[1])+2);
    }
    @Test void recursive() {
        recover(1,x -> 2*Math.sin(4.171*x[0])+Math.cos(11.13*x[0]));
    }
    @Test void envelope() {
        recover(2,x -> 4*x[1]*Math.cos(7.84*x[0]));
    }
    @Test void trend() {
        recover(2,x -> x[1]*x[1]+Math.sin(7.84*x[0]));
    }
}
