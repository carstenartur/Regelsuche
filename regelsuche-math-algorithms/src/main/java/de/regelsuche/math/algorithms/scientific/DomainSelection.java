package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Optional post-selection on ungrouped training data. A probe outside the observed
 * range is only a stress test. It cannot prove the true domain or rule out a pole.
 * The selected predictor is a single unmodified member of the original ranking.
 */
public record DomainSelection(EquationModel original, EquationModel selected, Warning warning,
                              int checks, int inspected) {
    public enum Warning { NONE, NONFINITE, EXCESSIVE_GROWTH, BUDGET, TRAINING_MATCH }
    private static final int LIMIT = 100_000;

    public static DomainSelection select(EquationSearchResult result, double[][] x, double[] y) {
        return select(result, x, y, point -> true);
    }

    /** The caller can exclude impossible probe inputs, including coupled constraints.
     * The predicate must be pure and deterministic. It does not redefine the formula. */
    public static DomainSelection select(EquationSearchResult result, double[][] x, double[] y,
                                         Predicate<double[]> admissible) {
        EquationCandidateContext.checkObservations(x, y);
        for (double[] row : x) {
            if (!admissible.test(row)) throw new IllegalArgumentException("training point outside input domain");
        }
        if (result.featureCount() != x[0].length ||
                result.fitRows()+result.interiorValidationRows()+result.edgeValidationRows() != x.length)
            throw new IllegalArgumentException("training shape");
        IntervalSelection base = IntervalSelection.select(result, x, y);
        return choose(base, result.ranked(), x, y, LIMIT, admissible);
    }

    private static double loss(RankedEquation r) {
        return Math.sqrt(Math.max(r.edgeNmse(), r.interiorNmse()));
    }

    static DomainSelection choose(IntervalSelection base, List<RankedEquation> ranked,
                                  double[][] x, double[] y, int limit) {
        return choose(base, ranked, x, y, limit, point -> true);
    }

    static DomainSelection choose(IntervalSelection base, List<RankedEquation> ranked,
                                  double[][] x, double[] y, int limit, Predicate<double[]> admissible) {
        EquationModel original = base.selected();
        int checks = base.checks();
        if (limit-checks < y.length)
            return new DomainSelection(original, original, Warning.BUDGET, checks, 0);
        // Keep a complete observed fit, even if an extrapolation assumption fails.
        boolean match = true;
        double scale = 1e-12;
        for (int i=0; i<y.length; i++) {
            double value = original.predict(x[i]);
            checks++;
            if (!(Math.abs(value-y[i]) <= 1e-8 + 1e-6*Math.abs(y[i]))) match = false;
            scale = Math.max(scale, Math.abs(y[i]));
        }
        if (match) return new DomainSelection(original, original, Warning.TRAINING_MATCH, checks, 0);
        // Avoid allocating a quadratic number of coordinates for very wide inputs.
        if (x[0].length > 256)
            return new DomainSelection(original, original, Warning.BUDGET, checks, 0);
        var probes = probes(x);
        probes.removeIf(admissible.negate());
        if (probes.size() > limit-checks)
            return new DomainSelection(original, original, Warning.BUDGET, checks, 0);
        Warning warning = inspect(original, probes, scale);
        checks += probes.size();
        if (warning == Warning.NONE)
            return new DomainSelection(original, original, warning, checks, 1);
        double initial = ranked.stream().filter(r -> r.model()==original)
                .mapToDouble(DomainSelection::loss).min().orElse(0);
        double threshold = Math.max(1e-10, 1.25*initial);
        var candidates = ranked.stream().filter(r -> r.model()!=original && Double.isFinite(loss(r))
                && loss(r)<=threshold).sorted(Comparator.comparingDouble(DomainSelection::loss)).toList();
        int inspected = 1;
        for (RankedEquation candidate : candidates) {
            if (inspected >= 32 || probes.size() > limit-checks) break;
            inspected++;
            checks += probes.size();
            if (inspect(candidate.model(), probes, scale) == Warning.NONE)
                return new DomainSelection(original, candidate.model(), warning, checks, inspected);
        }
        return new DomainSelection(original, original, warning, checks, inspected);
    }

    private static Warning inspect(EquationModel model, List<double[]> probes, double scale) {
        Warning risk = Warning.NONE;
        var portable = model.archiveFormula().filter(f -> f.portableTree().isPresent()
                && f.depth() <= 128 && f.boundedOperationCount() <= 1024);
        for (double[] point : probes) {
            double value = portable.isPresent()
                    ? RealFormulaEvaluation.evaluate(portable.get(), point).value().orElse(Double.NaN)
                    : model.predict(point);
            if (!Double.isFinite(value)) risk = Warning.NONFINITE;
            else if (risk==Warning.NONE && Math.abs(value)/scale > 1e6) risk = Warning.EXCESSIVE_GROWTH;
        }
        return risk;
    }

    private static List<double[]> probes(double[][] x) {
        int d=x[0].length;
        double[] lo=x[0].clone(), hi=x[0].clone();
        boolean[] integral = new boolean[d];
        Arrays.fill(integral,true);
        for (double[] row : x) for (int j=0; j<d; j++) {
            lo[j]=Math.min(lo[j],row[j]);
            hi[j]=Math.max(hi[j],row[j]);
            integral[j] &= row[j]==Math.rint(row[j]);
        }
        var points = new ArrayList<double[]>();
        for (int i=0; i<Math.min(16,x.length); i++) {
            double[] sample=x[i*x.length/Math.min(16,x.length)];
            for (double step : new double[]{0.125,0.25,0.5}) {
                addEdges(points,sample,i,step,lo,hi,integral);
            }
        }
        // Also challenge simultaneous outward motion away from the sample midpoint.
        for (int i=0; i<Math.min(64,x.length); i++) {
            double[] sample=x[i*x.length/Math.min(64,x.length)];
            for (double factor : new double[]{1.5,2}) {
                double[] row=sample.clone();
                for (int j=0; j<d; j++) {
                    double center=lo[j]*0.5+hi[j]*0.5;
                    double v=Math.fma(factor,sample[j]-center,center);
                    if (Double.isFinite(v)) row[j]=integral[j] ? Math.rint(v) : v;
                }
                if (!Arrays.equals(row, sample)) points.add(row);
            }
        }
        return points;
    }

    private static void addEdges(List<double[]> points,double[] sample,int i,double step,
            double[] lo,double[] hi,boolean[] integral) {
        double[] corner=sample.clone();
        for (int j=0; j<sample.length; j++) {
            if (hi[j]==lo[j]) continue;
            for (int sign : new int[]{-1,1}) {
                double edge=sign<0 ? lo[j] : hi[j];
                double value=edge+sign*(step*hi[j]-step*lo[j]);
                if (integral[j]) value=Math.rint(value);
                if (!Double.isFinite(value) || value==edge) continue;
                double[] row=sample.clone();
                row[j]=value;
                points.add(row);
                if (((i>> (j%4)) & 1)==(sign+1)/2) corner[j]=value;
            }
        }
        if (!Arrays.equals(corner,sample)) points.add(corner);
    }
}
