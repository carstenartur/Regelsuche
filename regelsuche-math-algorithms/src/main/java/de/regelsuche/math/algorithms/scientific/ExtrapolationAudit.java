package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Optional training-only sensitivity analysis of a fixed shortlist, never an identity proof. */
public final class ExtrapolationAudit {
    private ExtrapolationAudit() {}

    public record Evidence(EquationModel model,double validation,double windowError,int refits,
                           int invalid,int possiblePoles,int plateaus,double growth,double disagreement) {}
    public record Report(List<Evidence> alternatives,EquationModel validationOnly,EquationModel windows,EquationModel rays,
                         EquationModel consensus,EquationModel combined,double maxSeparation,
                         List<Double> discriminatingPoint) {
        public Report {
            alternatives=List.copyOf(alternatives);
            discriminatingPoint=List.copyOf(discriminatingPoint);
        }
    }

    /** Use the original ungrouped training set, in its original row order. */
    public static Report assess(EquationSearchResult result,double[][] x,double[] y) {
        EquationCandidateContext.checkObservations(x,y);
        if (result.featureCount()!=x[0].length || result.fitRows()+result.interiorValidationRows()
                +result.edgeValidationRows()!=x.length || x.length<16) throw new IllegalArgumentException("training shape");
        var pool=shortlist(result);
        var split=ValidationDesign.split(x);
        var box=new Box(x);
        var points=box.probes();
        double scale=Math.max(1e-30,Arrays.stream(y).map(Math::abs).max().orElseThrow());
        var folds=box.windows(x,split[0]);
        var forecasts=forecast(pool,points);
        var separation=separation(forecasts,points,scale);
        var rows=new ArrayList<Evidence>();
        for (int i=0;i<pool.size();i++) {
            double distance=separation.distance()[i]/Math.max(1,(pool.size()-1)*points.size());
            rows.add(windowProfile(pool.get(i),x,y,folds,split[2],forecasts[i],scale,distance));
        }
        return new Report(rows,select(rows,0),select(rows,1),select(rows,2),select(rows,4),select(rows,7),
                separation.max(),separation.witness());
    }

    private static List<RankedEquation> shortlist(EquationSearchResult result) {
        var first=result.parsimonious().or(result::best).orElseThrow();
        var pool=new ArrayList<RankedEquation>();
        pool.add(first);
        var seen=new HashSet<String>();
        seen.add(first.model().expression());
        for (var r:result.ranked()) {
            if (pool.size()==12) break;
            if (loss(r)<=Math.max(1e-10,4*loss(first)) && seen.add(r.model().expression())) pool.add(r);
        }
        return pool;
    }

    private static double[][] forecast(List<RankedEquation> pool,List<double[]> points) {
        var forecasts=new double[pool.size()][points.size()];
        for (int i=0;i<pool.size();i++) for (int j=0;j<points.size();j++)
            forecasts[i][j]=pool.get(i).model().predict(points.get(j));
        return forecasts;
    }

    private record Separation(double max,List<Double> witness,double[] distance) {}

    private static Separation separation(double[][] forecasts,List<double[]> points,double scale) {
        double max=0;
        List<Double> witness=List.of();
        double[] distance=new double[forecasts.length];
        for (int i=0;i<forecasts.length;i++) for (int j=0;j<i;j++) {
            double gap=0;
            for (int k=0;k<points.size();k++) {
                double delta=normalizedGap(forecasts[i][k],forecasts[j][k],scale);
                gap+=delta;
                if (delta>max) {
                    max=delta;
                    witness=Arrays.stream(points.get(k)).boxed().toList();
                }
            }
            distance[i]+=gap;
            distance[j]+=gap;
        }
        return new Separation(max,witness,distance);
    }

    private static double normalizedGap(double a,double b,double scale) {
        double norm=Math.max(scale,Math.max(Math.abs(a),Math.abs(b)));
        return Double.isFinite(a) && Double.isFinite(b) ? Math.abs(a/norm-b/norm)
                : Double.isFinite(a)==Double.isFinite(b) ? 0 : 2;
    }

    private static Evidence windowProfile(RankedEquation r,double[][] x,double[] y,List<int[]> folds,
                                          int[] validation,double[] forecasts,double scale,double distance) {
        var m=r.model();
        double worst=0;
        int refits=0;
        for (var ids:folds) {
            var fitX=new double[ids.length][];
            var fitY=new double[ids.length];
            for (int j=0;j<ids.length;j++) { fitX[j]=x[ids[j]]; fitY[j]=y[ids[j]]; }
            var local=refit(m,fitX,fitY);
            if (local!=null) refits++;
            else local=calibrate(m,fitX,fitY);
            double error=windowError(local,x,y,validation,scale);
            worst=Double.isFinite(error) ? Math.max(worst,error/Math.sqrt(validation.length)) : Double.POSITIVE_INFINITY;
        }
        return profile(m,loss(r),worst,refits,forecasts,scale,distance);
    }

    private static EquationModel refit(EquationModel m,double[][] fitX,double[] fitY) {
        var f=m.archiveFormula();
        if (f.isEmpty()) return null;
        var budget=EquationCandidateBudget.standard().allowance(1,50000);
        return ScientificFormulaFit.fit(f.get(),fitX,fitY,budget).model().orElse(null);
    }

