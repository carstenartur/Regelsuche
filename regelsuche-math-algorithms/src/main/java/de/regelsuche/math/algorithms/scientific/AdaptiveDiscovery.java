package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.Expr;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/** Bounded, resumable competition between independent expression grammars.
 * The caller supplies a monotone CPU clock in ns. A Session is single-threaded. */
public final class AdaptiveDiscovery {
    private final List<List<ScientificFormula>> grammars;
    public record Proposal(ScientificFormula formula,String source) {}
    public AdaptiveDiscovery(List<SubtreeGrammar> sources) {
        if(sources.size()<2)throw new IllegalArgumentException("competing grammars required");
        var rules=new ArrayList<List<ScientificFormula>>();
        for(var grammar:sources) {
            var terms=new ArrayList<ScientificFormula>();
            terms.add(input(0));
            terms.addAll(grammar.instantiate(1,12));
            rules.add(List.copyOf(terms));
        }
        grammars=List.copyOf(rules);
    }
    /** The caller must keep the observation arrays unchanged for the session lifetime. */
    public Session start(double[][] x,double[] y,ScientificFormula incumbent) {
        EquationCandidateContext.checkObservations(x,y);
        return new Session(x,y,incumbent);
    }
    private static final class Lane {
        final String name;
        final boolean product;
        final List<ScientificFormula[]> bases;
        final int limit;
        int cursor;
        long cost;
        double merit;
        Lane(String name,boolean product,List<ScientificFormula[]> bases,int limit,double merit) {
            this.name=name;this.product=product;this.bases=bases;this.limit=limit;this.merit=merit;
        }
        double priority() {
            if(cursor==0)return Double.POSITIVE_INFINITY;
            return (.15+merit*merit)/(1+cost/20000.0);
        }
    }

    public final class Session {
        private final double[][] x;
        private final double[] y;
        private final ScientificFormula incumbent;
        private final int d;
        private final ArrayList<Lane> lanes=new ArrayList<>();
        private boolean initialized,done;
        private Proposal best;
        private int attempts;
        private long committedAt;
        public long committedAt(){return committedAt;}

        private Session(double[][] x,double[] y,ScientificFormula incumbent) {
            this.x=x;this.y=y;this.incumbent=incumbent;d=x[0].length;
        }
        public Optional<Proposal> best(){return Optional.ofNullable(best);}
        public boolean complete(){return done;}
        public int attempts(){return attempts;}
        private boolean initialize(LongSupplier cpu,long until) {
            if(x.length<8 || d>4){done=true;return true;}
            if(incumbent!=null && TransformSearch.matches(incumbent,x,y)) {
                var canonical=PowerCanonicalizer.canonical(incumbent,d);
                if(canonical.isPresent() && TransformSearch.matches(canonical.get(),x,y)) {
                    long now=cpu.getAsLong();
                    if(now>=until)return false;
                    committedAt=now;
                    best=new Proposal(canonical.get(),"power");
                }
                done=true;
                return true;
            }
            if(incumbent!=null && InvariantSearch.sameShape(incumbent,x,y)){done=true;return true;}
            boolean discrete=true;
            for(var row:x)for(double u:row)if(u!=Math.rint(u)||u<0||u>128)discrete=false;
            if(discrete)lanes.add(new Lane("series",false,List.of(),d*4*31,1));
            if(x.length<15)return true;
            double add=.5,mul=.5;
            if(d==2) {
                var remaining=new EquationSearchDeadline(1,cpu);
                var estimate=LocalDifferential.estimate(x,y,0,1,0,remaining);
                if(estimate!=null) {
                    double a=estimate.additiveError(),b=estimate.productError();
                    if(Double.isFinite(a+b)) {
                        add=b/(a+b+1e-12);
                        mul=a/(a+b+1e-12);
                    }
                }
            }
            var union=new ArrayList<ScientificFormula[]>();
            int index=0;
            for(var grammar:grammars) {
                var bases=new ArrayList<ScientificFormula[]>();
                for(var t:grammar) {
                    var row=new ScientificFormula[d];
                    for(int j=0;j<d;j++)row[j]=t.withInputs(new ScientificFormula[]{input(j)});
                    bases.add(row);
                    if(bases.size()>1 || index==0)union.add(row);
                }
                lanes.add(new Lane("single-"+index,false,bases,d*bases.size(),.5));
                if(d>=2) {
                    int pairs=bases.size()*bases.size()*d*(d-1)/2;
                    lanes.add(new Lane("sum-"+index,false,bases,pairs,add));
                    lanes.add(new Lane("product-"+index,true,bases,pairs,mul));
                }
                index++;
            }
            if(d>=2) {
                int pairs=union.size()*union.size()*d*(d-1)/2;
                lanes.add(new Lane("sum-mixed",false,union,pairs,add));
                lanes.add(new Lane("product-mixed",true,union,pairs,mul));
            }
            return true;
        }

