package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.numeric.RadixTwoFourier;
import java.util.Arrays;

/** Phase starts only. Every returned equation is fitted against the original timestamps. */
final class CarrierAnalysis {
    static final double TAU=2*Math.PI;
    private static final int GRID=256;
    private static final int WINDOWS=17;
    private CarrierAnalysis() {}

    record Trace(double[] time,double[] phase,double[] locked,double[] ridge,
                 double primary,double secondary,int reassigned,int narrow) {}

    /** Linear interpolation of a sorted scalar graph, for initialisation only. */
    static double[] sample(double[] x,double[] y) {
        double[] a=new double[GRID];
        int j=1;
        for (int i=0;i<GRID;i++) {
            double u=(double)i/GRID;
            while (j<x.length-1 && x[j]<u) j++;
            a[i]=y[j-1]+(y[j]-y[j-1])*((u-x[j-1])/(x[j]-x[j-1]));
        }
        return a;
    }

    private static double[] quadrature(double[] y) {
        double[] real=y.clone(),im=new double[GRID];
        RadixTwoFourier.forward(real,im);
        for (int i=0;i<GRID;i++) {
            int sign=i==0 || i==GRID/2 ? 0 : i<GRID/2 ? 1 : -1;
            double r=real[i];
            real[i]=sign*im[i];
            im[i]=sign*r;
        }
        RadixTwoFourier.forward(real,im);
        for (int i=0;i<GRID;i++) real[i]/=GRID;
        return real;
    }

    /** Gaussian STFT and its centre derivative. Reassign positive-frequency coefficients
     * by Im(dS/S)/(2 pi). Frequency is in cycles over the fitted interval. */
    private static int squeeze(double[] y,int center,double sigma,double[] bins) {
        double[] re=new double[GRID],im=new double[GRID],dr=new double[GRID],di=new double[GRID];
        for (int i=0;i<GRID;i++) {
            double d=(i-center)/sigma;
            re[i]=Math.exp(-.5*d*d)*y[i];
            dr[i]=re[i]*d*GRID/sigma;
        }
        RadixTwoFourier.forward(re,im);
        RadixTwoFourier.forward(dr,di);
        double max=0;
        for (int k=1;k<GRID/2;k++) max=Math.max(max,re[k]*re[k]+im[k]*im[k]);
        double[] real=new double[bins.length],imag=new double[bins.length];
        int count=0;
        for (int k=1;k<GRID/2;k++) {
            double power=re[k]*re[k]+im[k]*im[k];
            if (power<=max*.015 || power==0) continue;
            double f=k+(di[k]*re[k]-dr[k]*im[k])/(TAU*power);
            if (!(f>=1 && f<GRID/2-1)) continue;
            int bin=(int)Math.round(4*f);
            double angle=TAU*k*center/GRID;
            real[bin]+=re[k]*Math.cos(angle)-im[k]*Math.sin(angle);
            imag[bin]+=im[k]*Math.cos(angle)+re[k]*Math.sin(angle);
            count++;
        }
        for (int i=0;i<bins.length;i++) bins[i]=Math.hypot(real[i],imag[i])/sigma;
        return count;
    }

    private static int peak(double[] bins,double prior,int excluded) {
        double best=0;
        int at=0;
        for (int i=4;i<bins.length;i++) {
            if (excluded>0 && Math.abs(i-excluded)<12) continue;
            double distance=prior==0 ? 0 : (i/4.-prior)/5;
            double value=bins[i]/(1+distance*distance);
            if (value>best) { best=value; at=i; }
        }
        return at;
    }

    static Trace measure(double[] y,EquationSearchDeadline deadline) {
        double[] q=quadrature(y),raw=new double[GRID],locked=new double[GRID],t=new double[GRID];
        double[] ridge=new double[WINDOWS],second=new double[WINDOWS];
        double[] rough=new double[WINDOWS];
        for (int j=0;j<WINDOWS;j++) {
            int center=8+15*j;
            double slope=0,power=0;
            for (int i=center-7;i<=center+7;i++) {
                double d=q[i]*y[i-1]-q[i-1]*y[i],b=y[i]*y[i-1]+q[i]*q[i-1];
                double w=Math.hypot(d,b);
                power+=w;
                slope+=w*Math.atan2(d,b);
            }
            rough[j]=slope*GRID/(TAU*Math.max(1e-20,power));
        }
        int moved=0,narrow=0;
        double[] bins=new double[4*GRID/2];
        for (int j=0;j<WINDOWS;j++) {
            if (deadline.stopRequested()) return null;
            double variation=Math.abs(rough[Math.min(j+1,WINDOWS-1)]-rough[Math.max(j-1,0)]);
            double sigma=Math.max(6,Math.min(22,24/Math.sqrt(1+variation)));
            if (sigma<14) narrow++;
            moved+=squeeze(y,8+15*j,sigma,bins);
            int k=peak(bins,j==0?0:ridge[j-1],0);
            ridge[j]=k/4.;
            second[j]=peak(bins,j==0?0:second[j-1],k)/4.;
        }
        // Second-order digital PLL. Limit the phase detector near envelope nulls.
        double theta=Math.atan2(q[0],y[0]),omega=TAU*ridge[0]/GRID;
        double mean=0;
        for (int i=0;i<GRID;i++) mean+=Math.hypot(y[i],q[i])/GRID;
        for (int i=0;i<GRID;i++) {
            t[i]=(double)i/GRID;
            double angle=Math.atan2(q[i],y[i]);
            raw[i]=i==0 ? angle : raw[i-1]+Math.IEEEremainder(angle-raw[i-1],TAU);
            if (i>0) theta+=omega;
            double confidence=Math.min(1,Math.hypot(q[i],y[i])/Math.max(1e-20,.35*mean));
            double e=Math.IEEEremainder(angle-theta,TAU)*confidence;
            omega=Math.clamp(omega+.065*e,0.,Math.PI);
            theta+=.46*e;
            locked[i]=theta;
        }
        double[] integrated=new double[GRID];
        for (int i=1;i<GRID;i++) {
            double index=Math.clamp((i-8)/15.,0.,WINDOWS-1.);
            int j=Math.min(WINDOWS-2,(int)index);
            integrated[i]=integrated[i-1]+TAU*(ridge[j]+(index-j)*(ridge[j+1]-ridge[j]))/GRID;
        }
        Arrays.sort(ridge);
        Arrays.sort(second);
        return new Trace(t,raw,locked,integrated,ridge[WINDOWS/2],second[WINDOWS/2],moved,narrow);
    }
}
