package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Comparator;
import de.regelsuche.math.algorithms.numeric.RadixTwoFourier;
import static de.regelsuche.math.algorithms.scientific.CarrierAnalysis.TAU;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.ModulatedPhaseFit.*;
import de.regelsuche.math.algorithms.scientific.InverseCompositionCandidates.Run;

/** Ordered phase hypotheses with validation on the unsmoothed coordinates. */
final class RecursivePhase {
    private RecursivePhase() {}

    static void search(Run r) {
        for (var coordinate:r.basis) {
            if (r.loss<=1e-23) return;
            if (r.d==1 && coordinate.boundedOperationCount()>0) continue;
            if (!r.pay(30L*r.n)) return;
            double[] time=new double[r.n];
            if (!r.pay((long)r.n*FormulaTreeOps.nodes(coordinate.tree()))) return;
            for (int i=0;i<r.n;i++) time[i]=coordinate.applyAsDouble(r.x[i]);
            Integer[] order=new Integer[r.n];
            for (int i=0;i<r.n;i++) order[i]=i;
            Arrays.sort(order,Comparator.comparingDouble(i->time[i]));
            double start=time[order[0]],span=time[order[r.n-1]]-start;
            if (!(span>0) || !Double.isFinite(span)) continue;
            double[] sorted=r.y.clone();
            Arrays.sort(sorted);
            int trim=r.n/40;
            double mid=.5*(sorted[trim]+sorted[r.n-trim-1]),scale=.5*(sorted[r.n-trim-1]-sorted[trim]);
            if (!(scale>0) || !Double.isFinite(scale)) continue;
            double[] t=new double[r.n],y=new double[r.n],clean=new double[r.n];
            if (!prepareSignal(r,time,order,start,span,mid,scale,t,y,clean) || !r.pay(240000)) continue;
            var axis=new Axis(0,0,0,start,span,t,y,0);
            if (!fitAxis(r,coordinate,order,axis,clean,mid,scale)) return;
        }
    }

    /** Joint phase fit on original rows, including cross terms independent of time order. */
    private static void surface(Run r,ScientificFormula coordinate,Seed seed,Axis axis,double mid,double scale) {
        int m=1+r.d+r.d*(r.d+1)/2;
        if (m+2>r.budget.maxParameters() || m+2>=r.n || !r.pay(3L*m*r.n)) return;
        var basis=surfaceBasis(r,m);
        double[] p=new double[m+2];
        int col=r.basis.indexOf(coordinate)+1;
        p[col]=seed.omega()/axis.span();
        p[0]=seed.phase()-p[col]*axis.origin();
        p[m]=mid;
        p[m+1]=scale;
        double previous=Double.POSITIVE_INFINITY;
        for (int it=0;it<r.budget.maxIterations();it++) {
            if (!r.pay((long)r.n*(3*m+12))) return;
            double[][] jac=new double[m+2][r.n];
            double[] e=new double[r.n];
            double loss=0;
            for (int i=0;i<r.n;i++) {
                double phase=0;
                for (int j=0;j<m;j++) phase+=p[j]*basis[j][i];
                jac[m][i]=1;
                jac[m+1][i]=Math.cos(phase);
                e[i]=r.y[i]-p[m]-p[m+1]*jac[m+1][i];
                loss+=e[i]*e[i];
                double g=-p[m+1]*Math.sin(phase);
                for (int j=0;j<m;j++) jac[j][i]=g*basis[j][i];
            }
            if (!(loss<previous)) break;
            previous=loss;
            if (loss<r.variance*.025 && Arrays.stream(p).allMatch(Double::isFinite)) {
                var phase=literal(p[0]);
                for (int j=1;j<m;j++) if (Math.abs(p[j])>1e-10)
                    phase=phase.add(literal(p[j]).multiply(r.basis.get(j-1)));
                if (r.check(literal(p[m]).add(literal(p[m+1]).multiply(phase.cos())))<1e-23) return;
            }
            var correction=CenteredLeastSquares.solveUncenteredFullRank(jac,e);
            if (correction==null) return;
            for (int j=0;j<p.length;j++) p[j]+=correction[j];
        }
    }

