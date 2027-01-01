package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Fit constants of competing expression trees on the same observations. */
public final class IntervalSearch {
    public enum Noise { WHITE, RELATIVE, AR1, RELATIVE_AR1 }
    /** Local linearized interval, conditional on the structure and noise model. */
    public record Estimate(double center, double standardError, double lower, double upper) {}
    public record Proposal(ScientificFormula formula, String stage, Noise noise,
                           List<Estimate> estimates, double score) {
        public Proposal { estimates = List.copyOf(estimates); }
    }
    record Choice(double value, ScientificFormula expression, double cost) {}
    private record Binding(Choice[] values, double cost) {}
    record Metric(Noise kind, double[] weight, double rho, double penalty) {}
    record Model(double[] p, double[] residual, double loss, double[][] h, double[] gradient) {}
    private static final int PARAMS = 20;
    private static final List<Choice> CONSTANTS = constants();

    private static List<Choice> constants() {
        var list = new ArrayList<Choice>();
        list.add(new Choice(0,literal(0),0));
        for (int i=1;i<=16;i++) list.add(new Choice(i,literal(i),i<=3?.1:.4));
        for (int q=2;q<=12;q++) for (int p=1;p<=24;p++) {
            int a=p,b=q;
            while(b!=0){int t=a%b; a=b; b=t;}
            if(a==1) list.add(new Choice((double)p/q,literal(p).divide(literal(q)),.7+.05*q));
        }
        var pi=literal(4).multiply(literal(1).atan());
        for(var f:List.of(pi,literal(1).exp(),literal(2).sqrt(),literal(3).sqrt(),
                literal(5).sqrt(),literal(2).log(),literal(5).sqrt().add(literal(1)).divide(literal(2)))) {
            for(int k=1;k<=4;k++) {
                var div=k==1?f:f.divide(literal(k));
                list.add(new Choice(div.applyAsDouble(new double[0]),div,k==1?.65:1.2));
                if(k>1) {
                    var mult=literal(k).multiply(f);
                    list.add(new Choice(mult.applyAsDouble(new double[0]),mult,1.3));
                }
            }
        }
        return List.copyOf(list);
    }

