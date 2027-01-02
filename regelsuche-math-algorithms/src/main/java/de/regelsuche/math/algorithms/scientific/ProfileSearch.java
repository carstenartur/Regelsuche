package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.IntervalSearch.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional post-fit stage. All selection, including covariance selection,
 * uses only observations supplied by the caller. */
public final class ProfileSearch {
    public record Diagnostics(int structures, int profiles, int supporters, double likelihoodRatio) {}
    public record Proposal(ScientificFormula formula, String stage, Noise noise, Diagnostics diagnostics) {}
    private record Fit(Tape tape, Model model, Metric metric, double[] se, int ops) {}
    private record Link(int source, int target, double factor, boolean circle) {
        double value(double a) {
            return circle ? factor*Math.sqrt(1-a*a) : factor*a;
        }
        double slope(double a) {
            return circle ? -a/value(a) : factor;
        }
    }

    /** Profile out nuisance coefficients under fixed coordinates or one
     * equality constraint. Project both residual gradient and normal matrix
     * through the Jacobian of the constraint at each iteration. */
    private static Model profile(Run r, Fit fit, double[] fixed, Link link) {
        var p=fit.model.p().clone();
        int[] index=new int[p.length];
        int k=0;
        for(int i=0;i<p.length;i++) {
            if(Double.isFinite(fixed[i]))p[i]=fixed[i];
            else if(link==null || link.target!=i)index[k++]=i;
        }
        if(link!=null)p[link.target]=link.value(p[link.source]);
        var m=r.evaluate(fit.tape,p,fit.metric);
        if(k==0)return m;
        double damping=.0001;
        for(int step=0;step<7 && m!=null;step++) {
            if(r.deadline.stopRequested())return null;
            double[][] h=new double[k][k];
            double[] g=new double[k];
            int t=link==null?0:link.target;
            double slope=link==null?0:link.slope(p[link.source]);
            if(!Double.isFinite(slope))return null;
            projectDerivatives(m,link,slope,index,t,k,g,h);
            var inv=inverse(h,damping);
            if(inv==null)break;
            var next=updateParameters(p,k,index,inv,g,link,t);
            var trial=r.evaluate(fit.tape,next,fit.metric);
            if(trial!=null && trial.loss()<m.loss()) {
                double gain=m.loss()-trial.loss();
                p=next;m=trial;damping*=.2;
                if(gain<=1e-9*m.loss())break;
            } else damping*=10;
        }
        return m;
    }

    // Fold boundaries break AR chains. The training side is contiguous,
    // with an unused observation between it and the validation block.
    private static Noise select(Run r,Tape tape,double[] initial) {
        double[] scores=new double[Noise.values().length];
        for(int side=0;side<2;side++) {
            int m=r.n/3;
            int start=side==0?m+1:0,end=side==0?r.n:r.n-m-1;
            double trainingMean=0,trainingVariance=0;
            for(int i=start;i<end;i++)trainingMean+=r.y[i]/(end-start);
            for(int i=start;i<end;i++)trainingVariance+=Math.pow(r.y[i]-trainingMean,2);
            if(!(trainingVariance>0))return Noise.WHITE;
            var train=new Run(Arrays.copyOfRange(r.x,start,end),Arrays.copyOfRange(r.y,start,end),
                    trainingVariance,r.loss,r.ops,r.deadline);
            var white=train.optimize(tape,initial,train.metric(Noise.WHITE,null));
            if(white==null)return Noise.WHITE;
            scoreFold(r,train,tape,white,trainingVariance,side,m,scores);
        }
        Noise winner=Noise.WHITE;
        for(var kind:Noise.values())if(scores[kind.ordinal()]<scores[winner.ordinal()])winner=kind;
        return winner;
    }

    private static final class Search {
        final Run r;
        final List<Fit> fits=new ArrayList<>();
        final int budget;
        final double incumbent;
        int profiles;
        double best;
        Proposal result;
        Search(Run run,int effort) {
            r=run;budget=effort;
            incumbent=Math.log(r.loss)+Math.log(r.n)*Math.min(14,r.ops)/r.n;
            best=incumbent;
        }
        // Direct projection also works when no archived model represents
        // a linear combination of these two functions.
        void project(ScientificFormula a,ScientificFormula b) {
            double aa=0,bb=0,ab=0,ay=0,by=0;
            for(int i=0;i<r.n;i++) {
                double u=a.applyAsDouble(r.x[i]),v=b.applyAsDouble(r.x[i]);
                aa+=u*u;bb+=v*v;ab+=u*v;ay+=u*r.y[i];by+=v*r.y[i];
            }
            double det=aa*bb-ab*ab;
            if(!(det>1e-10*aa*bb))return;
            double first=(ay*bb-by*ab)/det,second=(by*aa-ay*ab)/det;
            if(!Double.isFinite(first+second))return;
            var offset=Run.seed(second);
            collect(Run.seed(first).multiply(a).add(Tape.is(b,1)?offset:offset.multiply(b)));
        }

