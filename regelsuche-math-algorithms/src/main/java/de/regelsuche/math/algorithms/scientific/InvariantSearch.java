package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import de.regelsuche.math.algorithms.scientific.TransformSearch.Link;
import java.util.*;

/** Optional bounded refinement for a completed discovery. No reference targets required. */
public final class InvariantSearch {
    public record Proposal(ScientificFormula formula,String source) {}
    private final List<List<ScientificFormula>> library;
    private static final Link[] OUTER={Link.EXP,Link.LOG,Link.ROOT,Link.RECIPROCAL,
            Link.TANH,Link.SINE,Link.REFLECTED_SINE,Link.COSINE,Link.NEGATIVE_COSINE};

    public InvariantSearch(SubtreeGrammar grammar) {
        var bases=new ArrayList<List<ScientificFormula>>();
        for(int d=1;d<=4;d++) {
            var terms=new LinkedHashMap<String,ScientificFormula>();
            for(int j=0;j<d;j++)terms.put(input(j).expression(),input(j));
            for(var f:grammar.instantiate(d,48))terms.putIfAbsent(f.expression(),f);
            bases.add(List.copyOf(terms.values()));
        }
        library=List.copyOf(bases);
    }

    /** Inverse images of affine laws have constant derivative w.r.t. their argument.
     * Use normalized first divided differences on fitting rows only. */
    static double variation(double[] u,double[] v) {
        int count=0,last=-1;
        double mean=0,scatter=0;
        for(int i=0;i<u.length && count<10;i++) {
            if(i%5==4)continue;
            if(last>=0) {
                double h=u[i]-u[last];
                if(Math.abs(h)<=1e-10*(1+Math.abs(u[i])))continue;
                double derivative=(v[i]-v[last])/h;
                double delta=derivative-mean;
                mean+=delta/++count;
                scatter+=delta*(derivative-mean);
            }
            last=i;
        }
        if(count<4 || !(Math.abs(mean)>1e-14))return Double.POSITIVE_INFINITY;
        return Math.sqrt(Math.max(0,scatter)/count)/Math.abs(mean);
    }

    private static ScientificFormula snap(double value,double tolerance) {
        if(!Double.isFinite(value) || Math.abs(value)>1e6)return null;
        return new IntervalCoefficientSearch.Estimate(value,tolerance).rational(48).orElse(null);
    }

    /** Joint intercept and slope, Huber iteratively reweighted least squares.
     * Rows 4,9,... are reserved for a validation check in the original coordinates. */
    static ScientificFormula robust(ScientificFormula term,double[] u,double[] v) {
        double a=0,b=0,scale=0;
        var error=new double[u.length];
        for(int pass=0;pass<4;pass++) {
            double total=0,mx=0,my=0,ss=0,xy=0;
            for(int i=0;i<v.length;i++) if(i%5!=4) {
                double residual=Math.abs(a*u[i]+b-v[i]);
                double w=pass==0 || residual<=scale?1:scale/residual;
                total+=w;
                double delta=u[i]-mx;
                mx+=delta*w/total;
                my+=(v[i]-my)*w/total;
                ss+=w*delta*(u[i]-mx);
                xy+=w*delta*(v[i]-my);
            }
            if(!(ss>1e-15))return null;
            a=xy/ss;b=my-a*mx;
            if(!Double.isFinite(a+b) || Math.abs(a)<1e-10)return null;
            int k=0;
            for(int i=0;i<v.length;i++)if(i%5!=4)error[k++]=Math.abs(a*u[i]+b-v[i]);
            Arrays.sort(error,0,k);
            scale=Math.max(1e-12,2*error[k/2]);
            if(scale<1e-10)break;
        }
        double tolerance=Math.max(1e-10,Math.min(.004,scale*2));
        var slope=snap(a,tolerance);
        var offset=snap(b,tolerance);
        if(slope==null || offset==null || Math.abs(a)<=tolerance)return null;
        var product=Math.abs(a-1)<=tolerance?term:slope.multiply(term);
        return Math.abs(b)<=tolerance?product:product.add(offset);
    }

    private static double loss(ScientificFormula f,double[][] x,double[] y,int fold) {
        if(f==null)return Double.POSITIVE_INFINITY;
        double sum=0;
        for(int i=0;i<y.length;i++)if((i%5==4?1:0)==fold) {
            double error=(f.applyAsDouble(x[i])-y[i])/(1+Math.abs(y[i]));
            if(!Double.isFinite(error))return Double.POSITIVE_INFINITY;
            sum+=error*error;
        }
        return sum;
    }
    private record Basis(ScientificFormula term,double[] values) {}
    private record Branch(List<Link> path,double[] values,double priority) {
        ScientificFormula forward(ScientificFormula inner) {
            for(int i=path.size()-1;i>=0;i--)inner=path.get(i).forward(inner);
            return inner;
        }
    }

    private static Branch inverse(Branch parent,Link link,List<Basis> bases) {
        var values=new double[parent.values.length];
        for(int i=0;i<values.length;i++) {
            values[i]=link.inverse(parent.values[i]);
            if(!Double.isFinite(values[i]))return null;
        }
        var path=new ArrayList<>(parent.path);
        path.add(link);
        double best=Double.POSITIVE_INFINITY;
        for(var basis:bases)best=Math.min(best,variation(basis.values,values));
        return new Branch(path,values,best);
    }

