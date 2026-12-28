package de.regelsuche.math.algorithms.scientific;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LinkageSearchTest {
    private final LinkageSearch engine=new LinkageSearch(8192,4721);
    @Test void mineExamples() {
        var u=ScientificFormula.input(0);
        var v=ScientificFormula.input(1);
        var learned=new LinkageSearch(java.util.List.of(u.log().multiply(v.sqrt()),u.sin().add(v.cos())));
        assertEquals(2,learned.productionCount());
    }
    @Test void learns() {
        assertTrue(engine.productionCount()>250);
        assertEquals(5,engine.linkedMask());
    }
    @Test void recoverPower() {
        var x=new double[40][1];
        var y=new double[40];
        for (int i=0;i<40;i++) y[i]=Math.pow(3*(x[i][0]=i%8)+2,4)+(i%3-1)*.01;
        var p=engine.propose(x,y,new double[40],EquationSearchDeadline.unlimited());
        assertEquals(Math.pow(32,4),p.formula().applyAsDouble(new double[]{10}));
    }
    @Test void recoverGeometric() {
        var x=new double[40][1];
        var y=new double[40];
        for (int i=0;i<40;i++) y[i]=2*Math.pow(3,x[i][0]=i%8)+7+(i%3-1)*.01;
        var p=engine.propose(x,y,new double[40],EquationSearchDeadline.unlimited());
        assertEquals(2*Math.pow(3,10)+7,p.formula().applyAsDouble(new double[]{10}));
    }
}