    /** Post-order tape. Each occurrence of a free literal has a separate
     * parameter. Propagate adjoints back through all nested subexpressions. */
    static final class Tape {
        final Op[] op=new Op[128];
        final int[] left=new int[128],right=new int[128],axis=new int[128],slot=new int[128];
        final double[] value=new double[128],adjoint=new double[128],start=new double[PARAMS];
        int size,count;
        Tape(ScientificFormula formula,int width) {
            Arrays.fill(axis,-1); Arrays.fill(slot,-1);
            compile(formula.tree(),width,false);
        }
        int compile(Expr node,int width,boolean exponent) {
            if(size>=128)throw new IllegalArgumentException("Tree too large");
            if(node instanceof VariableExpr v) {
                int j=Integer.parseInt(v.name().substring(1));
                if(j<0 || j>=width)throw new IllegalArgumentException("Input axis");
                axis[size]=j;
            } else {
                var f=(FunctionExpr)node;
                if(isLiteral(f)) {
                    double z=literalValue(f);
                    value[size]=z;
                    if(!exponent && z!=Math.rint(z) && Math.abs(z)<1e8) {
                        if(count==PARAMS)throw new IllegalArgumentException("Too many parameters");
                        start[count]=z; slot[size]=count++;
                    }
                } else {
                    Op operation=operation(f);
                    int a=compile(f.argument(),width,false);
                    int b=f.arguments().size()==1?-1:compile(f.arguments().get(1),width,operation==Op.POWER);
                    if(size>=128)throw new IllegalArgumentException("Tree too large");
                    left[size]=a;right[size]=b;op[size]=operation;
                }
            }
            return size++;
        }
        double eval(double[] row,double[] p,double[] jac) {
            for(int i=0;i<size;i++) {
                if(axis[i]>=0)value[i]=row[axis[i]];
                else if(slot[i]>=0)value[i]=p[slot[i]];
                else if(op[i]!=null)value[i]=op[i].evaluate(value[left[i]],right[i]<0?0:value[right[i]]);
                if(!Double.isFinite(value[i]))return Double.NaN;
            }
            if(jac==null)return value[size-1];
            Arrays.fill(adjoint,0,size,0);
            adjoint[size-1]=1;
            for(int i=size-1;i>=0;i--) {
                double d=adjoint[i];
                if(slot[i]>=0)jac[slot[i]]=d;
                if(op[i]==null || d==0)continue;
                int a=left[i],b=right[i];
                double u=value[a],v=b<0?0:value[b];
                switch(op[i]) {
                    case ADD -> {adjoint[a]+=d;adjoint[b]+=d;}
                    case SUBTRACT -> {adjoint[a]+=d;adjoint[b]-=d;}
                    case MULTIPLY -> {adjoint[a]+=d*v;adjoint[b]+=d*u;}
                    case DIVIDE -> {adjoint[a]+=d/v;adjoint[b]-=d*value[i]/v;}
                    case POWER -> {
                        if(v!=0)adjoint[a]+=d*v*Math.pow(u,v-1);
                        adjoint[b]+=d*value[i]*Math.log(u);
                    }
                    case SIN -> adjoint[a]+=d*Math.cos(u);
                    case COS -> adjoint[a]-=d*Math.sin(u);
                    case TAN -> adjoint[a]+=d*(1+value[i]*value[i]);
                    case LOG -> adjoint[a]+=d/u;
                    case EXP -> adjoint[a]+=d*value[i];
                    case TANH -> adjoint[a]+=d*(1-value[i]*value[i]);
                    case ATAN -> adjoint[a]+=d/(1+u*u);
                    case SQRT -> adjoint[a]+=.5*d/value[i];
                    case ABS -> adjoint[a]+=d*Math.signum(u);
                    case SIGN -> { /* locally constant away from zero */ }
                }
            }
            return value[size-1];
        }
        ScientificFormula build(int i,Choice[] choices) {
            if(axis[i]>=0)return input(axis[i]);
            if(slot[i]>=0)return choices[slot[i]].expression;
            if(op[i]==null)return literal(value[i]);
            var a=build(left[i],choices);
            if(right[i]<0)return a.unary(op[i]);
            var b=build(right[i],choices);
            if(op[i]==Op.MULTIPLY) {
                if(is(a,1))return b;
                if(is(b,1))return a;
                if(is(a,0)||is(b,0))return literal(0);
            }
            if(op[i]==Op.ADD && is(a,0))return b;
            if((op[i]==Op.ADD || op[i]==Op.SUBTRACT) && is(b,0))return a;
            return a.binary(op[i],b);
        }
        static boolean is(ScientificFormula f,double z) {
            return f.tree() instanceof FunctionExpr fn && isLiteral(fn) && literalValue(fn)==z;
        }
    }

    // Diagonal equilibration keeps different physical units comparable.
    static double[][] inverse(double[][] h,double damping) {
        int n=h.length;
        double[][] a=new double[n][2*n];
        double[] scale=new double[n];
        for(int i=0;i<n;i++) {
            scale[i]=Math.sqrt(h[i][i]);
            if(!(scale[i]>0 && Double.isFinite(scale[i])))return null;
        }
        for(int i=0;i<n;i++) {
            for(int j=0;j<n;j++)a[i][j]=h[i][j]/scale[i]/scale[j];
            a[i][i]+=damping;
            a[i][i+n]=1;
        }
        for(int j=0;j<n;j++) {
            int k=j;
            for(int i=j+1;i<n;i++)if(Math.abs(a[i][j])>Math.abs(a[k][j]))k=i;
            var tmp=a[j];a[j]=a[k];a[k]=tmp;
            double v=a[j][j];
            if(!(Math.abs(v)>1e-10))return null;
            for(int i=j;i<2*n;i++)a[j][i]/=v;
            for(int i=0;i<n;i++)if(i!=j) {
                double f=a[i][j];
                for(int l=j;l<2*n;l++)a[i][l]-=f*a[j][l];
            }
        }
        for(int i=0;i<n;i++)for(int j=0;j<n;j++)a[i][j]=a[i][j+n]/scale[i]/scale[j];
        return a;
    }

