package de.regelsuche.math.algorithms.scientific;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StructureSearchTest {
    private final double[][] x=new double[20][2];
    private final double[] y=new double[20];
    StructureSearchTest() {
        for (int i=0;i<20;i++) { x[i][0]=1+i%4; x[i][1]=1+i/4; }
    }
    private StructureSearch.Proposal run(String text) {
        return StructureSearch.find(x,y,y,text,EquationSearchDeadline.unlimited());
    }
    @Test void rational() {
        for (int i=0;i<20;i++) y[i]=(x[i][0]+x[i][1])/3;
        assertEquals("constants",run("0.3333333333333333*(x0+x1)").stage());
    }
    @Test void composition() {
        for (int i=0;i<20;i++) y[i]=Math.exp(Math.sqrt(x[i][0]));
        assertEquals("composition",run("exp(sqrt(abs(x0)))").stage());
        x[0][0]=-1;
        assertNull(run("exp(sqrt(abs(x0)))"));
        x[0][0]=1;
    }
    @Test void jointSlope() {
        for (int i=0;i<20;i++) y[i]=3*Math.pow(2,x[i][0]*x[i][1]);
        var p=run("");
        assertEquals("derivative",p.stage());
        assertEquals(192,p.formula().applyAsDouble(new double[]{2,3}));
        y[19]++;
        assertNull(run(""));
    }
    @Test void nestedInverse() {
        for (int i=0;i<20;i++) y[i]=Math.log(3*Math.sqrt(x[i][0])+2);
        assertEquals("composition",run("log").stage());
    }
    @Test void preserveDecimal() {
        for (int i=0;i<20;i++) y[i]=.34*x[i][0];
        assertNull(run("0.34*x0"));
    }
    @Test void unsupportedAndCancelled() {
        for (int i=0;i<20;i++) y[i]=.15+i;
        assertNull(run("unknown(0.125)"));
        assertNull(StructureSearch.find(x,y,y,"",EquationSearchDeadline.afterMillis(0)));
    }
}
