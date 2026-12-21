package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import static de.regelsuche.math.algorithms.scientific.CarrierAnalysis.TAU;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Fit on the actual observations after the phase, frequency and separation starts. */
final class ModulatedPhaseFit {
    enum Shape { CHIRP, PERIODIC, NESTED, TWO_TONE }
    record Seed(double omega,double phase,double beta,double rate,double shift,double loss) {}
    record Fit(Shape shape,double[] p,int carriers,double loss) {}
    record Axis(int first,int second,int sign,double origin,double span,double[] time,double[] y,double score) {
        ScientificFormula expression() {
            var a=input(first);
            return sign==0 ? a : sign==1 ? a.add(input(second)) : a.subtract(input(second));
        }
    }
    private final FrequencyModulationCandidates.Work work;
    private final Axis axis;
    ModulatedPhaseFit(Axis axis,FrequencyModulationCandidates.Work work) {
        this.axis=axis;
        this.work=work;
    }
    private static double[] solve(double[][] m,double[] y) {
        var p=CenteredLeastSquares.solveUncenteredFullRank(m,y);
        if (p!=null) for (double v:p) if (!Double.isFinite(v)) return null;
        return p;
    }
    private static Seed regress(double[] phase,double frequency) {
        double[][] m=new double[frequency==0?3:4][60];
        double[] target=new double[60];
        for (int i=0;i<60;i++) {
            double x=(8+4*i)/256.;
            target[i]=phase[8+4*i];
            m[0][i]=1;
            m[1][i]=x;
            if (frequency==0) m[2][i]=x*x;
            else {
                m[2][i]=Math.sin(frequency*x);
                m[3][i]=Math.cos(frequency*x);
            }
        }
        var p=solve(m,target);
        if (p==null) return null;
        double error=0;
        for (int i=0;i<60;i++) {
            double x=(8+4*i)/256.;
            double v=frequency==0 ? p[2]*x*x : p[2]*Math.sin(frequency*x)+p[3]*Math.cos(frequency*x);
            double diff=p[0]+p[1]*x+v-phase[8+4*i];
            error+=diff*diff;
        }
        return new Seed(p[1],p[0],frequency==0?p[2]:Math.hypot(p[2],p[3]),frequency,
                frequency==0?0:Math.atan2(p[3],p[2]),error);
    }
    private Seed periodic(double[] phase) {
        Seed best=null;
        for (int i=4;i<=60;i++) {
            if (!work.pay(60*12)) return best;
            var s=regress(phase,i*TAU/4);
            if (s!=null && (best==null || s.loss<best.loss)) best=s;
        }
        double step=TAU/8;
        for (int i=0;i<7 && best!=null;i++,step*=.5) {
            double center=best.rate;
            for (double f:new double[]{center-step,center+step}) {
                if (!work.pay(60*12)) return best;
                var s=regress(phase,f);
                if (s!=null && s.loss<best.loss) best=s;
            }
        }
        return best;
    }

