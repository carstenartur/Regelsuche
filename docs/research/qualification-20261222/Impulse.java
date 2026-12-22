import de.regelsuche.math.algorithms.scientific.*;
import de.regelsuche.math.algorithms.scientific.DynamicResidualSearch.*;
import java.util.*;
public class Impulse {
    static Series series(int seed,boolean noise) {
        var random=new Random(seed);
        double[] x=new double[1024],y=x.clone();
        for(int i=1;i<x.length;i++){
            double v=x[i]=random.nextDouble(-1,1);
            y[i]=.6*v+v*v*v+.25*y[i-1];
        }
        if(noise) for(int i=27;i<y.length;i+=40)y[i]+=random.nextBoolean()?8:-8;
        return new Series(x,y);
    }
    public static void main(String[] args) {
        Predictor zero=(u,p)->new double[u.length];
        for(int i=0;i<20;i++) for(boolean noisy:new boolean[]{false,true}){
            var fit=series(3*i,noisy);
            var val=series(3*i+1,false);
            var test=series(3*i+2,false);
            for(var arm:List.of(Library.NONLINEAR,Library.ROBUST_NONLINEAR)){
                var chosen=DynamicResidualSearch.select(zero,List.of(fit),List.of(val),new Budget(50,1024,8,12),arm).orElseThrow();
                System.out.println(i+" "+noisy+" "+arm+" "+Dynamics.rmse(chosen.model(),test));
            }
        }
    }
}