    static final class Run {
        final double[][] x;
        final double[] y,lo,hi;
        final int n,d;
        final double variance,loss;
        final int ops;
        final EquationSearchDeadline deadline;
        Proposal best;
        double bound;
        Run(double[][] x,double[] y,double variance,double loss,int ops,EquationSearchDeadline limit) {
            this.x=x;this.y=y;this.variance=variance;this.loss=loss;this.ops=ops;deadline=limit;
            n=y.length;d=x[0].length;
            lo=x[0].clone();hi=lo.clone();
            for(var row:x)for(int j=0;j<d;j++){lo[j]=Math.min(lo[j],row[j]);hi[j]=Math.max(hi[j],row[j]);}
            bound=Math.min(.04*variance,loss*Math.exp(Math.min(ops,14)*Math.log(n)/n));
        }

        Metric metric(Noise kind,double[] residual) {
            double[] w=new double[n];
            boolean relative=kind==Noise.RELATIVE || kind==Noise.RELATIVE_AR1;
            boolean ar=kind==Noise.AR1 || kind==Noise.RELATIVE_AR1;
            double scale=Math.sqrt(variance/n),lag=0,ss=0,log=0;
            for(int i=0;i<n;i++) {
                w[i]=relative?scale/Math.max(.12*scale,Math.abs(y[i]-residual[i])):1;
                log+=Math.log(w[i]);
            }
            double normalizer=Math.exp(-log/n);
            for(int i=0;i<n;i++) {
                w[i]*=normalizer;
                if(ar) {
                    double e=w[i]*residual[i];
                    ss+=e*e;
                    if(i>0)lag+=e*w[i-1]*residual[i-1];
                }
            }
            double rho=ss>0?Math.clamp(lag/ss,-.85,.85):0;
            double penalty=((relative?1:0)+(ar?1:0))*Math.log(n)-Math.log1p(-rho*rho);
            return new Metric(kind,w,rho,penalty);
        }

        Model evaluate(Tape t,double[] p,Metric m) {
            int k=p.length;
            double[] g=new double[k],r=new double[n],jac=new double[k],previous=new double[k];
            double[][] h=new double[k][k];
            double error=0;
            for(int i=0;i<n;i++) {
                r[i]=y[i]-t.eval(x[i],p,jac);
                double mult=i==0?Math.sqrt(1-m.rho*m.rho):1;
                double e=r[i]*m.weight[i]*mult-(i==0?0:m.rho*r[i-1]*m.weight[i-1]);
                error+=e*e;
                if(!Double.isFinite(error))return null;
                for(int j=0;j<k;j++) {
                    double v=jac[j]*m.weight[i];
                    jac[j]=v*mult-m.rho*previous[j];previous[j]=v;
                    g[j]+=jac[j]*e;
                    for(int l=0;l<=j;l++)h[j][l]+=jac[j]*jac[l];
                }
            }
            for(int j=0;j<k;j++)for(int l=0;l<j;l++)h[l][j]=h[j][l];
            return new Model(p,r,error,h,g);
        }

        Model optimize(Tape tape,double[] start,Metric metric) {
            Model current=evaluate(tape,start,metric);
            double lambda=1e-4;
            for(int step=0;step<12 && current!=null && current.loss>1e-27*variance;step++) {
                if(deadline.stopRequested())return null;
                double[][] inv=inverse(current.h,lambda);
                if(inv==null)break;
                double[] p=current.p.clone();
                for(int i=0;i<p.length;i++)for(int j=0;j<p.length;j++)p[i]+=inv[i][j]*current.gradient[j];
                var next=evaluate(tape,p,metric);
                if(next!=null && next.loss<current.loss) {
                    double change=current.loss-next.loss;
                    current=next;lambda=Math.max(1e-10,lambda*.25);
                    if(change<1e-10*current.loss)break;
                } else lambda*=10;
            }
            return current;
        }

