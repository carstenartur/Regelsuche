package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Compact compositions and sparse expressions inferred from observed columns.
 * Anchor rows only screen models. All accepted expressions replay every observation. */
final class ComposedSearch {
    private final double[][] x;
    private final double[] y,prior;
    private final EquationSearchDeadline deadline;
    private int j,lo,hi,mid,fourth;
    private boolean integers,discrete,fifth;
    private String source="none";
    String source() { return source; }
    private static final int MAX_ATOMS=30;

    ComposedSearch(double[][] x,double[] y,double[] prior,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.prior=prior;
        this.deadline=deadline;
    }

    ScientificFormula search() {
        if (x[0].length>MAX_INPUTS || x[0].length==0 || deadline.stopRequested()) return null;
        integers=true;
        boolean solved=true;
        for (int i=0;i<y.length;i++) {
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i]) || x[i].length!=x[0].length) return null;
            integers &= y[i]==Math.rint(y[i]);
            solved &= close(prior[i],y[i]);
        }
        if (solved) return null;
        for (j=0;j<x[0].length;j++) {
            if (deadline.stopRequested()) return null;
            if (!anchors()) continue;
            var found=searchCoordinate();
            if (found!=null) return found;
        }
        return null;
    }

    private static boolean close(double v,double target) {
        return Double.isFinite(v) && Math.abs(v-target)<=1e-11*Math.max(1,Math.abs(target));
    }

    private boolean anchors() {
        lo=hi=0;
        discrete=true;
        for (int i=0;i<y.length;i++) {
            double u=x[i][j];
            if (!Double.isFinite(u) || Math.abs(u)>1e6) return false;
            discrete &= u==Math.rint(u);
            if (u<x[lo][j]) lo=i;
            if (u>x[hi][j]) hi=i;
        }
        if (lo==hi || y[lo]==y[hi]) return false;
        mid=fourth=-1;
        double center=(x[lo][j]+x[hi][j])/2;
        for (int i=0;i<y.length;i++) {
            double u=x[i][j];
            if (u==x[lo][j] || u==x[hi][j]) continue;
            if (mid<0 || Math.abs(u-center)<Math.abs(x[mid][j]-center)) mid=i;
        }
        if (mid<0) return false;
        fifth=false;
        for (int i=0;i<y.length;i++) {
            double u=x[i][j];
            if (u!=x[lo][j] && u!=x[hi][j] && u!=x[mid][j]) {
                if (fourth<0) fourth=i;
                else if (x[fourth][j]!=u) { fifth=true; break; }
            }
        }
        return true;
    }

    private boolean monotoneRange() {
        if (!fifth) return false;
        double lower=Math.min(y[lo],y[hi]),upper=Math.max(y[lo],y[hi]);
        if (upper-lower<1e-8*Math.max(1,Math.max(Math.abs(lower),Math.abs(upper)))) return false;
        for (double v:y) if (v<lower || v>upper) return false;
        return true;
    }

    // Profile the discrete exponent, then update both inner parameters
    // together by damped Gauss-Newton in the original response coordinates.
    // Only the fitting fold determines the proposal. The held-out fold can veto.
    private static double intPower(double x,int k) {
        double product=1;
        while (k>0) {
            if ((k&1)!=0) product*=x;
            x*=x;
            k>>=1;
        }
        return product;
    }

    private ScientificFormula refinePower() {
        double peak=0;
        int left=1,right=1;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            if (!(y[i]>0)) return null;
            if (x[i][j]<x[left][j]) left=i;
            if (x[i][j]>x[right][j]) right=i;
            peak=Math.max(peak,y[i]);
        }
        double x0=x[left][j],width=x[right][j]-x0;
        if (width<3 || y[right]<.9*peak || y[left]>.7*peak) return null;
        return estimatePower(left,right,x0,width,peak);
    }

    private boolean replay(ScientificFormula f) {
        for (int i=0;i<y.length;i++) if (!close(f.applyAsDouble(x[i]),y[i])) return false;
        return true;
    }

    private static double root(double z,int k) {
        return z<0 && (k&1)==0 ? Double.NaN : Math.copySign(Math.pow(Math.abs(z),1.0/k),z);
    }

    // Profile the continuous affine parameters separately for every exponent.
    // Two extreme rows solve the inner line. Interior observations identify the exponent.
    private ScientificFormula nonlinear() {
        double left=x[lo][j],right=x[hi][j],middle=x[mid][j];
        for (int k=2;k<=16;k++) {
            double l=root(y[lo],k),r=root(y[hi],k);
            double a=(r-l)/(right-left),b=l-left*a;
            if (!close(Math.pow(a*middle+b,k),y[mid])) continue;
            a=parameter(a);
            b=parameter(b);
            if (!Double.isFinite(a) || !Double.isFinite(b) || a==0) continue;
            var f=plus(times(a,input(j)),b).pow(literal(k));
            if (replay(f)) return f;
        }
        return exponential(left,right,middle);
    }

    private double parameter(double v) {
        double rounded=snap(v);
        return !discrete && fifth && !Double.isFinite(rounded) ? v : rounded;
    }

    private static double snap(double v) {
        if (!Double.isFinite(v) || Math.abs(v)>1e6) return Double.NaN;
        for (int d=1;d<=128;d++) {
            double integer=Math.rint(v*d);
            if (Math.abs(v*d-integer)<=1e-8*Math.max(1,Math.abs(v*d))) return integer/d;
        }
        return Double.NaN;
    }

    private static ScientificFormula number(double v) {
        for (int d=1;d<=128;d++) if (Math.rint(v*d)/d==v)
            return d==1 ? literal(v) : literal(Math.rint(v*d)).divide(literal(d));
        return literal(v);
    }

    private static ScientificFormula times(double a,ScientificFormula f) {
        return a==1 ? f : number(a).multiply(f);
    }

    private static ScientificFormula plus(ScientificFormula f,double b) {
        return b==0 ? f : f.add(number(b));
    }

    private double value(int index,double u) {
        if (!discrete) return switch (index) {
            case 1 -> u;
            case 2 -> u*u;
            case 3 -> 1/u;
            case 4 -> Math.sqrt(u);
            case 5 -> Math.log(u);
            case 6 -> Math.exp(u);
            case 7 -> Math.sin(u);
            case 8 -> Math.cos(u);
            case 9 -> Math.sin(1/u);
            case 10 -> Math.cos(1/u);
            case 11 -> Math.sin(Math.log(u));
            case 12 -> Math.cos(Math.log(u));
            case 13 -> u*Math.sin(u);
            case 14 -> u*Math.cos(u);
            case 15 -> Math.log(u)/u;
            default -> u*Math.log(u);
        };
        if (index<=12) return Math.pow(u,index);
        if (index<=24) return Math.pow(index-11,u);
        return u*Math.pow(index-23,u);
    }

    private ScientificFormula build(int index) {
        var u=input(j);
        if (!discrete) return switch (index) {
            case 1 -> u;
            case 2 -> u.multiply(u);
            case 3 -> literal(1).divide(u);
            case 4 -> u.sqrt();
            case 5 -> u.log();
            case 6 -> u.exp();
            case 7 -> u.sin();
            case 8 -> u.cos();
            case 9 -> literal(1).divide(u).sin();
            case 10 -> literal(1).divide(u).cos();
            case 11 -> u.log().sin();
            case 12 -> u.log().cos();
            case 13 -> u.multiply(u.sin());
            case 14 -> u.multiply(u.cos());
            case 15 -> u.log().divide(u);
            default -> u.multiply(u.log());
        };
        if (index<=12) return index==1 ? u : u.pow(literal(index));
        if (index<=24) return literal(index-11).pow(u);
        return u.multiply(literal(index-23).pow(u));
    }

    // Search a sparse two-branch tree by solving for both unknown scales and
    // an offset on three rows, then vetoing collisions on a fourth row.
    private ScientificFormula discover() {
        int count=discrete ? MAX_ATOMS : 16;
        double[][] v=new double[4][count+1];
        int[] rows={lo,hi,mid,fourth};
        for (int i=0;i<4;i++) for (int k=1;k<=count;k++) v[i][k]=value(k,x[rows[i]][j]);
        double dy=y[hi]-y[lo],dz=y[mid]-y[lo];
        for (int a=1;a<count;a++) {
            if (deadline.stopRequested()) return null;
            double p=v[1][a]-v[0][a],q=v[2][a]-v[0][a];
            for (int b=a+1;b<=count;b++) {
                double r=v[1][b]-v[0][b],s=v[2][b]-v[0][b];
                double det=p*s-q*r;
                if (!Double.isFinite(det) || Math.abs(det)<=1e-12*(Math.abs(p*s)+Math.abs(q*r))) continue;
                double u=(dy*s-dz*r)/det,w=(p*dz-q*dy)/det;
                if (!close(y[lo]+u*(v[3][a]-v[0][a])+w*(v[3][b]-v[0][b]),y[fourth])) continue;
                u=snap(u);
                w=snap(w);
                double c=snap(y[lo]-u*v[0][a]-w*v[0][b]);
                if (!Double.isFinite(u) || !Double.isFinite(w) || !Double.isFinite(c) || u==0 || w==0) continue;
                if (!fifth && (u!=Math.rint(u) || w!=Math.rint(w) || c!=Math.rint(c))) continue;
                var f=plus(times(u,build(a)).add(times(w,build(b))),c);
                if (replay(f)) return f;
            }
        }
        return null;
    }

    private ScientificFormula searchCoordinate() {
        if (discrete || monotoneRange()) {
            var nested=nonlinear();
            if (nested!=null) {
                source="nonlinear";
                return nested;
            }
        }
        if (discrete && !integers && fifth && y.length>=15) {
            var fit=refinePower();
            if (fit!=null) {
                source="refined";
                return fit;
            }
        }
        if (fourth>=0 && (integers && discrete || !discrete && x[0].length<=2 && fifth)) {
            var expression=discover();
            if (expression!=null) {
                source="structure";
                return expression;
            }
        }
        return null;
    }

    private ScientificFormula validatePower(int degree,double best,double slope,double offset,double peak) {
        if (degree==0 || best>1e-5*y.length) return null;
        double test=0,old=0;
        for (int i=0;i<y.length;i++) if (i%3==0) {
            double e=(intPower(slope*x[i][j]+offset,degree)-y[i])/peak;
            double control=(prior[i]-y[i])/peak;
            test+=e*e;
            old+=control*control;
        }
        if (!(test<1e-5*y.length && test<2*old)) return null;
        return plus(times(slope,input(j)),offset).pow(literal(degree));
    }

    private ScientificFormula estimatePower(int left,int right,double x0,double width,double peak) {
        double best=Double.POSITIVE_INFINITY,slope=0,offset=0;
        int degree=0;
        for (int k=2;k<=16;k++) {
            if (deadline.stopRequested()) return null;
            double b=root(y[left],k),a=root(y[right],k)-b;
            for (int pass=0;pass<4;pass++) {
                double aa=0,ab=0,bb=0,ra=0,rb=0;
                for (int i=0;i<y.length;i++) if (i%3!=0) {
                    double t=(x[i][j]-x0)/width,z=a*t+b;
                    double derivative=k*intPower(z,k-1)/peak;
                    double residual=y[i]/peak-z*derivative/k;
                    double weight=.01/Math.max(.01,Math.abs(residual));
                    double h=weight*derivative*derivative;
                    aa+=t*t*h;
                    ab+=t*h;
                    bb+=h;
                    ra+=weight*t*derivative*residual;
                    rb+=weight*derivative*residual;
                }
                double ridge=1e-8*(aa+bb);
                aa+=ridge;
                bb+=ridge;
                double det=aa*bb-ab*ab;
                if (!(det>1e-9*aa*bb)) break;
                a+=(bb*ra-ab*rb)/det;
                b+=(aa*rb-ab*ra)/det;
            }
            double m=Math.rint(a/width),c=Math.rint(b-m*x0);
            if (!(m>0 && m<=128 && Math.abs(c)<=128 && m*x0+c>0)) continue;
            double score=0;
            for (int i=0;i<y.length;i++) if (i%3!=0) {
                double e=(intPower(m*x[i][j]+c,k)-y[i])/peak;
                score+=e*e;
            }
            if (score<best) {
                best=score;
                slope=m;
                offset=c;
                degree=k;
            }
        }
        return validatePower(degree,best,slope,offset,peak);
    }

    private ScientificFormula exponential(double left,double right,double middle) {
        // y = c * base^x + offset. Eliminate c and offset first. The
        // normalized exponential ratio decreases monotonically with log(base).
        double ratio=(y[mid]-y[lo])/(y[hi]-y[lo]);
        if (!(ratio>0 && ratio<1)) return null;
        double low=-8,high=8;
        for (int i=0;i<48;i++) {
            double t=(low+high)*.5;
            double v=t==0 ? (middle-left)/(right-left)
                    : t<0 ? Math.expm1(t*(middle-left))/Math.expm1(t*(right-left))
                    : Math.exp(t*(middle-right))*Math.expm1(-t*(middle-left))/Math.expm1(-t*(right-left));
            if (v>ratio) low=t;
            else high=t;
        }
        double rate=(low+high)*.5;
        double base=snap(Math.exp(rate));
        if (base==1 || base==0 || (!Double.isFinite(base) && !fifth)) return null;
        boolean continuous=!Double.isFinite(base);
        double l=continuous ? Math.exp(rate*left) : Math.pow(base,left);
        double r=continuous ? Math.exp(rate*right) : Math.pow(base,right);
        double a=parameter((y[hi]-y[lo])/(r-l));
        double b=parameter(Math.abs(l)<Math.abs(r) ? y[lo]-a*l : y[hi]-a*r);
        if (!Double.isFinite(a) || a==0 || !Double.isFinite(b)) return null;
        if (fourth<0 && (a!=Math.rint(a) || b!=Math.rint(b))) return null;
        double check=continuous ? Math.exp(rate*middle) : Math.pow(base,middle);
        if (!close(a*check+b,y[mid])) return null;
        var inner=continuous ? literal(rate).multiply(input(j)).exp() : number(base).pow(input(j));
        var f=plus(times(a,inner),b);
        return replay(f) ? f : null;
    }
}
