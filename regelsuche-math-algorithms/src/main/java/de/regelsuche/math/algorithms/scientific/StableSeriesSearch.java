package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static de.regelsuche.math.algorithms.scientific.IntervalSearch.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Refinement for independent series with a common response law.
 * Series boundaries must be supplied by the experimenter. */
public final class StableSeriesSearch {
    public record Series(double[][] inputs, double[] targets) {
        public Series { EquationCandidateContext.checkObservations(inputs, targets); }
    }

    /** Number of decimals invariant over a local uncertainty window.
     * A value of -1 indicates that even integer rounding is ambiguous. */
    public record Precision(double value, double radius, int digits, boolean locked) {}
    public record Proposal(ScientificFormula formula, String stage, List<Precision> precision,
                           double extrapolation, double score) {
        public Proposal { precision=List.copyOf(precision); }
    }

    static int digits(double center,double radius) {
        if(!(radius>=0) || !Double.isFinite(Math.abs(center)+radius))return -1;
        int result=-1;
        for(int k=0;k<=9;k++) {
            double unit=Math.pow(10,k);
            if(Math.abs(center)*unit>4e15 || 2*radius*unit>=1)break;
            if(Math.rint((center-radius)*unit)==Math.rint((center+radius)*unit))result=k;
        }
        return result;
    }

    // A non-terminating rational can occur as a single rounded literal
    // after constant folding. Require an exact binary64 round trip.
    static boolean recurringFraction(double z) {
        if(!(Math.abs(z)<1e6) || z==Math.rint(z))return false;
        for(int d=2;d<=32;d++) {
            if(Math.rint(z*d)/d!=z)continue;
            int q=d;
            while(q%2==0)q/=2;
            while(q%5==0)q/=5;
            return q!=1;
        }
        return false;
    }

    private static boolean shortNumber(double z) {
        return recurringFraction(z) || (Math.abs(z)>=.001 && Math.abs(z)<1e5
                && Math.abs(z*1000-Math.rint(z*1000))<1e-10);
    }

    /** A simple scale or phase must not be discarded just because a
     * competing tree can shorten its decimal approximation. Constants
     * added at the root remain eligible for a joint affine projection. */
    private static boolean protectedStructure(Tape tape) {
        boolean[] depends=new boolean[tape.size];
        boolean[] compact=new boolean[tape.size];
        for(int i=0;i<tape.size;i++) {
            int a=tape.left[i],b=tape.right[i];
            if(tape.op[i]==null) {
                depends[i]=tape.axis[i]>=0;
                compact[i]=tape.slot[i]<0 || shortNumber(tape.start[tape.slot[i]]);
                continue;
            }
            depends[i]=depends[a] || (b>=0 && depends[b]);
            compact[i]=compact[a] && (b<0 || compact[b]);
            if(!depends[i])continue;
            if(protectedOperation(tape,compact,depends,i,a,b))return true;
        }
        return false;
    }

    private static boolean allShort(Tape t) {
        for(int i=0;i<t.count;i++)if(!shortNumber(t.start[i]))return false;
        return true;
    }