        void collect(ScientificFormula f) {
            if(f.boundedOperationCount()>22 || f.depth()>21 || r.deadline.stopRequested())return;
            Tape t;
            try {t=new Tape(f,r.d);}catch(IllegalArgumentException ex){return;}
            if(t.count==0 || t.count>6 || t.count*6>=r.n)return;
            for(int j=0;j<t.size;j++)if(t.op[j]==Op.ABS || t.op[j]==Op.SIGN)return;
            var p=Arrays.copyOf(t.start,t.count);
            var m=r.metric(Noise.WHITE,null);
            var initial=r.evaluate(t,p,m);
            if(initial==null || initial.loss()>Math.max(10*r.loss,.05*r.variance))return;
            var model=r.optimize(t,p,m);
            if(model==null || model.loss()>1.5*r.loss)return;
            for(var old:fits)if(Arrays.equals(old.tape.op,t.op) && Arrays.equals(old.tape.axis,t.axis)
                    && Arrays.equals(old.model.p(),model.p()) && Arrays.equals(old.model.residual(),model.residual()))return;
            var noise=select(r,t,p);
            if(noise!=Noise.WHITE) {
                m=r.metric(noise,model.residual());
                model=r.optimize(t,model.p(),m);
                if(model==null)return;
            }
            double[][] inv=inverse(model.h(),0);
            if(inv==null)return;
            double[] se=new double[t.count];
            for(int i=0;i<t.count;i++) {
                se[i]=Math.sqrt(inv[i][i]*model.loss()/(r.n-t.count));
                if(!Double.isFinite(se[i]))return;
            }
            fits.add(new Fit(t,model,m,se,f.boundedOperationCount()));
        }

        // An alternative model can support a value, but it does not
        // supply independent observations or reduce its standard error.
        int support(Fit self,double z) {
            int votes=0;
            for(var other:fits)if(other!=self) {
                for(int j=0;j<other.se.length;j++) {
                    double center=other.model.p()[j];
                    if(Math.abs(z-center)<=Math.min(.04*Math.max(.1,Math.abs(z)),2*other.se[j])) {
                        votes++;break;
                    }
                }
            }
            return votes;
        }
        boolean exhausted(){return profiles>=budget || r.deadline.stopRequested();}
        Model test(Fit f,double[] fixed,Link link) {
            if(exhausted())return null;
            profiles++;
            return profile(r,f,fixed,link);
        }
        double lr(Fit f,Model m) {
            if(m==null)return Double.POSITIVE_INFINITY;
            double eps=1e-24*r.variance;
            return r.n*Math.log((m.loss()+eps)/(f.model.loss()+eps));
        }

        void offer(Fit f,Model m,Choice[] choices,Link link,int votes,String stage) {
            int free=0;
            var bindings=choices.clone();
            for(int i=0;i<bindings.length;i++)if(bindings[i]==null) {
                double value=m.p()[i];
                bindings[i]=new Choice(value,literal(value),0);
                if(link==null || i!=link.target)free++;
            }
            var expr=f.tape.build(f.tape.size-1,bindings);
            int size=expr.boundedOperationCount();
            if(size==0 || size>14 || !conservative(expr.tree()) || !FormulaDomain.finiteOn(expr,r.lo,r.hi))return;
            double error=0;
            for(int i=0;i<r.n;i++) {
                double v=r.y[i]-expr.applyAsDouble(r.x[i]);
                error+=v*v;
            }
            if(!(error<=1.19*r.loss && error<.095*r.variance))return;
            double complexity=size+1.6*free-.45*Math.min(3,votes);
            double score=Math.log(Math.max(error,r.variance*1e-25))+complexity*Math.log(r.n)/r.n;
            if(!(score<best-.005))return;
            if(error>.65*r.loss && free>0 && link==null)return;
            best=score;
            result=new Proposal(expr,stage,f.metric.kind(),new Diagnostics(fits.size(),profiles,votes,lr(f,m)));
        }

