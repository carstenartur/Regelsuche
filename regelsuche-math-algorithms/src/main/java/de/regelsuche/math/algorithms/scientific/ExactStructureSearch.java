package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional refinements. No reference formulas, test points or task identifiers are inputs. */
public final class ExactStructureSearch {
    public record Options(boolean algebraic, boolean powers, boolean nonlinear) {}
    public static final Options ALL = new Options(true, true, true);
    public record Proposal(ScientificFormula formula, String source) {}

    private static final ScientificFormula ONE = literal(1);
    private static final TreeMap<Double,ScientificFormula> TABLE = constants();

    private static void register(TreeMap<Double,ScientificFormula> table, ScientificFormula f) {
        double v = f.applyAsDouble(new double[0]);
        if (Double.isFinite(v) && v > 1e-6 && v < 1e4)
            table.merge(v, f, (a,b) -> a.boundedOperationCount() <= b.boundedOperationCount() ? a : b);
    }

    private static TreeMap<Double,ScientificFormula> constants() {
        var table = new TreeMap<Double,ScientificFormula>();
        var basis = new ArrayList<ScientificFormula>();
        basis.add(literal(4).multiply(ONE.atan()));
        basis.add(ONE.exp());
        for (int i=2;i<=16;i++) {
            var n = literal(i);
            if (Math.sqrt(i) != Math.rint(Math.sqrt(i))) basis.add(n.sqrt());
            basis.add(n.log());
        }
        for (var a : basis) {
            for (var b : basis) {
                register(table,a.divide(b));
                register(table,a.multiply(b));
                register(table,a.add(b));
                register(table,a.subtract(b));
            }
            for (int k=-5;k<=5;k++) for (int d=1;d<=6;d++) {
                var t = k==0 ? a : literal(k).add(a);
                register(table,d==1 ? t : t.divide(literal(d)));
            }
        }
        return table;
    }

    static ScientificFormula recognize(double v) {
        if (!Double.isFinite(v) || Math.abs(v)<1e-6 || v==Math.rint(v)) return literal(v);
        // Keep short decimal coefficients in their original representation,
        // including small roundoff from the least-squares fit.
        if (Math.abs(v-Math.rint(v*1e6)/1e6)<=64*Math.ulp(v)) return literal(v);
        var simple = ValidationGuidedSearch.normalize(v);
        if (simple.boundedOperationCount()>0 && Math.abs(simple.applyAsDouble(new double[0])-v)<=64*Math.ulp(v))
            return simple;
        double tol = 64*Math.ulp(v);
        var e = TABLE.ceilingEntry(Math.abs(v)-tol);
        if (e==null || Math.abs(e.getKey()-Math.abs(v))>tol) return literal(v);
        return v>0 ? e.getValue() : literal(-1).multiply(e.getValue());
    }

    private static boolean op(Expr node, Op o) {
        return node instanceof FunctionExpr f && !isLiteral(f) && operation(f)==o;
    }

    private static boolean number(Expr node) {
        if (!(node instanceof FunctionExpr f)) return false;
        if (isLiteral(f)) return true;
        for (var a:f.arguments()) if (!number(a)) return false;
        return true;
    }

    // Only positive real bases. Avoid branch-unsafe log(x*y) expansions.
    private static ScientificFormula exponential(ScientificFormula arg,int d) {
        if (op(arg.tree(),Op.MULTIPLY) || op(arg.tree(),Op.DIVIDE)) {
            var t = (FunctionExpr)arg.tree();
            var l = t.argument();
            var r = t.arguments().get(1);
            boolean div = operation(t)==Op.DIVIDE;
            if (number(l) || (!div && number(r))) {
                var c=fromPortableTree(number(l)?l:r,d);
                var x=fromPortableTree(number(l)?r:l,d);
                double v = c.applyAsDouble(new double[0]);
                double base = Math.exp(Math.abs(v));
                if (base>=1.5 && base<=1024 && Math.abs(base-Math.rint(base))<=512*Math.ulp(base)) {
                    if (div) x=ONE.divide(x);
                    return literal(Math.rint(base)).pow(v<0 ? literal(-1).multiply(x) : x);
                }
            }
        }
        return arg.exp();
    }

