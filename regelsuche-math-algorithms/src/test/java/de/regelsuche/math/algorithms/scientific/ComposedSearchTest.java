package de.regelsuche.math.algorithms.scientific;

import java.util.function.DoubleUnaryOperator;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComposedSearchTest {
    private final double[][] x=new double[48][1];
    private final double[] y=new double[x.length];
    private final double[] prior=new double[x.length];

    private void sample(DoubleUnaryOperator law,boolean integers) {
        for (int i=0;i<y.length;i++) {
            double u=x[i][0]=integers ? i%12 : .2+i*.05;
            y[i]=law.applyAsDouble(u);
        }
    }

    private void check(DoubleUnaryOperator law,boolean integers,String stage) {
        sample(law,integers);
        var search=new ComposedSearch(x,y,prior,EquationSearchDeadline.unlimited());
        var f=search.search();
        assertNotNull(f);
        assertEquals(stage,search.source());
        for (double u:new double[]{.8,2.4,4.7}) {
            double v=law.applyAsDouble(u);
            assertEquals(v,f.applyAsDouble(new double[]{u}),1e-8*Math.max(1,Math.abs(v)));
        }
    }

    @Test void nestedPower() { check(u->Math.pow(3*u+7,5),true,"nonlinear"); }
    @Test void exponentialOffset() { check(u->.75*Math.pow(3,u)+.25,true,"nonlinear"); }
    @Test void continuousParameters() { check(u->1.17239*Math.exp(.713219*u)-2.18939,false,"nonlinear"); }
    @Test void continuousInnerLine() { check(u->Math.pow(1.23581*u+.34129,4),false,"nonlinear"); }
    @Test void inferBothBranches() { check(u->4*Math.pow(3,u)-7*u*u+3,true,"structure"); }
    @Test void mixedRealFunctions() { check(u->3*Math.sin(u)+2*Math.log(u)-.5,false,"structure"); }

    @Test void sparseFractionalFitNeedsAdditionalAnchors() {
        for (int i=0;i<y.length;i++) {
            x[i][0]=i%3;
            y[i]=(Math.pow(5,i%3)-1)/4;
        }
        assertNull(new ComposedSearch(x,y,prior,EquationSearchDeadline.unlimited()).search());
    }

    @Test void nonlinearFitWithNoise() {
        sample(u->Math.pow(4*u+3,3),true);
        var random=new Random(2158);
        for (int i=0;i<y.length;i++) y[i]+=.01*random.nextGaussian();
        var search=new ComposedSearch(x,y,prior,EquationSearchDeadline.unlimited());
        var f=search.search();
        assertNotNull(f);
        assertEquals("refined",search.source());
        assertEquals(Math.pow(4*17+3,3),f.applyAsDouble(new double[]{17}));
    }

    @Test void rejectCorruptionAndRespectDeadline() {
        sample(u->Math.pow(4*u+3,3),true);
        assertNull(new ComposedSearch(x,y,prior,EquationSearchDeadline.afterMillis(0)).search());
        assertNull(new ComposedSearch(x,y,y,EquationSearchDeadline.unlimited()).search());
        y[45]+=8000;
        assertNull(new ComposedSearch(x,y,prior,EquationSearchDeadline.unlimited()).search());
    }
}
