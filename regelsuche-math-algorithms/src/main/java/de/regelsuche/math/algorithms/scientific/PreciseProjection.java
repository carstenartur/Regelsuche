package de.regelsuche.math.algorithms.scientific;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Small decimal least squares systems after a binary64 screen. Columns include the intercept. */
final class PreciseProjection {
    private static final MathContext MC=new MathContext(64,RoundingMode.HALF_EVEN);
    private PreciseProjection() {}

    static double[] solve(double[][] columns,double[] target,EquationSearchDeadline deadline) {
        int n=columns.length;
        if (n==0 || n>12 || target.length<=n) return null;
        BigDecimal[][] a=new BigDecimal[n][n+1];
        for (var row:a) java.util.Arrays.fill(row,BigDecimal.ZERO);
        BigDecimal[] v=new BigDecimal[n+1];
        for (int i=0;i<target.length;i++) {
            if (deadline.stopRequested()) return null;
            for (int j=0;j<=n;j++) {
                double d=j==n ? target[i] : columns[j][i];
                if (!Double.isFinite(d)) return null;
                v[j]=BigDecimal.valueOf(d);
            }
            for (int j=0;j<n;j++) for (int k=j;k<=n;k++)
                a[j][k]=a[j][k].add(v[j].multiply(v[k],MC),MC);
        }
        for (int j=0;j<n;j++) for (int k=0;k<j;k++) a[j][k]=a[k][j];
        if (!eliminate(a)) return null;
        double[] out=new double[n];
        for (int i=n-1;i>=0;i--) {
            var sum=a[i][n];
            for (int j=i+1;j<n;j++) sum=sum.subtract(a[i][j].multiply(v[j],MC),MC);
            v[i]=sum.divide(a[i][i],MC);
            out[i]=v[i].doubleValue();
            if (!Double.isFinite(out[i])) return null;
        }
        return out;
    }

    private static boolean eliminate(BigDecimal[][] a) {
        int n=a.length;
        for (int j=0;j<n;j++) {
            int pivot=j;
            for (int k=j+1;k<n;k++) if (a[k][j].abs().compareTo(a[pivot][j].abs())>0) pivot=k;
            var tmp=a[j]; a[j]=a[pivot]; a[pivot]=tmp;
            if (a[j][j].signum()==0) return false;
            for (int k=j+1;k<n;k++) {
                var factor=a[k][j].divide(a[j][j],MC);
                for (int l=j;l<=n;l++) a[k][l]=a[k][l].subtract(a[j][l].multiply(factor,MC),MC);
            }
        }
        return true;
    }
}
