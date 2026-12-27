package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import de.regelsuche.ast.FunctionExpr;
import java.util.*;

/** Optional exact refinement. Training targets only. No benchmark identifiers. */
public final class TransformSearch {
    public enum Link {
        DIRECT, EXP, LOG, ROOT, RECIPROCAL, TANH, SINE, REFLECTED_SINE, COSINE, NEGATIVE_COSINE;
        double inverse(double y) {
            return switch (this) {
                case DIRECT -> y;
                case EXP -> Math.log(y);
                case LOG -> Math.exp(y);
                case ROOT -> y < 0 ? Double.NaN : y*y;
                case RECIPROCAL -> 1/y;
                case TANH -> .5*(Math.log1p(y)-Math.log1p(-y));
                case SINE -> Math.asin(y);
                case REFLECTED_SINE -> Math.PI-Math.asin(y);
                case COSINE -> Math.acos(y);
                case NEGATIVE_COSINE -> -Math.acos(y);
            };
        }
        ScientificFormula forward(ScientificFormula f) {
            return switch(this) {
                case DIRECT -> f;
                case EXP -> f.exp();
                case LOG -> f.log();
                case ROOT -> f.sqrt();
                case RECIPROCAL -> literal(1).divide(f);
                case TANH -> f.tanh();
                case SINE, REFLECTED_SINE -> f.sin();
                case COSINE, NEGATIVE_COSINE -> f.cos();
            };
        }
    }

    /** Gather unary productions once per independent solution, including nested occurrences. */
    private static void collect(de.regelsuche.ast.Expr node, Set<Op> ops) {
        if (node instanceof FunctionExpr f && !isLiteral(f)) {
            if (f.arguments().size()==1) ops.add(operation(f));
            for (var child:f.arguments()) collect(child,ops);
        }
    }
    private final List<Op> rules;
    public TransformSearch(List<ScientificFormula> solved) {
        var frequency=new EnumMap<Op,Integer>(Op.class);
        for (var solution:solved) {
            var ops=EnumSet.noneOf(Op.class);
            collect(solution.portableTree().orElseThrow(),ops);
            for (var op:ops) frequency.merge(op,1,Integer::sum);
        }
        rules=frequency.keySet().stream().filter(op->frequency.get(op)>=2)
            .sorted(Comparator.comparingInt(op->-frequency.get(op))).toList();
    }

