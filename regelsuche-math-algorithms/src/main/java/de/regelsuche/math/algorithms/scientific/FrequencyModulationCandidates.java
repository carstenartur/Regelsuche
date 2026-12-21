package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import static de.regelsuche.math.algorithms.scientific.CarrierAnalysis.TAU;
import static de.regelsuche.math.algorithms.scientific.ModulatedPhaseFit.*;

/** Optional, fitting-only FM proposals for a single graph, including shuffled, irregular samples. */
public final class FrequencyModulationCandidates implements EquationCandidateProvider {
    static final class Work {
        final long limit;
        final EquationSearchDeadline deadline;
        long used,axes,screened,squeezed,narrow,loops,nested,subtractions,prior;
        boolean exhausted;
        Work(long limit,EquationSearchDeadline deadline) {
            this.limit=Math.min(limit,4_000_000L);
            this.deadline=deadline;
        }
        boolean pay(long units) {
            if (deadline.stopRequested()) return false;
            if (units>limit-used) { exhausted=true; return false; }
            used+=units;
            return true;
        }
    }
    private record Tone(double amplitude,double omega,double phase,double error) {}
    private record Proposal(ScientificFormula formula,double error,int modes,Components components) {}

    /** A component reports instantaneous frequency in cycles per input unit.
     * With no calibration, offset and gain of the modulating signal are not identifiable. */
    public record Component(int first,int second,int sign,ScientificFormula frequency) {
        public double modulation(double[] row,double carrier,double sensitivity) {
            if (!Double.isFinite(carrier) || !Double.isFinite(sensitivity) || sensitivity==0)
                throw new IllegalArgumentException("invalid calibration");
            return (frequency.applyAsDouble(row)-carrier)/sensitivity;
        }
    }

    /** Joint waveform and demodulated components. The diagnostic fit may exceed the
     * expression limits of a downstream general search. It never uses validation rows. */
    public record Components(ScientificFormula waveform,List<Component> channels,double fittingNmse,long work) {
        public Components { channels=List.copyOf(channels); }
    }

    public Optional<Components> reconstruct(EquationCandidateContext context,long units,EquationSearchDeadline deadline) {
        if (units<0) throw new IllegalArgumentException("negative work grant");
        var work=new Work(units,deadline);
        if (context.observationCount()<48 || !work.pay(6L*context.observationCount())) return Optional.empty();
        var proposal=find(context,work,true);
        if (proposal==null || deadline.stopRequested()) return Optional.empty();
        var model=proposal.components;
        return Optional.of(new Components(proposal.formula,model.channels,proposal.error,work.used));
    }

