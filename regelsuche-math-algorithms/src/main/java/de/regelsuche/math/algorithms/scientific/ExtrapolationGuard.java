package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;

/** Opt-in selection over already validated models. No refits or external labels. */
public final class ExtrapolationGuard {
    public enum Risk { CLEAR, DOMAIN, GROWTH }
    public record Prediction(OptionalDouble value, int index) {}
    private final List<EquationModel> models;
    private final double scale;
    private final Risk initial;
    private final EquationModel original;
    private final double median;
    private final int width;
    private final int probes;

    private ExtrapolationGuard(List<EquationModel> models,double scale,Risk initial,int width,int probes,
                               EquationModel original,double median) {
        this.original=original;
        this.median=median;
        this.models=List.copyOf(models);
        this.scale=scale;
        this.initial=initial;
        this.width=width;
        this.probes=probes;
    }

    /** Single fixed expression. If no challenger passes, retain the original with its warning. */
    public EquationModel selected() { return models.getFirst(); }
    public Risk originalRisk() { return initial; }
    public int probes() { return probes; }
    public int modelCount() { return models.size(); }
    public boolean resolved() { return initial==Risk.CLEAR || models.size()>1; }

    /** Optional deployment policy, distinct from symbolic recovery. Empty means abstention. */
    public Prediction predict(double[] row) {
        if (row.length!=width) throw new IllegalArgumentException("width");
        for (double v:row) if (!Double.isFinite(v)) throw new IllegalArgumentException("coordinate");
        for (int i=0;i<models.size();i++) {
            double value=models.get(i).predict(row);
            if (risk(value,scale)==Risk.CLEAR) return new Prediction(OptionalDouble.of(value),i);
        }
        return new Prediction(OptionalDouble.empty(),-1);
    }

    public enum Source { ORIGINAL, ALTERNATIVE, TRAINING_MEDIAN }
    public record Forecast(double value, Source source, Risk reason) {}

    /** Keep every acceptable original value. The median is an explicit last resort, never a recovered law. */
    public Forecast forecast(double[] row) {
        return forecast(row,true);
    }

    /** Retain finite extremes and report the growth warning instead of replacing them. */
    public Forecast finiteForecast(double[] row) {
        return forecast(row,false);
    }

    private Forecast forecast(double[] row,boolean replaceGrowth) {
        if (row.length!=width) throw new IllegalArgumentException("width");
        for (double v:row) if (!Double.isFinite(v)) throw new IllegalArgumentException("coordinate");
        double prediction=original.predict(row);
        var reason=risk(prediction,scale);
        if (reason==Risk.CLEAR || (!replaceGrowth && reason==Risk.GROWTH)) return new Forecast(prediction,Source.ORIGINAL,reason);
        for (var model:models) {
            if (model==original) continue;
            double alternative=model.predict(row);
            if (risk(alternative,scale)==Risk.CLEAR) return new Forecast(alternative,Source.ALTERNATIVE,reason);
        }
        return new Forecast(median,Source.TRAINING_MEDIAN,reason);
    }

    private static Risk risk(double value,double scale) {
        if (!Double.isFinite(value)) return Risk.DOMAIN;
        return Math.abs(value)/scale>1e6 ? Risk.GROWTH : Risk.CLEAR;
    }

    private static double loss(RankedEquation r) {
        return Math.sqrt(Math.max(r.edgeNmse(),r.interiorNmse()));
    }

    public static ExtrapolationGuard select(EquationSearchResult result,double[][] train,double[] y) {
        EquationCandidateContext.checkObservations(train,y);
        if (result.featureCount()!=train[0].length ||
                result.fitRows()+result.interiorValidationRows()+result.edgeValidationRows()!=train.length)
            throw new IllegalArgumentException("training shape");
        return choose(FamilyShortlist.from(result).selected(),result.ranked(),train,y);
    }

    static ExtrapolationGuard choose(RankedEquation winner,List<RankedEquation> ranked,double[][] x,double[] y) {
        double scale=1e-30;
        for (double t:y) scale=Math.max(scale,Math.abs(t));
        var points=points(x);
        var original=winner.model();
        var initial=inspect(original,points,scale);
        var pool=new ArrayList<EquationModel>();
        var seen=new java.util.HashSet<String>();
        seen.add(original.expression());
        if (initial==Risk.CLEAR) pool.add(original);
        double limit=Math.max(1e-6,10*loss(winner));
        var candidates=ranked.stream().filter(r->loss(r)<=limit)
                .sorted(Comparator.comparingDouble(ExtrapolationGuard::loss)).toList();
        int inspected=1;
        for (var entry:candidates) {
            if (pool.size()>=8 || inspected>=32) break;
            var model=entry.model();
            if (!seen.add(model.expression())) continue;
            inspected++;
            if (inspect(model,points,scale)==Risk.CLEAR) pool.add(model);
        }
        if (initial!=Risk.CLEAR) pool.add(original);
        var sorted=y.clone();
        java.util.Arrays.sort(sorted);
        int mid=sorted.length/2;
        double median=sorted.length%2==1 ? sorted[mid] : sorted[mid-1]*.5+sorted[mid]*.5;
        return new ExtrapolationGuard(pool,scale,initial,x[0].length,points.size(),original,median);
    }

    private static Risk inspect(EquationModel model,List<double[]> points,double scale) {
        for (var p:points) {
            var reason=risk(model.predict(p),scale);
            if (reason!=Risk.CLEAR) return reason;
        }
        return Risk.CLEAR;
    }

    // Probe outward along observed extrema. Preserve integer grids, e.g. parity powers.
    private static List<double[]> points(double[][] x) {
        var out=new ArrayList<double[]>();
        for (int j=0;j<x[0].length;j++) {
            int lo=0,hi=0;
            boolean discrete=true;
            for (int i=0;i<x.length;i++) {
                if (x[i][j]<x[lo][j]) lo=i;
                if (x[i][j]>x[hi][j]) hi=i;
                discrete &= Math.rint(x[i][j])==x[i][j];
            }
            if (x[lo][j]==x[hi][j]) continue;
            for (double step:new double[]{.05,.2,.5,1,2}) for (int end:new int[]{lo,hi}) {
                double offset=step*x[hi][j]-step*x[lo][j];
                var row=x[end].clone();
                row[j]+=end==lo ? -offset : offset;
                if (discrete) row[j]=Math.rint(row[j]);
                if (Double.isFinite(row[j]) && row[j]!=x[end][j]) out.add(row);
            }
        }
        return out;
    }
}