    /** sqrt(t^2) = abs(t) on the real domain, including sign changes outside the sample. */
    static ScientificFormula normalize(ScientificFormula f,int d) {
        if (f.tree() instanceof FunctionExpr root && !isLiteral(root) && operation(root)==Op.SQRT
                && root.argument() instanceof FunctionExpr inner && !isLiteral(inner)) {
            var a=inner.argument();
            if ((operation(inner)==Op.MULTIPLY && a.equals(inner.arguments().get(1)))
                    || (operation(inner)==Op.POWER && inner.arguments().get(1) instanceof FunctionExpr p
                        && isLiteral(p) && literalValue(p)==2))
                return fromPortableTree(a,d).abs();
        }
        return f;
    }
    private List<ScientificFormula> basis(int d) {
        var terms=new ArrayList<ScientificFormula>();
        for(int i=0;i<d;i++) {
            var a=input(i);
            terms.add(a);
            terms.add(a.multiply(a));
            terms.add(literal(1).divide(a));
            for(var op:rules) terms.add(switch(op) {
                case SIN -> a.sin();
                case COS -> a.cos();
                case ABS -> a.abs();
                case TANH -> a.tanh();
                case EXP -> a.exp();
                case ATAN -> a.atan();
                case SIGN -> a.sign();
                case LOG -> a.log();
                case SQRT -> a.sqrt();
                default -> throw new IllegalStateException();
            });
            for(int j=0;j<i;j++) {
                terms.add(a.multiply(input(j)));
                terms.add(a.divide(input(j)));
                terms.add(input(j).divide(a));
            }
        }
        return terms;
    }
    private static ScientificFormula fraction(double v) {
        return new IntervalCoefficientSearch.Estimate(v,1e-10)
            .rational(100).orElse(null);
    }
    private static ScientificFormula fit(double[][] x,double[] target,ScientificFormula term) {
        // Estimate on a prefix of the fitting split, validate on all remaining rows.
        int n=Math.min(12,x.length);
        double mean=0,avg=0,ss=0,xy=0;
        int count=0;
        for(int i=0;i<n;i++) if(i%5!=4) {
            double u=term.applyAsDouble(x[i]),v=target[i];
            double delta=u-mean;
            mean+=delta/++count;
            avg+=(v-avg)/count;
            ss+=delta*(u-mean);
            xy+=delta*(v-avg);
        }
        double slope=xy/ss, offset=avg-slope*mean;
        if(!Double.isFinite(slope+offset) || Math.abs(slope)<1e-10 || ss<1e-15)return null;
        for(int i=0;i<n;i++) if(i%5!=4 &&
            !(Math.abs(slope*term.applyAsDouble(x[i])+offset-target[i])<=1e-10*(1+Math.abs(target[i]))))return null;
        var a=fraction(slope);
        var b=fraction(offset);
        if(a==null || b==null)return null;
        var f=Math.abs(slope-1)<1e-10?term:a.multiply(term);
        return Math.abs(offset)<1e-10?f:f.add(b);
    }
    private static ScientificFormula joint(double[][] x,double[] target,ScientificFormula first, ScientificFormula second) {
        double[][] columns=new double[3][12];
        double[] values=new double[12];
        for(int i=0,k=0;k<12;i++) if(i%5!=4) {
            columns[0][k]=1;
            columns[1][k]=first.applyAsDouble(x[i]);
            columns[2][k]=second.applyAsDouble(x[i]);
            values[k++]=target[i];
        }
        var e=IntervalCoefficientSearch.solve(columns,values);
        if(e==null || e[0].radius()>1e-8 || e[1].radius()>1e-8 || e[2].radius()>1e-8
                || Math.min(Math.abs(e[1].center()),Math.abs(e[2].center()))<1e-10)return null;
        var a=fraction(e[0].center());
        var b=fraction(e[1].center());
        var c=fraction(e[2].center());
        if(a==null || b==null || c==null)return null;
        var sum=b.multiply(first).add(c.multiply(second));
        return Math.abs(e[0].center())<1e-10?sum:sum.add(a);
    }
    static boolean matches(ScientificFormula f,double[][] x,double[] y) {
        for(int i=0;i<x.length;i++)
            if(!(Math.abs(f.applyAsDouble(x[i])-y[i])<=1e-12*(1+Math.abs(y[i]))))return false;
        return true;
    }