    static ScientificFormula rewrite(Expr node,int d,Options flags) {
        if (!(node instanceof FunctionExpr t)) return fromPortableTree(node,d);
        if (isLiteral(t)) return flags.algebraic ? recognize(literalValue(t)) : literal(literalValue(t));
        Op o=operation(t);
        var a=rewrite(t.argument(),d,flags);
        if (t.arguments().size()==1) {
            if (flags.powers && o==Op.EXP) return exponential(a,d);
            if (flags.powers && o==Op.SQRT && op(a.tree(),Op.EXP))
                return fromPortableTree(((FunctionExpr)a.tree()).argument(),d).divide(literal(2)).exp();
            if (flags.powers && o==Op.LOG && op(a.tree(),Op.EXP))
                return fromPortableTree(((FunctionExpr)a.tree()).argument(),d);
            return a.unary(o);
        }
        var b=rewrite(t.arguments().get(1),d,flags);
        if (flags.powers && o==Op.POWER && op(a.tree(),Op.EXP)) {
            var inner=fromPortableTree(((FunctionExpr)a.tree()).argument(),d);
            return exponential(b.multiply(inner),d);
        }
        if (flags.powers && o==Op.MULTIPLY && number(a.tree()) && op(b.tree(),Op.LOG)) {
            double k = a.applyAsDouble(new double[0]);
            double base=Math.exp(1/k);
            if (base>=1.5 && base<=1024 && Math.abs(base-Math.rint(base))<=512*Math.ulp(base))
                return b.divide(literal(Math.rint(base)).log());
        }
        return a.binary(o,b);
    }

    private static ScientificFormula replace(Expr node,int d,List<Double> parameters,double[] values,int[] cursor) {
        if (!(node instanceof FunctionExpr t)) return fromPortableTree(node,d);
        if (isLiteral(t)) {
            double v=literalValue(t);
            if (values==null) parameters.add(v);
            return literal(values==null ? v : values[cursor[0]++]);
        }
        var a=replace(t.argument(),d,parameters,values,cursor);
        if (t.arguments().size()==1) return a.unary(operation(t));
        return a.binary(operation(t),replace(t.arguments().get(1),d,parameters,values,cursor));
    }

    private static double loss(ScientificFormula f,double[][] x,double[] y,int fold) {
        double sum=0;
        for (int i=0;i<y.length;i++) {
            if ((i%5==4 ? 1:0)!=fold) continue;
            double e=(f.applyAsDouble(x[i])-y[i])/(1+Math.abs(y[i]));
            sum+=e*e;
        }
        return Double.isFinite(sum) ? sum : Double.POSITIVE_INFINITY;
    }

    // Damped Gauss-Newton on all literal occurrences of one topology.
    static ScientificFormula fit(ScientificFormula seed,double[][] x,double[] y,EquationSearchDeadline clock) {
        var params=new ArrayList<Double>();
        int d=x[0].length;
        replace(seed.tree(),d,params,null,null);
        int n=params.size();
        if (n==0 || n>6) return seed;
        double[] p=params.stream().mapToDouble(Double::doubleValue).toArray();
        var best=seed;
        double lambda=1e-5;
        for (int step=0;step<9 && !clock.stopRequested();step++) {
            double[][] j=new double[y.length][n];
            for (int k=0;k<n;k++) {
                double old=p[k], h=1e-6*(1+Math.abs(old));
                p[k]=old+h;
                var plus=replace(seed.tree(),d,params,p,new int[1]);
                p[k]=old;
                for(int i=0;i<y.length;i++) if(i%5!=4)
                    j[i][k]=(plus.applyAsDouble(x[i])-best.applyAsDouble(x[i]))/h/(1+Math.abs(y[i]));
            }
            double[][] m=normalEquations(x,y,best,j,n,lambda);
            if (!eliminate(m,n)) return best;
            double[] trial=p.clone();
            for(int k=0;k<n;k++) {
                trial[k]+=m[k][n];
                if(!Double.isFinite(trial[k])) return best;
            }
            var fitted=replace(seed.tree(),d,params,trial,new int[1]);
            if(loss(fitted,x,y,0)<loss(best,x,y,0)) {
                p=trial;
                best=fitted;
                lambda*=.15;
            } else lambda*=10;
        }
        return best;
    }

    private static boolean faithful(ScientificFormula previous,ScientificFormula candidate,double[][] x) {
        for(var row:x) {
            double a=previous.applyAsDouble(row), b=candidate.applyAsDouble(row);
            if(!Double.isFinite(a) || !Double.isFinite(b) || Math.abs(a-b)>2e-12*(1+Math.abs(a))) return false;
        }
        return true;
    }