        List<Choice> choices(Estimate estimate) {
            double z=estimate.center;
            var options=new ArrayList<Choice>();
            double tolerance=Math.max(1e-12,estimate.upper-z);
            for(var c:CONSTANTS) {
                if(Math.abs(Math.abs(z)-c.value)>tolerance)continue;
                double v=Math.copySign(c.value,z);
                var f=z<0 && v!=0?literal(-1).multiply(c.expression):c.expression;
                options.add(new Choice(v,f,c.cost+.6*Math.abs(z-v)/tolerance));
            }
            for(double unit=10;unit<=1000000;unit*=10) {
                double v=Math.rint(z*unit)/unit;
                if(v!=0 && Math.abs(z-v)<=tolerance) {
                    options.add(new Choice(v,literal(v),.85+.22*Math.log10(unit)));
                    break;
                }
            }
            options.sort(Comparator.comparingDouble(Choice::cost));
            var selected=new ArrayList<>(options.subList(0,Math.min(4,options.size())));
            selected.add(new Choice(z,literal(z),3));
            return selected;
        }

        void bind(Tape tape,Model model,Metric m,String stage) {
            var inv=inverse(model.h,0);
            if(inv==null)return;
            int k=tape.count;
            var estimates=new ArrayList<Estimate>();
            List<Binding> beam=List.of(new Binding(new Choice[k],0));
            for(int j=0;j<k;j++) {
                double se=Math.sqrt(inv[j][j]*model.loss/(n-k));
                double z=model.p[j];
                if(!Double.isFinite(se+z))return;
                double radius=Math.max(2.58*se,2e-12*Math.max(1,Math.abs(z)));
                var estimate=new Estimate(z,se,z-radius,z+radius);
                estimates.add(estimate);
                var options=choices(estimate);
                var next=new ArrayList<Binding>();
                for(var b:beam)for(var c:options) {
                    var q=b.values.clone();q[j]=c;
                    next.add(new Binding(q,b.cost+c.cost));
                }
                next.sort(Comparator.comparingDouble(Binding::cost));
                beam=next.subList(0,Math.min(next.size(),16));
            }
            // A free fit is always retained even if no discrete branch agrees.
            var free=new Choice[k];
            for(int j=0;j<k;j++)free[j]=new Choice(model.p[j],literal(model.p[j]),3);
            var variants=new ArrayList<>(beam);
            variants.add(new Binding(free,3*k));
            double[] p=new double[k];
            for(var variant:variants) {
                for(int j=0;j<k;j++)p[j]=variant.values[j].value;
                double sse=0,weighted=0,prev=0;
                for(int i=0;i<n;i++) {
                    double e=y[i]-tape.eval(x[i],p,null);
                    sse+=e*e;
                    if(sse>bound*2)break;
                    double v=e*m.weight[i];
                    double residual=i==0?v*Math.sqrt(1-m.rho*m.rho):v-m.rho*prev;
                    prev=v; weighted+=residual*residual;
                }
                if(!(sse<=bound*2 && weighted<=model.loss*(1+Math.min(.5,6.64*k/(n-k)))+variance*1e-22))continue;
                var f=tape.build(tape.size-1,variant.values);
                int complexity=f.boundedOperationCount();
                if(ops<=5 && complexity>=ops && sse>.3*loss)continue;
                double penalty=((complexity+variant.cost)*Math.log(n)+m.penalty)/n;
                double score=Math.max(variance*1e-25,.65*sse+.35*weighted)*Math.exp(penalty);
                if(!(score<bound && sse<=loss*1.35 && FormulaDomain.finiteOn(f,lo,hi)))continue;
                // Prefer stable compact replacements when a flexible incumbent
                // has already fitted the signal to within its noise scale.
                if(variant.cost>=3 && sse>.6*loss && complexity>=ops-1)continue;
                double actual=0;
                for(int i=0;i<n;i++) {
                    double e=y[i]-f.applyAsDouble(x[i]);actual+=e*e;
                }
                if(!(actual<=sse*1.00001+1e-23*variance))continue;
                bound=score;
                best=new Proposal(f,stage,m.kind,estimates,score);
            }
        }

