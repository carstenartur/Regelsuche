package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Comparator;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Compare the same two derivatives at three different data neighborhoods. */
public final class RegionalLaws {
    private RegionalLaws(){}
    public record Evidence(int regions,double additive,double product) {}
    public static Evidence estimate(double[][] x,double[] y,int a,int b,EquationSearchDeadline clock) {
        if(x.length<24)return new Evidence(0,0,0);
        double sum=0,product=0;
        int count=0;
        for(int center:new int[]{0,x.length/3,2*x.length/3}) {
            if(clock.stopRequested())break;
            int n=Math.min(40,x.length);
            Integer[] order=new Integer[x.length];
            double[] distance=new double[x.length];
            for(int i=0;i<x.length;i++){
                order[i]=i;
                distance[i]=Math.hypot(x[i][a]-x[center][a],x[i][b]-x[center][b]);
            }
            Arrays.sort(order,Comparator.comparingDouble(i->distance[i]));
            double[][] local=new double[n][];
            double[] obs=new double[n];
            for(int j=0;j<n;j++){local[j]=x[order[j]];obs[j]=y[order[j]];}
            var e=LocalDifferential.estimate(local,obs,a,b,0,clock);
            if(e==null)continue;
            double av=e.additiveError(),pv=e.productError();
            if(Double.isFinite(av+pv)){
                count++;sum+=av/(av+pv+1e-12);product+=pv/(av+pv+1e-12);
            }
        }
        return new Evidence(count,sum/Math.max(1,count),product/Math.max(1,count));
    }

    /** Solve the constant-coefficient recurrence for exp(k*x) plus a
     * polynomial of degree zero or one. Repeated inputs are not independent. */
    static ScientificFormula exponential(double[][] x,double[] y,int axis) {
        var unique=new java.util.TreeMap<Double,Double>();
        for(int i=0;i<x.length;i++) {
            var old=unique.put(x[i][axis],y[i]);
            if(old!=null && old.doubleValue()!=y[i])return null;
        }
        if(unique.size()<4)return null;
        double[] t=unique.keySet().stream().mapToDouble(Double::doubleValue).toArray();
        double[] v=unique.values().stream().mapToDouble(Double::doubleValue).toArray();
        double h=t[1]-t[0];
        if(!(h>0))return null;
        for(int i=2;i<t.length;i++)if(Math.abs(t[i]-t[i-1]-h)>1e-9*h)return null;
        double d0=v[2]-2*v[1]+v[0],d1=v[3]-2*v[2]+v[1];
        double ratio=d1/d0;
        if(!(ratio>0) || Math.abs(ratio-1)<1e-7)return null;
        double k=Math.pow(ratio,1/h);
        if(!(k>0)||!Double.isFinite(k))return null;
        double amp=d0/((ratio-1)*(ratio-1));
        double slope=(v[1]-v[0]-amp*(ratio-1))/h;
        double shift=v[0]-amp-slope*t[0];
        var base=SeparableFit.rational(k);
        if(base==null)return null;
        var u=input(axis);
        var law=SeparableFit.scale(base.pow(u),amp/Math.pow(k,t[0]));
        if(law==null)return null;
        if(Math.abs(slope)>1e-8){
            var trend=SeparableFit.scale(u,slope);
            if(trend==null)return null;
            law=law.add(trend);
        }
        return SeparableFit.shift(law,shift);
    }

    /** f'' + w^2 f = 0 on an equally spaced grid implies
     * f[i-1]+f[i+1] = 2 cos(w*h) f[i]. Fit sine and cosine jointly. */
    static ScientificFormula oscillator(double[][] x,double[] y,int axis) {
        if(y.length<8)return null;
        double h=x[1][axis]-x[0][axis];
        if(Math.abs(h)<1e-12)return null;
        double num=0,den=0;
        for(int i=1;i<y.length-1;i++){
            if(Math.abs(x[i+1][axis]-x[i][axis]-h)>1e-8*Math.abs(h))return null;
            num+=y[i]*(y[i+1]+y[i-1]);
            den+=2*y[i]*y[i];
        }
        double w=Math.acos(num/den)/Math.abs(h);
        var angle=SeparableFit.scale(input(axis),w);
        if(angle==null || !(w>0))return null;
        return SeparableFit.fit(x,y,angle.sin(),angle.cos(),false).model();
    }
}
