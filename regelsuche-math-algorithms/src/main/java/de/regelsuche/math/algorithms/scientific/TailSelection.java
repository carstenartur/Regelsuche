package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Optional second pass over an existing ranking. Never fits on probe points. */
public record TailSelection(EquationModel original, EquationModel selected, int checks,
                            int inspected, Reason warning) {
    public enum Reason { KEEP, DOMAIN, GROWTH, REWRITE, BUDGET }
    private static final int LIMIT = 100_000;

    /** Empirical growth on rays, not a proof of limiting behaviour at infinity. */
    public record Profile(int invalid, double peak, double doublingOrder) {
        boolean risky() { return invalid>0 || peak>1e6; }
        double penalty() { return Math.log1p(peak)*.025 + .04*doublingOrder; }
    }

    private record Ray(double[] near, double[] far) {}

    private static List<Ray> rays(double[][] x, Predicate<double[]> support) {
        var probes = new ArrayList<Ray>();
        for (int j=0; j<x[0].length; j++) {
            double lo=x[0][j],hi=lo;
            boolean discrete=true;
            for (double[] row:x) {
                lo=Math.min(lo,row[j]);
                hi=Math.max(hi,row[j]);
                discrete &= row[j]==Math.rint(row[j]);
            }
            if (hi==lo) continue;
            for (int i=0; i<Math.min(12,x.length); i++) {
                double[] sample=x[i*x.length/Math.min(12,x.length)];
                for (int sign:new int[]{-1,1}) {
                    double edge=sign<0 ? lo : hi;
                    for (double fraction:new double[]{.125,.5}) {
                        double[] a=sample.clone(), b=sample.clone();
                        double delta=sign*(fraction*hi-fraction*lo);
                        a[j]=edge+delta;
                        b[j]=edge+2*delta;
                        if (discrete) {
                            a[j]=Math.rint(a[j]);
                            b[j]=Math.rint(b[j]);
                        }
                        if (Double.isFinite(a[j]) && Double.isFinite(b[j]) && support.test(a) && support.test(b))
                            probes.add(new Ray(a,b));
                    }
                }
            }
        }
        return probes;
    }

    private static Profile profile(EquationModel m, List<Ray> probes, double scale) {
        int invalid=0;
        double peak=0,order=0;
        var tree=m.archiveFormula().filter(f->f.portableTree().isPresent()
                && f.depth()<=128 && f.boundedOperationCount()<=1024);
        for (var ray:probes) {
            double a=tree.isPresent() ? RealFormulaEvaluation.evaluate(tree.get(),ray.near()).value()
                    .orElse(Double.NaN) : m.predict(ray.near());
            double b=tree.isPresent() ? RealFormulaEvaluation.evaluate(tree.get(),ray.far()).value()
                    .orElse(Double.NaN) : m.predict(ray.far());
            if (!Double.isFinite(a) || !Double.isFinite(b)) {
                invalid++;
                continue;
            }
            peak=Math.max(peak,Math.max(Math.abs(a),Math.abs(b))/scale);
            order=Math.max(order,(Math.log(Math.max(scale,Math.abs(b)))
                    -Math.log(Math.max(scale,Math.abs(a))))/Math.log(2));
        }
        return new Profile(invalid,peak,order);
    }

    public static Profile characterize(EquationModel m, double[][] x, double[] y, Predicate<double[]> support) {
        EquationCandidateContext.checkObservations(x,y);
        if (x[0].length>64) throw new IllegalArgumentException("too many axes");
        return profile(m,rays(x,support),scale(y));
    }

    private static double scale(double[] y) {
        double scale=1e-12;
        for (double v:y) scale=Math.max(scale,Math.abs(v));
        return scale;
    }

    private static double loss(RankedEquation r) {
        return Math.sqrt(Math.max(r.edgeNmse(),r.interiorNmse()));
    }

    public static TailSelection select(EquationSearchResult result, double[][] x, double[] y,
                                       Predicate<double[]> support) {
        var prior=DomainSelection.select(result,x,y,support);
        return choose(prior,result.ranked(),x,y,support);
    }

    static TailSelection choose(DomainSelection prior,List<RankedEquation> ranked,double[][] x,
                                double[] y, Predicate<double[]> support) {
        var m=prior.selected();
        int checks=prior.checks();
        if (x[0].length>64 || prior.warning()==DomainSelection.Warning.BUDGET)
            return new TailSelection(m,m,checks,0,Reason.BUDGET);
        var alt=m.archiveFormula().flatMap(f->ConditionedFormula.alternative(f,x[0].length));
        if (alt.isPresent() && checks+2L*y.length<=LIMIT) {
            var f=alt.get();
            boolean same=true;
            for (double[] row:x) {
                checks+=2;
                if (Double.compare(m.predict(row),f.applyAsDouble(row))!=0) { same=false; break; }
            }
            if (same && f.boundedOperationCount()+1<m.complexity()) {
                var replacement=new EquationModel(m.family(),f.expression(),1+f.boundedOperationCount(),
                        m.fittedParameterCount(),f,java.util.Optional.empty());
                return new TailSelection(m,replacement,checks,1,Reason.REWRITE);
            }
        }
        if (prior.warning()==DomainSelection.Warning.TRAINING_MATCH || m!=prior.original())
            return new TailSelection(m,m,checks,0,Reason.KEEP);
        var rays=rays(x,support);
        int cost=2*rays.size();
        if (checks+cost>LIMIT) return new TailSelection(m,m,checks,0,Reason.BUDGET);
        var risk=profile(m,rays,scale(y));
        checks+=cost;
        if (!risk.risky()) return new TailSelection(m,m,checks,1,Reason.KEEP);
        double initial=ranked.stream().filter(r->r.model()==m).mapToDouble(TailSelection::loss).min().orElse(0);
        double bound=Math.max(1e-10,initial*4);
        int inspected=1;
        double best=Double.POSITIVE_INFINITY;
        var winner=m;
        for (var r:ranked.stream().filter(r->r.model()!=m && loss(r)<=bound)
                .sorted(Comparator.comparingDouble(TailSelection::loss)).toList()) {
            if (inspected>=32 || checks+cost>LIMIT) break;
            var p=profile(r.model(),rays,scale(y));
            checks+=cost;
            inspected++;
            if (p.risky()) continue;
            double score=Math.log1p(loss(r)/Math.max(initial,1e-10))+p.penalty()
                    +.02*Math.log1p(r.model().complexity());
            if (score<best) {
                best=score;
                winner=r.model();
            }
        }
        return new TailSelection(m,winner,checks,inspected,risk.invalid()>0 ? Reason.DOMAIN : Reason.GROWTH);
    }
}
