package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Fit-only extension of the portfolio. A signature is only a lookup key.
 * All proposals must survive replay and interval checks before ordinary validation. */
final class StructuredRecovery {
    private static final Op[] BINARY={Op.ADD,Op.SUBTRACT,Op.MULTIPLY,Op.DIVIDE};
    private static final Op[] UNARY={Op.SQRT,Op.EXP,Op.LOG,Op.SIN,Op.COS};
    private final EquationCandidateContext context;
    private final EquationSearchDeadline deadline;
    private final double[][] x;
    private final double[] y,lo,hi;
    private final long limit;
    private long spent,ceiling;
    private final ScientificFormula one=literal(1);
    private final List<SampledTerm> atoms=new ArrayList<>();
    private final SignatureIndex<SampledTerm> index=new SignatureIndex<>();
    private int width;
    private String source="none";

    StructuredRecovery(EquationCandidateContext context,long limit,EquationSearchDeadline deadline) {
        this.context=context;
        this.limit=limit;
        this.deadline=deadline;
        x=context.measurements();
        y=context.targets();
        lo=x[0].clone();
        hi=x[0].clone();
    }

    long spent() { return spent; }
    String source() { return source; }

    private boolean charge(long n) {
        if (n>ceiling-spent || deadline.stopRequested()) return false;
        spent+=n;
        return true;
    }

    ScientificFormula search() {
        ceiling=limit;
        if (y.length<8 || !charge(10L*y.length*(lo.length+1))) return null;
        boolean integral=true;
        for (int i=0;i<y.length;i++) {
            integral &= y[i]==Math.rint(y[i]);
            for (int j=0;j<lo.length;j++) {
                lo[j]=Math.min(lo[j],x[i][j]);
                hi[j]=Math.max(hi[j],x[i][j]);
            }
        }
        if (integral || y[0]==y[1] && y[1]==y[2]) return null;
        ceiling=Math.min(limit,spent+120_000);
        for (var seed:context.seeds()) {
            int nodes=FormulaTreeOps.nodes(seed.tree());
            if (!charge(24L*nodes*nodes)) break;
            var tree=resolve(seed.tree());
            if (tree==seed.tree()) continue;
            var f=fromPortableTree(tree,lo.length);
            if (accept(f)) return result("domain",f);
        }
        ceiling=limit;
        if (!dictionary()) return null;

        // Fit numerator and denominator together before spending the rest on compositions.
        ceiling=Math.min(limit,spent+Math.min(1_200_000L,(limit-spent)/3));
        var fitted=fitQuotients();
        if (fitted!=null) return result("joint",fitted);
        ceiling=limit;
        for (int depth=1;depth<=3;depth++) {
            for (var outer:Outer.ALL) {
                if (!charge(36)) return null;
                var f=solve(outer.invert(y[0]),outer.invert(y[1]),outer.invert(y[2]),depth,null,outer);
                if (f!=null) return result("recursive",f);
            }
        }
        return null;
    }

    private ScientificFormula result(String kind,ScientificFormula f) {
        ceiling=limit;
        if (!ResolvedTerms.visible(f.tree(),x,this::charge)
                || !ResolvedTerms.balanced(f,x,y,this::charge)) return null;
        source=kind;
        return f;
    }

    // Only strip |u| if interval arithmetic certifies its sign on the fitting box.
    private Expr resolve(Expr node) {
        if (!(node instanceof FunctionExpr f) || isLiteral(f)) return node;
        var left=resolve(f.argument());
        if (operation(f)==Op.ABS) {
            var operand=fromPortableTree(left,lo.length);
            if (FormulaDomain.finiteOn(operand,lo,hi,0,Double.MAX_VALUE)) return left;
            if (FormulaDomain.finiteOn(operand,lo,hi,-Double.MAX_VALUE,0))
                return literal(-1).multiply(operand).tree();
        }
        if (f.arguments().size()==1) return left==f.argument() ? node : new FunctionExpr(f.name(),left);
        var right=resolve(f.arguments().get(1));
        return left==f.argument() && right==f.arguments().get(1) ? node
                : new FunctionExpr(f.name(),List.of(left,right));
    }

