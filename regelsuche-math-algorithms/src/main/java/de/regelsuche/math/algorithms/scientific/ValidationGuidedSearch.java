package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/**
 * Optional generation and refinement of typed formulas. The last fifth of each
 * five-row block ranks proposals and allocates work. Those rows are internal
 * selection data, never an independent estimate of generalization.
 */
public final class ValidationGuidedSearch implements EquationCandidateProvider {
    public record Result(Optional<ScientificFormula> proposal, int attempts, int transfers,
                         int refits, double noise, String reason) {}

    @Override public String id() { return "validation-guided"; }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        return generate(context, context.budget().maxEvaluations(), EquationSearchDeadline.unlimited()).proposals();
    }

    @Override public Generation generate(EquationCandidateContext c, long grant, EquationSearchDeadline limit) {
        var b = c.budget();
        if (c.seeds().isEmpty() || b.maxCandidates() == 0 || grant < 1 || limit.stopRequested())
            return new Generation(List.of(), Optional.empty());
        var x = c.measurements();
        int effort = (int) Math.min(24, grant / (256L * x.length));
        var result = refine(x, c.targets(), c.seeds().getFirst(), c.seeds(), effort, limit);
        return new Generation(result.proposal().filter(f -> FormulaTreeOps.withinBounds(f, x[0].length, b))
                .stream().toList(), Optional.empty());
    }

    private static final ScientificFormula ONE = literal(1);
    private static final ScientificFormula PI = literal(4).multiply(ONE.atan());
    private static final int[] DIVISORS = {1,2,3,4,5,6,7,8,9,10,12,16,20,24,32,64,100,1000};
    private static final List<ScientificFormula> BASIS = basis();
    private static final double[] CONSTANTS = BASIS.stream().mapToDouble(f -> f.applyAsDouble(new double[0])).toArray();

    private static List<ScientificFormula> basis() {
        var basis = new ArrayList<ScientificFormula>();
        basis.add(PI);
        basis.add(ONE.exp());
        for (int i = 2; i <= 16; i++) {
            if (Math.sqrt(i) != Math.rint(Math.sqrt(i))) basis.add(literal(i).sqrt());
            basis.add(literal(i).log());
        }
        return List.copyOf(basis);
    }

    static ScientificFormula normalize(double v) {
        if (!Double.isFinite(v) || Math.abs(v) > 1e6 || v == Math.rint(v)) return literal(v);
        double tol = 2e-12 * Math.max(1, Math.abs(v));
        for (int q : DIVISORS) {
            double p = Math.rint(v*q);
            if (Math.abs(v-p/q) <= tol) return q == 1 || p == 0 ? literal(p) : literal(p).divide(literal(q));
        }
        double abs = Math.abs(v);
        for (int k = 0; k < CONSTANTS.length; k++) {
            double z = CONSTANTS[k];
            if (abs < z/16 || abs > z*16) continue;
            for (int q = 1; q <= 8; q++) {
                double p = Math.rint(abs*q/z);
                if (p < 1 || p > 16 || Math.abs(abs-p*z/q) > tol) continue;
                var r = p == 1 ? BASIS.get(k) : literal(p).multiply(BASIS.get(k));
                if (q != 1) r = r.divide(literal(q));
                return v < 0 ? literal(-1).multiply(r) : r;
            }
            if (Math.abs(abs-1/z) <= tol) return literal(Math.signum(v)).divide(BASIS.get(k));
        }
        return literal(v);
    }

    private static boolean is(ScientificFormula f, double n) {
        return f.tree() instanceof FunctionExpr c && isLiteral(c) && literalValue(c) == n;
    }

    static ScientificFormula rewrite(Expr node, int d, boolean expand) {
        if (!(node instanceof FunctionExpr f)) return fromPortableTree(node,d);
        if (isLiteral(f)) return normalize(literalValue(f));
        var op = operation(f);
        var a = rewrite(f.argument(),d,expand);
        if (f.arguments().size() == 1) {
            return rewriteUnary(f,a,op,d,expand);
        }
        var b = rewrite(f.arguments().get(1),d,expand);
        if (op == Op.MULTIPLY) {
            if (is(a,0) || is(b,0)) return literal(0);
            if (is(a,1)) return b;
            if (is(b,1)) return a;
            if (expand && trig(a) && trig(b)) {
                var p = (FunctionExpr)a.tree();
                var q = (FunctionExpr)b.tree();
                var u = fromPortableTree(p.argument(),d);
                var v = fromPortableTree(q.argument(),d);
                if (operation(p) == operation(q)) {
                    var lo = u.subtract(v).cos();
                    var hi = u.add(v).cos();
                    return (operation(p) == Op.SIN ? lo.subtract(hi) : lo.add(hi)).divide(literal(2));
                }
                var delta = operation(p) == Op.SIN ? u.subtract(v) : v.subtract(u);
                return u.add(v).sin().add(delta.sin()).divide(literal(2));
            }
        }
        if (op == Op.ADD && is(a,0)) return b;
        if ((op == Op.ADD || op == Op.SUBTRACT) && is(b,0)) return a;
        return a.binary(op,b);
    }

    private static boolean trig(ScientificFormula f) {
        return f.tree() instanceof FunctionExpr t && !isLiteral(t)
                && (operation(t) == Op.SIN || operation(t) == Op.COS);
    }

    private record Score(ScientificFormula formula, double fit, double check, double peak, int size) {}

    private static final class Run {
        final double[][] x;
        final double[] y;
        final double scale, noise;
        final Score prior;
        final List<ScientificFormula> parts = new ArrayList<>();
        final List<Score> branches = new ArrayList<>();
        int attempts, transfers, refits;
        Score choice;
        String reason = "keep";

        Run(double[][] x, double[] y, ScientificFormula incumbent) {
            this.x=x;
            this.y=y;
            double radius=1e-100;
            double[] residual=new double[y.length];
            int n=0;
            for (int i=0;i<y.length;i++) if (i%5!=4) {
                radius=Math.max(radius,Math.abs(y[i]));
                residual[n++]=incumbent.applyAsDouble(x[i])-y[i];
            }
            scale=radius;
            Arrays.sort(residual,0,n);
            double center=residual[n/2];
            for(int i=0;i<n;i++) residual[i]=Math.abs(residual[i]-center);
            Arrays.sort(residual,0,n);
            noise=Math.min(.2,1.4826*residual[n/2]/scale);
            prior=score(incumbent);
        }

        Score score(ScientificFormula f) {
            double fit=0,check=0,peak=0,cap=Math.max(1e-9,2.5*noise);
            for(int i=0;i<y.length;i++) {
                double diff=Math.abs(f.applyAsDouble(x[i])-y[i]);
                if (!Double.isFinite(diff)) return null;
                peak=Math.max(peak,diff/Math.min(scale,1+Math.abs(y[i])));
                double z=diff/scale;
                double loss=z<cap ? z*z : cap*(2*z-cap);
                if (i%5==4) check+=loss; else fit+=loss;
            }
            int v=y.length/5;
            return new Score(f,Math.sqrt(fit/(y.length-v)),Math.sqrt(check/v),peak,f.boundedOperationCount());
        }

        // Fit the affine coefficients of each generated structure using fitting rows only.
        ScientificFormula fit(ScientificFormula f) {
            double mean=0,target=0,cov=0,var=0;
            int n=0;
            for(int i=0;i<y.length;i++) if(i%5!=4) {
                double z=f.applyAsDouble(x[i]);
                if(!Double.isFinite(z)) return f;
                double dx=z-mean;
                mean+=dx/++n;
                target+=(y[i]-target)/n;
                cov+=dx*(y[i]-target);
                var+=dx*(z-mean);
            }
            if(!(var>0)) return f;
            double slope=cov/var, offset=target-slope*mean;
            if(!Double.isFinite(slope+offset)) return f;
            refits++;
            var a=normalize(slope);
            var b=normalize(offset);
            var g=is(a,1)?f:a.multiply(f);
            return is(b,0)?g:g.add(b);
        }

        double loss(Score s) {
            return s.check + .2*s.fit + noise*s.size/y.length;
        }

        void consider(Score s,String source) {
            if(s==null || s.size>40 || s.formula.tree().equals(prior.formula.tree())) return;
            boolean exact=s.peak<=1e-10 && s.size<=prior.size+8;
            boolean stable=y.length>=40 && noise>1e-6 && s.size<=prior.size
                    && s.fit<.75*prior.fit && s.check<.65*prior.check
                    && s.peak<prior.peak && loss(s)<.75*loss(prior);
            if(prior.peak<=1e-10) {
                // Repeated target levels provide little evidence for choosing between
                // equivalent formulas. Keep an accurate fit unless normalization simplifies it.
                if (!exact || !source.equals("normalize") || (s.size>=prior.size && !enoughLevels(y))
                        || s.peak>Math.max(1e-13,prior.peak)) return;
            } else if(!exact && !stable)return;
            if(choice==null || loss(s)<loss(choice)) {choice=s;reason=source;}
        }

        void seed(ScientificFormula f) {
            if(f.boundedOperationCount()>18 || f.portableTree().isEmpty())return;
            Score s=score(f);
            if(s==null)return;
            branches.add(s);
            parts.add(f);
            if(f.tree() instanceof FunctionExpr root && !isLiteral(root)) {
                for(var child:root.arguments()) if(!(child instanceof FunctionExpr c && isLiteral(c)))
                    parts.add(fromPortableTree(child,x[0].length));
            }
        }

        void evolve(int budget, EquationSearchDeadline deadline) {
            int m=branches.size();
            var originals = List.copyOf(branches);
            int[] used=new int[m];
            double[] reward=new double[m];
            for(int step=0;step<budget && m>0 && !deadline.stopRequested();step++) {
                int branch=0;
                double best=-1;
                for(int i=0;i<m;i++) {
                    double u=reward[i]/(1+used[i])+1/Math.sqrt(1+used[i]);
                    if(u>best){best=u;branch=i;}
                }
                Score parent=branches.get(branch);
                int round=used[branch]++;
                var a=parent.formula;
                var b=parts.get((branch+1+round/4)%parts.size());
                // Preserve one crossover of unfitted parents before reusing fitted offspring.
                if (round == 1 && m > 1) {
                    a = originals.get(branch).formula;
                    b = originals.get((branch + 1) % m).formula;
                }
                ScientificFormula f;
                if(round==0) f=rewrite(a.tree(),x[0].length,true);
                else {
                    transfers++;
                    f=switch(round%4) {
                        case 0 -> a.subtract(b);
                        case 1 -> a.add(b);
                        case 2 -> a.multiply(b);
                        default -> a.divide(b);
                    };
                }
                attempts++;
                if(f.boundedOperationCount()>24)continue;
                Score raw=score(f);
                if(raw==null)continue;
                Score fitted=score(fit(f));
                Score next=fitted!=null && loss(fitted)<loss(raw)?fitted:raw;
                consider(next,round==0?"identity-fit":"exchange-fit");
                if(loss(next)<loss(parent)) {
                    reward[branch]+=(loss(parent)-loss(next))/Math.max(1e-14,loss(parent));
                    branches.set(branch,next);
                    // New partial solutions become available to other branches immediately.
                    parts.set((branch+1)%parts.size(),next.formula);
                }
            }
        }
    }

    private static boolean enoughLevels(double[] y) {
        double[] levels=new double[8];
        int count=0;
        outer: for (double value:y) {
            for (int i=0;i<count;i++) if (levels[i]==value) continue outer;
            levels[count++]=value;
            if (count==levels.length) return true;
        }
        return false;
    }

    public Result refine(double[][] x,double[] y,ScientificFormula incumbent,
                         List<ScientificFormula> seeds,int budget,EquationSearchDeadline deadline) {
        EquationCandidateContext.checkObservations(x,y);
        if(budget<0 || budget>1024)throw new IllegalArgumentException("Invalid proposal budget");
        var empty=new Result(Optional.empty(),0,0,0,0,"keep");
        if(y.length<10 || budget==0 || deadline.stopRequested() || incumbent.boundedOperationCount()>24
                || incumbent.portableTree().isEmpty())return empty;
        Run run=new Run(x,y,incumbent);
        if(run.prior==null)return empty;
        var normalized=rewrite(incumbent.tree(),x[0].length,false);
        if(!normalized.tree().equals(incumbent.tree())) {
            String text=normalized.expression();
            if(run.prior.peak>1e-10 || text.contains("atan(1.0)") || text.contains("exp(1.0)")
                    || text.matches(".*(sqrt|log)\\([0-9].*"))
                run.consider(run.score(normalized),"normalize");
        }
        if(run.prior.peak>1e-10) {
            run.seed(incumbent);
            for(var f:seeds) {
                if(run.branches.size()>=4 || deadline.stopRequested())break;
                if(!f.tree().equals(incumbent.tree()))run.seed(f);
            }
            run.evolve(budget,deadline);
        }
        return new Result(Optional.ofNullable(run.choice).map(Score::formula),run.attempts,
                run.transfers,run.refits,run.noise,run.reason);
    }

    private static ScientificFormula rewriteUnary(FunctionExpr f,ScientificFormula a,Op op,int d,boolean expand) {
        if (expand && (op == Op.SIN || op == Op.COS) && f.argument() instanceof FunctionExpr t
                && !isLiteral(t) && (operation(t) == Op.ADD || operation(t) == Op.SUBTRACT)) {
            var u = rewrite(t.argument(),d,false);
            var v = rewrite(t.arguments().get(1),d,false);
            var left = u.unary(op).multiply(v.cos());
            var right = (op == Op.SIN ? u.cos() : u.sin()).multiply(v.sin());
            return (op == Op.SIN) == (operation(t) == Op.ADD) ? left.add(right) : left.subtract(right);
        }
        return a.unary(op);
    }
}
