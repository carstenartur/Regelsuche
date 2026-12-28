package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Comparator;

/** Scale estimates assume additive noise. Curvature and colored spectra can bias them. */
public final class MeasurementNoise {
    private MeasurementNoise() {}
    public record Estimate(double local,double spectral) {
        public double sigma() { return Double.isFinite(spectral) ? spectral : local; }
    }
    public record Slope(double value,double standardError) {}

    /** A secant estimates the directional derivative at the midpoint. */
    public static Slope slope(double a,double b,double distance,double sigma) {
        if (!(distance>0) || !(sigma>=0)) throw new IllegalArgumentException();
        return new Slope((b-a)/distance,Math.sqrt(2)*sigma/distance);
    }

    public static Estimate estimate(double[][] x,double[] y) {
        EquationCandidateContext.checkObservations(x,y);
        if (x.length<6) return new Estimate(Double.NaN,Double.NaN);
        if (x[0].length!=1) return new Estimate(local(x,y),Double.NaN);
        Integer[] order=new Integer[x.length];
        Arrays.setAll(order,i->i);
        Arrays.sort(order,Comparator.comparingDouble(i->x[i][0]));
        double[] v=new double[x.length],diff=new double[x.length-2];
        double step=(x[order[x.length-1]][0]-x[order[0]][0])/(x.length-1);
        boolean regular=step>0;
        int n=0;
        for (int i=0;i<x.length;i++) {
            v[i]=y[order[i]];
            if(i==0) continue;
            double h=x[order[i]][0]-x[order[i-1]][0];
            regular &= Math.abs(h-step)<1e-7*step;
            if (i<2) continue;
            double g=x[order[i-1]][0]-x[order[i-2]][0];
            if (h<=0 || g<=0) continue;
            double w=h/(g+h);
            diff[n++]=Math.abs(v[i-1]-w*v[i-2]-(1-w)*v[i])/Math.sqrt(1+w*w+(1-w)*(1-w));
        }
        return new Estimate(median(diff,n)/.6744897501960817,regular && y.length>=32 ? floor(v) : Double.NaN);
    }

    private static double median(double[] a,int n) {
        if (n==0) return Double.NaN;
        Arrays.sort(a,0,n);
        return .5*a[n/2]+.5*a[(n-1)/2];
    }

    // Orthogonal projection removes the local affine trend. Normalize
    // residuals by sqrt(1-leverage) before a robust pooled scale estimate.
    private static double local(double[][] x,double[] y) {
        int d=x[0].length,n=x.length,k=Math.min(n,2*d+5);
        if(k<=d+1)return Double.NaN;
        double[] range=new double[d];
        for(int j=0;j<d;j++) {
            double lo=x[0][j],hi=lo;
            for(var row:x){lo=Math.min(lo,row[j]);hi=Math.max(hi,row[j]);}
            range[j]=hi==lo?1:hi-lo;
        }
        double[] residual=new double[n];
        int size=0;
        int[] idx=new int[k];
        double[] distances=new double[k];
        double[][] q=new double[d+1][k];
        for(int i=0;i<n;i++) {
            nearest(x,range,i,idx,distances);
            if(idx[0]!=i)continue;
            double error=localError(x,y,range,i,idx,q);
            if(!Double.isNaN(error))residual[size++]=error;
        }
        return median(residual,size)/.6744897501960817;
    }

    // Unnormalized radix-2 FFT. For Gaussian white noise the interior
    // squared modulus has median log(2)*sigma²*sum(window²).
    private static double floor(double[] values) {
        int n=Integer.highestOneBit(values.length);
        double[] re=new double[n],im=new double[n];
        double energy=0;
        for(int i=0;i<n;i++) {
            double w=.5-.5*Math.cos(2*Math.PI*i/n);
            double t=(double)i/(n-1);
            re[Integer.reverse(i) >>> (32-Integer.numberOfTrailingZeros(n))]=
                    (values[i]-(1-t)*values[0]-t*values[n-1])*w;
            energy+=w*w;
        }
        for(int m=2;m<=n;m*=2)for(int j=0;j<m/2;j++) {
            double c=Math.cos(2*Math.PI*j/m),s=-Math.sin(2*Math.PI*j/m);
            for(int a=j;a<n;a+=m) {
                int b=a+m/2;
                double u=c*re[b]-s*im[b],v=s*re[b]+c*im[b];
                re[b]=re[a]-u;im[b]=im[a]-v;re[a]+=u;im[a]+=v;
            }
        }
        double[] power=new double[n/4];
        for(int i=n/4;i<n/2;i++)power[i-n/4]=re[i]*re[i]+im[i]*im[i];
        return Math.sqrt(median(power,power.length)/(energy*Math.log(2)));
    }

    private static void nearest(double[][] x,double[] range,int i,int[] idx,double[] distances) {
        int n=x.length,d=range.length,k=idx.length;
        Arrays.fill(distances,Double.POSITIVE_INFINITY);
        for (int h=0;h<n;h++) {
            double dist=0;
            for(int j=0;j<d;j++){double z=(x[h][j]-x[i][j])/range[j];dist+=z*z;}
            if (dist>=distances[k-1]) continue;
            int p=k-1;
            while(p>0 && dist<distances[p-1]) {
                distances[p]=distances[p-1];idx[p]=idx[p-1];p--;
            }
            distances[p]=dist;idx[p]=h;
        }
    }

    private static double localError(double[][] x,double[] y,double[] range,int i,int[] idx,double[][] q) {
        int d=range.length,k=idx.length;
        double e=0,leverage=0;
        for(int j=0;j<=d;j++) {
            var a=q[j];
            for(int h=0;h<k;h++) a[h]=j==0?1:(x[idx[h]][j-1]-x[i][j-1])/range[j-1];
            for(int r=0;r<j;r++) {
                double dot=0;
                for(int h=0;h<k;h++)dot+=a[h]*q[r][h];
                for(int h=0;h<k;h++)a[h]-=dot*q[r][h];
            }
            double norm=0;
            for(double v:a)norm+=v*v;
            if(norm<1e-20){Arrays.fill(a,0);continue;}
            norm=Math.sqrt(norm);
            double fit=0;
            for(int h=0;h<k;h++)fit+=(a[h]/=norm)*(y[idx[h]]-y[i]);
            e-=a[0]*fit;leverage+=a[0]*a[0];
        }
        return leverage<.99 ? Math.abs(e)/Math.sqrt(1-leverage) : Double.NaN;
    }
}