    private boolean accept(ScientificFormula f) {
        if (!FormulaTreeOps.withinBounds(f,lo.length,context.budget())) return false;
        int n=FormulaTreeOps.nodes(f.tree());
        for (int i=0;i<y.length;i++) {
            if (!charge(n+6)) return false;
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-11*Math.abs(y[i])+1e-300) return false;
        }
        return charge(40L*n) && FormulaDomain.finiteOn(f,lo,hi);
    }

    private static long key(double v) { return Double.doubleToLongBits(v)>>32; }

    private boolean add(SampledTerm f) {
        if (!charge(30L+3L*f.nodes)) return false;
        double a=f.a,b=f.b,c=f.c;
        if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) return true;
        var bucket=index.bucket(key(a));
        if (bucket.size()>=16) return true;
        for (var t:bucket) {
            if (!charge(4)) return false;
            if (a==t.a && b==t.b && c==t.c) return true;
        }
        var atom=f;
        bucket.add(atom);
        atoms.add(atom);
        return true;
    }

    private boolean dictionary() {
        if (!add(new SampledTerm(one,x))) return false;
        for (int j=0;j<lo.length;j++) if (!add(new SampledTerm(input(j),x))) return false;
        for (int j=0;j<lo.length;j++) {
            var t=input(j);
            for (var f:List.of(t.log(),t.sqrt(),t.multiply(t),one.divide(t),t.exp(),t.sin(),t.cos(),
                    t.sqrt().sqrt(),one.divide(t.sqrt()),literal(-1).multiply(t)))
                if (!add(new SampledTerm(f,x))) return false;
        }
        width=Math.min(atoms.size(),40);
        for (int i=0;i<width;i++) for (int j=0;j<width;j++) {
            for (var op:BINARY) if (!add(new SampledTerm(atoms.get(i),op,atoms.get(j)))) return false;
        }
        int pairs=atoms.size();
        for (int i=1;i<pairs && atoms.size()<5200;i++) {
            for (var op:UNARY) if (!add(new SampledTerm(atoms.get(i),op,null))) return false;
        }
        return true;
    }

    private enum Branch {
        PLUS, TIMES, OVER, MINUS, FROM, INTO;
        static final Branch[] ALL=values();
        double peel(double z,double t) {
            return switch (this) {
                case PLUS -> z-t;
                case TIMES -> z/t;
                case OVER -> z*t;
                case MINUS -> z+t;
                case FROM -> t-z;
                case INTO -> t/z;
            };
        }
        ScientificFormula build(ScientificFormula f,ScientificFormula t) {
            return switch (this) {
                case PLUS -> f.add(t);
                case TIMES -> f.multiply(t);
                case OVER -> f.divide(t);
                case MINUS -> f.subtract(t);
                case FROM -> t.subtract(f);
                case INTO -> t.divide(f);
            };
        }
    }

    private record Step(Step parent,Branch op,ScientificFormula t) {
        ScientificFormula apply(ScientificFormula f) {
            var next=op.build(f,t);
            return parent==null ? next : parent.apply(next);
        }
    }

    private static boolean near(double x,double y) {
        return Math.abs(x-y)<=1e-8*Math.abs(y)+1e-280;
    }

    private ScientificFormula solve(double a,double b,double c,int depth,Step path,Outer outer) {
        if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) return null;
        if (depth==0) {
            return matchLeaf(a,b,c,path,outer);
        }
        int count=depth==1 ? Math.min(atoms.size(),width+65) : Math.min(width,depth==3 ? 5 : 24);
        for (int i=0;i<count;i++) {
            var t=atoms.get(i);
            for (var op:Branch.ALL) {
                if (!charge(25)) return null;
                if (i==0 && (op==Branch.TIMES || op==Branch.OVER)) continue;
                var f=solve(op.peel(a,t.a),op.peel(b,t.b),op.peel(c,t.c),depth-1,new Step(path,op,t.build()),outer);
                if (f!=null) return f;
            }
        }
        return null;
    }

    private enum Outer {
        DIRECT, EXP, LOG, ROOT, SIN, COS;
        static final Outer[] ALL=values();
        double invert(double z) {
            return switch (this) {
                case DIRECT -> z;
                case EXP -> Math.log(z);
                case LOG -> Math.exp(z);
                case ROOT -> z<0 ? Double.NaN : z*z;
                case SIN -> Math.asin(z);
                case COS -> Math.acos(z);
            };
        }
        ScientificFormula wrap(ScientificFormula f) {
            return switch (this) {
                case DIRECT -> f;
                case EXP -> f.exp();
                case LOG -> f.log();
                case ROOT -> f.sqrt();
                case SIN -> f.sin();
                case COS -> f.cos();
            };
        }
    }

    // z=(a+b*u)/(1+c*v). Cross multiplication makes a,b,c jointly linear.
    // QR uses a bounded subset, with full replay in the original response coordinates.
    private ScientificFormula fitQuotients() {
        int n=Math.min(16,y.length);
        for (int size=1;size<width;size++) for (var outer:Outer.ALL) {
            if (!charge(12L*n)) return null;
            double[] z=invertSamples(outer,n);
            if (z==null) continue;
            for (int j=1;j<=size;j++) for (int flip=0;flip<(j==size ? 1 : 2);flip++) {
                var u=numerator(size,j,flip);
                var v=denominator(size,j,flip);
                if (!charge(140L*n+60)) return null;
                var f=fitQuotient(outer,u,v,z);
                if (f!=null) return f;
            }
        }
        return null;
    }

    private static ScientificFormula constant(double value) {
        for (int d=1;d<=16;d++) {
            double n=Math.rint(value*d);
            if (Math.abs(n)<=1000 && Math.abs(n/d-value)<=1e-12*Math.max(1,Math.abs(value)))
                return d==1 ? literal(n) : literal(n).divide(literal(d));
        }
        return literal(value);
    }

    private ScientificFormula fitQuotient(Outer outer,ScientificFormula u,ScientificFormula v,double[] z) {
        int n=z.length;
        double[][] columns=new double[3][n];
        Arrays.fill(columns[0],1);
        boolean finite=true;
        for (int i=0;i<n;i++) {
            columns[1][i]=u.applyAsDouble(x[i]);
            columns[2][i]=-z[i]*v.applyAsDouble(x[i]);
            finite &= Double.isFinite(columns[1][i]) && Double.isFinite(columns[2][i]);
        }
        if (!finite) return null;
        var co=CenteredLeastSquares.solveUncenteredFullRank(columns,z.clone());
        if (co==null || !Double.isFinite(co[0]) || !Double.isFinite(co[1]) || !Double.isFinite(co[2])
                || Math.abs(co[1])<1e-12 || Math.abs(co[2])<1e-12) return null;
        if (Math.abs(co[0]+co[1]*u.applyAsDouble(x[0])-z[0]*(1+co[2]*v.applyAsDouble(x[0])))
                >1e-8*Math.max(Math.abs(z[0]),1e-20)) return null;
        var numerator=constant(co[0]).add(constant(co[1]).multiply(u));
        var denominator=one.add(constant(co[2]).multiply(v));
        var f=outer.wrap(numerator.divide(denominator));
        if (accept(f)) return f;
        return null;
    }

    private ScientificFormula matchLeaf(double a,double b,double c,Step path,Outer outer) {
        long center=key(a);
        if (!index.mayContainNeighbour(center)) return null;
        for (long k=center-1;k<=center+1;k++) {
            var bucket=index.get(k);
            if (bucket==null) continue;
            for (var t:bucket) {
                if (!charge(12)) return null;
                if (!near(a,t.a) || !near(b,t.b) || !near(c,t.c)) continue;
                if (!charge(100)) return null;
                var f=outer.wrap(path.apply(t.build()));
                if (!SubtreeJoin.monomial(f.tree()) && !SubtreeJoin.riskyLog(f.tree()) && accept(f)) return f;
            }
        }
        return null;
    }

    private double[] invertSamples(Outer outer,int n) {
        double[] z=new double[n];
        boolean valid=true;
        for (int i=0;i<n;i++) {
            z[i]=outer.invert(y[i]);
            valid &= Double.isFinite(z[i]);
        }
        return valid ? z : null;
    }

    private ScientificFormula numerator(int size,int j,int flip) {
        return atoms.get(flip==0 ? size : j).build();
    }

    private ScientificFormula denominator(int size,int j,int flip) {
        return atoms.get(flip==0 ? j : size).build();
    }
}