    private static final class State {
        final double[][] x;
        final double[] y;
        final double train,check;
        final EquationSearchDeadline clock;
        Proposal choice;
        double best=Double.POSITIVE_INFINITY;
        State(double[][] x,double[] y,ScientificFormula incumbent,EquationSearchDeadline clock) {
            this.x=x;this.y=y;this.clock=clock;
            train=loss(incumbent,x,y,0);
            check=loss(incumbent,x,y,1);
        }
        void inspect(Branch branch,List<Basis> terms) {
            for(var basis:terms) {
                if(clock.stopRequested())return;
                if(!(variation(basis.values,branch.values)<.08))continue;
                var fit=robust(basis.term,basis.values,branch.values);
                if(fit==null)continue;
                var f=branch.forward(fit);
                double a=loss(f,x,y,0),b=loss(f,x,y,1);
                boolean exact=TransformSearch.matches(f,x,y);
                if(!exact && !(y.length>=30 && a<.25*train && b<.25*check
                        && a+b<1e-7*y.length && check<Double.POSITIVE_INFINITY))continue;
                double score=exact?f.operationCount()*1e-25:1e-18+a+b;
                if(score<best) {
                    best=score;
                    choice=new Proposal(f,(exact?"exact":"robust")+"-"+branch.path.size());
                }
            }
        }
        void explore(Branch parent,List<Basis> terms,int depth) {
            if(depth==0 || clock.stopRequested())return;
            var children=new ArrayList<Branch>();
            for(var link:OUTER) {
                if(clock.stopRequested())return;
                if(!parent.path.isEmpty()) {
                    var last=parent.path.getLast();
                    if((last==Link.EXP && link==Link.LOG)||(last==Link.LOG && link==Link.EXP)
                            || (last==Link.RECIPROCAL && link==last))continue;
                }
                var child=inverse(parent,link,terms);
                if(child!=null)children.add(child);
            }
            children.sort(Comparator.comparingDouble(Branch::priority));
            for(var child:children) {
                if(clock.stopRequested())return;
                if(child.priority<.08)inspect(child,terms);
            }
            if(best<1e-18)return;
            for(int i=0;i<Math.min(3,children.size());i++) {
                explore(children.get(i),terms,depth-1);
                if(best<1e-18 || clock.stopRequested())return;
            }
        }
    }

    // Preserve a previously discovered shape when only origin or scale differs.
    static boolean sameShape(ScientificFormula f,double[][] x,double[] y) {
        double offset=y[0]-f.applyAsDouble(x[0]);
        int largest=0;
        for(int i=1;i<y.length;i++)if(Math.abs(y[i])>Math.abs(y[largest]))largest=i;
        double scale=y[largest]/f.applyAsDouble(x[largest]);
        boolean translation=true,proportional=Double.isFinite(scale) && scale!=0;
        for(int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            double tol=1e-12*(1+Math.abs(y[i]));
            translation &= Math.abs(v+offset-y[i])<=tol;
            proportional &= Math.abs(v*scale-y[i])<=tol;
            if(!translation && !proportional)return false;
        }
        return true;
    }

    public Optional<Proposal> refine(double[][] x,double[] y,ScientificFormula incumbent,
            EquationSearchDeadline clock) {
        EquationCandidateContext.checkObservations(x,y);
        int d=x[0].length;
        if(clock.stopRequested() || d>4 || x.length<8)return Optional.empty();
        boolean fits=incumbent!=null && TransformSearch.matches(incumbent,x,y);
        if(fits && incumbent.operationCount()<=3)return Optional.empty();
        if(!fits && incumbent!=null && sameShape(incumbent,x,y))return Optional.empty();
        var discrete=DiscreteSupport.find(x,y,clock);
        if(clock.stopRequested() || discrete.ambiguous())return Optional.empty();
        if(discrete.formula()!=null && (!fits || discrete.formula().operationCount()+3<incumbent.operationCount()))
            return Optional.of(new Proposal(discrete.formula(),"support"));
        if(fits) {
            if(incumbent.portableTree().isPresent() && incumbent.operationCount()<40) {
                var signs=new DomainEquivalence.Sign[d];
                Arrays.fill(signs,DomainEquivalence.Sign.UNKNOWN);
                var simplified=new DomainEquivalence(signs).normal(incumbent);
                if(simplified.operationCount()<incumbent.operationCount() && TransformSearch.matches(simplified,x,y))
                    return Optional.of(new Proposal(simplified,"domain"));
            }
            return Optional.empty();
        }
        if(x.length<15)return Optional.empty();
        var state=new State(x,y,incumbent,clock);
        var terms=new ArrayList<Basis>();
        for(var term:library.get(d-1)) {
            if(clock.stopRequested())return Optional.empty();
            var values=new double[x.length];
            boolean valid=true;
            for(int i=0;i<x.length;i++) {
                values[i]=term.applyAsDouble(x[i]);
                if(!Double.isFinite(values[i])){valid=false;break;}
            }
            if(valid)terms.add(new Basis(term,values));
        }
        var root=new Branch(List.of(),y,0);
        state.inspect(root,terms);
        if(state.best>=1e-18)state.explore(root,terms,3);
        return Optional.ofNullable(state.choice);
    }
}
