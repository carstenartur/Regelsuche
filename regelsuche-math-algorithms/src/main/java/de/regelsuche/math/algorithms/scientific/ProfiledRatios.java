package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Profile linear coefficients while changing a nonlinear scale or growing the denominator. */
final class ProfiledRatios {
    record Term(int axis,int op,double frequency,ScientificFormula formula) {}
    record Shape(Term u,Term v,Term w) {}
    record Fit(Shape shape,double[] coefficients,double error) {}
    private final double[][] x;
    private final double[] y;
    private final EquationCandidateBudget budget;
    private final EquationSearchDeadline deadline;
    private final long grant;
    private final int pilot;
    private final List<Fit> beam=new ArrayList<>();
    private long ceiling,used;
    private int trials,refinements,robust,recursive;
    private boolean robustWinner;
    private String kind="empty";
    ProfiledRatios(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        this.x=c.measurements();
        this.y=c.targets();
        this.budget=c.budget();
        this.deadline=deadline;
        this.grant=units;
        pilot=Math.min(24,y.length);
    }
    long used() { return used; }
    int trials() { return trials; }
    int refinements() { return refinements; }
    int robust() { return robust; }
    int recursive() { return recursive; }
    boolean robustWinner() { return robustWinner; }
    String kind() { return kind; }

    private boolean pay(long cost) {
        if (deadline.stopRequested() || cost>ceiling-used) return false;
        used+=cost;
        return true;
    }
    private static Term term(int axis,int op,double scale) {
        var x=input(axis);
        var t=scale==1 ? x : literal(scale).multiply(x);
        var f=switch (op) {
            case 0 -> x;
            case 1 -> t.sin();
            case 2 -> t.cos();
            case 3 -> t.exp();
            case 4 -> x.sqrt();
            case 5 -> x.log();
            default -> throw new IllegalArgumentException("operation");
        };
        return new Term(axis,op,scale,f);
    }
    private static int cost(Term t) {
        return t==null ? 0 : FormulaTreeOps.nodes(t.formula.tree());
    }
    private void retain(Fit fit) {
        if (fit==null || fit.error>.08) return;
        for (int i=0;i<beam.size();i++) {
            var old=beam.get(i);
            var a=old.shape;
            var b=fit.shape;
            if (a.u.axis==b.u.axis && a.u.op==b.u.op && a.v==b.v && a.w==b.w) {
                if (old.error<=fit.error) return;
                beam.remove(i);
                break;
            }
        }
        beam.add(fit);
        beam.sort(Comparator.comparingDouble(Fit::error));
        if (beam.size()>10) beam.removeLast();
    }

    List<ScientificFormula> search() {
        if (pilot<16 || grant<1000 || deadline.stopRequested()) return List.of();
        double maximum=0;
        ceiling=grant;
        if (!pay(y.length)) return List.of();
        for (double v:y) maximum=Math.max(maximum,Math.abs(v));
        if (maximum<1e-10 || maximum>1e90) return List.of();
        int d=x[0].length;
        var terms=new ArrayList<Term>();
        for (int op:new int[]{0,4,5,1,2}) for (int j=0;j<d;j++) terms.add(term(j,op,1));
        ceiling=grant*29/100;
        screenScales(terms,d);
        // Keep separate beams so a family of similar denominators cannot displace every scale seed.
        var seeds=new ArrayList<>(beam);
        beam.clear();
        ceiling=grant*54/100;
        growDenominators(terms,d);
        ceiling=grant*85/100;
        Fit best=null;
        beam.addAll(seeds);
        for (var start:beam) {
            if (deadline.stopRequested()) break;
            var choice=start.shape.w==null ? refine(start) : start;
            var full=fit(choice.shape,y.length,null);
            if (full!=null && (best==null || full.error<best.error)) best=full;
            if (best!=null && best.error<1e-12) break;
        }
        ceiling=grant;
        if (best==null || best.error>.04) return List.of();
        if (best.error>1e-11) best=reweight(best);
        if (best.error>.006 || deadline.stopRequested()) return List.of();
        var f=expression(best);
        if (!ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()) return List.of();
        kind=best.shape.w==null ? "continuous" : "denominator";
        return List.of(f);
    }

    private void growDenominators(List<Term> terms,int d) {
        // Breadth first recursion. Only the denominator grows. Its other two free blocks stay joint.
        var roots=new ArrayList<Term>();
        for (int j=0;j<d;j++) roots.add(term(j,0,1));
        for (int depth=0;depth<=2 && !roots.isEmpty();depth++) {
            var next=new ArrayList<Term>();
            for (var root:roots) {
                if (ceiling-used<1200 || deadline.stopRequested()) break;
                extend(root,terms);
                if (depth<2) branch(root,depth,next);
            }
            roots=next;
        }
    }

    private void screenScales(List<Term> terms,int d) {
        for (double scale:new double[]{1,1.5,.75,1.25,1.75,.5,2,.875,1.125,1.375,1.625,2.5,3}) for (var v:terms)
            for (int op=1;op<=3;op++) for (int j=0;j<d;j++) {
                if (v.op!=0 && v.op!=4) continue;
                if (d>1 && v.axis==j) continue;
                if (ceiling-used<1000 || deadline.stopRequested()) return;
                retain(fit(new Shape(term(j,op,scale),v,null),pilot,null));
            }
    }

    private void branch(Term root,int depth,List<Term> next) {
        var f=root.formula;
        if (depth==0) {
            for (int op:new int[]{1,2,4,5}) next.add(term(root.axis,op,1));
        } else {
            var joined=input(root.axis).add(f);
            for (var g:List.of(joined.log(),joined.sqrt(),f.sin(),f.cos(),f.log()))
                next.add(new Term(root.axis,6,1,g));
        }
    }