        void links(Fit f,double[] fixed) {
            var p=f.model.p();
            for(int i=0;i<p.length;i++)for(int j=i+1;j<p.length;j++) {
                for(double factor:new double[]{1,-1,2,-2,.5,-.5,3,1.0/3,0}) {
                    if(exhausted())return;
                    boolean circle=factor==0;
                    var link=new Link(i,j,circle?Math.copySign(1,p[j]):factor,circle);
                    if(!(Math.abs(link.value(p[i])-p[j])<=3*(f.se[j]+Math.abs(link.slope(p[i]))*f.se[i])))continue;
                    var model=test(f,fixed,link);
                    if(lr(f,model)<=3.84)offer(f,model,new Choice[p.length],link,0,
                            circle?"unit-circle":factor==1?"shared":"ratio");
                }
            }
        }

        void search(Fit f) {
            var p=f.model.p();
            double[] fixed=new double[p.length];
            Arrays.fill(fixed,Double.NaN);
            links(f,fixed);
            var choices=new Choice[p.length];
            int total=0,bound=0;
            // Each likelihood comparison re-fits the remaining free coordinates.
            // Re-test the cumulative binding, since correlated estimates can
            // each be plausible yet be inconsistent when bound together.
            for(int j=0;j<p.length && !exhausted();j++) {
                double radius=Math.max(1e-11,4*f.se[j]);
                var candidates=new ArrayList<>(r.choices(new Estimate(p[j],f.se[j],p[j]-radius,p[j]+radius)));
                for(var other:fits)if(other!=f) {
                    for(double z:other.model.p())if(Math.abs(z-p[j])<=radius) {
                        double mean=.5*(z+p[j]);
                        for(double unit:new double[]{1,10,100,1000,10000}) {
                            double v=Math.rint(mean*unit)/unit;
                            if(Math.abs(v-p[j])<=radius && Math.abs(z-v)<=radius) {
                                candidates.add(new Choice(v,literal(v),.7+.25*Math.log10(unit)));
                                break;
                            }
                        }
                    }
                }
                double bestCost=Double.POSITIVE_INFINITY;
                Choice selected=null;
                int votes=0;
                for(var c:candidates) {
                    if(c.cost()>=3 || exhausted())continue;
                    fixed[j]=c.value();
                    var m=test(f,fixed,null);
                    double delta=lr(f,m);
                    if(!(delta<=6.64+2*bound))continue;
                    int count=support(f,c.value());
                    double cost=delta+3*c.cost()-1.25*count;
                    if(cost<bestCost){bestCost=cost;selected=c;votes=count;}
                }
                fixed[j]=selected==null?Double.NaN:selected.value();
                choices[j]=selected;
                total+=votes;
                if(selected!=null)bound++;
            }
            if(bound==0)return;
            var model=test(f,fixed,null);
            if(lr(f,model)<=6.64+2*(bound-1))
                offer(f,model,choices,null,total,total>0?"consensus":"profile");
        }
    }

    /** Spend more profile evaluations on small residuals. Use a fixed
     * evaluation budget so machine load cannot change the traversal. */
    public Proposal search(double[][] x,double[] y,double[] prior,int operations,
                           List<ScientificFormula> trees,EquationSearchDeadline limit) {
        EquationCandidateContext.checkObservations(x,y);
        if(y.length!=prior.length || operations<0)throw new IllegalArgumentException();
        int n=y.length;
        if(n<24 || n>160 || limit.stopRequested())return null;
        double mean=0,loss=0,var=0;
        boolean integral=true;
        for(int i=0;i<n;i++) {
            double e=y[i]-prior[i];
            mean+=y[i];loss+=e*e;
            integral&=Math.rint(x[i][0])==x[i][0];
        }
        mean/=n;
        for(double v:y)var+=(v-mean)*(v-mean);
        double ratio=loss/var;
        if(integral || !(ratio>1e-17 && ratio<.12) || !Double.isFinite(var+loss))return null;
        if(!trees.isEmpty() && operations<=12 && trees.getFirst().boundedOperationCount()==operations) {
            try {
                if(new Tape(trees.getFirst(),x[0].length).count==0)return null;
            } catch(IllegalArgumentException ex) { return null; }
        }
        return searchModels(x,y,prior,operations,trees,limit,ratio,var,loss);
    }