        private ScientificFormula propose(Lane lane) {
            int k=lane.cursor;
            if(lane.name.equals("series"))
                return SeparableFit.discrete(x,y,k%d,2+k/d/4,k/d%4);
            var terms=lane.bases;
            SeparableFit.Fit fit;
            if(lane.name.startsWith("single")) {
                fit=SeparableFit.fit(x,y,terms.get(k/d)[k%d],null,false);
            } else {
                int pairs=d*(d-1)/2;
                int axis=k%pairs; k/=pairs;
                int j=1;
                while(axis>=j){axis-=j;j++;}
                int width=terms.size();
                var a=terms.get(k%width)[axis];
                var b=terms.get(k/width)[j];
                fit=SeparableFit.fit(x,y,a,b,lane.product);
            }
            lane.merit=.75*lane.merit+.25*Math.max(0,Math.min(1,fit.merit()));
            return fit.model();
        }

        /** Continue at the first uncommitted item. Only candidates fully validated
         * before the deadline can replace the previous checkpoint. */
        public Optional<Proposal> resume(LongSupplier cpu,long until,int maximumSteps) {
            if(maximumSteps<0)throw new IllegalArgumentException("steps");
            if(done || maximumSteps==0 || cpu.getAsLong()>=until)return best();
            if(!initialized) {
                if(!initialize(cpu,until))return best();
                initialized=true;
            }
            for(int step=0;step<maximumSteps && !done;step++) {
                long t=cpu.getAsLong();
                if(t>=until)break;
                Lane lane=null;
                for(var option:lanes)if(option.cursor<option.limit &&
                        (lane==null || option.priority()>lane.priority()))lane=option;
                if(lane==null){done=true;break;}
                var candidate=propose(lane);
                boolean accept=candidate!=null && (best==null || candidate.boundedOperationCount()<best.formula.boundedOperationCount())
                        && TransformSearch.matches(candidate,x,y);
                long end=cpu.getAsLong();
                if(end>=until)break;
                lane.cost+=Math.max(1,end-t);
                lane.cursor++;attempts++;
                if(accept){best=new Proposal(candidate,lane.name);committedAt=end;}
            }
            return best();
        }
    }

    /** Factor one exact shared logarithm from an exponential. No numerical base guessing. */
    public static final class PowerCanonicalizer {
        private PowerCanonicalizer() {}
        private record Factor(double base,ScientificFormula exponent) {}
        private static boolean op(Expr node,Op kind) {
            return node instanceof FunctionExpr f && !isLiteral(f) && operation(f)==kind;
        }
        private static Factor factor(Expr e,int d) {
            if(!(e instanceof FunctionExpr f) || isLiteral(f))return null;
            if(op(e,Op.LOG) && f.argument() instanceof FunctionExpr b && isLiteral(b) && literalValue(b)>0)
                return new Factor(literalValue(b),literal(1));
            if(f.arguments().size()!=2)return null;
            var left=f.argument();
            var right=f.arguments().get(1);
            var a=factor(left,d);
            if(op(e,Op.ADD)||op(e,Op.SUBTRACT)) {
                var b=factor(right,d);
                if(a==null || b==null || a.base!=b.base)return null;
                return new Factor(a.base,op(e,Op.ADD)?a.exponent.add(b.exponent):a.exponent.subtract(b.exponent));
            }
            if(a!=null && op(e,Op.DIVIDE))
                return new Factor(a.base,a.exponent.divide(fromPortableTree(right,d)));
            if(op(e,Op.MULTIPLY)) {
                if(a!=null)return new Factor(a.base,a.exponent.multiply(fromPortableTree(right,d)));
                var b=factor(right,d);
                if(b!=null)return new Factor(b.base,b.exponent.multiply(fromPortableTree(left,d)));
            }
            return null;
        }
        private static Expr rewrite(Expr node,int d) {
            if(!(node instanceof FunctionExpr f)||isLiteral(f))return node;
            if(op(f,Op.EXP)) {
                var fact=factor(f.argument(),d);
                if(fact!=null)return literal(fact.base).pow(fact.exponent).tree();
            }
            return new FunctionExpr(f.name(),f.arguments().stream().map(child->rewrite(child,d)).toList());
        }
        public static Optional<ScientificFormula> canonical(ScientificFormula f,int d) {
            if(f.portableTree().isEmpty() || f.boundedOperationCount()>48)return Optional.empty();
            var tree=rewrite(f.tree(),d);
            if(tree.equals(f.tree()))return Optional.empty();
            return Optional.of(fromPortableTree(tree,d));
        }
    }
}
