package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Fitting-only search. Compute each reciprocal once per row and share it across branches. */
final class LinkedDenominators {
    private record Shape(int i,int j,int k,int transform,int shifted,int mode) {}
    private record Fit(Shape shape,double[] coefficients,double error) {}
    private final double[][] x;
    private final double[] y;
    private final long limit;
    private final EquationSearchDeadline deadline;
    private final EquationCandidateBudget budget;
    private final List<Fit> finalists=new ArrayList<>();
    private long used,ceiling;
    private int trials,checks,rejected;
    private String kind="empty";
    LinkedDenominators(EquationCandidateContext context,long limit,EquationSearchDeadline deadline) {
        this.x=context.measurements();
        this.y=context.targets();
        this.budget=context.budget();
        this.limit=Math.min(1_600_000L,Math.max(0,limit));
        this.deadline=deadline;
    }
    long used() { return used; }
    int trials() { return trials; }
    int checks() { return checks; }
    int rejected() { return rejected; }
    String kind() { return kind; }
    private boolean pay(long cost) {
        if (deadline.stopRequested() || cost>ceiling-used) return false;
        used+=cost;
        return true;
    }

    List<ScientificFormula> search() {
        int n=Math.min(24,y.length);
        if (n<14 || limit<2000 || deadline.stopRequested()) return List.of();
        int d=x[0].length;
        ceiling=limit*3/4;
        scanPairs(n,d);
        ceiling=limit;
        Fit best=null;
        ScientificFormula winner=null;
        for (var candidate:finalists) {
            if (deadline.stopRequested()) break;
            var fit=solve(candidate.shape,y.length);
            if (fit==null || fit.error>1e-5 || (best!=null && best.error<=fit.error)) continue;
            var f=expression(fit);
            if (!ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()) continue;
            if (!pay((long)y.length*FormulaTreeOps.nodes(f.tree()))) break;
            checks++;
            boolean safe=true;
            for (int i=0;i<y.length;i++) {
                double v=f.applyAsDouble(x[i]);
                if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-8+1e-6*Math.abs(y[i])) {
                    safe=false;
                    break;
                }
            }
            if (!safe) continue;
            best=fit;
            winner=f;
            if (fit.error<1e-13) break;
        }
        if (best==null || deadline.stopRequested()) return List.of();
        kind=switch (best.shape.mode) {
            case 0 -> "fraction";
            case 1 -> "chain";
            case 2 -> "feedback";
            case 3 -> "fork";
            default -> "cascade";
        };
        return List.of(winner);
    }

    private void scanPairs(int n,int d) {
        // Interleave axes. First cover raw directed pairs and triples, then transformed ones.
        for (int op=0;op<6;op++) for (int shift=0;shift<2;shift++)
            for (int offset=1;offset<=d;offset++) for (int i=0;i<d;i++) {
                int j=(i+offset)%d;
                if (!scanModes(n,d,op,shift,i,j)) return;
            }
    }

    private boolean scanModes(int n,int d,int op,int shift,int i,int j) {
        for (int mode=0;mode<5;mode++) {
            if (mode>=3 && (d<3 || i==j)) continue;
            for (int k=0;k<(mode>=3?d:1);k++) {
                if (mode>=3 && (k==i || k==j)) continue;
                if (ceiling-used<64L*n || deadline.stopRequested()) return false;
                var s=new Shape(i,j,k,op,shift,mode);
                var fit=solve(s,n);
                if (fit==null || fit.error>1e-5) continue;
                finalists.add(fit);
                finalists.sort(Comparator.comparingDouble(Fit::error));
                if (finalists.size()>12) finalists.removeLast();
            }
        }
        return true;
    }

    private Fit solve(Shape s,int n) {
        int m=s.mode==0 ? 6 : 4;
        if (!pay((long)n*(m==6?64:48))) return null;
        trials++;
        double[][] a=new double[m][n];
        double[] target=new double[n];
        if (!fillDesign(s,a,target)) return reject();
        var design=new double[m][];
        for (int j=0;j<m;j++) design[j]=a[j].clone();
        var p=CenteredLeastSquares.solveUncenteredFullRank(design,target.clone());
        if (p==null) return reject();
        for (double c:p) if (!Double.isFinite(c)) return reject();
        double error=0,norm=0;
        for (int i=0;i<n;i++) {
            double value=p[0]+p[1]*a[1][i]+p[2]*a[2][i]+p[3]*a[3][i];
            if (s.mode==0) {
                double den=1+p[4]*a[1][i]+p[5]*a[2][i];
                if (!Double.isFinite(den) || Math.abs(den)<1e-12) return reject();
                value/=den;
            }
            if (!Double.isFinite(value)) return reject();
            error=Math.hypot(error,value-target[i]);
            norm=Math.hypot(norm,target[i]);
        }
        if (!(norm>1e-12) || !Double.isFinite(norm) || !Double.isFinite(error)) return reject();
        return new Fit(s,p,error/norm);
    }
    private Fit reject() { rejected++; return null; }

    private static ScientificFormula expression(Fit fit) {
        var s=fit.shape;
        var p=fit.coefficients;
        var t=input(s.i);
        var v=input(s.j);
        var w=input(s.k);
        var u=switch (s.transform) {
            case 0 -> t;
            case 1 -> t.sqrt();
            case 2 -> t.log();
            case 3 -> t.sin();
            case 4 -> t.cos();
            default -> t.exp();
        };
        var one=literal(1);
        if (s.shifted==1) u=one.add(u);
        var inverse=literal(-1);
        var r=u.pow(inverse);
        var q=v.add(r).pow(inverse);
        var last=switch (s.mode) {
            case 0 -> r.multiply(v);
            case 1 -> r.multiply(q);
            case 2 -> u.add(q).pow(inverse);
            case 3 -> w.add(r).pow(inverse);
            default -> w.add(q).pow(inverse);
        };
        var f=literal(p[0]).add(literal(p[1]).multiply(r))
                .add(literal(p[2]).multiply(s.mode==0?v:q)).add(literal(p[3]).multiply(last));
        return s.mode==0 ? f.divide(one.add(literal(p[4]).multiply(r)).add(literal(p[5]).multiply(v))) : f;
    }

    private boolean fillDesign(Shape s,double[][] a,double[] target) {
        int n=target.length;
        for (int row=0;row<n;row++) {
            int index=(int)((long)row*y.length/n);
            double[] data=x[index];
            double t=data[s.i],v=data[s.j],w=data[s.k];
            double u=s.shifted+switch (s.transform) {
                case 0 -> t;
                case 1 -> Math.sqrt(t);
                case 2 -> Math.log(t);
                case 3 -> Math.sin(t);
                case 4 -> Math.cos(t);
                default -> Math.exp(t);
            };
            double r=1/u;
            double q=1/(v+r);
            double z=target[row]=y[index];
            a[0][row]=1;
            a[1][row]=r;
            if (s.mode==0) {
                // y = (a + b*r + c*v + d*r*v) / (1 + e*r + f*v)
                a[2][row]=v;
                a[3][row]=r*v;
                a[4][row]=-z*r;
                a[5][row]=-z*v;
            } else {
                a[2][row]=q;
                a[3][row]=switch (s.mode) {
                    case 1 -> r*q;
                    case 2 -> 1/(u+q);
                    case 3 -> 1/(w+r);
                    default -> 1/(w+q);
                };
            }
            if (!Double.isFinite(u) || Math.abs(u)<1e-12 || !Double.isFinite(z)) return false;
            for (var col:a) if (!(Math.abs(col[row])<1e50)) return false;
        }
        return true;
    }
}
