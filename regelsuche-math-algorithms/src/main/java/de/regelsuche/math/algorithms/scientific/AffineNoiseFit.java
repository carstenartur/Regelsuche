package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Small robust regressions on generated coordinates. Never uses the reserved
 * third of the rows for parameter estimation or proposal ranking. */
final class AffineNoiseFit {
    private final double[][] x;
    private final double[] y,incumbent,weights;
    private final double scale,noise;
    private final EquationSearchDeadline deadline;
    private final List<Term> terms=new ArrayList<>();
    private record Term(ScientificFormula f,double[] value,double max) {}
    private record Fit(Term u,Term v,double a,double b,double offset) {}
    private Fit winner;
    private double best;
    private final int n;

    AffineNoiseFit(double[][] x,double[] y,double[] incumbent,double scale,double median,
                   EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.incumbent=incumbent;
        this.scale=scale;
        this.deadline=deadline;
        noise=Math.min(.14,1.4826*median);
        weights=new double[y.length];
        n=y.length-(y.length+2)/3;
    }

    private Term add(ScientificFormula f) {
        double[] values=new double[y.length];
        double max=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            double z=f.applyAsDouble(x[i]);
            if (!Double.isFinite(z)) return null;
            values[i]=z;
            max=Math.max(max,Math.abs(z));
        }
        if (max==0) return null;
        for (int i=0;i<values.length;i++) values[i]/=max;
        var term=new Term(f,values,max);
        terms.add(term);
        return term;
    }

    private double loss(double e) {
        double limit=1.5*noise;
        return Math.abs(e)<=limit ? e*e : limit*(2*Math.abs(e)-limit);
    }

    // Prefer a small denominator only inside the estimated uncertainty.
    private static double simplify(double value,double tolerance) {
        if (Math.abs(value)<=tolerance) return 0;
        for (int d=1;d<=8;d++) {
            double numerator=Math.rint(value*d);
            if (Math.abs(numerator)<=128 && Math.abs(value-numerator/d)<=tolerance)
                return numerator/d;
        }
        return value;
    }

    private void fit(Term u,Term v) {
        if (u==null || n<(v==null ? 7 : 12)) return;
        double a=0,b=0,c=0,seA=0,seB=0,seC=0;
        for (int pass=0;pass<3;pass++) {
            double mass=0,mx=0,mz=0,my=0;
            for (int i=0;i<y.length;i++) if (i%3!=0) {
                double t=u.value[i],z=v==null ? 0 : v.value[i],r=y[i]/scale;
                double w=robustWeight(pass,r,a,t,b,z,c);
                weights[i]=w;
                mass+=w;
                mx+=w*t;
                mz+=w*z;
                my+=w*r;
            }
            if (!(mass>.5*n)) return;
            mx/=mass;
            mz/=mass;
            my/=mass;
            double xx=0,xz=0,zz=0,xy=0,zy=0;
            for (int i=0;i<y.length;i++) if (i%3!=0) {
                double t=u.value[i]-mx,z=v==null ? 0 : v.value[i]-mz,r=y[i]/scale-my,w=weights[i];
                xx+=w*t*t;
                xz+=w*t*z;
                zz+=w*z*z;
                xy+=w*t*r;
                zy+=w*z*r;
            }
            if (xx<1e-14) return;
            if (v==null) zz=1;
            double det=xx*zz-xz*xz;
            if (!(det>1e-7*xx*zz)) return;
            a=(xy*zz-zy*xz)/det;
            b=(zy*xx-xy*xz)/det;
            c=my-a*mx-b*mz;
            seA=noise*Math.sqrt(zz/det);
            seB=noise*Math.sqrt(xx/det);
            seC=noise*Math.sqrt(1/mass+(mx*mx*zz-2*mx*mz*xz+mz*mz*xx)/det);
        }
        considerCoefficients(u,v,a,b,c,seA,seB,seC);
    }

    private void consider(Fit f,double penalty) {
        double total=penalty*(f.v==null ? 2 : 3)*noise*noise;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            double value=f.a*f.u.max*f.u.value[i]+f.offset;
            if (f.v!=null) value+=f.b*f.v.max*f.v.value[i];
            total+=penalty*loss((value-y[i])/scale);
            if (total>=best) return;
        }
        if (total<best) {
            best=total;
            winner=f;
        }
    }

    private static ScientificFormula scaled(Term t,double coefficient) {
        return coefficient==1 ? t.f : literal(coefficient).multiply(t.f);
    }

    // A competing nonlinear fit on a narrow interval is weak evidence
    // against an incumbent already proportional to a simple coordinate.
    private boolean proportional(Term t) {
        double factor=0;
        for (int i=0;i<y.length;i++) if (Math.abs(t.value[i])==1) {
            factor=incumbent[i]/t.value[i];
            break;
        }
        if (factor==0) return false;
        for (int i=0;i<y.length;i++) if (i%3!=0 &&
                Math.abs(incumbent[i]-factor*t.value[i])>1e-12*scale) return false;
        return true;
    }

    // Protect multivariate power laws even when their exponents are outside
    // the candidate dictionary. Only use this as a veto, never to infer signs.
    boolean powerLawMagnitude() {
        int d=x[0].length;
        if (n<2*d+3) return false;
        double[][] columns=new double[d][n];
        double[] response=new double[n];
        int k=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            for (int j=0;j<d;j++) {
                columns[j][k]=Math.log(Math.abs(x[i][j]));
                if (!Double.isFinite(columns[j][k])) return false;
            }
            response[k]=Math.log(Math.abs(incumbent[i]));
            if (!Double.isFinite(response[k++])) return false;
        }
        double[] slopes=CenteredLeastSquares.solve(columns,response);
        double first=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            double residual=Math.log(Math.abs(incumbent[i]));
            for (int j=0;j<d;j++) residual-=slopes[j]*Math.log(Math.abs(x[i][j]));
            if (i==1) first=residual;
            if (!(Math.abs(residual-first)<=1e-10)) return false;
        }
        return true;
    }

    ScientificFormula search() {
        double prior=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) prior+=loss((incumbent[i]-y[i])/scale);
        best=2*prior;
        int d=x[0].length;
        Term[] inputs=new Term[d];
        for (int j=0;j<d;j++) {
            if (deadline.stopRequested()) return null;
            var t=input(j);
            inputs[j]=add(t);
            var square=t.multiply(t);
            var quadratic=add(square);
            fit(quadratic,inputs[j]);
            add(square.multiply(t));
            add(square.multiply(square));
            if (d<=3) for (int degree=5;degree<=12;degree++) add(t.pow(literal(degree)));
            add(t.sqrt());
            add(t.log());
            add(t.exp());
            add(t.sin());
            add(t.cos());
            add(literal(1).divide(t));
            add(t.multiply(t.sqrt()));
            add(t.multiply(t.log()));
        }
        for (int j=0;j<d;j++) for (int k=0;k<j;k++) {
            if (deadline.stopRequested()) return null;
            var u=input(j);
            var v=input(k);
            fit(inputs[j],inputs[k]);
            add(u.multiply(v));
            add(u.divide(v));
            add(v.divide(u));
            add(u.add(v));
            add(u.subtract(v));
        }
        for (var term:terms) {
            if (deadline.stopRequested()) return null;
            if (proportional(term)) return null;
            fit(term,null);
        }
        if (winner==null || deadline.stopRequested()) return null;
        return validateWinner();
    }

    private void considerCoefficients(Term u,Term v,double a,double b,double c,double seA,double seB,double seC) {
        if (Math.abs(a)<3*seA || (v!=null && Math.abs(b)<3*seB)) return;
        double ca=simplify(a*scale/u.max,1.3*seA*scale/u.max);
        double cb=v==null ? 0 : simplify(b*scale/v.max,1.3*seB*scale/v.max);
        double offset=simplify(c*scale,2*seC*scale);
        if (!Double.isFinite(ca) || !Double.isFinite(cb) || !Double.isFinite(offset)) return;
        // Test the simplified coefficients together. Correlated errors can
        // invalidate independent rounding, so retain the continuous fit too.
        if (v==null && Math.abs(c)<=2*seC) {
            // When the intercept is unresolved, project again through the
            // origin. Simply dropping it would leave a biased slope.
            double xx=0,xy=0;
            for (int i=0;i<y.length;i++) if (i%3!=0) {
                double t=u.value[i];
                xx+=weights[i]*t*t;
                xy+=weights[i]*t*(y[i]/scale);
            }
            double slope=xy/xx*scale/u.max;
            double snapped=simplify(slope,noise/Math.sqrt(xx)*scale/u.max);
            if (snapped!=0) consider(new Fit(u,null,snapped,0,0),.82);
            consider(new Fit(u,null,slope,0,0),.9);
        }
        // Rounding slopes changes the intercept on non-centred coordinates.
        // Re-estimate a nonzero offset from fitting rows alone if rounding
        // shifts the mean residual by more than one standard error.
        if (offset!=0) {
            double sum=0,mass=0;
            for (int i=0;i<y.length;i++) if (i%3!=0) {
                double predicted=ca*u.max*u.value[i]+(v==null ? 0 : cb*v.max*v.value[i]);
                sum+=weights[i]*((y[i]-predicted)/scale);
                mass+=weights[i];
            }
            if (Math.abs(sum/mass-offset/scale)>noise/Math.sqrt(mass)) offset=sum/mass*scale;
        }
        consider(new Fit(u,v,ca,cb,offset),1);
        consider(new Fit(u,v,a*scale/u.max,v==null ? 0 : b*scale/v.max,c*scale),1.2);
    }

    private ScientificFormula validateWinner() {
        var f=scaled(winner.u,winner.a);
        if (winner.v!=null) f=f.add(scaled(winner.v,winner.b));
        if (winner.offset!=0) f=f.add(literal(winner.offset));
        double test=0,base=0,bias=0,rss=0;
        for (int i=0;i<y.length;i++) {
            double e=(f.applyAsDouble(x[i])-y[i])/scale;
            if (!Double.isFinite(e) || Math.abs(e)>5*noise) return null;
            if (i%3==0) {
                test+=loss(e);
                base+=loss((incumbent[i]-y[i])/scale);
            }
            bias+=e;
            rss+=e*e;
        }
        if (test>1.5*base || bias*bias>5*rss || rss>2*y.length*noise*noise) return null;
        return powerLawMagnitude() ? null : f;
    }

    private double robustWeight(int pass,double r,double a,double t,double b,double z,double c) {
        double e=Math.abs(r-(a*t+b*z+c));
        return pass==0 || e<=1.5*noise ? 1 : 1.5*noise/e;
    }
}