    /** Select a query with maximal prediction spread. Never consult test targets. */
    public static int query(List<ScientificFormula> models,double[][] pool) {
        int best=-1;
        double spread=1e-8;
        for(int i=0;i<pool.length;i++) {
            double lo=Double.POSITIVE_INFINITY, hi=Double.NEGATIVE_INFINITY;
            for(var model:models) {
                double v=model.applyAsDouble(pool[i]);
                if(!Double.isFinite(v)){lo=Double.NaN;break;}
                lo=Math.min(lo,v);
                hi=Math.max(hi,v);
            }
            double score=(hi-lo)/(1+Math.max(Math.abs(lo),Math.abs(hi)));
            if(score>spread){spread=score;best=i;}
        }
        return best;
    }
    // Small discrete domains: test low-description-length alternatives against
    // repeated observations. At least three distinct arguments for offset models.
    private static void powers(double[][] x,double[] y,int j,List<ScientificFormula> found,
            EquationSearchDeadline clock) {
        double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
        int distinct=0;
        var seen=new HashSet<Double>();
        for(var row:x) {
            double u=row[j];
            if(u!=Math.rint(u) || Math.abs(u)>1000)return;
            low=Math.min(low,u);
            high=Math.max(high,u);
            if(seen.add(u))distinct++;
        }
        if(distinct<3 || high-low<2)return;
        var v=input(j);
        for(int p=2;p<=64;p++) {
            if(clock.stopRequested())return;
            for(int mode=0;mode<4;mode++) {
                if(mode>0 && p>32)break;
                double u=x[0][j];
                double value=switch(mode) {
                    case 0 -> Math.pow(u,p);
                    case 1 -> Math.pow(p,u);
                    case 2 -> Math.pow(p,u*u);
                    default -> u*Math.pow(p,u);
                };
                double shift=Math.rint(y[0]-value);
                if(!(Math.abs(shift)<=32 && Math.abs(y[0]-value-shift)<1e-10))continue;
                var k=literal(p);
                var t=switch(mode) {
                    case 0 -> v.pow(k);
                    case 1 -> k.pow(v);
                    case 2 -> k.pow(v.multiply(v));
                    default -> v.multiply(k.pow(v));
                };
                if(shift!=0)t=t.add(literal(shift));
                if(matches(t,x,y))found.add(t);
            }
        }
    }
    public record Result(Optional<ScientificFormula> proposal,String reason) {}
    public Result refine(double[][] x,double[] y,ScientificFormula prior,EquationSearchDeadline clock) {
        EquationCandidateContext.checkObservations(x,y);
        int d=x[0].length;
        if(clock.stopRequested() || x.length<8 || d>4)return new Result(Optional.empty(),"skip");
        var candidates=new ArrayList<ScientificFormula>();
        if(x.length<=100)for(int j=0;j<d;j++)powers(x,y,j,candidates,clock);
        if(prior!=null && matches(prior,x,y)) {
            var simplified=normalize(prior,d);
            if(prior!=simplified && matches(simplified,x,y))return new Result(Optional.of(simplified),"domain");
            if(candidates.size()==1 && candidates.getFirst().operationCount()+2<prior.operationCount())
                return new Result(Optional.of(candidates.getFirst()),"compact-power");
            return new Result(Optional.empty(),"retain");
        }
        var terms=basis(d);
        double[] target=new double[y.length];
        for(var link:Link.values()) {
            if(!invertLink(link,y,target))continue;
            if(!fitLink(x,y,target,link,terms,candidates,clock))return new Result(Optional.empty(),"timeout");
        }
        if(candidates.size()>1) {
            double[][] pool=new double[Math.min(12,x.length)][d];
            for(int i=0;i<pool.length;i++)for(int j=0;j<d;j++)
                pool[i][j]=(x[i][j]+x[(i+j+1)%x.length][j])*.5;
            if(query(candidates,pool)>=0)return new Result(Optional.empty(),"ambiguous");
        }
        var best=candidates.stream().min(Comparator.comparingInt(ScientificFormula::operationCount));
        return new Result(best,best.isPresent()?"transform":"miss");
    }

    private boolean invertLink(Link link,double[] y,double[] target) {
        boolean valid=true;
        for(int i=0;i<target.length;i++) {
            target[i]=link.inverse(y[i]);
            if(!Double.isFinite(target[i])){valid=false;break;}
        }
        return valid;
    }

    private boolean fitLink(double[][] x,double[] y,double[] target,Link link,
        List<ScientificFormula> terms,List<ScientificFormula> candidates,EquationSearchDeadline clock) {
        int d=x[0].length;
        if(x.length>=15 && d>=2) for(int j=0;j<d;j++)for(int k=0;k<j;k++) {
            if(clock.stopRequested())return false;
            var f=joint(x,target,input(j),input(k));
            if(f!=null && matches(link.forward(f),x,y))candidates.add(link.forward(f));
        }
        for(var term:terms) {
            if(clock.stopRequested())return false;
            var f=fit(x,target,term);
            if(f==null)continue;
            var model=link.forward(f);
            if(matches(model,x,y))candidates.add(model);
        }
        return true;
    }
}
