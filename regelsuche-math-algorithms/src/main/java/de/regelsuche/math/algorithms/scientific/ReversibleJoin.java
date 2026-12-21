package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/**
 * Meet bottom-up pairs with top-down arithmetic inverses. A single fitting
 * coordinate indexes possible completions, never certifies a model. Replaying
 * the forward tree also rejects wrong roots and invalid inverse branches.
 */
final class ReversibleJoin {
    private static final ScientificFormula ONE=ScientificFormula.literal(1);
    private enum Op {
        ADD, SUB, RSUB, MUL, DIV, RDIV;
        double forward(double a,double b) {
            return switch (this) {
                case ADD -> a+b;
                case SUB -> a-b;
                case RSUB -> b-a;
                case MUL -> a*b;
                case DIV -> a/b;
                case RDIV -> b/a;
            };
        }
        double missing(double y,double a) {
            return switch (this) {
                case ADD -> y-a;
                case SUB -> a-y;
                case RSUB -> y+a;
                case MUL -> y/a;
                case DIV -> a/y;
                case RDIV -> y*a;
            };
        }
        ScientificFormula join(ScientificFormula a,ScientificFormula b) {
            return switch (this) {
                case ADD -> a.add(b);
                case SUB -> a.subtract(b);
                case RSUB -> b.subtract(a);
                case MUL -> a.multiply(b);
                case DIV -> a.divide(b);
                case RDIV -> b.divide(a);
            };
        }
    }
    private static final Op[] OPS=Op.values();
    private record Term(double value,double check,ScientificFormula a,Op op,ScientificFormula b) {
        ScientificFormula formula() {
            return op==null ? a : op.join(a,b);
        }
    }
    private record Layer(Term term,Op op) {
        ScientificFormula wrap(ScientificFormula f) { return op.join(term.formula(),f); }
    }
    private record Transform(DoubleUnaryOperator inverse,UnaryOperator<ScientificFormula> forward) {}
    private static final List<Transform> ROOTS=List.of(
            new Transform(v->v,f->f),
            new Transform(v->1/v,ONE::divide),
            new Transform(Math::sqrt,f->f.multiply(f)),
            new Transform(Math::exp,ScientificFormula::log),
            new Transform(v->v*v,ScientificFormula::sqrt),
            new Transform(Math::log,ScientificFormula::exp),
            new Transform(Math::asin,ScientificFormula::sin),
            new Transform(Math::acos,ScientificFormula::cos),
            new Transform(v->Math.asin(Math.exp(v)),f->f.sin().log()));
    private final EquationCandidateContext context;
    private final EquationSearchDeadline deadline;
    private final long limit;
    private final List<Term> singles=new ArrayList<>();
    private final List<Term> terms=new ArrayList<>();
    private long spent,ceiling;
    private int checks;
    private double[][] x;
    private double[] y;
    private ScientificFormula solution;
    ReversibleJoin(EquationCandidateContext context,long limit,EquationSearchDeadline deadline) {
        this.context=context;
        this.limit=limit;
        this.deadline=deadline;
    }
    long spent() { return spent; }
    int checks() { return checks; }

    private boolean pay(long amount) {
        if (solution!=null || amount>ceiling-spent || deadline.stopRequested()) return false;
        spent+=amount;
        return true;
    }

    private void atom(ScientificFormula f) {
        if (!pay(2L*FormulaTreeOps.nodes(f.tree()))) return;
        double v=f.applyAsDouble(x[0]);
        double w=f.applyAsDouble(x[1]);
        if (Double.isFinite(v) && Double.isFinite(w) && v!=0)
            singles.add(new Term(v,w,f,null,null));
    }
    private final List<Term> affineAtoms=new ArrayList<>();
    private boolean index() {
        atom(ONE);
        atom(ScientificFormula.literal(-1));
        for (int j=0;j<context.featureCount();j++) {
            int start=singles.size();
            var t=ScientificFormula.input(j);
            var log=t.abs().log();
            var root=t.abs().sqrt();
            var reciprocal=ONE.divide(t);
            for (var f:List.of(t,t.sin(),t.cos(),log,root,reciprocal,t.multiply(t),
                    ONE.divide(root),t.exp(),ScientificFormula.literal(0).subtract(t).exp(),
                    log.sin(),log.cos(),log.sqrt(),log.abs().log(),reciprocal.cos(),
                    reciprocal.sin(),t.sin().abs().log(),t.cos().exp(),t.exp().exp(),
                    root.sqrt(),ONE.divide(root.multiply(root.sqrt())))) atom(f);
            int end=Math.min(singles.size(),start+72/context.featureCount());
            affineAtoms.addAll(singles.subList(start,end));
        }
        terms.addAll(singles);
        for (int i=0;i<singles.size();i++) {
            Term a=singles.get(i);
            for (int j=0;j<=i;j++) {
                Term b=singles.get(j);
                if (!pay(2L*OPS.length)) return false;
                for (Op op:OPS) {
                    double v=op.forward(a.value,b.value);
                    double w=op.forward(a.check,b.check);
                    if (Double.isFinite(v) && Double.isFinite(w) && v!=0)
                        terms.add(new Term(v,w,a.a,op,b.a));
                }
            }
        }
        terms.sort(Comparator.comparingDouble(Term::value));
        return true;
    }

