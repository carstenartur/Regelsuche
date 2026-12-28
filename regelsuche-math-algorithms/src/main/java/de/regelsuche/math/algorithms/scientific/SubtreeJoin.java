package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Grow both operands independently. Fingerprints nominate matches, never certify them. */
final class SubtreeJoin {
    private static final Op[] BINARY={Op.ADD,Op.SUBTRACT,Op.MULTIPLY,Op.DIVIDE};
    private static final Op[] UNARY={Op.SQRT,Op.LOG,Op.EXP,Op.SIN,Op.COS};
    private static final int MAX_TERMS=3600;
    private final EquationCandidateContext context;
    private final EquationSearchDeadline deadline;
    private final double[][] x;
    private final double[] y;
    private final long limit;
    private long spent;
    private boolean done;
    private final List<SampledTerm> terms=new ArrayList<>();
    private final SignatureIndex<SampledTerm> index=new SignatureIndex<>();
    private final ScientificFormula one=literal(1);

    SubtreeJoin(EquationCandidateContext context,long limit,EquationSearchDeadline deadline) {
        this.context=context;
        this.limit=limit;
        this.deadline=deadline;
        x=context.measurements();
        y=context.targets();
    }

    long spent() { return spent; }

    private boolean charge(long cost) {
        if (done || cost>limit-spent || deadline.stopRequested()) {
            done=true;
            return false;
        }
        spent+=cost;
        return true;
    }

    // Logarithmic bins via ordered magnitude bits. Probe neighbours for rounding at bin edges.
    private static long key(double v) {
        return Double.doubleToLongBits(v)>>32;
    }

    private static boolean close(double a,double b) {
        return Double.isFinite(b) && Math.abs(a-b)<=1e-8*Math.abs(a)+1e-280;
    }

