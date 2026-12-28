package de.regelsuche.math.algorithms.scientific;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SpectralSearchTest {
    @Test void fftScale() {
        var r=new java.util.Random(47);
        double avg=0;
        for(int rep=0;rep<100;rep++) {
            var x=new double[128][1];var y=new double[128];
            for(int i=0;i<128;i++)y[i]=Math.sin((x[i][0]=i)*Math.PI/16)+.01*r.nextGaussian();
            avg+=MeasurementNoise.estimate(x,y).spectral();
        }
        assertEquals(.01,avg/100,.001);
    }
    @Test void unevenGrid() {
        double[][] x={{1},{2},{4},{7},{11},{15}};
        var e=MeasurementNoise.estimate(x,new double[]{2,4,8,14,22,30});
        assertTrue(Double.isNaN(e.spectral()));
        assertEquals(0,e.local(),1e-12);
    }
    @Test void slope() {
        var s=MeasurementNoise.slope(2,8,3,.2);
        assertEquals(2,s.value());
        assertEquals(Math.sqrt(2)*.2/3,s.standardError(),1e-12);
    }
    @Test void affineNeighborhoods() {
        var random=new java.util.Random(712);
        double[][] x=new double[64][2];
        double[] y=new double[64];
        for(int i=0;i<64;i++)
            y[i]=3*(x[i][0]=random.nextDouble())-7*(x[i][1]=random.nextDouble())+1;
        var estimate=MeasurementNoise.estimate(x,y);
        assertEquals(0,estimate.local(),1e-12);
        assertTrue(Double.isNaN(estimate.spectral()));
    }
    @Test void suppliedGrammarAndCancellation() {
        var rule=ScientificFormula.input(0).sin().divide(ScientificFormula.input(1).cos());
        var engine=new SpectralSearch(java.util.List.of(rule));
        var random=new java.util.Random(819);
        double[][] x=new double[72][2];
        double[] y=new double[72],prior=new double[72];
        for(int i=0;i<72;i++) {
            x[i][0]=random.nextDouble()*4;
            x[i][1]=random.nextDouble();
            y[i]=rule.applyAsDouble(x[i])+.001*random.nextGaussian();
            prior[i]=x[i][0]+x[i][1];
        }
        String text="(x0+x1)+1+2-3+0+0";
        assertNull(engine.propose(x,y,prior,text,EquationSearchDeadline.afterMillis(0)));
        var result=engine.propose(x,y,prior,text,EquationSearchDeadline.afterMillis(1000));
        assertNotNull(result);
        assertEquals(rule.expression(),result.formula().expression());
    }
}