    ScientificFormula search() {
        ceiling=limit*5/8;
        exactSearch();
        if (solution==null && !affineAtoms.isEmpty() && !deadline.stopRequested()) {
            ceiling=limit;
            affineSearch();
        }
        return solution;
    }

    // For z = a*f + b, (z2-z0)/(z1-z0) is independent of a and b.
    // Use this invariant only to retrieve a small set of possible subtrees.
    private record Signature(double key,Term term) {}
    private record Sample(Term term,double third) {}
    private boolean affineHit;
    boolean affineHit() { return affineHit; }

    private void indexSignature(List<Signature> index,Term term,double third) {
        double delta=term.check-term.value;
        double scale=Math.max(Math.abs(term.check),Math.abs(term.value));
        if (!(Math.abs(delta)>1e-12*scale) || !Double.isFinite(delta)) return;
        double key=(third-term.value)/delta;
        if (Double.isFinite(key)) index.add(new Signature(key,term));
    }

    private void affineSearch() {
        var index=new ArrayList<Signature>();
        var samples=new ArrayList<Sample>();
        for (Term term:affineAtoms) {
            if (!pay(FormulaTreeOps.nodes(term.a.tree())+3L)) return;
            double third=term.a.applyAsDouble(x[2]);
            if (!Double.isFinite(third)) continue;
            indexSignature(index,term,third);
            // Bound the quadratic expansion independently of the input dimension.
            samples.add(new Sample(term,third));
        }
        for (int i=0;i<samples.size();i++) for (int j=0;j<=i;j++) {
            Sample a=samples.get(i),b=samples.get(j);
            for (Op op:OPS) {
                if (!pay(6)) return;
                Term t=new Term(op.forward(a.term.value,b.term.value),op.forward(a.term.check,b.term.check),
                        a.term.a,op,b.term.a);
                indexSignature(index,t,op.forward(a.third,b.third));
            }
        }
        index.sort(Comparator.comparingDouble(Signature::key));
        for (Transform root:ROOTS) {
            if (!pay(6)) return;
            double z0=root.inverse.applyAsDouble(y[0]);
            double z1=root.inverse.applyAsDouble(y[1]);
            double z2=root.inverse.applyAsDouble(y[2]);
            if (!Double.isFinite(z0) || !Double.isFinite(z1) || !Double.isFinite(z2)) continue;
            affineMatch(index,root,null,z0,z1,z2);
            for (Sample sample:samples) for (Op op:OPS) {
                if (!pay(3)) return;
                affineMatch(index,root,new Layer(sample.term,op),
                        op.missing(z0,sample.term.value),op.missing(z1,sample.term.check),
                        op.missing(z2,sample.third));
            }
        }
    }

    private void affineMatch(List<Signature> index,Transform root,Layer layer,double a,double b,double c) {
        if (!pay(3)) return;
        double key=(c-a)/(b-a);
        if (!Double.isFinite(key)) return;
        double tolerance=1e-8*(1+Math.abs(key));
        int low=0,high=index.size();
        while (low<high) {
            int mid=(low+high)>>>1;
            if (index.get(mid).key<key-tolerance) low=mid+1;
            else high=mid;
        }
        for (int i=low;i<Math.min(index.size(),low+8);i++) {
            Signature match=index.get(i);
            if (match.key>key+tolerance || !pay(5)) return;
            Term t=match.term;
            double slope=(b-a)/(t.check-t.value);
            double offset=Math.fma(-slope,t.value,a);
            if (!Double.isFinite(slope) || slope==0 || !Double.isFinite(offset)) continue;
            ScientificFormula f=t.formula();
            if (slope!=1) f=ScientificFormula.literal(slope).multiply(f);
            if (offset!=0) f=f.add(ScientificFormula.literal(offset));
            if (layer!=null) f=layer.wrap(f);
            verify(root.forward.apply(f));
            if (solution!=null) {
                affineHit=true;
                return;
            }
        }
    }