    // Test a simultaneous small-rational projection on integral grids.
    // On continuous data only drop a tiny additive offset. Replay is mandatory.
    private static ScientificFormula project(Expr node,int d,boolean grid,boolean additive) {
        if (!(node instanceof FunctionExpr f)) return fromPortableTree(node,d);
        if (isLiteral(f)) {
            double v=literalValue(f);
            if (grid && Math.abs(v)<1e6) {
                for (int q=1;q<=120;q++) {
                    double p=Math.rint(v*q);
                    if (Math.abs(v-p/q)<=1e-4)
                        return q==1 ? literal(p) : literal(p).divide(literal(q));
                }
            }
            return literal(additive && Math.abs(v)<1e-8 ? 0 : v);
        }
        var o=operation(f);
        if (f.arguments().size()==1) return fromPortableTree(node,d);
        boolean sum=o==Op.ADD || o==Op.SUBTRACT;
        var a=project(f.argument(),d,grid,sum);
        var b=project(f.arguments().get(1),d,grid && o!=Op.POWER,sum);
        if (sum && b.tree() instanceof FunctionExpr t && isLiteral(t) && literalValue(t)==0)return a;
        if (o==Op.ADD && a.tree() instanceof FunctionExpr t && isLiteral(t) && literalValue(t)==0)return b;
        return a.binary(o,b);
    }

    private static final ConsensusSearch GEOMETRIC = new ConsensusSearch(
            List.of(literal(2).pow(input(0)).add(input(0))));

    // Earlier stages may have stopped on a nearly exact fit. Reopen exact checks
    // only for a structured residual, and require agreement on every row.
    private static ScientificFormula revisit(ScientificFormula f,double[][] x,double[] y,
                                               EquationSearchDeadline clock) {
        String text=f.expression();
        boolean abs=text.contains("abs(");
        boolean tiny=text.contains("E-");
        if (!tiny && !abs) return null;
        double[] pred=new double[y.length];
        boolean integral=true;
        for(int i=0;i<y.length;i++) {
            pred[i]=f.applyAsDouble(x[i]);
            if(!Double.isFinite(pred[i]) || Math.abs(pred[i]-y[i])>1e-4*(1+Math.abs(y[i])))return null;
            integral &= Math.abs(y[i]-Math.rint(y[i]))<=4*Math.ulp(y[i]) && x[i][0]==Math.rint(x[i][0]);
        }
        ScientificFormula candidate=null;
        if(tiny && !abs) {
            var projected=validatedProjection(f,x,y,integral,clock);
            if(projected!=null)return projected;
        }
        if(integral && tiny && y.length>=10) {
            candidate=integralCandidate(x,y,pred,text,clock);
        }
        if(candidate==null && !clock.stopRequested())
            candidate=StructureSearch.jointHint(x,y,text,clock);
        if(candidate==null && abs && !clock.stopRequested())
            candidate=StructureSearch.signedHint(x,y,text,clock);
        if(candidate==null || candidate.boundedOperationCount()>f.boundedOperationCount()+6 || candidate.tree().equals(f.tree()))
            return null;
        for(int i=0;i<y.length;i++) {
            double v=candidate.applyAsDouble(x[i]);
            if(!Double.isFinite(v) || Math.abs(v-y[i])>1e-12*(1+Math.abs(y[i])))return null;
        }
        return candidate;
    }

    public Optional<Proposal> refine(double[][] x,double[] y,ScientificFormula incumbent,
            List<ScientificFormula> trees,Options flags,EquationSearchDeadline clock) {
        EquationCandidateContext.checkObservations(x,y);
        if(y.length<10 || clock.stopRequested() || incumbent.portableTree().isEmpty()
                || incumbent.boundedOperationCount()>32) return Optional.empty();
        int d=x[0].length;
        if(flags.algebraic && flags.powers) {
            var recovered=revisit(incumbent,x,y,clock);
            if(recovered!=null && !clock.stopRequested()) {
                var simplified=rewrite(recovered.tree(),d,flags);
                return Optional.of(new Proposal(faithful(recovered,simplified,x) ? simplified : recovered,"revisit"));
            }
        }
        var normalized=rewrite(incumbent.tree(),d,flags);
        if (!normalized.tree().equals(incumbent.tree()) && normalized.boundedOperationCount()<=48
                && faithful(incumbent,normalized,x) && !clock.stopRequested())
            return Optional.of(new Proposal(normalized,"rewrite"));
        if(!flags.nonlinear || y.length<20) return Optional.empty();
        return refineSeeds(x,y,incumbent,trees,flags,clock,d);
    }

