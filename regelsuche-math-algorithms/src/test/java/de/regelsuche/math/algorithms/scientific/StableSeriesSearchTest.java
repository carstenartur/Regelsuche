package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class StableSeriesSearchTest {
    private final StableSeriesSearch solver=new StableSeriesSearch();

    @Test void roundingResolution(){
        assertEquals(-1,StableSeriesSearch.digits(1.5,.1));
        assertEquals(2,StableSeriesSearch.digits(1.23,.004));
        assertEquals(0,StableSeriesSearch.digits(1,.24));
    }

    @Test void independentSeries(){
        double[][] x=new double[80][1];
        double[] y=new double[80],prior=new double[80];
        var random=new Random(937);
        for(int i=0;i<80;i++){
            double v=random.nextDouble(.2,3);
            x[i][0]=v;
            y[i]=2*(v+1)+random.nextGaussian()*(i<40?.02:.06);
            prior[i]=2.05*(v+1);
        }
        var a=new StableSeriesSearch.Series(Arrays.copyOf(x,40),Arrays.copyOf(y,40));
        var b=new StableSeriesSearch.Series(Arrays.copyOfRange(x,40,80),Arrays.copyOfRange(y,40,80));
        var fit=solver.search(List.of(a,b),prior,8,List.of(),EquationSearchDeadline.unlimited());
        assertNotNull(fit);
        assertEquals(2,fit.formula().applyAsDouble(new double[]{0}),1e-8);
        assertEquals("relation",fit.stage());
        assertTrue(Double.isFinite(fit.extrapolation()));
        assertThrows(IllegalArgumentException.class,()->solver.search(List.of(a),prior,8,List.of(),EquationSearchDeadline.unlimited()));
    }

    @Test void protectedSlope(){
        var x=new double[80][1];
        double[] y=new double[80],prior=new double[80];
        var f=literal(1.75).multiply(input(0)).add(literal(.423456));
        for(int i=0;i<80;i++){
            x[i][0]=i/32.;
            prior[i]=f.applyAsDouble(x[i]);
            y[i]=1.75*x[i][0]+.4+.001*Math.sin(i);
        }
        var fit=solver.search(x,y,prior,2,List.of(f),EquationSearchDeadline.unlimited());
        assertNotNull(fit);
        assertTrue(fit.precision().getFirst().locked());
        assertEquals(1.75,fit.formula().applyAsDouble(new double[]{1})-fit.formula().applyAsDouble(new double[]{0}),1e-12);
        assertNull(solver.search(x,y,prior,2,List.of(f),EquationSearchDeadline.afterMillis(0)));
        assertNull(solver.search(x,y,y,2,List.of(f),EquationSearchDeadline.unlimited()));
    }

    @Test void symbolicPhaseSurvivesNoisyApproximation(){
        var x=new double[64][1];
        var y=new double[64];
        var prior=new double[64];
        var root=literal(5).sqrt();
        var original=root.multiply(root.multiply(input(0)).sin());
        var alt=literal(2.2).multiply(literal(2.24).multiply(input(0)).sin());
        for(int i=0;i<64;i++){
            x[i][0]=.039*i;
            prior[i]=original.applyAsDouble(x[i]);
            y[i]=alt.applyAsDouble(x[i])+.08*Math.sin(40*x[i][0]);
        }
        assertNull(solver.search(x,y,prior,original.boundedOperationCount(),List.of(original,alt),
                EquationSearchDeadline.unlimited()));
    }

    @Test void equalCoefficientsAcrossSubtrees(){
        var x=new double[80][1];
        var y=new double[80];
        var prior=new double[80];
        var f=literal(2.1).multiply(input(0).multiply(input(0).add(literal(1))));
        for(int i=0;i<80;i++){
            x[i][0]=.019*i;
            y[i]=2*x[i][0]*(1+x[i][0]);
            prior[i]=f.applyAsDouble(x[i]);
        }
        var result=solver.search(x,y,prior,8,List.of(),EquationSearchDeadline.unlimited());
        assertNotNull(result);
        assertEquals(24,result.formula().applyAsDouble(new double[]{3}),1e-10);
    }

    @Test void recognizeOnlyRoundedRecurringFractions(){
        assertTrue(StableSeriesSearch.recurringFraction(5.0/3));
        assertTrue(StableSeriesSearch.recurringFraction(-7.0/11));
        assertFalse(StableSeriesSearch.recurringFraction(Math.nextUp(5.0/3)));
        assertFalse(StableSeriesSearch.recurringFraction(1.75));
        assertFalse(StableSeriesSearch.recurringFraction(0));
    }
}