    private static double windowError(EquationModel local,double[][] x,double[] y,int[] validation,double scale) {
        double error=0;
        for (int index:validation) {
            double diff=(local.predict(x[index])-y[index])/scale;
            error=Math.hypot(error,diff);
        }
        return error;
    }

    private static double loss(RankedEquation r) {
        double score=Math.sqrt(Math.max(r.edgeNmse(),r.interiorNmse()));
        return Double.isFinite(score) ? score : Double.POSITIVE_INFINITY;
    }

    private static EquationModel calibrate(EquationModel m,double[][] x,double[] y) {
        var col=new double[2][y.length];
        Arrays.fill(col[0],1);
        for (int i=0;i<y.length;i++) {
            col[1][i]=m.predict(x[i]);
            if (!Double.isFinite(col[1][i])) return m;
        }
        double[] p=CenteredLeastSquares.solveUncenteredFullRank(col,y.clone());
        if (p==null || !Double.isFinite(p[0]) || !Double.isFinite(p[1])) return m;
        return new EquationModel("calibration",m.expression(),m.complexity(),v -> p[0]+p[1]*m.predict(v));
    }

    private static final double[] STEPS={0,.125,.25,.5,1,2,4,8};

    static Evidence profile(EquationModel m,double validation,double window,int refits,double[] values,
                            double scale,double distance) {
        int invalid=0,poles=0,flat=0;
        double growth=0;
        for (int j=0;j<values.length;j+=STEPS.length) {
            double previous=0,change=0;
            for (int k=0;k<STEPS.length;k++) {
                double v=values[j+k]/scale;
                if (!Double.isFinite(v)) { invalid++; previous=Double.NaN; change=Double.NaN; continue; }
                if (k>0 && Double.isFinite(previous)) {
                    double diff=Math.abs(v-previous);
                    if (Math.signum(v)!=Math.signum(previous) && Math.min(Math.abs(v),Math.abs(previous))>4) poles++;
                    if (k==STEPS.length-1 && Math.max(diff,change)<1e-5*(1+Math.abs(v))) flat++;
                    if (k>1 && diff>1e-6) growth=Math.max(growth,Math.log1p(Math.abs(v))-Math.log1p(Math.abs(previous)));
                    change=diff;
                }
                previous=v;
            }
        }
        return new Evidence(m,validation,window,refits,invalid,poles,flat,growth,distance);
    }

    private static EquationModel select(List<Evidence> rows,int mask) {
        var best=rows.getFirst();
        if (best.validation<=1e-12) return best.model;
        double score=Double.POSITIVE_INFINITY;
        for (var e:rows) {
            double value=Math.log(Math.max(1e-14,e.validation));
            if ((mask&1)!=0) value+=.5*Math.log(Math.max(1e-14,e.windowError));
            if ((mask&2)!=0) value+=Math.min(3,e.invalid*.25+e.possiblePoles+.15*Math.max(0,e.growth-1));
            if ((mask&4)!=0) value+=3*e.disagreement;
            if (value<score) { score=value; best=e; }
        }
        return best.model;
    }

    private static final class Box {
        final double[] lo,hi;
        Box(double[][] x) {
            lo=x[0].clone();
            hi=lo.clone();
            for (var row:x) for (int j=0;j<lo.length;j++) {
                lo[j]=Math.min(lo[j],row[j]);
                hi[j]=Math.max(hi[j],row[j]);
            }
        }

        double radius(double[] row) {
            double r=0;
            for (int j=0;j<lo.length;j++) {
                double half=hi[j]*.5-lo[j]*.5;
                if (half>0) r=Math.max(r,Math.abs((row[j]-(hi[j]*.5+lo[j]*.5))/half));
            }
            return r;
        }

        List<int[]> windows(double[][] x,int[] fit) {
            Integer[] order=Arrays.stream(fit).boxed().toArray(Integer[]::new);
            Arrays.sort(order,Comparator.comparingDouble(i -> radius(x[i])));
            var out=new ArrayList<int[]>();
            for (int percent:new int[]{50,70,90}) {
                int n=Math.min(order.length,Math.max(6,order.length*percent/100));
                out.add(Arrays.stream(order,0,n).mapToInt(Integer::intValue).sorted().toArray());
            }
            return out;
        }

        List<double[]> probes() {
            var out=new ArrayList<double[]>();
            var center=new double[lo.length];
            Arrays.setAll(center,j -> .5*lo[j]+.5*hi[j]);
            for (int j=0;j<lo.length;j++) if (lo[j]<hi[j]) {
                for (int sign:new int[]{-1,1}) for (double t:STEPS) {
                    double bound=sign<0 ? lo[j] : hi[j];
                    double v=bound+sign*t*(hi[j]*.5-lo[j]*.5);
                    if (sign<0 && lo[j]>=0) v=lo[j]/(1+t);
                    if (sign>0 && hi[j]<=0) v=hi[j]/(1+t);
                    var p=center.clone();
                    p[j]=Math.max(-Double.MAX_VALUE,Math.min(Double.MAX_VALUE,v));
                    out.add(p);
                }
            }
            return out;
        }
    }
}
