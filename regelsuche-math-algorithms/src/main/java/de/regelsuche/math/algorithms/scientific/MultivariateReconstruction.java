package de.regelsuche.math.algorithms.scientific;

import java.util.Optional;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional reconstruction after the composed selector. Match transformed
 * subtrees across coordinates and validate the reconstructed full expression. */
public final class MultivariateReconstruction {
    private static final int CAP=4000;
    private static final Op[] BINARY={Op.ADD,Op.SUBTRACT,Op.MULTIPLY,Op.DIVIDE};
    private static final Op[] UNARY={Op.SQRT,Op.LOG,Op.SIN,Op.COS,Op.EXP};
    private final double[][] x;
    private final double[] y,lo,hi;
    private final EquationSearchDeadline deadline;
    private final SampledTerm[] terms=new SampledTerm[CAP];
    private final int[] mask=new int[CAP],link=new int[CAP],heads=new int[8192];
    private final double[][] sample;
    private int size,width,checks;
    private final int first,second,third;
    private ScientificFormula result;
    private String source="none";

    private MultivariateReconstruction(double[][] x,double[] y,EquationSearchDeadline deadline,int a,int b,int c) {
        this.x=x;
        this.y=y;
        this.deadline=deadline;
        first=a;
        second=b;
        third=c;
        sample=new double[][]{x[a],x[b],x[c]};
        lo=x[0].clone();
        hi=x[0].clone();
        for (var row:x) for (int j=0;j<lo.length;j++) {
            lo[j]=Math.min(lo[j],row[j]);
            hi[j]=Math.max(hi[j],row[j]);
        }
    }

