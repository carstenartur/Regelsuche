package de.regelsuche.math.algorithms.scientific;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IslandSearchTest {
    @Test void priority() {
        assertEquals(0,IslandSearch.weight(new double[]{1},new double[]{1}));
        assertTrue(IslandSearch.weight(new double[]{1},new double[]{200})>IslandSearch.weight(new double[]{1},new double[]{1.001}));
    }
    @Test void replay() {
        double[][] x=new double[30][1];
        double[] y=new double[30];
        for (int i=0;i<30;i++) y[i]=3*Math.sin(x[i][0]=i*.1)+2;
        var p=IslandSearch.find(x,y,new double[30],"",EquationSearchDeadline.unlimited());
        assertEquals(3*Math.sin(4)+2,p.formula().applyAsDouble(new double[]{4}),1e-10);
    }
    @Test void sparseGuard() {
        var x=new double[20][1];
        var y=new double[20];
        for (int i=0;i<20;i++) y[i]=Math.exp(x[i][0]=i%3);
        var f=ScientificFormula.input(0).exp();
        var p=new StructureSearch.Proposal(f,"trial");
        assertNull(IslandSearch.finish(x,y,f.expression(),p,EquationSearchDeadline.unlimited()));
    }
    @Test void completedCandidate() {
        var x=new double[20][1];
        var y=new double[20];
        for (int i=0;i<20;i++) y[i]=x[i][0]=i;
        var p=new StructureSearch.Proposal(ScientificFormula.input(0),"trial");
        assertSame(p,IslandSearch.finish(x,y,"x0",p,EquationSearchDeadline.afterMillis(0)));
    }
    @Test void timedOut() {
        assertNull(IslandSearch.find(new double[20][1],new double[20],new double[20],"",EquationSearchDeadline.afterMillis(0)));
    }
}
