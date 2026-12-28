package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;

/** Local quadratic or cubic regression, in scaled coordinates, for ranking
 * separability hypotheses. A small score is not a proof of separability. */
public final class LocalDifferential {
    private LocalDifferential() {}
    public record Estimate(double value,double dx,double dy,double dxx,double dxy,
            double dyy,double dxxx,double dxxy,double dxyy,double dyyy) {
        public double additiveError() {return Math.abs(dxy);}
        public double productError() {return Math.abs(value*dxy-dx*dy)/(Math.abs(value)+1e-12);}
    }

    /** At most 96 training rows. Locality weights times Huber residual weights.
     * Return null for a rank deficient design or an interrupted fit. */
    public static Estimate estimate(double[][] x,double[] y,int a,int b,int center,
                                    EquationSearchDeadline clock) {
        if(a==b || x.length!=y.length || x.length<20)return null;
        int n=Math.min(96,y.length),p=n>=32?10:6;
        double sx=0,sy=0;
        for(int i=0;i<n;i++) {
            sx=Math.max(sx,Math.abs(x[i][a]-x[center][a]));
            sy=Math.max(sy,Math.abs(x[i][b]-x[center][b]));
        }
        if(!(sx>0 && sy>0))return null;
        double[][] design=new double[n][];
        double[] local=new double[n],weights=new double[n],residual=new double[n];
        for(int i=0;i<n;i++) {
            double u=(x[i][a]-x[center][a])/sx,v=(x[i][b]-x[center][b])/sy;
            design[i]=new double[]{1,u,v,u*u,u*v,v*v,u*u*u,u*u*v,u*v*v,v*v*v};
            local[i]=1/(1+8*(u*u+v*v));
            weights[i]=local[i];
        }
        var coef=new double[10];
        for(int pass=0;pass<4;pass++) {
            if(clock.stopRequested())return null;
            var cols=new double[p][n];
            var target=new double[n];
            for(int i=0;i<n;i++) {
                target[i]=weights[i]*y[i];
                for(int j=0;j<p;j++)cols[j][i]=weights[i]*design[i][j];
            }
            var fit=IntervalCoefficientSearch.solve(cols,target);
            if(fit==null)return null;
            for(int j=0;j<p;j++)coef[j]=fit[j].center();
            for(int i=0;i<n;i++) {
                double err=y[i];
                for(int j=0;j<p;j++)err-=coef[j]*design[i][j];
                residual[i]=Math.abs(err);
            }
            double[] sorted=residual.clone();
            Arrays.sort(sorted);
            double s=Math.max(1e-14,2*sorted[n/2]);
            if(sorted[n-1]<=s)break;
            for(int i=0;i<n;i++)weights[i]=local[i]*Math.sqrt(Math.min(1,s/residual[i]));
        }
        return new Estimate(coef[0],coef[1]/sx,coef[2]/sy,2*coef[3]/sx/sx,
                coef[4]/sx/sy,2*coef[5]/sy/sy,6*coef[6]/sx/sx/sx,
                2*coef[7]/sx/sx/sy,2*coef[8]/sx/sy/sy,6*coef[9]/sy/sy/sy);
    }
}
