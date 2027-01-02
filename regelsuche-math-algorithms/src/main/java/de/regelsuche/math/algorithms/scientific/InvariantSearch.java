package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.Expr;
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
                double score=exact?f.boundedOperationCount()*1e-25:1e-18+a+b;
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
        if(fits && incumbent.boundedOperationCount()<=3)return Optional.empty();
        if(!fits && incumbent!=null && sameShape(incumbent,x,y))return Optional.empty();
        var discrete=DiscreteSupport.find(x,y,clock);
        if(clock.stopRequested() || discrete.ambiguous())return Optional.empty();
        if(discrete.formula()!=null && (!fits || discrete.formula().boundedOperationCount()+3<incumbent.boundedOperationCount()))
            return Optional.of(new Proposal(discrete.formula(),"support"));
        if(fits) {
            if(incumbent.portableTree().isPresent() && incumbent.boundedOperationCount()<40) {
                var signs=new DomainEquivalence.Sign[d];
                Arrays.fill(signs,DomainEquivalence.Sign.UNKNOWN);
                var simplified=new DomainEquivalence(signs).normal(incumbent);
                if(simplified.boundedOperationCount()<incumbent.boundedOperationCount() && TransformSearch.matches(simplified,x,y))
                    return Optional.of(new Proposal(simplified,"domain"));
            }
            return Optional.empty();
        }
        return exploreBasis(x,y,incumbent,clock,d);
    }

    /**
     * Sound but incomplete normalization over the reals on the common domain.
     * A sign must be a caller guarantee, never a guess from sampled inputs.
     * No comparison of sampled values is a proof.
     */
    public static final class DomainEquivalence {
        public enum Sign { UNKNOWN, POSITIVE, NONNEGATIVE, NEGATIVE, NONPOSITIVE, ZERO }
        private final Sign[] axes;

        public DomainEquivalence(Sign... axes) {
            if (axes.length==0 || axes.length>MAX_INPUTS) throw new IllegalArgumentException("dimensions");
            this.axes=axes.clone();
            for (Sign sign:this.axes) Objects.requireNonNull(sign);
        }
        private static boolean op(Expr node,Op operator) {
            return node instanceof FunctionExpr f && !isLiteral(f) && operation(f)==operator;
        }
        private static boolean number(Expr node,double value) {
            return node instanceof FunctionExpr f && isLiteral(f) && literalValue(f)==value;
        }
        private Sign sign(Expr node) {
            if(node instanceof VariableExpr v) return axes[Integer.parseInt(v.name().substring(1))];
            var f=(FunctionExpr) node;
            if(isLiteral(f))return literalValue(f)>0?Sign.POSITIVE:literalValue(f)<0?Sign.NEGATIVE:Sign.ZERO;
            if(op(f,Op.EXP))return Sign.POSITIVE;
            if(op(f,Op.SQRT)||op(f,Op.ABS)||square(f))return Sign.NONNEGATIVE;
            return Sign.UNKNOWN;
        }
        private static boolean square(Expr e) {
            if(!(e instanceof FunctionExpr f))return false;
            return (op(f,Op.MULTIPLY) && f.argument().equals(f.arguments().get(1)))
                || (op(f,Op.POWER) && number(f.arguments().get(1),2));
        }
        private Expr absolute(Expr node) {
            return switch(sign(node)) {
                case POSITIVE, NONNEGATIVE, ZERO -> node;
                case NEGATIVE, NONPOSITIVE -> literal(-1).multiply(fromPortableTree(node,axes.length)).tree();
                case UNKNOWN -> fromPortableTree(node,axes.length).abs().tree();
            };
        }
        private Expr reduce(Expr node) {
            if(!(node instanceof FunctionExpr f) || isLiteral(f))return node;
            var args=f.arguments().stream().map(this::reduce).toList();
            var a=args.getFirst();
            if(op(f,Op.ABS))return absolute(a);
            if(op(f,Op.SQRT) && square(a))return absolute(((FunctionExpr)a).argument());
            if(op(f,Op.LOG) && op(a,Op.EXP))return ((FunctionExpr)a).argument();
            if(op(f,Op.EXP) && op(a,Op.LOG) && sign(((FunctionExpr)a).argument())==Sign.POSITIVE)
                return ((FunctionExpr)a).argument();
            if(op(f,Op.DIVIDE) && a.equals(args.get(1)) && (sign(a)==Sign.POSITIVE||sign(a)==Sign.NEGATIVE))
                return literalTree(1);
            if(op(f,Op.POWER) && number(args.get(1),2) && op(a,Op.SQRT)) {
                var inner=((FunctionExpr)a).argument();
                if(sign(inner)==Sign.POSITIVE||sign(inner)==Sign.NONNEGATIVE||sign(inner)==Sign.ZERO)return inner;
            }
            return new FunctionExpr(f.name(),args);
        }
        public ScientificFormula normal(ScientificFormula f) {
            var root=f.portableTree().orElseThrow();
            fromPortableTree(root,axes.length);
            return fromPortableTree(reduce(root),axes.length);
        }
        public boolean provenEqual(ScientificFormula a,ScientificFormula b) {
            return normal(a).tree().equals(normal(b).tree());
        }
    }

    /** A bounded version space for integer observations.
     * Repeat measurements cannot increase the number of independent arguments.
     * The search never resolves a tie by looking at an external data set. */
    static final class DiscreteSupport {
        private DiscreteSupport() {}
        record Choice(ScientificFormula formula,boolean ambiguous) {}
        private record Atom(int exponent,boolean geometric,double value) {
            ScientificFormula bind(ScientificFormula x) {
                var n=literal(exponent);
                return geometric?n.pow(x):x.pow(n);
            }
        }
        private static boolean same(double a,double b) {
            return Double.isFinite(a) && Math.abs(a-b)<=Math.max(1e-12,8*Math.ulp(b));
        }
        private static final class Pool {
            private ScientificFormula best;
            private boolean ambiguous;
            void offer(ScientificFormula f,double[][] x,double[] y) {
                if(best!=null && f.boundedOperationCount()>best.boundedOperationCount())return;
                for(int i=0;i<y.length;i++)if(!same(f.applyAsDouble(x[i]),y[i]))return;
                if(best==null || f.boundedOperationCount()<best.boundedOperationCount()) {
                    best=f;
                    ambiguous=false;
                } else if(!f.tree().equals(best.tree()))ambiguous=true;
            }
        }
        static Choice find(double[][] x,double[] y,EquationSearchDeadline clock) {
            int n=x.length,d=x[0].length;
            if(n>128 || d>4)return new Choice(null,false);
            int anchor=0;
            for(int i=0;i<n;i++) {
                if(y[i]!=Math.rint(y[i]) || Math.abs(y[i])>1e30)return new Choice(null,false);
                if(Math.abs(y[i])>Math.abs(y[anchor]))anchor=i;
            }
            if(Math.abs(y[anchor])<16)return new Choice(null,false);
            var pool=new Pool();
            for(int j=0;j<d;j++) {
                var support=new HashMap<Double,Double>();
                boolean valid=true;
                for(int i=0;i<n;i++) {
                    double u=x[i][j];
                    if(u!=Math.rint(u)||u<0||u>128){valid=false;break;}
                    var prev=support.put(u,y[i]);
                    if(prev!=null && !same(prev,y[i])){valid=false;break;}
                }
                if(!valid || support.size()<2 || new HashSet<>(support.values()).size()<2)continue;
                double u=x[anchor][j],target=y[anchor];
                var v=input(j);
                var atoms=new ArrayList<Atom>();
                for(int p=2;p<=64;p++) {
                    atoms.add(new Atom(p,false,Math.pow(u,p)));
                    if(p<=24)atoms.add(new Atom(p,true,Math.pow(p,u)));
                }
                if(!offerAtoms(x,y,clock,pool,v,atoms,u,target,support.size()))return new Choice(null,true);
                if(support.size()>=3 && target>0)for(int p=2;p<=20;p++) {
                    if(clock.stopRequested())return new Choice(null,true);
                    double root=Math.rint(Math.pow(target,1.0/p));
                    if(!same(Math.pow(root,p),target))continue;
                    for(int a=1;a<=16;a++) {
                        double b=root-u*a;
                        if(b==0 || Math.abs(b)>16)continue;
                        var base=a==1?v:v.multiply(literal(a));
                        pool.offer(base.add(literal(b)).pow(literal(p)),x,y);
                    }
                }
            }
            return new Choice(pool.ambiguous?null:pool.best,pool.ambiguous);
        }

        private static boolean offerAtoms(double[][] x,double[] y,EquationSearchDeadline clock,Pool pool,
                                          ScientificFormula v,List<Atom> atoms,double u,double target,int levels) {
            for(int i=0;i<atoms.size();i++) {
                if(clock.stopRequested())return false;
                var a=atoms.get(i);
                double av=a.value();
                if(same(av,target))pool.offer(a.bind(v),x,y);
                if(levels<3)continue;
                double shift=target-av;
                if(shift!=0 && Math.abs(shift)<=128 && shift==Math.rint(shift))
                    pool.offer(a.bind(v).add(literal(shift)),x,y);
                if(same(av+u,target))pool.offer(a.bind(v).add(v),x,y);
                if(same(av-u,target))pool.offer(a.bind(v).subtract(v),x,y);
                if(same(u-av,target))pool.offer(v.subtract(a.bind(v)),x,y);
                for(int k=0;k<i;k++) {
                    var b=atoms.get(k);
                    double bv=b.value();
                    if(same(av+bv,target))pool.offer(a.bind(v).add(b.bind(v)),x,y);
                    if(same(av-bv,target))pool.offer(a.bind(v).subtract(b.bind(v)),x,y);
                    if(same(bv-av,target))pool.offer(b.bind(v).subtract(a.bind(v)),x,y);
                    if(a.geometric()!=b.geometric() && same(av*bv,target))
                        pool.offer(a.bind(v).multiply(b.bind(v)),x,y);
                }
            }
            return true;
        }
    }

    private Optional<Proposal> exploreBasis(double[][] x,double[] y,ScientificFormula incumbent,
        EquationSearchDeadline clock,int d) {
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
