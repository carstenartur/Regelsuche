package de.regelsuche.math.algorithms.scientific;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModularSearchTest {
    private static StructureSearch.Proposal run(double[][] x,double[] y,String text) {
        return ModularSearch.find(x,y,y,text,EquationSearchDeadline.unlimited());
    }
    @Test void affinePower() {
        var x=new double[20][1];
        var y=new double[20];
        for (int i=0;i<20;i++) y[i]=3*Math.pow(5,x[i][0]=i*3%7)-7;
        var p=run(x,y,"");
        assertEquals("geometric",p.stage());
        assertEquals(3*Math.pow(5,9)-7,p.formula().applyAsDouble(new double[]{9}));
        y[19]++;
        assertNull(run(x,y,""));
    }
    @Test void negativeDomain() {
        var x=new double[20][1];
        var y=new double[20];
        for (int i=0;i<20;i++) y[i]=Math.log(-(x[i][0]=-1-i));
        assertEquals("signed",run(x,y,"log(abs(x0))").stage());
        x[0][0]=1;
        assertNull(run(x,y,"log(abs(x0))"));
    }
    @Test void symmetricGradientAndRepeatedComposition() {
        var x=new double[20][2];
        var y=new double[20];
        for (int i=0;i<20;i++) {
            x[i][0]=.02*i;
            x[i][1]=.003*i*i;
            y[i]=3*Math.exp(Math.exp(x[i][0]+x[i][1]))-5;
        }
        var p=run(x,y,"3*exp(exp(x0+x1))-5");
        assertEquals("symmetry",p.stage());
        assertEquals(3*Math.exp(Math.exp(.5))-5,p.formula().applyAsDouble(new double[]{.3,.2}),1e-10);
        assertNull(run(x,y,"exp(x0+2*x1)"));
    }
    @Test void sharedProduct() {
        var x=new double[20][2];
        var y=new double[20];
        for (int i=0;i<20;i++) y[i]=2*Math.sin((x[i][0]=.2+i*.05)*(x[i][1]=.4+i*.01))+1;
        var p=run(x,y,"2*sin(x0*x1)+1");
        assertEquals("symmetry",p.stage());
        assertEquals(2*Math.sin(.63)+1,p.formula().applyAsDouble(new double[]{.7,.9}),1e-10);
    }
    @Test void cancelled() {
        var deadline=EquationSearchDeadline.unlimited();
        deadline.cancel();
        assertNull(ModularSearch.find(new double[20][1],new double[20],new double[20],"",deadline));
    }
}