    // Split the analytic starts in frequency, then remove the band restriction during joint refinement.
    private static void split(Run r,Axis axis,ModulatedPhaseFit solver,double[] grid,
                              CarrierAnalysis.Trace trace,double mid,double scale,ScientificFormula coordinate) {
        if (!r.pay(30000)) return;
        double[] real=grid.clone(),imag=new double[256];
        RadixTwoFourier.forward(real,imag);
        int center=(int)Math.round((trace.primary()+trace.secondary())*.5);
        for (int cut:new int[]{center,center-3,center+3}) {
            if (cut<3 || cut>=124 || !r.pay(500000)) return;
            double[] low=real.clone(),im=imag.clone(),high=new double[256];
            for (int k=0;k<256;k++) {
                if (Math.min(k,256-k)>cut || k==0) low[k]=im[k]=0;
                im[k]=-im[k];
            }
            RadixTwoFourier.forward(low,im);
            for (int i=0;i<256;i++) high[i]=grid[i]-(low[i]/=256);
            var a=CarrierAnalysis.measure(low,r.work.deadline);
            var b=CarrierAnalysis.measure(high,r.work.deadline);
            if (a==null || b==null) return;
            var u=solver.periodic(a.phase());
            var v=solver.periodic(b.phase());
            if (u==null || v==null) continue;
            double[] p={0,rms(low),u.omega(),u.phase(),u.beta(),u.rate(),u.shift(),0,0,0,
                    rms(high),v.omega(),v.phase(),v.beta(),v.rate(),v.shift()};
            r.pairs++;
            var fit=solver.refine(Shape.PERIODIC,p,3);
            if (fit!=null && fit.loss()<.03 && r.check(solver.formula(fit,scale,mid).withInputs(new ScientificFormula[]{coordinate}))<1e-23) return;
        }
    }
    private static double rms(double[] a) {
        return Math.sqrt(2*Arrays.stream(a).map(v->v*v).average().orElseThrow());
    }

    // Each new terminal adds amplitude, angular frequency and phase. Propagate its
    // sensitivity through every enclosing sine for a single joint Gauss-Newton step.
    private record Chain(Run run,Axis axis,double mid,double scale,ScientificFormula coordinate) {
        private double evaluate(double[] p,double[][] jac,double[] residual,double[] link) {
            double cost=0;
            double[] angle=new double[p.length];
            for (int i=0;i<run.n;i++) {
                double t=axis.time()[i],inner=0;
                for (int j=p.length-3;j>=4;j-=3) {
                    angle[j]=p[j+1]*t+p[j+2]+inner;
                    inner=p[j]*Math.sin(angle[j]);
                }
                double theta=p[2]*t+p[3]+inner;
                double e=axis.y()[i]-p[0]-p[1]*Math.cos(theta);
                cost+=e*e;
                if (jac==null) continue;
                residual[i]=e;
                double g=-p[1]*Math.sin(theta);
                jac[0][i]=1; jac[1][i]=Math.cos(theta); jac[2][i]=g*t; jac[3][i]=g;
                for (int j=4;j<p.length;j+=3) {
                    jac[j][i]=g*Math.sin(angle[j]);
                    g*=p[j]*Math.cos(angle[j]);
                    jac[j+1][i]=g*t; jac[j+2][i]=g;
                }
                link[i]=g;
            }
            return cost;
        }