        void trial(ScientificFormula f,String stage) {
            if(f.boundedOperationCount()>35 || f.depth()>28 || deadline.stopRequested())return;
            Tape t;
            try { t=new Tape(f,d); } catch(IllegalArgumentException ex) { return; }
            if(t.count==0 || 3*t.count>=n)return;
            double[] p=Arrays.copyOf(t.start,t.count);
            var white=metric(Noise.WHITE,null);
            var base=optimize(t,p,white);
            if(base==null || !(base.loss<.08*variance && base.loss<=bound*2))return;
            bind(t,base,white,stage);
            if(base.loss<=1e-21*variance)return;
            // Each branch starts from the same unweighted fit. No single
            // classification can suppress a competing explanation.
            for(var kind:Noise.values())if(kind!=Noise.WHITE) {
                var m=metric(kind,base.residual);
                var next=optimize(t,base.p,m);
                if(next==null)continue;
                m=metric(kind,next.residual);
                next=optimize(t,next.p,m);
                if(next!=null)bind(t,next,m,stage);
            }
        }

        record Feature(ScientificFormula formula,double[] column) {}
        record Atom(Feature feature,double coefficient) {}
        record Phase(List<Atom> atoms,double[] angle,double power) {}

        void feature(List<Feature> list,ScientificFormula f) {
            double[] v=new double[n];
            double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
            for(int i=0;i<n;i++) {
                v[i]=f.applyAsDouble(x[i]);
                min=Math.min(min,v[i]);max=Math.max(max,v[i]);
            }
            if(max-min>.25 && max-min<=40 && Math.max(Math.abs(min),Math.abs(max))<100)
                list.add(new Feature(f,v));
        }

        void phaseSeed(Phase state) {
            double[] s=new double[n],c=new double[n];
            for(int i=0;i<n;i++){s[i]=Math.sin(state.angle[i]);c[i]=Math.cos(state.angle[i]);}
            double sy=0,ss=0,sc=0,sv=0,cv=0,cs=0,ys=0,yc=0;
            for(int i=0;i<n;i++) {
                sy+=y[i];ss+=s[i];sc+=c[i];sv+=s[i]*s[i];cv+=c[i]*c[i];cs+=s[i]*c[i];
                ys+=y[i]*s[i];yc+=y[i]*c[i];
            }
            sv-=ss*ss/n;cv-=sc*sc/n;cs-=ss*sc/n;ys-=sy*ss/n;yc-=sy*sc/n;
            double det=sv*cv-cs*cs;
            if(!(det>1e-6*sv*cv))return;
            double a=(ys*cv-yc*cs)/det,b=(yc*sv-ys*cs)/det;
            double amplitude=Math.hypot(a,b),offset=(sy-a*ss-b*sc)/n;
            double shift=Math.atan2(b,a);
            if(shift>Math.PI/2){shift-=Math.PI;amplitude=-amplitude;}
            if(shift< -Math.PI/2){shift+=Math.PI;amplitude=-amplitude;}
            ScientificFormula phase=null;
            for(var atom:state.atoms) {
                var term=seed(atom.coefficient).multiply(atom.feature.formula);
                phase=phase==null?term:phase.add(term);
            }
            if(phase==null)return;
            var candidate=seed(amplitude).multiply(phase.add(seed(shift)).sin()).add(seed(offset));
            trial(candidate,"phase");
        }

