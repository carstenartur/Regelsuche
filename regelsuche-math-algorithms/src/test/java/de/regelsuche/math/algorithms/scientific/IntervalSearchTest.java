package de.regelsuche.math.algorithms.scientific;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class IntervalSearchTest {
    private final double[][] x=new double[96][3];
    private final double[] y=new double[96],prior=new double[96];
    private final IntervalSearch engine=new IntervalSearch();
    IntervalSearchTest(){
        var random=new Random(7319);
        for(var row:x)Arrays.setAll(row,j->random.nextDouble(.3,2.4));
    }
    private IntervalSearch.Proposal solve(ScientificFormula f) {
        return engine.search(x,y,prior,16,List.of(f),EquationSearchDeadline.unlimited());
    }
    @Test void simultaneousSubtrees(){
        var seed=literal(1.41).multiply(literal(3.12).multiply(input(0)).sin())
                .add(literal(2.69).multiply(input(1).add(literal(.49)).log()));
        for(int i=0;i<x.length;i++)
            y[i]=Math.sqrt(2)*Math.sin(Math.PI*x[i][0])+Math.E*Math.log(x[i][1]+.5);
        var fit=solve(seed);
        assertNotNull(fit);
        assertEquals(4,fit.estimates().size());
        for(int i=0;i<x.length;i++) assertEquals(y[i],fit.formula().applyAsDouble(x[i]),1e-9);
        assertTrue(fit.formula().expression().contains("atan"));
    }
    @Test void phaseThreeAxes(){
        for(int i=0;i<x.length;i++)y[i]=Math.sin(2*x[i][0]-x[i][1]+x[i][2]);
        var fit=engine.search(x,y,prior,8,List.of(),EquationSearchDeadline.unlimited());
        assertNotNull(fit);
        for(int i=0;i<x.length;i++)assertEquals(y[i],fit.formula().applyAsDouble(x[i]),1e-8);
    }
    @Test void cancellation(){
        Arrays.fill(y,1);
        assertNull(engine.search(x,y,prior,0,List.of(),EquationSearchDeadline.afterMillis(0)));
        assertNull(engine.search(x,y,prior,0,List.of(),EquationSearchDeadline.unlimited()));
    }
    @Test void conditionalIntervalsWithNoise(){
        var noise=new Random(529);
        for(int i=0;i<x.length;i++)
            y[i]=1.75*x[i][0]+.5+.01*noise.nextGaussian();
        var fit=solve(literal(1.71).multiply(input(0)).add(literal(.53)));
        assertNotNull(fit);
        assertEquals(2,fit.estimates().size());
        for(var e:fit.estimates()){
            assertTrue(e.standardError()>0);
            assertTrue(e.lower()<e.center() && e.center()<e.upper());
            assertEquals(5.16*e.standardError(),e.upper()-e.lower(),1e-12);
        }
        assertThrows(UnsupportedOperationException.class,fit.estimates()::clear);
    }
    @Test void residualSubtreeAndOffset(){
        var initial=literal(2.47).multiply(input(0));
        for(int i=0;i<x.length;i++){
            y[i]=2.5*x[i][0]+.4*x[i][1]+.3;
            prior[i]=initial.applyAsDouble(x[i]);
        }
        var fit=solve(initial);
        assertNotNull(fit);
        assertEquals("subtree",fit.stage());
        for(int i=0;i<x.length;i++)assertEquals(y[i],fit.formula().applyAsDouble(x[i]),1e-9);
    }
    @Test void nonlinearPhase(){
        for(int i=0;i<x.length;i++)y[i]=Math.sin(2*x[i][0]*x[i][0]);
        var fit=engine.search(x,y,prior,8,List.of(),EquationSearchDeadline.unlimited());
        assertNotNull(fit);
        for(int i=0;i<x.length;i++)assertEquals(y[i],fit.formula().applyAsDouble(x[i]),1e-8);
    }
}