        private double[] refine(double[] p) {
            int n=run.n;
            double[][] jac=new double[p.length][n];
            double[] e=new double[n],link=new double[n];
            for (int iter=0;iter<run.budget.maxIterations();iter++) {
                if (!run.pay((long)n*(12+5*p.length))) break;
                double loss=evaluate(p,jac,e,link);
                if (loss<1e-26*n) break;
                double[] abs=Arrays.stream(e).map(Math::abs).sorted().toArray();
                double cutoff=Math.max(1e-10,3*abs[n/2]);
                // Delta-method phase error from a robust residual scale and local sensitivity.
                double[] uncertainty=new double[n];
                for (int i=0;i<n;i++) uncertainty[i]=1.4826*abs[n/2]/Math.max(1e-9,Math.abs(jac[3][i]));
                Arrays.sort(uncertainty);
                run.phaseMadMicrorad=Math.round(1e6*uncertainty[n/2]);
                for (int i=0;i<n;i++) if (Math.abs(e[i])>cutoff) {
                    double w=Math.sqrt(cutoff/Math.abs(e[i]));
                    run.downweighted++;
                    e[i]*=w;
                    for (var col:jac) col[i]*=w;
                }
                var step=CenteredLeastSquares.solveUncenteredFullRank(jac,e);
                if (step==null) break;
                boolean improved=false;
                for (double alpha=1;alpha>=.0625;alpha*=.5) {
                    if (!run.pay((long)n*(6+2*p.length))) return p;
                    double[] trial=p.clone();
                    for (int j=0;j<p.length;j++) trial[j]+=alpha*step[j];
                    if (evaluate(trial,null,null,null)<loss) { p=trial; improved=true; break; }
                }
                if (!improved) break;
            }
            return p;
        }

        private ScientificFormula angle(double omega,double phase) {
            double slope=omega/axis.span();
            return literal(slope).multiply(coordinate).add(literal(phase-slope*axis.origin()));
        }
        private ScientificFormula formula(double[] p) {
            ScientificFormula inner=null;
            for (int j=p.length-3;j>=4;j-=3) {
                var a=angle(p[j+1],p[j+2]);
                inner=literal(p[j]).multiply((inner==null?a:a.add(inner)).sin());
            }
            return literal(mid+scale*p[0]).add(literal(scale*p[1]).multiply(angle(p[2],p[3]).add(inner).cos()));
        }
        void grow(double[] p) {
            double previous=Double.POSITIVE_INFINITY;
            while (p.length<=run.budget.maxParameters() && run.pay((long)run.n*(12+4*p.length))) {
                p=refine(p);
                double[] e=new double[run.n],link=e.clone();
                double loss=evaluate(p,new double[p.length][run.n],e,link);
                if (!(loss<previous*.98)) break;
                previous=loss;
                var f=formula(p);
                if (!FormulaTreeOps.withinBounds(f,run.d,run.budget)) break;
                run.layers=Math.max(run.layers,(p.length-4)/3);
                if (run.check(f)<1e-23 || loss>run.n*.08 || p.length+3>run.budget.maxParameters()) break;
                double gain=loss*.02,amp=0,omega=0,phase=0;
                for (int k=1;k<=60;k++) {
                    if (!run.pay(15L*run.n)) break;
                    double w=k*TAU/4;
                    double[][] a=new double[2][run.n];
                    for (int i=0;i<run.n;i++) {
                        a[0][i]=link[i]*Math.sin(w*axis.time()[i]);
                        a[1][i]=link[i]*Math.cos(w*axis.time()[i]);
                    }
                    var q=CenteredLeastSquares.solveUncenteredFullRank(new double[][]{a[0].clone(),a[1].clone()},e.clone());
                    if (q==null) continue;
                    double improvement=0;
                    for (int i=0;i<run.n;i++) improvement+=e[i]*(q[0]*a[0][i]+q[1]*a[1][i]);
                    if (improvement>gain) {
                        gain=improvement; amp=Math.hypot(q[0],q[1]); omega=w; phase=Math.atan2(q[1],q[0]);
                    }
                }
                if (!(amp>.001) || !Double.isFinite(amp)) break;
                int j=p.length;
                p=Arrays.copyOf(p,j+3);
                p[j]=amp; p[j+1]=omega; p[j+2]=phase;
            }
        }
    }

