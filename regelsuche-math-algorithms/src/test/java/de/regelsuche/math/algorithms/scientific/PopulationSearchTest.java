package de.regelsuche.math.algorithms.scientific;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PopulationSearchTest {
    private static StructureSearch.Proposal check(double[][] x,double[] y,String text) {
        return PopulationSearch.find(x,y,text.isEmpty()?new double[y.length]:y,text,EquationSearchDeadline.unlimited());
    }
    @Test void integerGrid() {
        var x=new double[30][1];
        var y=new double[30];
        for (int i=0;i<30;i++) {
            double t=x[i][0]=i%12-3;
            y[i]=t*(t-1)*(t-2)/6+8;
        }
        var p=check(x,y,"");
        assertEquals("grid",p.stage());
        assertEquals(228,p.formula().applyAsDouble(new double[]{12}));
        y[29]++;
        assertNull(check(x,y,""));
    }
    @Test void jointParameters() {
        var x=new double[20][1];
        var y=new double[20];
        for (int i=0;i<20;i++) y[i]=1.25*(x[i][0]=i*.3)+3.75;
        assertEquals("joint",check(x,y,"1.25000001*x0+3.74999999").stage());
    }
    @Test void samplesOnly() {
        var x=new double[50][2];
        var y=new double[50];
        for (int i=0;i<50;i++) y[i]=2*(x[i][0]=.13*(i%10))+2*(x[i][1]=.19*(i/10))+1;
        assertEquals("gradient",check(x,y,"").stage());
    }
    @Test void crossover() {
        var x=new double[50][1];
        var y=new double[50];
        for (int i=0;i<50;i++) y[i]=3*Math.sin(x[i][0]=i*.13)*x[i][0]-2;
        assertEquals("population",check(x,y,"").stage());
    }
}