        // Integer literals in existing trees denote structural constants.
        // Mark generated seeds as free by a one-ulp perturbation.
        static ScientificFormula seed(double v) {
            return literal(v==Math.rint(v)?Math.nextUp(v):v);
        }

        // Fit a residual subtree and then refit every branch together.
        // Partial out the intercept while selecting an atom. The recursion
        // is bounded independently of the nesting of the supplied formula.
        void extend(ScientificFormula parent,int depth) {
            if(depth==0 || parent.boundedOperationCount()>18 || deadline.stopRequested())return;
            double[] r=new double[n];
            double avg=0,ss=0;
            for(int i=0;i<n;i++) {
                r[i]=y[i]-parent.applyAsDouble(x[i]);
                avg+=r[i];ss+=r[i]*r[i];
            }
            if(!(ss>variance*1e-14 && ss<.8*variance))return;
            avg/=n;
            double strongest=.35*(ss-n*avg*avg);
            ScientificFormula child=null;
            double coefficient=0,intercept=0;
            var basis=new ArrayList<Feature>();
            for(int j=0;j<d;j++) {
                var t=input(j);
                for(var f:List.of(t,t.multiply(t),t.sqrt(),t.log(),t.sin(),t.cos()))feature(basis,f);
            }
            for(var f:basis) {
                double sum=0;
                for(double v:f.column)sum+=v;
                double center=sum/n,cov=0,norm=0;
                for(int i=0;i<n;i++) {
                    double a=f.column[i]-center;
                    norm+=a*a;cov+=a*(r[i]-avg);
                }
                if(norm>0 && cov*cov>norm*strongest) {
                    strongest=cov*cov/norm;child=f.formula;
                    coefficient=cov/norm;intercept=avg-coefficient*center;
                }
            }
            if(child==null)return;
            var expanded=parent.add(seed(coefficient).multiply(child));
            if(Math.abs(intercept)>1e-9*Math.sqrt(variance/n))expanded=expanded.add(seed(intercept));
            trial(expanded,"subtree");
            extend(expanded,depth-1);
        }

        void phases() {
            if(n<36 || deadline.stopRequested())return;
            var features=new ArrayList<Feature>();
            for(int j=0;j<d;j++) {
                var t=input(j);
                feature(features,t);feature(features,t.multiply(t));feature(features,t.sqrt());feature(features,t.log());
                for(int h=0;h<j;h++)feature(features,t.multiply(input(h)));
            }
            if(features.isEmpty())return;
            if(d>1) {
                var axes=new ArrayList<Feature>();
                for(int j=0;j<d;j++)feature(axes,input(j));
                grow(axes);
            }
            grow(features);
        }

        void grow(List<Feature> features) {
            Phase state=new Phase(List.of(),new double[n],0);
            double[] s=new double[n],c=new double[n],angle=new double[n];
            // Forward selection in phase space with no fixed two-axis limit.
            for(int level=0;level<Math.min(PARAMS-3,Math.max(3,d));level++) {
                Phase next=null;
                for(var f:features) {
                    if(deadline.stopRequested())return;
                    for(int k=-5;k<=5;k++) {
                        if(k==0 || (level==0 && k<0))continue;
                        for(int i=0;i<n;i++) {
                            angle[i]=state.angle[i]+k*f.column[i];
                            s[i]=Math.sin(angle[i]);c[i]=Math.cos(angle[i]);
                        }
                        double power=WaveSearch.power(y,s,c);
                        if(power>state.power+.015 && (next==null || power>next.power)) {
                            var atoms=new ArrayList<>(state.atoms);
                            atoms.add(new Atom(f,k));next=new Phase(atoms,angle.clone(),power);
                        }
                    }
                }
                if(next==null)return;
                state=next;
                features.remove(state.atoms.getLast().feature);
                if(state.power>.43)phaseSeed(state);
                if(state.power>.995 || features.isEmpty())return;
            }
        }
    }