    private static void fitResidual(Run r,ScientificFormula coordinate,Integer[] order,Axis axis,
            double[] clean,CarrierAnalysis.Trace trace,Seed s,double mid,double scale) {
        double[] t=axis.time();
        double start=axis.origin(),span=axis.span();
        double[] residual=new double[r.n];
        double slope=s.omega()/span,offset=s.phase()-slope*start;
        if (!Double.isFinite(slope) || !Double.isFinite(offset)) return;
        var carrier=literal(slope).multiply(coordinate).add(literal(offset));
        for (int i=0;i<r.n;i++) {
            int k=Math.min(255,(int)Math.round(t[i]*256));
            double ref=trace.phase()[k]+s.omega()*(t[i]-k/256.);
            double a=Math.acos(Math.clamp(clean[i],-1.,1.));
            double plus=Math.IEEEremainder(a-ref,TAU),minus=Math.IEEEremainder(-a-ref,TAU);
            // Near extrema inverse-cosine has unbounded sensitivity. Shrink to the phase prior.
            double confidence=Math.min(1,Math.abs(Math.sin(a))/.25);
            if (confidence<1) r.downweighted++;
            double phase=ref+confidence*(Math.abs(plus)<Math.abs(minus)?plus:minus);
            residual[order[i]]=phase-s.omega()*t[i]-s.phase();
        }
        java.util.function.UnaryOperator<ScientificFormula> wrap=f->literal(mid).add(
            literal(scale).multiply(carrier.add(f).cos()));
        if (r.d>1) {
            double[] full=new double[r.n];
            for (int i=0;i<r.n;i++) full[i]=residual[i]+carrier.applyAsDouble(r.x[i]);
            var surface=r.quadratic(full);
            if (surface!=null) r.check(literal(mid).add(literal(scale).multiply(surface.cos())));
        }
        var projection=r.project(residual);
        if (projection!=null) r.check(wrap.apply(projection));
        r.evolve(residual,wrap,projection==null?java.util.List.of():java.util.List.of(projection),r.left()/4);
        r.invert(residual,wrap,r.left()/3);
    }

    private static boolean prepareSignal(Run r,double[] time,Integer[] order,double start,double span,
            double mid,double scale,double[] t,double[] y,double[] clean) {
        int changes=0;
        double rough=0;
        boolean ok=true;
        for (int i=0;i<r.n;i++) {
            t[i]=(time[order[i]]-start)/span;
            y[i]=(r.y[order[i]]-mid)/scale;
            clean[i]=Math.clamp(y[i],-1.08,1.08);
            if (i>0) {
                rough+=Math.pow(clean[i]-clean[i-1],2);
                if (t[i]<=t[i-1] || t[i]-t[i-1]>.12) ok=false;
                if ((clean[i]>0)!=(clean[i-1]>0)) changes++;
            }
        }
        return ok && !(rough>.85*r.n) && changes>=7 && changes<=.45*r.n;
    }

    private static boolean fitAxis(Run r,ScientificFormula coordinate,Integer[] order,Axis axis,
            double[] clean,double mid,double scale) {
        double[] t=axis.time();
        double[] grid=CarrierAnalysis.sample(t,clean);
        var trace=CarrierAnalysis.measure(grid,r.work.deadline);
        if (trace==null) return false;
        r.phase++;
        var solver=new ModulatedPhaseFit(axis,r.work);
        var s=solver.periodic(trace.phase());
        if (s==null) return true;
        double[] p={0,1,s.omega(),s.phase(),s.beta(),s.rate(),s.shift()};
        if (r.d>1 && coordinate.boundedOperationCount()==0) {
            surface(r,coordinate,s,axis,mid,scale);
            if (r.loss<1e-23) return false;
        }
        var chain=new Chain(r,axis,mid,scale,coordinate);
        chain.grow(p);
        if (r.loss<1e-23) return false;
        if (r.d==1 && r.loss>.002 && r.left()>640000) split(r,axis,solver,grid,trace,mid,scale,coordinate);
        if (r.loss<1e-23 || !r.pay(20L*r.n)) return false;
        fitResidual(r,coordinate,order,axis,clean,trace,s,mid,scale);
        return true;
    }

    private static double[][] surfaceBasis(Run r,int m) {
        double[][] basis=new double[m][r.n];
        Arrays.fill(basis[0],1);
        for (int j=1;j<m;j++) for (int i=0;i<r.n;i++)
            basis[j][i]=r.basis.get(j-1).applyAsDouble(r.x[i]);
        return basis;
    }
}