    private double[] start(Seed s,double[] tone) {
        double[] p=new double[16];
        p[1]=Math.sqrt(2);
        p[2]=s.omega; p[3]=s.phase; p[4]=s.beta; p[5]=s.rate; p[6]=s.shift;
        if (tone!=null) System.arraycopy(tone,0,p,10,3);
        return p;
    }
    private static double evaluate(double x,Shape shape,double[] p,int carriers,double[][] a,int i) {
        double inner=p[8]*x+p[9],h=Math.sin(inner),g=Math.cos(inner);
        double m=p[5]*x+p[6]+(shape==Shape.NESTED?p[7]*h:0);
        double phase=p[2]*x+p[3]+(shape==Shape.CHIRP?p[4]*x*x:p[4]*Math.sin(m))
                +(shape==Shape.TWO_TONE?p[7]*h:0);
        double z=p[0]+p[1]*Math.cos(phase);
        if (a!=null) {
            double d=-p[1]*Math.sin(phase);
            a[0][i]=1; a[1][i]=Math.cos(phase); a[2][i]=d*x; a[3][i]=d;
            a[4][i]=d*(shape==Shape.CHIRP?x*x:Math.sin(m));
            if (shape!=Shape.CHIRP) {
                double outer=d*p[4]*Math.cos(m);
                a[5][i]=outer*x; a[6][i]=outer;
                if (shape==Shape.NESTED || shape==Shape.TWO_TONE) {
                    double link=shape==Shape.NESTED ? outer : d;
                    a[7][i]=link*h; a[8][i]=link*p[7]*g*x; a[9][i]=link*p[7]*g;
                }
            }
        }
        if (carriers>1) {
            double sub=p[14]*x+p[15];
            double other=p[11]*x+p[12]+p[13]*Math.sin(sub);
            z+=p[10]*Math.cos(other);
            if (a!=null) {
                double d=-p[10]*Math.sin(other);
                a[10][i]=Math.cos(other); a[11][i]=d*x; a[12][i]=d;
                if (carriers==3) {
                    a[13][i]=d*Math.sin(sub); a[14][i]=d*p[13]*Math.cos(sub)*x;
                    a[15][i]=d*p[13]*Math.cos(sub);
                }
            }
        }
        return z;
    }
    private double loss(Shape shape,double[] p,int count,double[][] a,double[] residual) {
        double s=0;
        for (int i=0;i<axis.time.length;i++) {
            double r=axis.y[i]-evaluate(axis.time[i],shape,p,count,a,i);
            if (residual!=null) residual[i]=r;
            s+=r*r;
        }
        return s/axis.time.length;
    }
    private Fit refine(Shape shape,double[] p,int count) {
        int n=axis.y.length;
        int end=shape==Shape.CHIRP?5:shape==Shape.PERIODIC?7:10;
        int extra=count==1 ? 0 : count==2 ? 3 : 6;
        int width=end+extra;
        if (!work.pay(20L*n)) return null;
        double error=loss(shape,p,count,null,null);
        for (int iter=0;iter<18 && error>1e-27;iter++) {
            if (!work.pay((long)n*(20+width))) break;
            double[][] a=new double[16][n];
            double[] residual=new double[n];
            loss(shape,p,count,a,residual);
            double[][] active=Arrays.copyOf(a,width);
            System.arraycopy(a,10,active,end,extra);
            var step=solve(active,residual);
            if (step==null) break;
            boolean progress=false;
            for (double factor=1;factor>=.0625;factor*=.5) {
                if (!work.pay(20L*n)) break;
                double[] next=p.clone();
                for (int i=0;i<width;i++) next[i<end?i:10+i-end]+=factor*step[i];
                double value=loss(shape,next,count,null,null);
                if (value<error) {
                    error=value;
                    p=next;
                    progress=true;
                    break;
                }
            }
            if (!progress) break;
        }
        if (!Double.isFinite(error)) return null;
        return new Fit(shape,p,count,error);
    }
    private static Fit choose(Fit a,Fit b) {
        return b!=null && (a==null || b.loss<a.loss) ? b : a;
    }
    private static boolean exact(Fit f) { return f!=null && f.loss<1e-23; }

    /** Recursively demodulate the residual phase rather than appending another carrier. */
    private record Layer(Seed seed,Layer next) {}
    private Layer decompose(double[] phase,Seed outer,int depth) {
        if (depth>=2 || outer.beta<.08 || !work.pay(240_000)) return new Layer(outer,null);
        double[] sub=new double[phase.length];
        for (int i=0;i<sub.length;i++) sub[i]=phase[i]-outer.omega*i/sub.length-outer.phase;
        var trace=CarrierAnalysis.measure(sub,work.deadline);
        if (trace==null) return new Layer(outer,null);
        work.nested++;
        Seed inner=periodic(trace.phase());
        return new Layer(outer,inner==null ? null : decompose(trace.phase(),inner,depth+1));
    }

    private Fit descend(double[] phase,Seed outer,double[] tone) {
        var child=decompose(phase,outer,1).next;
        if (child==null || child.seed.beta<.015) return null;
        var inner=child.seed;
        var p=start(outer,tone);
        p[5]=inner.omega; p[6]=inner.phase+Math.PI/2;
        p[7]=inner.beta; p[8]=inner.rate; p[9]=inner.shift;
        return refine(Shape.NESTED,p,tone==null?1:2);
    }

    Fit search(CarrierAnalysis.Trace trace,double[] tone,boolean deep) {
        int count=tone==null?1:2;
        var phase=trace.phase();
        Seed seed=periodic(phase);
        if (seed==null || !work.pay(720)) return null;
        Fit best=refine(Shape.PERIODIC,start(seed,tone),count);
        if (exact(best)) return best;
        var chirp=regress(phase,0);
        if (chirp!=null) best=choose(best,refine(Shape.CHIRP,start(chirp,tone),count));
        if (exact(best) || !deep) return best;
        best=choose(best,descend(phase,seed,tone));
        if (exact(best)) return best;
        if (work.pay(phase.length*6L)) {
            double[] residual=phase.clone();
            for (int i=0;i<phase.length;i++) {
                double t=trace.time()[i];
                residual[i]-=seed.omega*t+seed.phase+seed.beta*Math.sin(seed.rate*t+seed.shift);
            }
            var sub=periodic(residual);
            if (sub!=null && sub.beta>.02) {
                var p=start(seed,tone);
                p[7]=sub.beta; p[8]=sub.rate; p[9]=sub.shift;
                best=choose(best,refine(Shape.TWO_TONE,p,count));
            }
        }
        for (var startPhase:new double[][]{trace.locked(),trace.ridge()}) {
            if (exact(best) || work.deadline.stopRequested()) break;
            var init=periodic(startPhase);
            if (init!=null) {
                double[] p=start(init,tone);
                p[3]=seed.phase;
                best=choose(best,refine(Shape.PERIODIC,p,count));
            }
        }
        return best;
    }

