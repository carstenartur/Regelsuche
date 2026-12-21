package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** For ungrouped searches only. Score complete tails outside the fitting range on each axis. */
public record IntervalSelection(EquationModel selected,int windows,int checks) {
    static List<int[]> tails(double[][] x) {
        var folds=ValidationDesign.split(x);
        var tails=new ArrayList<int[]>();
        for (int axis=0;axis<x[0].length;axis++) {
            int j=axis;
            var range=Arrays.stream(folds[0]).mapToDouble(i->x[i][j]).summaryStatistics();
            var validation=java.util.stream.IntStream.concat(Arrays.stream(folds[1]),Arrays.stream(folds[2])).toArray();
            for (boolean lower:new boolean[]{true,false}) {
                int[] rows=Arrays.stream(validation)
                        .filter(i->lower ? x[i][j]<range.getMin() : x[i][j]>range.getMax()).toArray();
                if (rows.length>=2) tails.add(rows);
            }
        }
        return tails;
    }
    private static double loss(RankedEquation r) {
        return Math.sqrt(Math.max(r.edgeNmse(),r.interiorNmse()));
    }
    public static IntervalSelection select(EquationSearchResult result,double[][] x,double[] y) {
        if (x.length!=y.length) throw new IllegalArgumentException("rows");
        var menu=FamilyShortlist.from(result);
        var initial=menu.selected();
        var tails=tails(x);
        long count=tails.stream().mapToLong(t->t.length).sum()*menu.entries().size();
        if (count==0 || count>100_000 || loss(initial)<1e-12)
            return new IntervalSelection(initial.model(),tails.size(),0);
        int checks=0;
        var best=initial.model();
        double minimum=Double.POSITIVE_INFINITY,baseline=Double.POSITIVE_INFINITY;
        for (var r:menu.entries()) {
            if (loss(r)>1.2*loss(initial)) continue;
            double worst=0;
            for (int[] rows:tails) {
                double error=0;
                for (int i:rows) {
                    checks++;
                    error=Math.hypot(error,r.model().predict(x[i])-y[i]);
                }
                worst=Math.max(worst,error/Math.sqrt(rows.length));
            }
            if (r==initial) baseline=worst;
            if (worst<minimum) {
                minimum=worst;
                best=r.model();
            }
        }
        return new IntervalSelection(minimum<.85*baseline ? best : initial.model(),tails.size(),checks);
    }
}