    private void add(SampledTerm f) {
        if (terms.size()>=MAX_TERMS || !charge(24L+3L*f.nodes)) return;
        double a=f.a,b=f.b,c=f.c;
        if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) return;
        var bucket=index.bucket(key(a));
        if (bucket.size()>=24) return;
        for (var t:bucket) {
            if (!charge(4)) return;
            if (t.a==a && t.b==b && t.c==c) return;
        }
        var term=f;
        terms.add(term);
        bucket.add(term);
    }

    private void unary(SampledTerm a) {
        for (var op:UNARY) add(new SampledTerm(a,op,null));
        add(new SampledTerm(terms.get(0),Op.DIVIDE,a));
        add(new SampledTerm(a,Op.MULTIPLY,a));
        add(new SampledTerm(new SampledTerm(literal(-1),x),Op.MULTIPLY,a));
    }

    private void binary(SampledTerm a,SampledTerm b) {
        for (var op:BINARY) add(new SampledTerm(a,op,b));
    }

    ScientificFormula search() {
        if (y.length<10 || !charge(10L*y.length)) return null;
        if (y[0]==y[1] && y[1]==y[2]) return null;
        // Leave discrete responses to the existing exact searches. Floating
        // affine refits can perturb otherwise exact integer identities.
        boolean integral=true;
        for (double value:y) integral &= value==Math.rint(value);
        if (integral) return null;
        add(new SampledTerm(one,x));
        for (int j=0;j<x[0].length;j++) add(new SampledTerm(input(j),x));
        int leaves=terms.size();
        for (int i=1;i<leaves && !done;i++) unary(terms.get(i));
        int simple=terms.size();
        for (int i=0;i<simple && !done;i++) {
            var a=terms.get(i);
            if (i>=leaves) unary(a);
            for (int j=0;j<simple && !done && terms.size()<MAX_TERMS;j++) binary(a,terms.get(j));
        }
        int pairs=terms.size();
        for (int i=simple;i<pairs && !done && terms.size()<MAX_TERMS;i++) unary(terms.get(i));
        return matchTerms();
    }

    private ScientificFormula matchTerms() {
        for (var outer:Outer.values()) {
            if (!charge(32)) break;
            double a=outer.invert(y[0]),b=outer.invert(y[1]),c=outer.invert(y[2]);
            if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) continue;
            for (var t:terms) for (var op:Join.ALL) {
                if (!charge(22)) return null;
                double u=op.solve(a,t.a),v=op.solve(b,t.b),w=op.solve(c,t.c);
                if (!Double.isFinite(u)) continue;
                var f=lookup(outer,op,t,u,v,w);
                if (f!=null) return eligible(f);
                if (done) return null;
            }
        }
        return null;
    }

    // The existing power-law search handles monomials. Rewriting fractional
    // powers into nested radicals can introduce extra sign assumptions.
    static boolean monomial(Expr tree) {
        if (!(tree instanceof FunctionExpr f) || ScientificFormula.isLiteral(f)) return true;
        return switch (ScientificFormula.operation(f)) {
            case MULTIPLY, DIVIDE, SQRT -> f.arguments().stream().allMatch(SubtreeJoin::monomial);
            default -> false;
        };
    }

    // log(exp(a)*b) and log(b/exp(a)) can overflow or underflow
    // before the logarithm restores the scale. Prefer direct additive laws.
    static boolean riskyLog(Expr tree) {
        if (!(tree instanceof FunctionExpr f) || ScientificFormula.isLiteral(f)) return false;
        if (ScientificFormula.operation(f)==ScientificFormula.Op.LOG && exponentialFactor(f.argument())) return true;
        return f.arguments().stream().anyMatch(SubtreeJoin::riskyLog);
    }

    private static boolean exponentialFactor(Expr tree) {
        if (!(tree instanceof FunctionExpr f) || ScientificFormula.isLiteral(f)) return false;
        return switch (ScientificFormula.operation(f)) {
            case EXP -> true;
            case MULTIPLY, DIVIDE -> f.arguments().stream().anyMatch(SubtreeJoin::exponentialFactor);
            default -> false;
        };
    }

    private boolean matches(ScientificFormula f) {
        if (!FormulaTreeOps.withinBounds(f,x[0].length,context.budget())) return false;
        int cost=FormulaTreeOps.nodes(f.tree())+6;
        for (int i=0;i<y.length;i++) {
            if (!charge(cost)) return false;
            double value=f.applyAsDouble(x[i]);
            if (!Double.isFinite(value) || Math.abs(value-y[i])>1e-11*Math.abs(y[i])+1e-300) return false;
        }
        return true;
    }

    private enum Join {
        DIVIDE, ADD, SUBTRACT, MULTIPLY;
        static final Join[] ALL=values();
        double solve(double y,double right) {
            return switch (this) {
                case DIVIDE -> y*right;
                case ADD -> y-right;
                case SUBTRACT -> y+right;
                case MULTIPLY -> y/right;
            };
        }
        ScientificFormula combine(ScientificFormula left,ScientificFormula right) {
            return switch (this) {
                case DIVIDE -> left.divide(right);
                case ADD -> left.add(right);
                case SUBTRACT -> left.subtract(right);
                case MULTIPLY -> left.multiply(right);
            };
        }
    }

    private enum Outer {
        DIRECT, SQRT, EXP, LOG, SIN, COS, NEGATIVE_ROOT;
        double invert(double v) {
            return switch (this) {
                case DIRECT -> v;
                case SQRT -> v<0 ? Double.NaN : v*v;
                case NEGATIVE_ROOT -> v>0 ? Double.NaN : v*v;
                case EXP -> Math.log(v);
                case LOG -> Math.exp(v);
                case SIN -> Math.asin(v);
                case COS -> Math.acos(v);
            };
        }
        ScientificFormula wrap(ScientificFormula f) {
            return switch (this) {
                case DIRECT -> f;
                case SQRT -> f.sqrt();
                case NEGATIVE_ROOT -> literal(-1).multiply(f.sqrt());
                case EXP -> f.exp();
                case LOG -> f.log();
                case SIN -> f.sin();
                case COS -> f.cos();
            };
        }
    }

    private ScientificFormula lookup(Outer outer,Join op,SampledTerm t,double u,double v,double w) {
        long center=key(u);
        if (!index.mayContainNeighbour(center)) return null;
        for (long k=center-1;k<=center+1;k++) {
            var bucket=index.get(k);
            if (bucket==null) continue;
            for (var other:bucket) {
                if (!charge(12)) return null;
                if (!close(other.a,u) || !close(other.b,v) || !close(other.c,w)) continue;
                var f=outer.wrap(op.combine(other.build(),t.build()));
                if (matches(f)) return f;
                if (done) return null;
            }
        }
        return null;
    }

    private static ScientificFormula eligible(ScientificFormula f) {
        return monomial(f.tree()) || riskyLog(f.tree()) ? null : f;
    }
}