    Fit fromLaw(double[] grid) {
        ModulationLawSearch.Law law;
        try {
            law=ModulationLawSearch.estimate(grid,256,ModulationLawSearch.Method.BISECTION).law();
        } catch (IllegalArgumentException unresolved) {
            return null;
        }
        if (law.family()!=ModulationLawSearch.Family.PERIODIC) return null;
        double beta=TAU*Math.hypot(law.b(),law.c())/law.rate();
        double shift=Math.atan2(-law.c(),law.b());
        double re=0,im=0;
        for (int i=0;i<axis.time.length;i++) {
            double t=axis.time[i];
            double angle=TAU*law.a()*t+beta*Math.sin(law.rate()*t+shift);
            re+=axis.y[i]*Math.cos(angle);
            im-=axis.y[i]*Math.sin(angle);
        }
        var seed=new Seed(TAU*law.a(),Math.atan2(im,re),beta,law.rate(),shift,0);
        return refine(Shape.PERIODIC,start(seed,null),1);
    }

    Fit secondModulated(Fit first) {
        if (first==null || first.carriers!=2 || first.shape!=Shape.PERIODIC || first.loss<1e-8
                || !work.pay(240000+20L*axis.time.length)) return first;
        double[] p=first.p.clone(),res=new double[axis.time.length];
        loss(first.shape,p,1,null,res);
        var trace=CarrierAnalysis.measure(CarrierAnalysis.sample(axis.time,res),work.deadline);
        if (trace==null) return first;
        var s=periodic(trace.phase());
        if (s==null) return first;
        p[11]=s.omega; p[12]=s.phase; p[13]=s.beta; p[14]=s.rate; p[15]=s.shift;
        return choose(first,refine(first.shape,p,3));
    }

    private ScientificFormula angle(double omega,double shift) {
        double slope=omega/axis.span;
        return literal(slope).multiply(axis.expression()).add(literal(shift-slope*axis.origin));
    }
    java.util.List<FrequencyModulationCandidates.Component> channels(Fit fit) {
        var p=fit.p;
        double factor=1/(axis.span*TAU);
        var f=literal(p[2]*factor);
        if (fit.shape==Shape.CHIRP) {
            f=f.add(literal(2*p[4]*factor/axis.span).multiply(axis.expression().subtract(literal(axis.origin))));
        } else {
            var phase=angle(p[5],p[6]);
            var derivative=literal(p[5]);
            if (fit.shape==Shape.NESTED) {
                var inner=angle(p[8],p[9]);
                phase=phase.add(literal(p[7]).multiply(inner.sin()));
                derivative=derivative.add(literal(p[7]*p[8]).multiply(inner.cos()));
            }
            f=f.add(literal(p[4]*factor).multiply(derivative).multiply(phase.cos()));
            if (fit.shape==Shape.TWO_TONE)
                f=f.add(literal(p[7]*p[8]*factor).multiply(angle(p[8],p[9]).cos()));
        }
        var a=new FrequencyModulationCandidates.Component(axis.first,axis.second,axis.sign,f);
        if (fit.carriers==1) return java.util.List.of(a);
        var other=literal(p[11]*factor);
        if (fit.carriers==3)
            other=other.add(literal(p[13]*p[14]*factor).multiply(angle(p[14],p[15]).cos()));
        return java.util.List.of(a,new FrequencyModulationCandidates.Component(axis.first,axis.second,axis.sign,other));
    }

    ScientificFormula formula(Fit fit,double scale,double mean) {
        var p=fit.p;
        var carrier=angle(p[2],p[3]);
        if (fit.shape==Shape.CHIRP) {
            double c=p[4]/axis.span/axis.span;
            carrier=angle(p[2]-2*c*axis.origin*axis.span,p[3]-c*axis.origin*axis.origin)
                    .add(literal(c).multiply(axis.expression().multiply(axis.expression())));
        } else {
            var m=angle(p[5],p[6]);
            if (fit.shape==Shape.NESTED) m=m.add(literal(p[7]).multiply(angle(p[8],p[9]).sin()));
            carrier=carrier.add(literal(p[4]).multiply(m.sin()));
            if (fit.shape==Shape.TWO_TONE) carrier=carrier.add(literal(p[7]).multiply(angle(p[8],p[9]).sin()));
        }
        var f=literal(mean+scale*p[0]).add(literal(scale*p[1]).multiply(carrier.cos()));
        if (fit.carriers>1) {
            var other=angle(p[11],p[12]);
            if (fit.carriers==3) other=other.add(literal(p[13]).multiply(angle(p[14],p[15]).sin()));
            f=f.add(literal(scale*p[10]).multiply(other.cos()));
        }
        return f;
    }
}