    // A small residual on a bounded sample gives little evidence for extrapolating
    // shifted roots, nonintegral powers or exponential growth. Accept those only
    // for a numerically exact reconstruction. Keep bounded exp(log(...)) scalings.
    static boolean conservative(Expr node) {
        if(node instanceof VariableExpr)return true;
        var f=(FunctionExpr)node;
        if(isLiteral(f))return true;
        switch(operation(f)) {
            case POWER -> {
                if(!(f.arguments().get(1) instanceof FunctionExpr power && isLiteral(power)))return false;
                double v=literalValue(power);
                if(v!=Math.rint(v) && !(Math.abs(v)==.5 && f.argument() instanceof VariableExpr))return false;
            }
            case EXP -> {
                if(!conservativeExponent(f))return false;
            }
            case SQRT -> {
                if(!(f.argument() instanceof VariableExpr)
                        && !(f.argument() instanceof FunctionExpr z && isLiteral(z)))return false;
            }
            default -> { }
        }
        for(var child:f.arguments())if(!conservative(child))return false;
        return true;
    }

    /** Structural integers and literal powers are held fixed. The remaining
     * finite nonintegral constants are optimized jointly in postorder. */
    public Proposal search(double[][] x,double[] y,double[] prior,int operations,
                           List<ScientificFormula> trees,EquationSearchDeadline limit) {
        EquationCandidateContext.checkObservations(x,y);
        int n=y.length;
        if(prior.length!=n || operations<0)throw new IllegalArgumentException();
        if(n<10 || n>160 || limit.stopRequested())return null;
        double mean=0,loss=0;
        boolean integral=true;
        for(int i=0;i<n;i++) {
            mean+=y[i];double e=prior[i]-y[i];loss+=e*e;
            integral&=x[i][0]==Math.rint(x[i][0]);
        }
        mean/=n;
        double variance=0;
        for(double v:y)variance+=(v-mean)*(v-mean);
        if(integral || !(variance>0 && Double.isFinite(loss+variance)))return null;
        if(loss<variance*1e-16)return null;
        return searchCandidates(x,y,operations,trees,limit,variance,loss);
    }

    private static boolean conservativeExponent(FunctionExpr f) {
        if(!(f.argument() instanceof FunctionExpr arg))return false;
        if(!isLiteral(arg)) {
            if(operation(arg)!=Op.MULTIPLY || !(arg.argument() instanceof FunctionExpr scale)
                    || !isLiteral(scale) || Math.abs(literalValue(scale))>1
                    || !(arg.arguments().get(1) instanceof FunctionExpr log)
                    || isLiteral(log) || operation(log)!=Op.LOG
                    || !(log.argument() instanceof VariableExpr))return false;
        }
        return true;
    }

    private Proposal searchCandidates(double[][] x,double[] y,int operations,
        List<ScientificFormula> trees,EquationSearchDeadline limit,double variance,double loss) {
        int n=y.length;
        var run=new Run(x,y,variance,Math.max(loss,variance*1e-23),operations,limit);
        for(int i=0;i<Math.min(3,trees.size());i++)
            run.trial(trees.get(i),"tree");
        if(!trees.isEmpty() && n>=24 && loss>variance*1e-8 && x[0].length<=6)
            run.extend(trees.getFirst(),2);
        if(loss>variance*1e-7 && (loss>.005*variance || operations>6))run.phases();
        if(limit.stopRequested() || run.best==null)return null;
        var proposed=run.best.formula;
        if(!trees.isEmpty() && proposed.tree().equals(trees.getFirst().tree()))return null;
        if(proposed.boundedOperationCount()>operations+2 && run.best.score>.25*loss)return null;
        if(run.best.score>variance*1e-20 && (proposed.boundedOperationCount()==0
                || proposed.boundedOperationCount()>14 || !conservative(proposed.tree())))return null;
        return run.best;
    }
}