    @Override public String id() { return "frequency_modulation"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) {
        return generate(c,c.budget().maxEvaluations());
    }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        Work work=new Work(units,deadline);
        Proposal best=null;
        if (c.observationCount()>=48 && c.budget().maxCandidates()>0 && work.pay(6L*c.observationCount())) {
            best=find(c,work,false);
        }
        if (deadline.stopRequested()) best=null;
        String status=deadline.stopRequested()?deadline.termination().name():work.exhausted?"WORK_LIMIT":"COMPLETED";
        var evidence=new EquationGenerationEvidence(id(),"fm/v1",status,EquationCandidateWorkBudget.GENERATION_UNIT,
                units,work.used,Map.of("cap",work.limit,"maxAxes",2L,"phaseDepth",2L),
                Map.of("screened",work.screened,"axes",work.axes,"reassigned",work.squeezed,
                        "narrow",work.narrow,"pll",work.loops,"nested",work.nested,
                        "separations",work.subtractions,"prior",work.prior,"modes",best==null?0L:(long)best.modes),
                status.equals("COMPLETED")?Set.of():Set.of(status));
        return new Generation(best==null?List.of():List.of(best.formula),Optional.of(evidence));
    }

    private static Proposal find(EquationCandidateContext c,Work work,boolean diagnostic) {
        double[][] x=c.measurements();
        double[] y=c.targets();
        double mean=Arrays.stream(y).average().orElseThrow(),scale=0;
        for (int i=0;i<y.length;i++) scale=Math.hypot(scale,y[i]-=mean);
        scale/=Math.sqrt(y.length);
        if (!Double.isFinite(scale) || scale<1e-12) return null;
        for (int i=0;i<y.length;i++) y[i]/=scale;
        int d=x[0].length;
        var axes=screenAxes(x,y,work);
        Proposal best=null;
        for (var axis:axes) {
            if (work.axes>=2 || !work.pay(240_000)) break;
            work.axes++;
            var grid=CarrierAnalysis.sample(axis.time(),axis.y());
            var trace=measure(grid,work);
            if (trace==null) break;
            var solver=new ModulatedPhaseFit(axis,work);
            var fit=fitAxis(axis,solver,trace,grid,work);
            if (fit==null || fit.loss()>.12 || work.deadline.stopRequested()) continue;
            try {
                var f=solver.formula(fit,scale,mean);
                if ((!diagnostic && !ScientificFormulaFit.assessStructure(f,d,x.length,c.budget()).eligible())
                        || !work.pay((long)x.length*FormulaTreeOps.nodes(f.tree()))) continue;
                double error=0;
                for (int i=0;i<x.length;i++) {
                    double diff=(f.applyAsDouble(x[i])-mean)/scale-y[i];
                    error+=diff*diff;
                }
                error/=x.length;
                if (error<=.12 && (best==null || error<best.error))
                    best=new Proposal(f,error,Math.min(2,fit.carriers()),diagnostic
                            ? new Components(f,solver.channels(fit),error,work.used) : null);
                if (error<1e-22) break;
            } catch (IllegalArgumentException invalid) {
                // Extreme unit conversions may not have a finite representation.
            }
        }
        return best;
    }

    private static Fit fitAxis(Axis axis,ModulatedPhaseFit solver,CarrierAnalysis.Trace trace,
            double[] grid,Work work) {
        var fit=solver.search(trace,null,true);
        if (fit==null || fit.loss()>.015) {
            var separated=separate(axis,solver,trace,work);
            if (separated!=null && (fit==null || separated.loss()<fit.loss())) fit=separated;
        }
        if ((fit==null || fit.loss()>.015) && work.pay(500000)) {
            work.prior++;
            var prior=solver.fromLaw(grid);
            if (prior!=null && (fit==null || prior.loss()<fit.loss())) fit=prior;
        }
        return fit;
    }
    private static CarrierAnalysis.Trace measure(double[] grid,Work work) {
        var trace=CarrierAnalysis.measure(grid,work.deadline);
        if (trace!=null) {
            work.squeezed+=trace.reassigned();
            work.narrow+=trace.narrow();
            work.loops++;
        }
        return trace;
    }

    private static void screen(double[][] x,double[] y,int first,int second,int sign,List<Axis> out,Work work) {
        int n=x.length;
        if (!work.pay(12L*n)) return;
        work.screened++;
        double[] values=new double[n];
        Integer[] order=new Integer[n];
        for (int i=0;i<n;i++) {
            values[i]=x[i][first]+sign*x[i][second];
            order[i]=i;
        }
        Arrays.sort(order,Comparator.comparingDouble(i->values[i]));
        double origin=values[order[0]],span=values[order[n-1]]-origin;
        if (!Double.isFinite(span) || span<=0) return;
        double[] t=new double[n],z=new double[n];
        int crossings=0;
        double rough=0;
        for (int i=0;i<n;i++) {
            t[i]=(values[order[i]]-origin)/span;
            z[i]=y[order[i]];
            if (i==0) continue;
            if (!(t[i]>t[i-1]) || t[i]-t[i-1]>.12) return;
            if ((z[i]>0)!=(z[i-1]>0)) crossings++;
            double v=z[i]-z[i-1];
            rough+=v*v;
        }
        if (crossings>=7 && crossings<=.42*n && rough/n<1.6)
            out.add(new Axis(first,second,sign,origin,span,t,z,rough/n));
    }

    private static Tone tone(Axis axis,double omega,Work work) {
        int n=axis.y().length;
        if (!work.pay(10L*n)) return null;
        double[][] m=new double[3][n];
        for (int i=0;i<n;i++) {
            double theta=omega*axis.time()[i];
            m[0][i]=1; m[1][i]=Math.cos(theta); m[2][i]=Math.sin(theta);
        }
        var p=CenteredLeastSquares.solveUncenteredFullRank(m,axis.y().clone());
        if (p==null) return null;
        double error=0;
        for (int i=0;i<n;i++) {
            double theta=omega*axis.time()[i];
            double d=axis.y()[i]-p[0]-p[1]*Math.cos(theta)-p[2]*Math.sin(theta);
            error+=d*d;
        }
        return Double.isFinite(error)?new Tone(Math.hypot(p[1],p[2]),omega,Math.atan2(-p[2],p[1]),error/n):null;
    }

    private static Fit separate(Axis axis,ModulatedPhaseFit solver,CarrierAnalysis.Trace trace,Work work) {
        double[] candidates={trace.primary(),trace.secondary()};
        Tone strongest=null;
        for (double f:candidates) if (f>0) {
            var t=tone(axis,TAU*f,work);
            if (t!=null && (strongest==null || t.error<strongest.error)) strongest=t;
        }
        int upper=Math.min(116,(int)(.42*axis.y().length));
        for (int j=8;j<=4*upper;j++) {
            var t=tone(axis,j*TAU/4,work);
            if (t==null) break;
            if (strongest==null || t.error<strongest.error) strongest=t;
        }
        if (strongest==null || strongest.error>.93) return null;
        double step=TAU/8;
        for (int i=0;i<9;i++,step*=.5) {
            double center=strongest.omega;
            for (double f:new double[]{center-step,center+step}) {
                var t=tone(axis,f,work);
                if (t!=null && t.error<strongest.error) strongest=t;
            }
        }
        if (!work.pay(240000+6L*axis.y().length)) return null;
        double[] residual=axis.y().clone();
        for (int i=0;i<residual.length;i++)
            residual[i]-=strongest.amplitude*Math.cos(strongest.omega*axis.time()[i]+strongest.phase);
        work.subtractions++;
        var rest=measure(CarrierAnalysis.sample(axis.time(),residual),work);
        if (rest==null) return null;
        var seed=new double[]{strongest.amplitude,strongest.omega,strongest.phase};
        return solver.secondModulated(solver.search(rest,seed,false));
    }

    private static List<Axis> screenAxes(double[][] x,double[] y,Work work) {
        int d=x[0].length;
        List<Axis> axes=new ArrayList<>();
        for (int i=0;i<d;i++) screen(x,y,i,0,0,axes,work);
        for (int i=0;i<d;i++) for (int j=i+1;j<d;j++) {
            screen(x,y,i,j,1,axes,work);
            screen(x,y,i,j,-1,axes,work);
        }
        axes.sort(Comparator.comparingDouble(Axis::score));
        return axes;
    }
}