    /** Retain any earlier proposal. Use the same caller deadline for both passes. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] incumbent,
                                                      EquationSearchDeadline deadline) {
        return propose(x,y,incumbent,"",deadline);
    }

    /** The optional display text is only a hint to reconsider an exact fit
     * containing absolute values. No formula is parsed or executed from text. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] incumbent,String expression,
                                                      EquationSearchDeadline deadline) {
        var existing=NoiseRecovery.proposeWithStructure(x,y,incumbent,deadline);
        if (existing.isPresent()) return existing;
        return Optional.ofNullable(reconstruct(x,y,incumbent,expression,deadline).formula());
    }

    record Proposal(ScientificFormula formula,String stage) {}
    private static final Proposal NONE=new Proposal(null,"none");

    static Proposal reconstruct(double[][] x,double[] y,double[] prior,String expression,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<10 || y.length>1024 || deadline.stopRequested()) return NONE;
        int d=x[0].length;
        if (d<2 || d>MAX_INPUTS) return NONE;
        return witnesses(x,y,prior,expression,deadline,d);
    }

    private static Proposal witnesses(double[][] x,double[] y,double[] prior,String expression,
                                      EquationSearchDeadline deadline,int d) {
        boolean exact=true;
        int a=-1,b=-1,c=-1;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return NONE;
            exact &= Math.abs(prior[i]-y[i])<=1e-11*Math.abs(y[i])+1e-300;
            if (y[i]!=0 && c<0) {
                if (a<0) a=i;
                else if (b<0) { if (y[i]!=y[a]) b=i; }
                else if (y[i]!=y[a] && y[i]!=y[b]) c=i;
            }
        }
        if (c<0) return NONE;
        if (exact && !expression.contains("abs(") && !expression.contains("Abs(")) return NONE;
        return checkVariation(x,y,deadline,d,a,b,c);
    }

    private static Proposal reconstructFromWitnesses(double[][] x,double[] y,EquationSearchDeadline deadline,
                                                      int d,int a,int b,int c) {
        // Discrete columns may coincide on the first three rows. Prefer a
        // witness which separates as many of those tied columns as possible.
        for (int j=1;j<d;j++) for (int k=0;k<j;k++) {
            if (x[a][j]!=x[a][k] || x[b][j]!=x[b][k] || x[c][j]!=x[c][k]) continue;
            for (int i=c+1;i<y.length;i++) {
                if (y[i]!=0 && y[i]!=y[a] && y[i]!=y[b] && distinct(x[i])>distinct(x[c])) c=i;
            }
        }
        if (distinct(x[c])>distinct(x[a])) {
            int swap=a;
            a=c;
            c=swap;
        }
        var search=new MultivariateReconstruction(x,y,deadline,a,b,c);
        search.powerLaw();
        if (search.result==null) search.run();
        return search.result==null ? NONE : new Proposal(search.result,search.source);
    }

    private static int distinct(double[] row) {
        int count=0;
        outer: for (int i=0;i<row.length;i++) {
            for (int j=0;j<i;j++) if (row[j]==row[i]) continue outer;
            count++;
        }
        return count;
    }

    // Estimate the exponents jointly in log space. No signs are inferred
    // for fractional powers on negative coordinates.
    private void powerLaw() {
        int d=lo.length;
        if (y.length<2*d+4 || deadline.stopRequested()) return;
        double[][] columns=new double[d][y.length];
        double[] target=new double[y.length];
        for (int i=0;i<y.length;i++) {
            if (y[i]==0) return;
            target[i]=Math.log(Math.abs(y[i]));
            for (int j=0;j<d;j++) {
                if (x[i][j]==0) return;
                columns[j][i]=Math.log(Math.abs(x[i][j]));
            }
        }
        var slopes=CenteredLeastSquares.solve(columns,target);
        ScientificFormula f=null;
        int used=0;
        for (int j=0;j<d;j++) {
            double e=slopes[j];
            if (Math.abs(e)<1e-8) continue;
            if (!Double.isFinite(e) || Math.abs(e)>12) return;
            int k=1;
            while (k<=12 && Math.abs(k*e-Math.rint(k*e))>1e-8) k++;
            if (k>12 || k>1 && lo[j]<0) return;
            var t=input(j);
            double p=Math.rint(k*e);
            if (p!=1 || k!=1) t=t.pow(k==1 ? literal(p) : literal(p).divide(literal(k)));
            f=f==null ? t : f.multiply(t);
            used++;
        }
        if (used<2) return;
        scalePowerLaw(f);
    }

    private static long key(double v) { return Double.doubleToRawLongBits(v)>>33; }
    private static int slot(long k) { return (int)((k^(k>>>14))*0x9e3779b9L) & 8191; }

    // Mark all three possible query bins. Hash collisions cause only extra probes.
    private final long[] present=new long[4096];

    private static int bit(long k) {
        return (int)(k^(k>>>18)) & 262143;
    }

    private void mark(long k) {
        int b=bit(k);
        present[b>>>6]|=1L<<(b&63);
    }

    private void add(SampledTerm t,int inputs) {
        if (size==CAP || !Double.isFinite(t.a) || !Double.isFinite(t.b) || !Double.isFinite(t.c)) return;
        int h=slot(key(t.a));
        int visits=0;
        for (int k=heads[h]-1;k>=0;k=link[k]-1) {
            var old=terms[k];
            if (old.a==t.a && old.b==t.b && old.c==t.c) return;
            if (++visits>=16) return;
        }
        long k=key(t.a);
        mark(k-1);
        mark(k);
        mark(k+1);
        terms[size]=t;
        mask[size]=inputs;
        link[size]=heads[h];
        heads[h]=++size;
    }

    private void dictionary() {
        var one=new SampledTerm(literal(1),sample);
        add(one,0);
        for (int j=0;j<lo.length;j++) add(new SampledTerm(input(j),sample),1<<j);
        int leaves=size;
        for (int i=1;i<leaves;i++) {
            var u=terms[i];
            for (var op:UNARY) add(new SampledTerm(u,op,null),mask[i]);
            add(new SampledTerm(one,Op.DIVIDE,u),mask[i]);
            add(new SampledTerm(u,Op.MULTIPLY,u),mask[i]);
        }
        width=Math.min(size,36);
        for (int i=0;i<width && size<CAP;i++) {
            if (deadline.stopRequested()) return;
            for (int j=0;j<width;j++) for (var op:BINARY) {
                if (j<i && (op==Op.ADD || op==Op.MULTIPLY)) continue;
                add(new SampledTerm(terms[i],op,terms[j]),mask[i]|mask[j]);
            }
        }
        int pairs=size;
        for (int i=width;i<Math.min(pairs,width+90) && size<CAP;i++) {
            for (int j=1;j<leaves;j++) {
                add(new SampledTerm(terms[i],Op.MULTIPLY,terms[j]),mask[i]|mask[j]);
                add(new SampledTerm(terms[i],Op.DIVIDE,terms[j]),mask[i]|mask[j]);
                add(new SampledTerm(terms[j],Op.DIVIDE,terms[i]),mask[i]|mask[j]);
            }
        }
        for (int i=leaves;i<pairs && size<CAP;i++) {
            if ((i&63)==0 && deadline.stopRequested()) return;
            for (var op:UNARY) add(new SampledTerm(terms[i],op,null),mask[i]);
        }
    }

    private static boolean near(double v,double target) {
        return Math.abs(v-target)<=1e-8*Math.abs(target)+1e-280;
    }

    private static int inputs(Expr tree) {
        if (tree instanceof VariableExpr v) return 1<<Integer.parseInt(v.name().substring(1));
        int bits=0;
        for (var child:((FunctionExpr)tree).arguments()) bits|=inputs(child);
        return bits;
    }

    // sqrt(t*t) hides a sign choice when extrapolating beyond the fit box.
    private static boolean ambiguous(Expr tree,boolean underRoot) {
        if (!(tree instanceof FunctionExpr f) || isLiteral(f)) return false;
        var op=operation(f);
        if (underRoot && (op==Op.MULTIPLY || op==Op.DIVIDE)
                && (inputs(f.argument()) & inputs(f.arguments().get(1)))!=0) return true;
        for (var child:f.arguments()) if (ambiguous(child,underRoot || op==Op.SQRT)) return true;
        return false;
    }

    // Switching just one coordinate must have an observable effect. This
    // excludes dummy inputs introduced by a cancelling factor or quotient.
    private boolean dependsOnInputs(ScientificFormula f) {
        int bits=inputs(f.tree());
        if (Integer.bitCount(bits)<2) return false;
        for (int j=0;j<lo.length;j++) if ((bits & (1<<j))!=0) {
            boolean visible=false;
            for (int i=0;i<Math.min(8,y.length);i++) {
                double[] probe=x[i].clone();
                probe[j]=x[(i+1)%x.length][j];
                double v=f.applyAsDouble(probe);
                if (Double.isFinite(v) && Math.abs(v-y[i])>1e-9*Math.max(Math.abs(v),Math.abs(y[i]))) {
                    visible=true;
                    break;
                }
            }
            if (!visible) return false;
        }
        return true;
    }

    private boolean accept(ScientificFormula f) {
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-11*Math.abs(y[i])+1e-300) return false;
        }
        return !ambiguous(f.tree(),false) && dependsOnInputs(f) && !SubtreeJoin.riskyLog(f.tree()) && FormulaDomain.finiteOn(f,lo,hi)
                && ResolvedTerms.visible(f.tree(),x,n->!deadline.stopRequested())
                && ResolvedTerms.balanced(f,x,y,n->!deadline.stopRequested());
    }

    // Isolate the missing right operand. Bucket membership alone never
    // certifies a match. Keep a bound on expensive full-expression replays.
    private void probe(int i,Op op,double a,double b,double c,Op outer,int prefix,Op join) {
        long center=key(a);
        if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) return;
        for (long h=center-1;h<=center+1;h++) {
            for (int k=heads[slot(h)]-1;k>=0;k=link[k]-1) {
                var t=terms[k];
                if (!near(t.a,a) || !near(t.b,b) || !near(t.c,c)) continue;
                if (Integer.bitCount(mask[i]|mask[k]|mask[prefix])<2) continue;
                if (++checks>24) return;
                var f=terms[i].build().binary(op,t.build());
                if (outer!=null) f=f.unary(outer);
                if (join!=null) f=terms[prefix].build().binary(join,f);
                if (accept(f)) {
                    result=f;
                    source=join!=null ? "nested" : outer!=null ? "outer" : "pair";
                    return;
                }
            }
        }
    }

    // Defer the two remaining inverse evaluations until the first bin is possible.
    private boolean possible(double value) {
        int bin=bit(key(value));
        return (present[bin>>>6] & (1L<<(bin&63)))!=0;
    }

    private void match(double a,double b,double c,Op outer,int prefix,Op join,int count) {
        if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) return;
        for (int i=1;i<count;i++) {
            if ((i&63)==0 && deadline.stopRequested()) return;
            var t=terms[i];
            if (possible(a-t.a)) {
                probe(i,Op.ADD,a-t.a,b-t.b,c-t.c,outer,prefix,join);
                if (result!=null || checks>=24) return;
            }
            if (possible(t.a-a)) {
                probe(i,Op.SUBTRACT,t.a-a,t.b-b,t.c-c,outer,prefix,join);
                if (result!=null || checks>=24) return;
            }
            if (possible(a/t.a)) {
                probe(i,Op.MULTIPLY,a/t.a,b/t.b,c/t.c,outer,prefix,join);
                if (result!=null || checks>=24) return;
            }
            if (possible(t.a/a)) {
                probe(i,Op.DIVIDE,t.a/a,t.b/b,t.c/c,outer,prefix,join);
                if (result!=null || checks>=24) return;
            }
        }
    }

    // Estimate both branch weights and the intercept from independent
    // columns. A separate row screens the solve before full replay.
    private void weighted() {
        int test=0;
        while (test==first || test==second || test==third) test++;
        double dy=y[second]-y[first],dz=y[third]-y[first];
        double[] extra=new double[width];
        for (int i=1;i<width;i++) extra[i]=terms[i].build().applyAsDouble(x[test]);
        for (int i=1;i<width;i++) {
            if (deadline.stopRequested()) return;
            if (weightedPairs(i,test,extra,dy,dz)) return;
        }
    }

    private static ScientificFormula coefficient(double v) {
        for (int d=1;d<=16;d++) {
            double n=Math.rint(v*d);
            if (n!=0 && Math.abs(n/d-v)<=1e-11*Math.abs(v))
                return d==1 ? literal(n) : literal(n).divide(literal(d));
        }
        return literal(v);
    }

    private void run() {
        dictionary();
        double a=y[first],b=y[second],c=y[third];
        if (deadline.stopRequested()) return;
        match(a,b,c,null,0,null,size);
        if (result!=null || checks>=24) return;
        weighted();
        if (result!=null || checks>=24) return;
        int limit=Math.min(size,224);
        for (var op:UNARY) {
            if (deadline.stopRequested()) return;
            match(inverse(op,a),inverse(op,b),inverse(op,c),op,0,null,limit);
            if (result!=null || checks>=24) return;
        }
        // Reserve work for recursive decomposition beyond the two-branch join.
        limit=Math.min(limit,24);
        for (int j=1;j<Math.min(width,10);j++) {
            if (deadline.stopRequested()) return;
            var t=terms[j];
            match(a-t.a,b-t.b,c-t.c,null,j,Op.ADD,limit);
            if (result!=null || checks>=24) return;
            match(a/t.a,b/t.b,c/t.c,null,j,Op.MULTIPLY,limit);
            if (result!=null || checks>=24) return;
            match(t.a-a,t.b-b,t.c-c,null,j,Op.SUBTRACT,limit);
            if (result!=null || checks>=24) return;
            match(t.a/a,t.b/b,t.c/c,null,j,Op.DIVIDE,limit);
            if (result!=null || checks>=24) return;
        }
    }

    private static double inverse(Op op,double v) {
        return switch (op) {
            case SQRT -> v<0 ? Double.NaN : v*v;
            case LOG -> Math.exp(v);
            case SIN -> Math.asin(v);
            case COS -> Math.acos(v);
            case EXP -> Math.log(v);
            default -> throw new IllegalArgumentException();
        };
    }

    private static Proposal checkVariation(double[][] x,double[] y,EquationSearchDeadline deadline,
        int d,int a,int b,int c) {
        int varying=0;
        for (int j=0;j<d;j++) {
            boolean changes=false;
            for (double[] row:x) {
                if (!Double.isFinite(row[j])) return NONE;
                if (row[j]!=x[a][j]) changes=true;
            }
            if (changes) varying++;
        }
        if (varying<2) return NONE;
        return reconstructFromWitnesses(x,y,deadline,d,a,b,c);
    }

    private void scalePowerLaw(ScientificFormula f) {
        double scale=y[first]/f.applyAsDouble(x[first]);
        if (!Double.isFinite(scale)) return;
        for (int k=1;k<=32;k++) {
            double p=Math.rint(k*scale);
            if (p==0 || Math.abs(p)>10000 || Math.abs(p/k-scale)>1e-10*Math.abs(scale)) continue;
            if (p!=1 || k!=1) f=(k==1 ? literal(p) : literal(p).divide(literal(k))).multiply(f);
            if (accept(f)) {
                result=f;
                source="powers";
            }
            return;
        }
    }

    private boolean weightedPairs(int i,int test,double[] extra,double dy,double dz) {
        var u=terms[i];
        double p=u.b-u.a,q=u.c-u.a;
        for (int j=i+1;j<width;j++) {
            if ((mask[i]&mask[j])!=0) continue;
            var v=terms[j];
            double r=v.b-v.a,s=v.c-v.a,det=p*s-q*r;
            if (!Double.isFinite(det) || Math.abs(det)<=1e-8*(Math.abs(p*s)+Math.abs(q*r))) continue;
            double a=(dy*s-dz*r)/det,b=(p*dz-q*dy)/det;
            if (!near(y[first]+a*(extra[i]-u.a)+b*(extra[j]-v.a),y[test])) continue;
            if (!Double.isFinite(a) || !Double.isFinite(b) || a==0 || b==0) continue;
            if (++checks>24) return true;
            double c=y[first]-a*u.a-b*v.a;
            if (!Double.isFinite(c)) continue;
            var f=coefficient(a).multiply(u.build()).add(coefficient(b).multiply(v.build()));
            if (Math.abs(c)>1e-12*Math.abs(y[first])) f=f.add(coefficient(c));
            if (accept(f)) {
                result=f;
                source="weighted";
                return true;
            }
        }
        return false;
    }
}
