package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Fitting-only search for rational expressions sharing transformed coordinates. */
final class SharedRatioSearch {
    private record Atom(int axis,ScientificFormula f,double[] values) {}
    private final double[][] x;
    private final double[] y;
    private final EquationCandidateBudget budget;
    private final EquationSearchDeadline deadline;
    private final List<Atom> atoms=new ArrayList<>();
    private final List<ScientificFormula> output=new ArrayList<>();
    private long remaining;
    private int refinements;
    private int systems;
    private String source="none";

    SharedRatioSearch(EquationCandidateContext context,long grant,EquationSearchDeadline deadline) {
        x=context.measurements();
        y=context.targets();
        budget=context.budget();
        remaining=grant;
        this.deadline=deadline;
    }
    long remaining() { return remaining; }
    int refinements() { return refinements; }
    int systems() { return systems; }
    String source() { return source; }
    private boolean pay(long cost) {
        if (cost>remaining || deadline.stopRequested() || !output.isEmpty()) return false;
        remaining-=cost;
        return true;
    }

    List<ScientificFormula> search() {
        if (x.length<12 || !pay(y.length)) return List.of();
        double scale=0;
        for (double t:y) scale=Math.max(scale,Math.abs(t));
        if (scale<=1e-8) return List.of();
        for (int j=0;j<x[0].length;j++) integerPolynomial(j);
        collectAtoms();
        // Every input is tried independently of the incumbent's variable set.
        for (var a:atoms) for (var b:atoms) {
            if (a.axis!=b.axis || a==b) continue;
            if (!pay(1)) return List.copyOf(output);
            shiftedRoot(a,b);
        }
        recoverInteractions();
        for (int k=1;k<atoms.size();k++) for (int j=0;j<k;j++) {
            if (!pay(1)) return List.copyOf(output);
            var u=atoms.get(j);
            var v=atoms.get(k);
            ratio(u,v);
        }
        profileScales();
        return List.copyOf(output);
    }

    private void collectAtoms() {
        for (int op=0;op<14;op++) for (int j=0;j<x[0].length;j++) {
            var u=input(j);
            var f=switch(op) {
                case 0 -> u;
                case 1 -> u.sin();
                case 2 -> u.cos();
                case 3 -> u.log();
                case 4 -> u.sqrt();
                case 5 -> u.exp();
                case 6 -> literal(1).divide(u);
                case 7 -> u.multiply(u);
                case 8 -> u.log().sin();
                case 9 -> u.log().cos();
                case 10 -> u.cos().log();
                case 11 -> u.sin().log();
                case 12 -> u.sqrt().sin();
                default -> u.exp().cos();
            };
            var a=atom(j,f);
            if (a!=null) atoms.add(a);
        }
    }

    private void recoverInteractions() {
        // Try transformed quotients involving three independently chosen axes.
        for (int i=0;i<x[0].length;i++) for (int j=0;j<x[0].length;j++) {
            for (int k=j;k<x[0].length;k++) {
                if (!pay(1)) return;
                var t=input(i).divide(input(j).multiply(input(k)));
                for (var f:List.of(t.sin(),t.cos(),t.log(),t.sqrt(),t.exp(),t.sin().log(),t.cos().log(),
                        t.log().sin(),t.log().cos())) {
                    if (!pay(1)) return;
                    if (accept(f,"interaction")) return;
                }
            }
        }
    }

    private Atom atom(int axis,ScientificFormula f) {
        if (!pay((long)FormulaTreeOps.nodes(f.tree())*y.length)) return null;
        double[] values=new double[y.length];
        for (int i=0;i<y.length;i++) {
            values[i]=f.applyAsDouble(x[i]);
            if (!Double.isFinite(values[i]) || Math.abs(values[i])>1e90) return null;
        }
        return new Atom(axis,f,values);
    }

    // Shared shifted radical: y=(u +/- v)*sqrt(a+b*u). Eliminate the root then check the sign forward.
    private void shiftedRoot(Atom u,Atom v) {
        for (int sign:new int[]{1,-1}) {
            if (!pay(12L*y.length)) return;
            double[] target=new double[y.length];
            boolean valid=true;
            for (int i=0;i<y.length;i++) {
                double r=y[i]/(u.values[i]+sign*v.values[i]);
                target[i]=r*r;
                if (!Double.isFinite(target[i])) { valid=false; break; }
            }
            if (!valid) continue;
            var cols=new double[][]{ones(),u.values};
            double[] p=project(cols,target);
            if (p==null) continue;
            var factor=sign==1 ? u.f.add(v.f) : u.f.subtract(v.f);
            var expr=factor.multiply(literal(p[0]).add(literal(p[1]).multiply(u.f)).sqrt());
            accept(expr,"radical");
        }
    }

