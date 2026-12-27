package de.regelsuche.math.algorithms.scientific;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaveSearchTest {
    @Test void unevenAndResidual() {
        var random=new java.util.Random(712);
        double[][] x=new double[70][1];
        double[] y=new double[70],p=new double[70],s=new double[70],c=new double[70];
        for(int i=0;i<70;i++){
            double t=x[i][0]=random.nextDouble()*4;
            p[i]=8*t;s[i]=Math.sin(13*t);c[i]=Math.cos(13*t);
            y[i]=p[i]+s[i]+random.nextGaussian()*.001;
        }
        assertEquals(1,WaveSearch.power(s,s,c),1e-10);
        var engine=new WaveSearch();
        assertNull(engine.propose(x,y,p,"8*x0",EquationSearchDeadline.afterMillis(0)));
        var result=engine.propose(x,y,p,"8*x0",EquationSearchDeadline.afterMillis(1000));
        assertNotNull(result);
        for(int i=0;i<70;i++)assertEquals(p[i]+s[i],result.formula().applyAsDouble(x[i]),1e-9);
    }
    @Test void graphAndOrder() {
        double[][] x=new double[80][2];
        double[] y=new double[80],p=new double[80];
        for(int i=0;i<80;i++){x[i][0]=i%10;x[i][1]=i/10;y[i]=x[i][0];}
        var profile=WaveSearch.profile(x,y,p);
        assertEquals(WaveSearch.Noise.CORRELATED,profile.noise());
        assertTrue(profile.graphEnergy()<.1);
        assertEquals(WaveSearch.Noise.UNRESOLVED,WaveSearch.profile(x,y,y).noise());
    }
    @Test void planeWithoutMarginalPeak() {
        var random=new java.util.Random(904);
        double[][] x=new double[82][2];
        double[] y=new double[82];
        for(int i=0;i<82;i++){
            x[i][0]=random.nextDouble()*6;x[i][1]=random.nextDouble()*6;
            y[i]=Math.sin(3*x[i][0]-7*x[i][1]);
        }
        var result=new WaveSearch().propose(x,y,new double[82],"0",EquationSearchDeadline.afterMillis(1000));
        assertNotNull(result);
        for(int i=0;i<82;i++)assertEquals(y[i],result.formula().applyAsDouble(x[i]),1e-10);
    }
    @Test void varyingScaleAndInteriorPole() {
        double[][] x=new double[64][2];
        double[] y=new double[64],p=new double[64];
        for(int i=0;i<64;i++){
            p[i]=i+1;y[i]=p[i]*(i%2==0?1.1:.9);
            x[i][0]=i-31.5;x[i][1]=i*.17;
        }
        assertEquals(WaveSearch.Noise.MULTIPLICATIVE,WaveSearch.profile(x,y,p).noise());
        for(int i=0;i<64;i++)y[i]=Math.sin(x[i][1])/x[i][0];
        assertNull(new WaveSearch().propose(x,y,p,"x0+32.5",EquationSearchDeadline.afterMillis(1000)));
    }
}
