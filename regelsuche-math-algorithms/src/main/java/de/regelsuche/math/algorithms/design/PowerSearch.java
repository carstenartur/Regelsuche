package de.regelsuche.math.algorithms.design;

import java.util.Arrays;

/**
 * Sequential maximization of x * response(x) on a known, strictly increasing
 * nonnegative grid. Only the caller can read the hidden responses.
 * One instance per experiment. The next measurement must be acknowledged.
 */
public final class PowerSearch {
    public enum Method { ADAPTIVE, UNIFORM, PERTURB_OBSERVE, INCREMENTAL, GOLDEN, SWARM,
        BAYES, SECTION_SCAN, GLOBAL_SPLIT, INTERVAL, HYBRID }

    private final double[] grid;
    private final Method method;
    private final int[] index;
    private final double[] x, y, power;
    private int size, best, pending = -1;
    private double step = .05;
    private double lo, hi = 1;
    private int left = -1, right = -1;
    private final int[] personal = {-1,-1,-1,-1};
    private final double[] velocity = new double[4];
    private int seed = 907;

    public PowerSearch(double[] grid, int budget, Method method) {
        if (budget < 2 || budget > grid.length || method == null) throw new IllegalArgumentException();
        this.grid = grid.clone();
        for (int j=0; j<grid.length; j++) {
            if (!Double.isFinite(grid[j]) || grid[j]<0 || (j>0 && grid[j]<=grid[j-1]))
                throw new IllegalArgumentException("Expected ascending voltage");
        }
        this.method = method;
        index = new int[budget];
        x = new double[budget];
        y = new double[budget];
        power = new double[budget];
    }

    /** Return a distinct grid index, or -1 when the budget is spent. */
    public int next() {
        if (size == x.length) return -1;
        if (pending >= 0) return pending;
        double target = switch (method) {
            case ADAPTIVE -> adaptive();
            case UNIFORM -> (size+.5)/x.length;
            case PERTURB_OBSERVE, INCREMENTAL -> hill();
            case GOLDEN -> golden();
            case SWARM -> swarm();
            case BAYES -> bayes();
            case SECTION_SCAN -> size<6 ? .8*(size+1)/6 : refine();
            case GLOBAL_SPLIT -> size<5 ? .1+.2*size : refine();
            case INTERVAL -> interval();
            case HYBRID -> hybrid();
        };
        double v = grid[0]+Math.clamp(target,0,1)*span();
        int b = Arrays.binarySearch(grid,v);
        if (b<0) b=-b-1;
        int a=b-1;
        while (a>=0 && used(a)) a--;
        while (b<grid.length && used(b)) b++;
        pending = a<0 || (b<grid.length && grid[b]-v < v-grid[a]) ? b : a;
        return pending;
    }

    public void observe(double response) {
        if (pending<0) throw new IllegalStateException("Call next first");
        double p = grid[pending]*response;
        if (!Double.isFinite(p) || !Double.isFinite(response)) throw new IllegalArgumentException();
        index[size]=pending;
        x[size]=(grid[pending]-grid[0])/span();
        y[size]=response;
        power[size]=p;
        if (p>power[best]) best=size;
        pending=-1;
        size++;
    }

    public int bestIndex() {
        if (size==0) throw new IllegalStateException();
        return index[best];
    }

    private double span() { return grid[grid.length-1]-grid[0]; }

    private boolean used(int k) {
        for (int j=0;j<size;j++) if (index[j]==k) return true;
        return false;
    }

    private int neighbour(int k, int direction) {
        int result=-1;
        for (int j=0;j<size;j++)
            if ((x[j]-x[k])*direction>0 && (result<0 || (x[j]-x[result])*direction<0)) result=j;
        return result;
    }

    // Potential upper bound only for stationary non-increasing response.
    private double interval() {
        if (size==0) return 0;
        double score=Double.NEGATIVE_INFINITY, point=.5;
        for (int j=0;j<size;j++) {
            int r=neighbour(j,1);
            int end=r<0 ? grid.length-1 : index[r]-1;
            double bound=grid[end]*Math.max(0,y[j]);
            if (end>index[j] && bound>score) {
                score=bound;
                point=(x[j]+(r<0 ? 1 : x[r]))/2;
            }
        }
        return point;
    }