    private void extend(Term root,List<Term> terms) {
        int limit=Math.max(3,(int)(grant/160000/x[0].length));
        // Visit pairs on two other axes before spending the per-root quota on unary variants.
        // For three inputs this reserves one slot for the complementary pair, in any column order.
        int d=x[0].length;
        if (d>=3) {
            for (int j=0;j<d;j++) for (int k=j+1;k<d;k++) {
                if (j==root.axis || k==root.axis) continue;
                if (ceiling-used<1200 || deadline.stopRequested() || limit--<=0) return;
                recursive++;
                retain(fit(new Shape(terms.get(j),terms.get(k),root),pilot,null));
            }
        }
        extendVariants(root,terms,limit);
    }

    private Fit refine(Fit start) {
        Fit best=start;
        double step=.125;
        for (int iteration=0;iteration<75 && step>1e-12;iteration++) {
            var s=best.shape;
            double center=s.u.frequency;
            for (double scale:new double[]{center-step,center+step}) {
                if (scale<=.02 || scale>4) continue;
                if (ceiling-used<120L*y.length+3000 || deadline.stopRequested()) return best;
                refinements++;
                var trial=fit(new Shape(term(s.u.axis,s.u.op,scale),s.v,null),pilot,null);
                if (trial!=null && trial.error<best.error) best=trial;
            }
            if (best.shape==s) step*=.5;
            if (best.error<1e-13) break;
        }
        return best;
    }

    private Fit fit(Shape shape,int n,double[] weights) {
        if (!pay((long)n*(32+cost(shape.u)+cost(shape.v)+cost(shape.w)))) return null;
        trials++;
        int width=shape.w==null ? 6 : 7;
        double[][] a=new double[width][n];
        double[] target=new double[n];
        for (int i=0;i<n;i++) {
            double u=shape.u.formula.applyAsDouble(x[i]),v=shape.v.formula.applyAsDouble(x[i]);
            double w=shape.w==null ? 0 : shape.w.formula.applyAsDouble(x[i]);
            double k=weights==null ? 1 : weights[i];
            if (!(Math.abs(u)<1e45 && Math.abs(v)<1e45 && Math.abs(w)<1e45)) return null;
            target[i]=k*y[i];
            a[0][i]=k; a[1][i]=k*u; a[2][i]=k*v; a[3][i]=k*u*v;
            a[4][i]=-target[i]*u; a[5][i]=-target[i]*v;
            if (width==7) a[6][i]=-target[i]*w;
        }
        var p=CenteredLeastSquares.solveUncenteredFullRank(a,target);
        if (p==null) return null;
        for (double v:p) if (!Double.isFinite(v)) return null;
        var formula=expression(new Fit(shape,p,0));
        if (!pay((long)n*FormulaTreeOps.nodes(formula.tree()))) return null;
        double[] distances=new double[n];
        double norm=0;
        for (int i=0;i<n;i++) {
            double value=formula.applyAsDouble(x[i]);
            if (!Double.isFinite(value)) return null;
            distances[i]=Math.abs(value-y[i]);
            norm=Math.hypot(norm,y[i]);
        }
        if (norm==0) return null;
        Arrays.sort(distances);
        double loss=0;
        for (int i=0;i<n-n/10;i++) loss=Math.hypot(loss,distances[i]);
        return Double.isFinite(loss) ? new Fit(shape,p,loss/norm) : null;
    }

    private Fit reweight(Fit start) {
        Fit best=start,current=start;
        for (int pass=0;pass<6;pass++) {
            var f=expression(current);
            if (!pay((long)y.length*(FormulaTreeOps.nodes(f.tree())+10))) break;
            double[] residual=new double[y.length];
            for (int i=0;i<y.length;i++) residual[i]=Math.abs(f.applyAsDouble(x[i])-y[i]);
            var sorted=residual.clone();
            Arrays.sort(sorted);
            double cutoff=Math.max(1e-30,1.345*1.4826*sorted[sorted.length/2]);
            for (int i=0;i<y.length;i++)
                residual[i]=residual[i]<=cutoff ? 1 : Math.sqrt(cutoff/residual[i]);
            current=fit(start.shape,y.length,residual);
            if (current==null) break;
            robust++;
            if (current.error<best.error) best=current;
        }
        robustWinner=best!=start;
        return best;
    }

    private static ScientificFormula expression(Fit fit) {
        var p=fit.coefficients;
        var u=fit.shape.u.formula;
        var v=fit.shape.v.formula;
        var num=literal(p[0]).add(literal(p[1]).multiply(u)).add(literal(p[2]).multiply(v))
                .add(literal(p[3]).multiply(u.multiply(v)));
        var den=literal(1).add(literal(p[4]).multiply(u)).add(literal(p[5]).multiply(v));
        if (fit.shape.w!=null) den=den.add(literal(p[6]).multiply(fit.shape.w.formula));
        return num.divide(den);
    }

    private void extendVariants(Term root,List<Term> terms,int limit) {
        for (var u:terms) for (var v:terms) {
            if (u.op==0 && v.op==0 && u.axis!=root.axis && v.axis!=root.axis) continue;
            if (ceiling-used<1200 || deadline.stopRequested()) return;
            if (u==v || u.axis>v.axis || u.formula.tree().equals(root.formula.tree())
                    || v.formula.tree().equals(root.formula.tree())) continue;
            if (limit--<=0) return;
            recursive++;
            retain(fit(new Shape(u,v,root),pilot,null));
        }
    }
}
