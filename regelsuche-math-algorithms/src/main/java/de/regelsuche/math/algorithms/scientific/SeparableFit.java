package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Screening by normalized residual, followed by exact coefficient reconstruction.
 * Validation of reconstructed expressions is the responsibility of the search session. */
final class SeparableFit {
    private SeparableFit() {}
    record Fit(ScientificFormula model,double merit) {}
    static ScientificFormula rational(double value) {
        if(!Double.isFinite(value)||Math.abs(value)>1e6)return null;
        return new IntervalCoefficientSearch.Estimate(value,1e-8).rational(100).orElse(null);
    }
    static ScientificFormula scale(ScientificFormula term,double value) {
        var c=rational(value);
        return c==null?null:Math.abs(value-1)<1e-8?term:c.multiply(term);
    }
    static ScientificFormula shift(ScientificFormula f,double b) {
        var c=rational(b);
        return f==null||c==null?null:Math.abs(b)<1e-8?f:f.add(c);
    }

    /** Solve the centered normal equations in one or two dimensions.
     * Reject nearly parallel columns. Fit on 4/5 of rows only. */
    static Fit fit(double[][] x,double[] y,ScientificFormula first,ScientificFormula second,boolean product) {
        double mu=0,mv=0,my=0,uu=0,uv=0,vv=0,uy=0,vy=0,yy=0;
        int n=0;
        boolean pair=second!=null&&!product;
        for(int i=0;i<x.length && n<32;i++)if(i%5!=4) {
            double u=first.applyAsDouble(x[i]);
            double v=second==null?0:second.applyAsDouble(x[i]);
            if(product){u*=v;v=0;}
            double du=u-mu,dv=v-mv,dy=y[i]-my;
            n++;
            mu+=du/n;mv+=dv/n;my+=dy/n;
            uu+=du*(u-mu);vv+=dv*(v-mv);uv+=du*(v-mv);
            uy+=du*(y[i]-my);vy+=dv*(y[i]-my);yy+=dy*(y[i]-my);
        }
        if(!(uu>0 && yy>0)||n<6)return new Fit(null,0);
        double det=uu*vv-uv*uv;
        if(pair && !(det>1e-8*uu*vv))return new Fit(null,0);
        double a=pair?(uy*vv-vy*uv)/det:uy/uu;
        double b=pair?(vy*uu-uy*uv)/det:0;
        double r2=(a*uy+b*vy)/yy;
        if(!Double.isFinite(r2))return new Fit(null,0);
        if(r2<1-1e-10 || Math.abs(a)<1e-8 || (pair && Math.abs(b)<1e-8))return new Fit(null,r2);
        var t=scale(product?first.multiply(second):first,a);
        if(t==null)return new Fit(null,r2);
        if(pair) {
            var other=scale(second,b);
            if(other==null)return new Fit(null,r2);
            t=t.add(other);
        }
        return new Fit(shift(t,my-a*mu-b*mv),r2);
    }

    /** Affine image of a monotone basis on a short discrete series.
     * Use the two smallest distinct abscissae to avoid cancellation at high powers. */
    static ScientificFormula discrete(double[][] x,double[] y,int axis,int degree,int mode) {
        int i=-1,j=-1;
        double low=Double.POSITIVE_INFINITY,second=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
        for(int k=0;k<x.length;k++) {
            double u=x[k][axis];
            if(u<low){second=low;j=i;low=u;i=k;}
            else if(u>low && u<second){second=u;j=k;}
            high=Math.max(high,u);
        }
        if(j<0 || high<=second)return null;
        double p=value(low,degree,mode),q=value(second,degree,mode);
        double a=(y[j]-y[i])/(q-p),b=y[i]-a*p;
        if(!Double.isFinite(a+b)||Math.abs(a)<1e-8 || Math.abs(b)>1e5)return null;
        for(int k=0;k<x.length;k++) {
            double diff=a*value(x[k][axis],degree,mode)+b-y[k];
            if(!(Math.abs(diff)<=1e-10*(1+Math.abs(y[k]))))return null;
        }
        var u=input(axis);
        var n=literal(degree);
        var term=switch(mode) {
            case 0 -> n.pow(u);
            case 1 -> u.pow(n);
            case 2 -> n.pow(u).multiply(u);
            default -> n.pow(u.multiply(u));
        };
        return shift(scale(term,a),b);
    }
    private static double value(double x,int d,int mode) {
        return switch(mode) {
            case 0 -> Math.pow(d,x);
            case 1 -> Math.pow(x,d);
            case 2 -> Math.pow(d,x)*x;
            default -> Math.pow(d,x*x);
        };
    }
}
