package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Fitting-only search for a sparse additive argument with an optional exponential envelope. */
final class SparseEnvelope {
    private final EquationCandidateContext context;
    private final double[][] x;
    private final double[] y;
    private final EquationSearchDeadline deadline;
    private final long limit;
    private long spent;
    private boolean done;
    private final ScientificFormula one=literal(1);
    private record Atom(ScientificFormula f,double a,double b,double c) {}

    SparseEnvelope(EquationCandidateContext context,long limit,EquationSearchDeadline deadline) {
        this.context=context;
        this.limit=limit;
        this.deadline=deadline;
        x=context.measurements();
        y=context.targets();
    }

    long spent() { return spent; }

    private boolean charge(long n) {
        if (done || n>limit-spent || deadline.stopRequested()) {
            done=true;
            return false;
        }
        spent+=n;
        return true;
    }

    private boolean matches(ScientificFormula f) {
        if (!FormulaTreeOps.withinBounds(f,x[0].length,context.budget())) return false;
        int cost=FormulaTreeOps.nodes(f.tree())+6;
        for (int i=0;i<y.length;i++) {
            if (!charge(cost)) return false;
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-9*Math.abs(y[i])+1e-300) return false;
        }
        return true;
    }

    ScientificFormula search() {
        int d=x[0].length;
        if (y.length<8 || !charge(10L*y.length*(d+1))) return null;
        double max=Double.NEGATIVE_INFINITY,min=Double.POSITIVE_INFINITY;
        boolean discrete=true;
        for (int i=0;i<y.length;i++) {
            max=Math.max(max,y[i]);
            min=Math.min(min,y[i]);
            discrete &= y[i]>0 && y[i]==Math.rint(y[i]);
        }
        if (min==max) return null;
        if (discrete) {
            var f=discretePowers(d);
            if (f!=null || done) return f;
        }
        return searchEnvelope(d,Math.max(max,-min));
    }

    private ScientificFormula discretePowers(int d) {
        for (int j=0;j<d;j++) {
            var t=input(j);
            for (int b=2;b<=6;b++) {
                var base=literal(b);
                for (var inner:List.of(base.pow(t),t.multiply(t),t.exp())) {
                    for (var exponent:List.of(inner.add(t),inner.subtract(t),inner,t.multiply(inner))) {
                        var f=base.pow(exponent);
                        if (matches(f)) return f;
                    }
                }
            }
        }
        return null;
    }

    private ScientificFormula searchEnvelope(int d,double magnitude) {
        // Choose the envelope that contracts the log-amplitude range most.
        double best=Double.POSITIVE_INFINITY;
        ScientificFormula carrier=null,axis=null;
        for (int j=0;j<d;j++) for (int sign:new int[]{-1,1}) {
            if (!charge(12L*y.length)) return null;
            double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
            int n=0;
            for (int i=0;i<y.length;i++) if (Math.abs(y[i])>1e-285) {
                double z=Math.log(Math.abs(y[i]))-sign*x[i][j];
                lo=Math.min(lo,z);
                hi=Math.max(hi,z);
                n++;
            }
            if (n>=8 && hi-lo<best && hi<60 && lo> -60) {
                best=hi-lo;
                axis=input(j);
                carrier=(sign==1 ? axis : literal(-1).multiply(axis)).exp();
            }
        }
        if (carrier!=null && magnitude<1e-10) {
            var f=weightedPowers(carrier,axis);
            if (f!=null || done) return f;
            f=join(carrier.multiply(axis),true);
            if (f!=null || done) return f;
            return join(carrier,false);
        }
        return join(one,false);
    }

    // Factor y = exp(±u) |u|^p (a + b u^q) / v. Estimate on
    // well separated abscissae, then require agreement on every fitting row.
    private ScientificFormula weightedPowers(ScientificFormula carrier,ScientificFormula axis) {
        for (int j=0;j<x[0].length;j++) {
            var v=input(j);
            for (double p:new double[]{0,.5,-.5,1,-1,2,-2}) {
                var factor=carrier.multiply(axis.abs().pow(literal(p))).divide(v);
                if (!charge(24L*y.length)) return null;
                var f=fitFactor(factor,axis);
                if (f!=null || done) return f;
            }
        }
        return null;
    }

    private ScientificFormula fitFactor(ScientificFormula factor,ScientificFormula axis) {
        int low=-1,high=-1;
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for (int i=0;i<y.length;i++) {
            double w=factor.applyAsDouble(x[i]);
            if (!Double.isFinite(w) || Math.abs(w)<1e-275) continue;
            double u=axis.applyAsDouble(x[i]);
            if (u<min) { min=u; low=i; }
            if (u>max) { max=u; high=i; }
        }
        if (low<0 || low==high) return null;
        for (int q:new int[]{1,2,3}) {
            if (!charge(80)) return null;
            double a=y[low]/factor.applyAsDouble(x[low]);
            double b=y[high]/factor.applyAsDouble(x[high]);
            double slope=(b-a)/(Math.pow(max,q)-Math.pow(min,q));
            double offset=Math.fma(-slope,Math.pow(min,q),a);
            if (!Double.isFinite(offset) || !Double.isFinite(slope)) continue;
            var f=factor.multiply(literal(offset).add(literal(slope).multiply(axis.pow(literal(q)))));
            if (matches(f)) return f;
        }
        return null;
    }

    private List<ScientificFormula> dictionary() {
        var terms=new ArrayList<ScientificFormula>();
        int d=x[0].length;
        for (int j=0;j<d;j++) {
            var t=input(j);
            var u=t.abs().sqrt();
            terms.addAll(List.of(t,t.sin(),t.cos(),t.exp(),t.log(),t.abs().log(),u,u.sqrt(),
                    one.divide(t),one.divide(u),t.multiply(t),t.log().sin(),t.log().cos(),
                    t.sin().log(),t.cos().log(),t.cos().exp(),t.sin().exp(),t.exp().exp(),
                    t.sin().divide(t),t.cos().divide(t),t.log().divide(t),t.multiply(t.cos().log()),
                    t.multiply(u),t.multiply(t).multiply(u),t.multiply(t.log()),one.divide(t).sin(),
                    u.subtract(t).sin(),t.log().multiply(t.cos()),t.log().multiply(t.log().cos()),
                    t.log().multiply(t.cos()).divide(t)));
        }
        for (int j=0;j<d;j++) for (int k=0;k<d;k++) if (k!=j) {
            var a=input(j);
            var b=input(k);
            var u=a.abs().sqrt();
            var v=b.abs().sqrt();
            terms.addAll(List.of(a.multiply(b),a.divide(b),u.divide(b),u.multiply(b),
                    a.divide(v.sqrt()),a.multiply(v),a.multiply(b.multiply(b)),a.divide(b.multiply(b)),
                    a.multiply(b.sin()),u.multiply(b.cos()),a.multiply(b.log()),a.multiply(b.log().sin()),
                    a.exp().multiply(b.log().sin()),a.multiply(b.exp()),a.divide(v),
                    a.cos().divide(u).divide(b.multiply(b)),u.multiply(a.cos()).divide(b),
                    a.multiply(u).divide(b),a.multiply(a).multiply(u).divide(b),
                    a.subtract(b).sqrt(),a.subtract(b).sqrt().cos(),u.multiply(a.subtract(b).sqrt()),
                    a.multiply(a).divide(b),a.multiply(b).divide(v)));
        }
        for (int i=0;i<d;i++) for (int j=0;j<d;j++) for (int k=j+1;k<d;k++) if (i!=j && i!=k)
            terms.add(input(j).multiply(input(k)).divide(input(i)));
        return terms;
    }

    private static long key(long a,long b) { return (a<<32) ^ (b & 0xffffffffL); }

    private ScientificFormula join(ScientificFormula carrier,boolean pairsOnly) {
        return join(carrier,pairsOnly,Path.ROOT);
    }

    private enum Outer {
        RECIPROCAL, EXP, LOG, SIN, COS, ROOT, SQUARE, NEGATIVE_EXP;

        double invert(double value) {
            return switch (this) {
                case ROOT -> value<0 ? Double.NaN : value*value;
                case SQUARE -> Math.sqrt(value);
                case NEGATIVE_EXP -> Math.log(-value);
                case RECIPROCAL -> 1/value;
                case EXP -> Math.log(value);
                case LOG -> Math.exp(value);
                case SIN -> Math.asin(value);
                case COS -> Math.acos(value);
            };
        }

        ScientificFormula wrap(ScientificFormula sum) {
            return switch (this) {
                case ROOT -> sum.sqrt();
                case SQUARE -> sum.multiply(sum);
                case NEGATIVE_EXP -> literal(-1).multiply(sum.exp());
                case RECIPROCAL -> literal(1).divide(sum);
                case EXP -> sum.exp();
                case LOG -> sum.log();
                case SIN -> sum.sin();
                case COS -> sum.cos();
            };
        }
    }

    // The innermost operator is applied first when reconstructing the formula.
    private record Path(Path parent,Outer op) {
        static final Path ROOT=new Path(null,null);

        double invert(double value) {
            return this==ROOT ? value : op.invert(parent.invert(value));
        }

        ScientificFormula wrap(ScientificFormula sum) {
            return this==ROOT ? sum : parent.wrap(op.wrap(sum));
        }

        boolean cancels(Outer next) {
            return (op==Outer.EXP && next==Outer.LOG) || (op==Outer.LOG && next==Outer.EXP)
                    || (op==Outer.RECIPROCAL && next==op) || (op==Outer.SQUARE && next==Outer.ROOT);
        }
    }

    /** Iterative deepening keeps all shallow paths ahead of deeper compositions. */
    ScientificFormula inverse(int depth) {
        if (depth<1 || depth>3) throw new IllegalArgumentException("expected depth 1 to 3");
        if (y.length<8 || !charge(10L*y.length*(x[0].length+1))) return null;
        for (int level=1;level<=depth;level++) {
            var result=extend(Path.ROOT,level);
            if (result!=null) return unambiguous(result.tree()) ? result : null;
            if (done) return null;
        }
        return null;
    }

    // Reject the whole proposal after the first fit. Looking for a different
    // branch on the same samples would not resolve a sign ambiguity.
    private static boolean unambiguous(de.regelsuche.ast.Expr tree) {
        if (!(tree instanceof de.regelsuche.ast.FunctionExpr f)) return true;
        if (ScientificFormula.isLiteral(f)) {
            double value=ScientificFormula.literalValue(f);
            return Math.abs(value-Math.rint(value))<=1e-12;
        }
        if (ScientificFormula.operation(f)==ScientificFormula.Op.ABS) return false;
        for (var child:f.arguments()) if (!unambiguous(child)) return false;
        return true;
    }

    private ScientificFormula extend(Path prefix,int remaining) {
        for (var op:Outer.values()) {
            if (prefix.cancels(op)) continue;
            if (!charge(32)) return null;
            var path=new Path(prefix,op);
            if (!Double.isFinite(path.invert(y[0]))) continue;
            var result=remaining==1 ? join(one,true,path) : extend(path,remaining-1);
            if (done || result!=null) return result;
        }
        return null;
    }

    private ScientificFormula join(ScientificFormula carrier,boolean pairsOnly,Path outer) {
        if (!charge(300L*x[0].length*x[0].length+1000)) return null;
        int[] rows=new int[4];
        double[] target=new double[4];
        int count=0;
        for (int i=0;i<y.length && count<4;i++) {
            if (!charge(20)) return null;
            double w=carrier.applyAsDouble(x[i]);
            if (!Double.isFinite(w) || Math.abs(w)<1e-275) continue;
            rows[count]=i;
            target[count]=outer.invert(y[i]/w);
            if (!Double.isFinite(target[count])) return null;
            count++;
        }
        if (count<4) return null;
        double scale=0;
        for (int i=1;i<4;i++) scale=Math.max(scale,Math.abs(target[i]-target[0]));
        if (!(scale>0) || !Double.isFinite(scale)) return null;
        double h=scale*1e-7;
        if (h==0) return null;
        var terms=new ArrayList<Atom>();
        var index=new HashMap<Long,List<Atom>>();
        terms.add(new Atom(literal(0),0,0,0));
        for (var f:dictionary()) {
            if (!charge(4L*FormulaTreeOps.nodes(f.tree())+45)) return null;
            double base=f.applyAsDouble(x[rows[0]]);
            double a=f.applyAsDouble(x[rows[1]])-base;
            double b=f.applyAsDouble(x[rows[2]])-base;
            double c=f.applyAsDouble(x[rows[3]])-base;
            double norm=Math.max(Math.abs(a),Math.max(Math.abs(b),Math.abs(c)));
            if (!Double.isFinite(norm) || norm==0 || norm>100*scale) continue;
            for (int sign:new int[]{1,-1}) {
                var atom=new Atom(sign==1 ? f : literal(-1).multiply(f),sign*a,sign*b,sign*c);
                terms.add(atom);
                var bucket=index.computeIfAbsent(key(Math.round(atom.a/h),Math.round(atom.b/h)),k->new ArrayList<>());
                if (bucket.size()<6) bucket.add(atom);
            }
        }
        var join=new JoinIndex(outer,carrier,terms,index,rows[0],target[0],scale,h,
                target[1]-target[0],target[2]-target[0],target[3]-target[0]);
        return scan(join,pairsOnly);
    }

    private record JoinIndex(Path outer,ScientificFormula carrier,List<Atom> terms,HashMap<Long,List<Atom>> index,
            int row,double base,double scale,double h,double da,double db,double dc) {}

    private ScientificFormula scan(JoinIndex join,boolean pairsOnly) {
        var carrier=join.carrier;
        var terms=join.terms;
        // Single terms and pairs first. For triples, prioritize nearby terms in
        // the feature dictionary before the full cross-axis join.
        int passes=pairsOnly || carrier!=one ? 1 : 3;
        for (int pass=0;pass<passes;pass++) {
            int from=pass==0 ? 0 : 1;
            int to=pass==0 && (pairsOnly || carrier==one) ? 1 : terms.size();
            for (int i=from;i<to;i++) {
                int start=pass==2 ? i+12 : i;
                int end=pass==1 ? Math.min(terms.size(),i+12) : terms.size();
                for (int j=start;j<end;j++) {
                    if (!charge(55)) return null;
                    var result=probe(join,i,j);
                    if (result!=null || done) return result;
                }
            }
        }
        return null;
    }

    private ScientificFormula probe(JoinIndex join,int i,int j) {
        var a=join.terms.get(i);
        var b=join.terms.get(j);
        long p=Math.round((join.da-a.a-b.a)/join.h);
        long q=Math.round((join.db-a.b-b.b)/join.h);
        for (int l=-1;l<=1;l++) for (int m=-1;m<=1;m++) {
            var list=join.index.get(key(p+l,q+m));
            if (list==null) continue;
            var result=matchBucket(join,i,j,list);
            if (result!=null || done) return result;
        }
        return null;
    }

    private ScientificFormula matchBucket(JoinIndex join,int i,int j,List<Atom> list) {
        var a=join.terms.get(i);
        var b=join.terms.get(j);
        for (var c:list) {
            if (!charge(6)) return null;
            if (Math.abs(join.dc-a.c-b.c-c.c)>join.h) continue;
            var sum=c.f;
            if (j>0) sum=b.f.add(sum);
            if (i>0) sum=a.f.add(sum);
            if (!charge(FormulaTreeOps.nodes(sum.tree())+10)) return null;
            double offset=join.base-sum.applyAsDouble(x[join.row]);
            if (!Double.isFinite(offset)) continue;
            // A rounded phase shift can hide an exact cosine behind an approximate sine.
            if ((join.outer.op==Outer.SIN || join.outer.op==Outer.COS) && Math.abs(offset)>join.scale*1e-12) continue;
            if (Math.abs(offset)>join.scale*1e-12) sum=literal(offset).add(sum);
            var result=join.carrier==one ? sum : join.carrier.multiply(sum);
            var wrapped=join.outer.wrap(result);
            if (matches(wrapped)) return wrapped;
            if (done) return null;
        }
        return null;
    }
}