    private ScientificFormula exactSearch() {
        if (context.observationCount()<12 || context.budget().maxCandidates()==0
                || !pay(context.observationCount())) return null;
        x=context.measurements();
        y=context.targets();
        double peak=0;
        for (double v:y) peak=Math.max(peak,Math.abs(v));
        if (peak<=1e-10 || !index()) return null;
        // First cover every outer transform with shallow trees.
        for (Transform root:ROOTS) {
            if (!pay(2)) return solution;
            double target=root.inverse.applyAsDouble(y[0]);
            if (!Double.isFinite(target) || target==0) continue;
            match(target,root,null,null);
            for (Term a:singles) for (Op op:OPS) {
                if (!pay(1)) return solution;
                match(op.missing(target,a.value),root,new Layer(a,op),null);
            }
        }
        for (Transform root:ROOTS) {
            if (!pay(4)) break;
            double target=root.inverse.applyAsDouble(y[0]);
            if (!Double.isFinite(target) || target==0) continue;
            if (root==ROOTS.getFirst() && !searchPairs(root,target)) return solution;
            if (!searchChains(root,target)) return solution;
        }
        return solution;
    }

    private void match(double target,Transform root,Layer outer,Layer inner) {
        if (!Double.isFinite(target) || target==0) return;
        double tolerance=1e-8*Math.abs(target)+1e-12;
        int low=0,high=terms.size();
        while (low<high) {
            int mid=(low+high)>>>1;
            if (terms.get(mid).value<target-tolerance) low=mid+1;
            else high=mid;
        }
        // Cap collisions for constants and saturated transforms.
        for (int i=low;i<Math.min(low+4,terms.size());i++) {
            Term term=terms.get(i);
            if (term.value>target+tolerance || !pay(1)) return;
            if (!pay(4)) return;
            double v=term.check;
            if (inner!=null) v=inner.op.forward(inner.term.check,v);
            if (outer!=null) v=outer.op.forward(outer.term.check,v);
            double expected=root.inverse.applyAsDouble(y[1]);
            if (!Double.isFinite(expected) || !(Math.abs(v-expected)<=1e-10+1e-8*Math.abs(expected))) continue;
            ScientificFormula f=term.formula();
            if (inner!=null) f=inner.wrap(f);
            if (outer!=null) f=outer.wrap(f);
            verify(root.forward.apply(f));
        }
    }

    private void verify(ScientificFormula f) {
        if (!ScientificFormulaFit.assessStructure(f,context.featureCount(),y.length,context.budget()).eligible()) return;
        int nodes=FormulaTreeOps.nodes(f.tree());
        checks++;
        for (int i=y.length-1;i>=0;i--) {
            if (!pay(nodes)) return;
            double prediction=f.applyAsDouble(x[i]);
            if (!(Math.abs(prediction-y[i])<=1e-11+1e-10*Math.abs(y[i]))) return;
        }
        solution=f;
    }

    private boolean searchChains(Transform root,double target) {
        // Unbalanced trees. Limit deeper layers to elementary coordinates.
        int width=root==ROOTS.getFirst() ? singles.size() : Math.min(42,singles.size());
        for (int i=0;i<width;i++) {
            Term a=singles.get(i);
            for (Op op:OPS) {
                if (!pay(1)) return false;
                double inner=op.missing(target,a.value);
                Layer outer=new Layer(a,op);
                for (int j=0;j<width;j++) {
                    Term b=singles.get(j);
                    for (Op next:OPS) {
                        if (!pay(1)) return false;
                        match(next.missing(inner,b.value),root,outer,new Layer(b,next));
                    }
                }
            }
        }
        return true;
    }

    private boolean searchPairs(Transform root,double target) {
        // Balanced trees. Search all left pairs only for the identity.
        for (Term a:terms) {
            for (Op op:OPS) {
                if (!pay(1)) return false;
                match(op.missing(target,a.value),root,new Layer(a,op),null);
            }
        }
        return true;
    }
}