    private static ScientificFormula validatedProjection(ScientificFormula f,double[][] x,double[] y,
                                                         boolean integral,EquationSearchDeadline clock) {
        var projection=project(f.tree(),x[0].length,integral,false);
        if(!projection.tree().equals(f.tree())) {
            boolean valid=true;
            for(int i=0;i<y.length && valid;i++) {
                double v=projection.applyAsDouble(x[i]);
                valid=Double.isFinite(v) && Math.abs(v-y[i])<=1e-12*(1+Math.abs(y[i]));
            }
            if(valid && !clock.stopRequested())return projection;
        }
        return null;
    }

    private static double[][] normalEquations(double[][] x,double[] y,ScientificFormula best,
        double[][] j,int n,double lambda) {
        double[][] m=new double[n][n+1];
        for(int i=0;i<y.length;i++) if(i%5!=4) {
            double r=(y[i]-best.applyAsDouble(x[i]))/(1+Math.abs(y[i]));
            for(int k=0;k<n;k++) {
                for(int l=0;l<n;l++) m[k][l]+=j[i][k]*j[i][l];
                m[k][n]+=j[i][k]*r;
            }
        }
        for(int k=0;k<n;k++) m[k][k]+=lambda*(1+m[k][k]);
        return m;
    }

    private static boolean eliminate(double[][] m,int n) {
        for(int k=0;k<n;k++) {
            double pivot=m[k][k];
            if (!(pivot>0) || !Double.isFinite(pivot)) return false;
            for(int l=k;l<=n;l++) m[k][l]/=pivot;
            for(int h=0;h<n;h++) if(h!=k) {
                double factor=m[h][k];
                for(int l=k;l<=n;l++) m[h][l]-=factor*m[k][l];
            }
        }
        return true;
    }

    private static ScientificFormula integralCandidate(double[][] x,double[] y,double[] pred,
        String text,EquationSearchDeadline clock) {
        var candidate=GEOMETRIC.select(x,y,List.of(text),List.of(pred),clock).formula();
        if(candidate==null && !clock.stopRequested()) {
            var fit=ResidualSearch.find(x,y,pred,text,clock);
            if(fit!=null)candidate=fit.formula();
        }
        if(candidate==null && !clock.stopRequested() && y.length<=128) {
            int[][] folds=new int[3][];
            for(int k=0;k<3;k++) {
                int fold=k;
                folds[k]=java.util.stream.IntStream.range(0,y.length).filter(i->i%3==fold).toArray();
            }
            var models=ExactObservedPolynomial.fit(x,y,folds);
            if(!models.isEmpty() && models.getFirst().evaluator() instanceof ScientificFormula p)candidate=p;
        }
        return candidate;
    }

    private static Optional<Proposal> refineSeeds(double[][] x,double[] y,ScientificFormula incumbent,
        List<ScientificFormula> trees,Options flags,EquationSearchDeadline clock,int d) {
        double train=loss(incumbent,x,y,0), holdout=loss(incumbent,x,y,1);
        if(!(train>1e-18 && holdout>1e-18 && train<.001*y.length && holdout<.001*y.length)) return Optional.empty();
        Proposal best=null;
        double score=holdout;
        var seeds=new ArrayList<ScientificFormula>();
        seeds.add(incumbent);
        for(var t:trees) if(seeds.size()<2 && t.portableTree().isPresent() &&
                t.boundedOperationCount()<=18 && !t.tree().equals(incumbent.tree())) seeds.add(t);
        for(var seed:seeds) {
            if(clock.stopRequested())break;
            var fitted=fit(seed,x,y,clock);
            var proposed=rewrite(fitted.tree(),d,flags);
            double check=loss(proposed,x,y,1);
            if(check<score && check<1e-21 && loss(proposed,x,y,0)<1e-21
                    && proposed.boundedOperationCount()<=incumbent.boundedOperationCount()+8 && !clock.stopRequested()) {
                best=new Proposal(proposed,"joint");
                score=check;
            }
        }
        return Optional.ofNullable(best);
    }
}