    // Eliminate the denominator by moving y*u and y*v to the design matrix.
    // The same subtree objects occur in numerator, denominator and the product.
    private void ratio(Atom u,Atom v) {
        if (!pay(10L*y.length)) return;
        var cols=new double[][]{ones(),u.values,v.values,new double[y.length],new double[y.length],new double[y.length]};
        for (int i=0;i<y.length;i++) {
            cols[3][i]=u.values[i]*v.values[i];
            cols[4][i]=-y[i]*u.values[i];
            cols[5][i]=-y[i]*v.values[i];
            if (!Double.isFinite(cols[4][i]) || !Double.isFinite(cols[5][i])) return;
        }
        var p=project(cols,y);
        if (p==null) return;
        var product=u.f.multiply(v.f);
        var num=linear(p[0],new double[]{p[1],p[2],p[3]},new ScientificFormula[]{u.f,v.f,product});
        var den=linear(1,new double[]{p[4],p[5]},new ScientificFormula[]{u.f,v.f});
        accept(p[4]==0 && p[5]==0 ? num : num.divide(den),"ratio");
    }

    private static ScientificFormula linear(double offset,double[] coef,ScientificFormula[] terms) {
        ScientificFormula f=literal(offset);
        for (int i=0;i<coef.length;i++) if (coef[i]!=0)
            f=f.add(coef[i]==1 ? terms[i] : literal(coef[i]).multiply(terms[i]));
        return f;
    }

    private double[] ones() {
        double[] col=new double[y.length];
        Arrays.fill(col,1);
        return col;
    }

    private double[] project(double[][] cols,double[] target) {
        int n=Math.min(20,y.length);
        if (!pay((long)n*(2*cols.length+1))) return null;
        var design=new double[cols.length][];
        for (int j=0;j<cols.length;j++) design[j]=Arrays.copyOf(cols[j],n);
        systems++;
        var p=CenteredLeastSquares.solveUncenteredFullRank(design,Arrays.copyOf(target,n));
        if (p==null) return null;
        for (int i=0;i<n;i++) {
            double residual=target[i];
            for (int j=0;j<p.length;j++) residual-=p[j]*cols[j][i];
            if (!(Math.abs(residual)<=1e-9+1e-8*Math.abs(target[i]))) return null;
        }
        if (refinements>=8 || !pay((long)y.length*cols.length*cols.length)) return null;
        refinements++;
        p=PreciseProjection.solve(cols,target,deadline);
        if (p==null) return null;
        for (int j=0;j<p.length;j++) if (Math.abs(p[j]-Math.rint(p[j]))<1e-13) p[j]=Math.rint(p[j]);
        return p;
    }

    // Interpolate integer grids in Newton form, using exact decimal differences before conversion.
    private void integerPolynomial(int axis) {
        if (!pay(2L*y.length)) return;
        var points=new java.util.TreeMap<Long,java.math.BigDecimal>();
        for (int i=0;i<y.length;i++) {
            double t=x[i][axis];
            if (t!=Math.rint(t) || Math.abs(t)>1e6 || Math.abs(y[i])>1e50) return;
            var value=java.math.BigDecimal.valueOf(y[i]);
            var old=points.putIfAbsent((long)t,value);
            if (old!=null && old.compareTo(value)!=0) return;
        }
        int n=Math.min(11,points.size()-2);
        if (n<3 || !pay((long)n*n)) return;
        var keys=new ArrayList<>(points.keySet());
        var diff=new ArrayList<>(points.values());
        for (int deg=0;deg<n;deg++) {
            if (deadline.stopRequested()) return;
            if (deg>=2 && diff.get(deg).signum()!=0) {
                var f=literal(diff.get(deg).doubleValue());
                for (int j=deg-1;j>=0;j--)
                    f=literal(diff.get(j).doubleValue()).add(input(axis).subtract(literal(keys.get(j))).multiply(f));
                if (accept(f,"grid")) return;
            }
            for (int j=n-1;j>deg;j--) {
                var d=diff.get(j).subtract(diff.get(j-1));
                diff.set(j,d.divide(java.math.BigDecimal.valueOf(keys.get(j)-keys.get(j-deg-1)),java.math.MathContext.DECIMAL128));
            }
        }
    }

    private boolean accept(ScientificFormula f,String kind) {
        if (!ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()) return false;
        int nodes=FormulaTreeOps.nodes(f.tree());
        for (int i=0;i<y.length;i++) {
            if (!pay(nodes)) return false;
            double error=Math.abs(f.applyAsDouble(x[i])-y[i]);
            if (!(error<=1e-9+1e-8*Math.abs(y[i]))) return false;
        }
        output.add(f);
        source=kind;
        return true;
    }

    private void profileScales() {
        // Profile a shared nonlinear scale. Its single value is reused in both blocks.
        for (double scaleFactor:new double[]{.5,2,1.5,3}) for (int j=0;j<x[0].length;j++) {
            var scaled=literal(scaleFactor).multiply(input(j));
            for (var term:List.of(scaled.sin(),scaled.cos(),scaled.exp())) {
                var a=atom(j,term);
                if (a==null) continue;
                for (var b:atoms) {
                    if (!pay(1)) return;
                    ratio(a,b);
                }
            }
        }
    }
}