    // Probe plausible knees, split an unresolved interval if it can
    // plausibly contain a second peak, then fit a local quadratic.
    private double adaptive() {
        if (size<5) return .22+.18*size;
        if (size==5 || size==6) {
            double score=power[best]*1.05, target=-1;
            for (int j=0;j<size;j++) {
                int r=neighbour(j,1);
                if (r<0 || x[r]-x[j]<.12) continue;
                double bound=grid[index[r]]*y[j];
                double estimate=.45*bound+.55*Math.max(power[j],power[r]);
                if (estimate>score) {
                    score=estimate;
                    target=x[j]+.48*(x[r]-x[j]);
                }
            }
            if (target>=0) return target;
        }
        return refine();
    }

    // Use the global interval priority until there is evidence of a single
    // broad knee. For multiple knees reserve one probe for local fitting.
    private double hybrid() {
        if (size < 4) return interval();
        boolean plateau = y[0] > 0 && y[1] >= .92 * y[0] && y[2] >= .80 * y[0];
        if (!plateau && size < 9) return interval();
        if (neighbour(best, -1) < 0 || neighbour(best, 1) < 0) return interval();
        return refine();
    }

    private double refine() {
        int l=neighbour(best,-1), r=neighbour(best,1);
        double a=l<0 ? 0 : x[l], b=r<0 ? 1 : x[r], m=x[best];
        if (l>=0 && r>=0) {
            double up=(power[best]-power[l])/(m-a);
            double down=(power[best]-power[r])/(b-m);
            if (up+down>0) {
                double vertex=(m+b-(b-a)*down/(up+down))/2;
                if (Math.abs(vertex-m)>.025*(b-a)) return vertex;
            }
        }
        return m+.382*(m-a>b-m ? a-m : b-m);
    }

    private double hill() {
        if (size==0) return .78;
        int j=size-1;
        if (j>0) {
            double slope=(power[j]-power[j-1])/(x[j]-x[j-1]);
            if (method==Method.INCREMENTAL)
                slope=y[j]+grid[index[j]]*(y[j]-y[j-1])/(grid[index[j]]-grid[index[j-1]]);
            if (step*slope<=0) step=-step*.5;
        }
        if (x[j]+step>1 || x[j]+step<0) step=-step*.5;
        return x[j]+step;
    }

    private double golden() {
        double g=(Math.sqrt(5)-1)/2;
        if (size==0) return 1-g;
        if (size==1) { left=0; right=1; return g; }
        if (power[left]<power[right]) {
            lo=x[left]; left=right; right=size;
            return lo+g*(hi-lo);
        }
        hi=x[right]; right=left; left=size;
        return hi-g*(hi-lo);
    }

    private double random() {
        seed=(seed*1664525+1013904223);
        return (seed>>>1)/2147483648.0;
    }

    private double swarm() {
        int k=size%4, j=size-4;
        if (j<0) {
            velocity[k]=.14*(random()-.5);
            return (k+.5)/4;
        }
        if (personal[k]<0 || power[j]>power[personal[k]]) personal[k]=j;
        velocity[k]=.65*velocity[k]+1.5*random()*(x[personal[k]]-x[j])+1.5*random()*(x[best]-x[j]);
        return x[j]+velocity[k];
    }

    private static double kernel(double a,double b) {
        double d=(a-b)/.14;
        return Math.exp(-.5*d*d);
    }

    // Gaussian process with RBF covariance, triangular solves and UCB.
    private double bayes() {
        if (size<3) return .2+.3*size;
        double[][] lower=new double[size][size];
        double[] scaled=new double[size], cross=new double[size];
        for (int j=0;j<size;j++) {
            scaled[j]=power[j]/Math.max(1e-12,power[best])-.5;
            for (int k=0;k<=j;k++) {
                double v=kernel(x[j],x[k]);
                for (int t=0;t<k;t++) v-=lower[j][t]*lower[k][t];
                lower[j][k]=k==j ? Math.sqrt(v+1e-6) : v/lower[k][k];
                if (k<j) scaled[j]-=lower[j][k]*scaled[k];
            }
            scaled[j]/=lower[j][j];
        }
        double score=Double.NEGATIVE_INFINITY, point=0;
        for (int k=0;k<=256;k++) {
            double u=k/256.0, mean=.5, variance=1;
            for (int j=0;j<size;j++) {
                double v=kernel(u,x[j]);
                for (int t=0;t<j;t++) v-=lower[j][t]*cross[t];
                cross[j]=v/lower[j][j];
                mean+=cross[j]*scaled[j];
                variance-=cross[j]*cross[j];
            }
            double value=mean+.55*Math.sqrt(Math.max(0,variance));
            if (value>score) { score=value; point=u; }
        }
        return point;
    }
}
