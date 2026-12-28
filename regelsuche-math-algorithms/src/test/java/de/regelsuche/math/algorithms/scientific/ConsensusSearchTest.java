package de.regelsuche.math.algorithms.scientific;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class ConsensusSearchTest {
    @Test void sparseAndContradictory() {
        var info=ConsensusSearch.assess(new double[][]{{1},{1},{2}},new double[]{1,2,3});
        assertTrue(info.contradictory());
        assertEquals(2,info.distinct());
    }
    @Test void transfer() {
        var f=input(0).add(literal(1)).pow(literal(5));
        var s=new ConsensusSearch(List.of(f));
        double[][] x=new double[12][1];
        double[] y=new double[12];
        for (int i=0;i<12;i++) y[i]=Math.pow(2*(x[i][0]=i)+3,5);
        var result=s.select(x,y,List.of("0"),List.of(new double[12]),EquationSearchDeadline.unlimited());
        assertEquals("grammar",result.stage());
        assertEquals(Math.pow(33,5),result.formula().applyAsDouble(new double[]{15}));
        assertNull(new ConsensusSearch(List.of()).select(x,y,List.of("0"),List.of(new double[12]),EquationSearchDeadline.unlimited()).formula());
    }
    @Test void affineBackground() {
        var engine=new ConsensusSearch(List.of(literal(2).pow(input(0)).add(input(0))));
        double[][] x=new double[15][1];
        double[] y=new double[15];
        for (int i=0;i<15;i++) y[i]=3*Math.pow(4,x[i][0]=i)+2*i-5;
        var p=engine.select(x,y,List.of("0"),List.of(new double[15]),EquationSearchDeadline.unlimited());
        assertEquals("recurrence",p.stage());
        assertEquals(3*Math.pow(4,17)+29,p.formula().applyAsDouble(new double[]{17}));
    }
    @Test void recoverAlternative() {
        var s=new ConsensusSearch(List.of());
        double[][] x=new double[12][1];
        double[] y=new double[12],v=new double[12];
        for (int i=0;i<12;i++) v[i]=(y[i]=Math.sin(x[i][0]=i+.3))*1.000001;
        var r=s.select(x,y,List.of("1.000001*sin(x0)","sin(x0)"),List.of(v,y),EquationSearchDeadline.unlimited());
        assertEquals("consensus",r.stage());
    }
}