    /** A zero derivative for a locked coordinate leaves it exactly fixed.
     * Invert the reduced normal matrix to estimate conditional uncertainty. */
    private static double[][] reduced(Model m,boolean[] lock,double damping) {
        int n=lock.length;
        double[][] h=new double[n][n];
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)
            h[i][j]=lock[i] || lock[j] ? (i==j?1:0) : m.h()[i][j];
        return inverse(h,damping);
    }

    private static Model refit(Run run,Tape tape,Metric metric,double[] start,boolean[] lock) {
        var current=run.evaluate(tape,start,metric);
        double damping=1e-5;
        for(int step=0;step<6 && current!=null;step++) {
            if(run.deadline.stopRequested())return null;
            var inv=reduced(current,lock,damping);
            if(inv==null)return null;
            double[] p=current.p().clone();
            for(int i=0;i<p.length;i++)if(!lock[i])
                for(int j=0;j<p.length;j++)if(!lock[j])p[i]+=inv[i][j]*current.gradient()[j];
            var next=run.evaluate(tape,p,metric);
            if(next!=null && next.loss()<current.loss()) {
                double old=current.loss();
                current=next;
                if(old-next.loss()<1e-9*old)break;
                damping*=.25;
            } else damping*=10;
        }
        return current;
    }

    /** Stress the model on extended rays from the observed center.
     * No ground truth at the stress points is assumed. */
    private static double stress(Run run,ScientificFormula f) {
        double largest=0;
        double[] row=new double[run.d];
        for(int i=0;i<run.n;i+=Math.max(1,run.n/16)) {
            double base=f.applyAsDouble(run.x[i]);
            for(int step=1;step<=2;step++) {
                for(int j=0;j<run.d;j++) {
                    double center=.5*run.lo[j]+.5*run.hi[j];
                    row[j]=run.x[i][j]+.15*step*(run.x[i][j]-center);
                }
                double v=f.applyAsDouble(row);
                if(!Double.isFinite(v))return Double.POSITIVE_INFINITY;
                largest=Math.max(largest,Math.abs(v-base));
            }
        }
        return largest/Math.sqrt(run.variance/run.n);
    }

    private static final class State {
        final Run r;
        final double[] prior;
        final int[] ends;
        final Metric metric;
        final double priorStress;
        final double weighted;
        final int maxFits;
        int spent;
        int protectedAxes;
        boolean discreteIncumbent;

        static int axes(Tape tape) {
            int mask=0;
            for(int i=0;i<tape.size;i++)if(tape.axis[i]>=0)mask|=1<<tape.axis[i];
            return mask;
        }

        final List<Double> simple=new ArrayList<>();

        void remember(ScientificFormula f) {
            if(f.boundedOperationCount()>6)return;
            try {
                var t=new Tape(f,r.d);
                for(int j=0;j<t.count;j++) {
                    double z=t.start[j];
                    if(!shortNumber(z))continue;
                    for(int den=2;den<=8;den++)if(Math.abs(z*den-Math.rint(z*den))<1e-10) {
                        if(!simple.contains(z))simple.add(z);
                        break;
                    }
                }
            } catch(IllegalArgumentException ex) { /* skip unsupported trees */ }
        }

        Proposal best;
        double bound;

        State(Run run,double[] incumbent,int[] ends,ScientificFormula first) {
            r=run;prior=incumbent;this.ends=ends;
            priorStress=first==null?4:stress(r,first);
            double[] w=new double[r.n];
            int begin=0;
            double sum=0;
            for(int end:ends) {
                double ss=0;
                for(int i=begin;i<end;i++) {
                    double e=prior[i]-r.y[i];ss+=e*e;
                }
                // Independent noise scales, bounded to prevent any one run
                // with a chance near-perfect fit from dominating the others.
                double scale=Math.clamp(Math.sqrt(r.loss/r.n/Math.max(ss/(end-begin),1e-300)),.35,3);
                Arrays.fill(w,begin,end,scale);
                sum+=ss*scale*scale;
                begin=end;
            }
            metric=new Metric(Noise.WHITE,w,0,0);
            weighted=sum;
            double relative=r.loss/r.variance;
            maxFits=relative<1e-4?9:relative<.04?6:3;
            bound=Math.log(r.loss)+Math.log(r.n)*Math.min(14,r.ops)/r.n;
        }

        void offer(ScientificFormula f,String stage,List<Precision> estimates,double freedom) {
            int complexity=f.boundedOperationCount();
            if(complexity==0 || complexity>14 || !conservative(f.tree()) || r.deadline.stopRequested())return;
            double total=0,ws=0,difference=0;
            int begin=0;
            for(int end:ends) {
                double a=0,b=0;
                for(int i=begin;i<end;i++) {
                    double z=f.applyAsDouble(r.x[i]);
                    double e=z-r.y[i],old=prior[i]-r.y[i];
                    a+=e*e;b+=old*old;
                    difference+=(z-prior[i])*(z-prior[i]);
                }
                if(!(a<=1.35*b+1e-24*r.variance))return;
                total+=a;ws+=a*metric.weight()[begin]*metric.weight()[begin];begin=end;
            }
            if(!(total<=1.18*r.loss && ws<=1.18*weighted))return;
            if(difference<=1e-23*r.variance && complexity>=r.ops)return;
            if(discreteIncumbent) {
                if(complexity>=r.ops || freedom>0 || total>1.1*r.loss)return;
                try {
                    if(axes(new Tape(f,r.d))!=protectedAxes)return;
                }catch(IllegalArgumentException ex){return;}
            }
            if(total>=.99*r.loss && complexity>=r.ops && freedom>0)return;
            if(!FormulaDomain.finiteOn(f,r.lo,r.hi))return;
            double instability=stress(r,f);
            if(!(instability<=Math.min(50,Math.max(4,1.35*priorStress))))return;
            double score=Math.log(Math.max(1e-26*r.variance,.5*(total+r.loss*ws/weighted)))
                    +(Math.log(r.n)*(complexity+freedom)+Math.log1p(instability))/r.n;
            if(score<bound-1e-5) {
                bound=score;
                best=new Proposal(f,stage,estimates,instability,score);
            }
        }

        void refine(ScientificFormula f,boolean preserve) {
            if(spent>=maxFits || f.boundedOperationCount()>24 || f.depth()>23 || r.deadline.stopRequested())return;
            Tape t;
            try {t=new Tape(f,r.d);}catch(IllegalArgumentException ex){return;}
            if(t.count==0 || t.count>6 || t.count*5>=r.n)return;
            double[] initial=Arrays.copyOf(t.start,t.count);
            double ss=0;
            for(int i=0;i<r.n;i++) {
                double v=f.applyAsDouble(r.x[i])-r.y[i];ss+=v*v;
                if(!(ss<=3*r.loss))return;
            }
            spent++;
            var free=r.optimize(t,initial,metric);
            if(free==null || !(free.loss()<=1.2*weighted))return;
            var cov=inverse(free.h(),0);
            if(cov==null)return;
            boolean[] lock=new boolean[t.count];
            var p=free.p().clone();
            int remaining=t.count;
            for(int j=0;j<t.count;j++) {
                double radius=2.58*Math.sqrt(cov[j][j]*free.loss()/(r.n-t.count));
                if(shortNumber(initial[j]) && (preserve || Math.abs(initial[j]-p[j])<=radius)) {
                    lock[j]=true;p[j]=initial[j];remaining--;
                }
            }
            var fitted=remaining==0?r.evaluate(t,p,metric):refit(r,t,metric,p,lock);
            if(fitted==null || fitted.loss()>1.16*weighted)return;
            var inv=reduced(fitted,lock,0);
            if(inv==null)return;
            var parameters=new Choice[t.count];
            var info=new ArrayList<Precision>();
            double degrees=0;
            for(int j=0;j<t.count;j++) {
                double value=fitted.p()[j];
                double radius=lock[j]?2.58*Math.sqrt(cov[j][j]*free.loss()/(r.n-t.count)):
                        2.58*Math.sqrt(inv[j][j]*fitted.loss()/(r.n-remaining));
                if(!Double.isFinite(radius+value))return;
                int places=digits(value,radius);
                info.add(new Precision(value,radius,places,lock[j]));
                double v=value;
                if(!lock[j]) {
                    degrees++;
                    for(double unit=1;unit<=1e6;unit*=10) {
                        double rounded=Math.rint(value*unit)/unit;
                        if(Math.abs(rounded-value)<=.6*radius && (unit==1 || unit<=Math.pow(10,places+1))) {
                            v=rounded;degrees-=.85;break;
                        }
                    }
                }
                parameters[j]=new Choice(v,literal(v),0);
            }
            shared(t,parameters,info);
            var result=t.build(t.size-1,parameters);
            offer(result,remaining<t.count?"locked":"precision",info,degrees);
        }

        // Try a single symbolic value in several locations of a nonlinear
        // expression. The outer scale may for example equal an inner scale.
        void shared(Tape tape,Choice[] parameters,List<Precision> info) {
            if(tape.count<2 || tape.count>4)return;
            for(int i=0;i<tape.count;i++) {
                var a=info.get(i);
                if(a.locked || !(a.radius>0))continue;
                for(int j=i+1;j<tape.count;j++) {
                    var b=info.get(j);
                    if(b.locked || Math.abs(a.value-b.value)>a.radius+b.radius)continue;
                    var narrow=a.radius<b.radius?a:b;
                    for(var c:r.choices(new Estimate(narrow.value,narrow.radius/2.58,
                            narrow.value-narrow.radius,narrow.value+narrow.radius))) {
                        if(Math.abs(c.value()-a.value)>a.radius || Math.abs(c.value()-b.value)>b.radius)continue;
                        var linked=parameters.clone();
                        linked[i]=c;linked[j]=c;
                        offer(tape.build(tape.size-1,linked),"shared-tree",info,c.cost()*.3);
                    }
                }
            }
        }

        // Fit a single coefficient shared across related subtrees. Search
        // linear, nonlinear and doubled-angle relationships in the same basis.
        void project(ScientificFormula basis) {
            double norm=0,dot=0;
            for(int i=0;i<r.n;i++) {
                double u=basis.applyAsDouble(r.x[i]),w=metric.weight()[i];
                norm+=w*w*u*u;dot+=w*w*r.y[i]*u;
            }
            double a=dot/norm;
            if(!Double.isFinite(a) || Math.abs(a)>1e6)return;
            double ss=0;
            for(int i=0;i<r.n;i++) {
                double v=(r.y[i]-a*basis.applyAsDouble(r.x[i]))*metric.weight()[i];
                ss+=v*v;
                if(!(ss<=1.1*weighted))return;
            }
            double radius=2.58*Math.sqrt(ss/(r.n-1)/norm);
            if(!Double.isFinite(radius))return;
            var info=List.of(new Precision(a,radius,digits(a,radius),false));
            // Prefer a previously represented small rational to a new
            // decimal only if the joint projection supports that value.
            double nearest=Double.NaN;
            for(double z:simple)if(Math.abs(a-z)<=radius && (!Double.isFinite(nearest)
                    || Math.abs(a-z)<Math.abs(a-nearest)))nearest=z;
            if(Double.isFinite(nearest)) {
                offer(literal(nearest).multiply(basis),"anchored",info,0);
                return;
            }
            for(var c:r.choices(new Estimate(a,radius/2.58,a-radius,a+radius))) {
                if(c.value()==0)continue;
                var f=c.value()==1?basis:c.expression().multiply(basis);
                offer(f,"relation",info,c.value()==Math.rint(c.value())?0:c.cost()*.42);
            }
        }

        void relations(ScientificFormula u) {
            project(u);
            project(u.add(literal(1)));
            project(u.multiply(u.add(literal(1))));
            project(u.multiply(u.log()));
            project(literal(1).divide(u.sqrt()));
            project(u.sin().multiply(u.cos()));
            project(u.sin().add(u.cos()));
        }
    }

    public Proposal search(double[][] x,double[] y,double[] prior,int operations,
                           List<ScientificFormula> trees,EquationSearchDeadline limit) {
        return search(List.of(new Series(x,y)),prior,operations,trees,limit);
    }

    /** Use only series known to measure the same law, in order of concatenation. */
    public Proposal search(List<Series> data,double[] prior,int operations,
                           List<ScientificFormula> trees,EquationSearchDeadline limit) {
        if(data.isEmpty() || operations<0)throw new IllegalArgumentException();
        int n=0,d=data.getFirst().inputs[0].length;
        int[] ends=new int[data.size()];
        for(int j=0;j<data.size();j++) {
            var block=data.get(j);
            if(block.inputs[0].length!=d)throw new IllegalArgumentException();
            n=Math.addExact(n,block.targets.length);
            ends[j]=n;
        }
        if(prior.length!=n)throw new IllegalArgumentException();
        if(n<20 || n>160 || d>12 || limit.stopRequested())return null;
        var x=new double[n][];
        double[] y=new double[n];
        int offset=0;
        for(var block:data) {
            System.arraycopy(block.inputs,0,x,offset,block.inputs.length);
            System.arraycopy(block.targets,0,y,offset,block.targets.length);
            offset+=block.targets.length;
        }
        double mean=0,ss=0,variance=0;
        boolean integral=true;
        for(int i=0;i<n;i++) {
            mean+=y[i]/n;
            ss+=(y[i]-prior[i])*(y[i]-prior[i]);
            integral&=x[i][0]==Math.rint(x[i][0]);
        }
        for(double v:y)variance+=(v-mean)*(v-mean);
        double fraction=ss/variance;
        if(integral || !(fraction>1e-18 && fraction<.15) || !Double.isFinite(ss+variance))return null;
        var run=new Run(x,y,variance,ss,operations,limit);
        var first=trees.isEmpty()?null:trees.getFirst();
        var s=new State(run,prior,ends,first);
        return refineSeries(s,trees,first);
    }

    private Proposal refineSeries(State s,List<ScientificFormula> trees,ScientificFormula first) {
        Run run=s.r;
        int d=run.d;
        var limit=run.deadline;
        if(first!=null && first.boundedOperationCount()<=14) {
            try {
                var signature=new Tape(first,d);
                if(protectedStructure(signature)) {
                    // Only the original form with its simple values held
                    // fixed may compete with the incumbent in this case.
                    if(!allShort(signature))s.refine(first,true);
                    return limit.stopRequested()?null:s.best;
                }
                s.protectedAxes=State.axes(signature);
                if(signature.count==0) {
                    if(run.ops<=3)return null;
                    s.discreteIncumbent=true;
                }
            }catch(IllegalArgumentException ex){return null;}
        }
        refineTrees(s,trees,run,limit);
        if(run.best!=null)s.offer(run.best.formula(),"continuation",List.of(),0);
        if(d<=5 && !limit.stopRequested()) {
            for(int j=0;j<d;j++)s.relations(input(j));
            for(int j=0;j<Math.min(2,trees.size());j++)
                if(trees.get(j).boundedOperationCount()<=3)s.relations(trees.get(j));
        }
        return limit.stopRequested()?null:s.best;
    }

    private static boolean protectedOperation(Tape tape,boolean[] compact,boolean[] depends,int i,int a,int b) {
        if((tape.op[i]==Op.SIN || tape.op[i]==Op.COS) && compact[a]
                && tape.op[a]!=null && tape.count>0 && allShort(tape))return true;
        if(tape.op[i]==Op.ADD || tape.op[i]==Op.SUBTRACT)return false;
        if(tape.slot[a]>=0 && recurringFraction(tape.start[tape.slot[a]]))return true;
        if(b>=0 && tape.slot[b]>=0 && recurringFraction(tape.start[tape.slot[b]]))return true;
        if(!depends[a] && tape.op[a]!=null && compact[a])return true;
        if(b>=0 && !depends[b] && tape.op[b]!=null && compact[b])return true;
        return false;
    }

    private void refineTrees(State s,List<ScientificFormula> trees,Run run,EquationSearchDeadline limit) {
        for(int i=0;i<Math.min(10,trees.size());i++) {
            var f=trees.get(i);
            s.remember(f);
            s.refine(f,false);
            // Spend the deeper continuation on plausible alternatives.
            if(i>=3 && i<s.maxFits+3 && run.loss/run.variance<.05 && f.boundedOperationCount()<=18
                    && s.ends.length==1 && !limit.stopRequested()) {
                double error=0;
                for(int j=0;j<run.n && error<=4*run.loss;j++) {
                    double e=f.applyAsDouble(run.x[j])-run.y[j];
                    error+=e*e;
                }
                if(error<=4*run.loss)run.trial(f,"continuation");
            }
        }
    }
}