    private static void projectDerivatives(Model m,Link link,double slope,int[] index,int t,int k,
        double[] g,double[][] h) {
        for(int i=0;i<k;i++) {
            int a=index[i];
            double u=link!=null && a==link.source?slope:0;
            g[i]=m.gradient()[a]+u*m.gradient()[t];
            for(int j=0;j<k;j++) {
                int b=index[j];
                double v=link!=null && b==link.source?slope:0;
                h[i][j]=m.h()[a][b]+u*m.h()[t][b]+v*m.h()[a][t]+u*v*m.h()[t][t];
            }
        }
    }

    private static void scoreFold(Run r,Run train,Tape tape,Model white,double trainingVariance,
        int side,int m,double[] scores) {
        for(var noise:Noise.values()) {
            var metric=train.metric(noise,white.residual());
            var fit=noise==Noise.WHITE?white:train.optimize(tape,white.p(),metric);
            int ix=noise.ordinal();
            if(fit==null){scores[ix]=Double.POSITIVE_INFINITY;continue;}
            boolean relative=noise==Noise.RELATIVE || noise==Noise.RELATIVE_AR1;
            double floor=.12*Math.sqrt(trainingVariance/train.n);
            double mult=relative?metric.weight()[0]*Math.max(floor,Math.abs(train.y[0]-white.residual()[0])):1;
            double var=Math.max(fit.loss()/(train.n-tape.count),1e-22*trainingVariance/train.n);
            double prev=0;
            for(int j=0;j<m;j++) {
                int i=side==0?j:r.n-m+j;
                double mu=tape.eval(r.x[i],fit.p(),null);
                double w=relative?mult/Math.max(floor,Math.abs(mu)):1;
                double v=w*(r.y[i]-mu);
                double scale=j==0?Math.sqrt(1-metric.rho()*metric.rho()):1;
                double e=v*scale-metric.rho()*prev;
                scores[ix]+=Math.log(var)-2*Math.log(w*scale)+e*e/var;
                prev=v;
            }
            scores[ix]+=metric.penalty();
        }
    }

    private Proposal searchModels(double[][] x,double[] y,double[] prior,int operations,
        List<ScientificFormula> trees,EquationSearchDeadline limit,double ratio,double var,double loss) {
        int n=y.length;
        var r=new Run(x,y,var,loss,operations,limit);
        var s=new Search(r,ratio<.001?84:ratio<.03?52:32);
        for(int i=0;i<Math.min(trees.size(),ratio<.03?6:3);i++)s.collect(trees.get(i));
        if(x[0].length<=3)for(int j=0;j<x[0].length;j++) {
            var u=input(j);
            s.project(u,literal(1));
            s.project(u.cos(),u.sin());
            s.project(u.cos(),literal(1));
            s.project(u.sin(),literal(1));
            for(int h=0;h<j;h++)s.project(u,input(h));
        }
        s.fits.sort(Comparator.comparingDouble(f->Math.log(f.model.loss())+f.ops*Math.log(n)/n));
        for(var f:s.fits)if(!s.exhausted())s.search(f);
        if(limit.stopRequested() || s.result==null || !trees.isEmpty()
                && trees.getFirst().tree().equals(s.result.formula.tree()))return null;
        // For a compact fit, changing a coefficient without simplifying
        // the expression must improve the Gaussian deviance by one unit.
        // Penalize such substitutions even if other trees agree on rounding.
        double change=0,proposedLoss=0;
        for(int i=0;i<n;i++) {
            double delta=s.result.formula.applyAsDouble(x[i])-prior[i];
            change+=delta*delta;
            double residual=(y[i]-prior[i])-delta;
            proposedLoss+=residual*residual;
        }
        if(operations<=12 && s.result.formula.boundedOperationCount()>=operations
                && proposedLoss>=loss*Math.exp(-1.0/n))return null;
        return change>1e-22*var?s.result:null;
    }

    private static double[] updateParameters(double[] p,int k,int[] index,double[][] inv,double[] g,Link link,int t) {
        double[] next=p.clone();
        for(int i=0;i<k;i++)for(int j=0;j<k;j++)next[index[i]]+=inv[i][j]*g[j];
        if(link!=null)next[t]=link.value(next[link.source]);
        return next;
    }
}
