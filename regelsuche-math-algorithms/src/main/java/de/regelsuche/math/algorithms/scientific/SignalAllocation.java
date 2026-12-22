package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Comparator;

/** Estimate signal structure on fitting rows only. The probe spends at most the
 * portfolio's previous half-percent margin, including any early inverse fit. */
record SignalAllocation(long spent, long reserve, int crossings, ScientificFormula exact) {
    private static final SignalAllocation NONE = new SignalAllocation(0,0,0,null);

    static SignalAllocation probe(EquationCandidateContext context, long units, EquationSearchDeadline deadline) {
        int n=context.observationCount(), d=context.featureCount();
        long cap=units/200;
        if (deadline.stopRequested() || context.budget().maxCandidates()==0 || n<12 || cap<10L*n) return NONE;
        double[] y=context.targets();
        double[] sorted=y.clone();
        Arrays.sort(sorted);
        int trim=n/40;
        double mid=.5*sorted[trim]+.5*sorted[n-1-trim];
        double radius=.5*sorted[n-1-trim]-.5*sorted[trim];
        long spent=10L*n;
        if (!(radius>0) || !Double.isFinite(radius)) return new SignalAllocation(spent,0,0,null);
        // A one-sided response can hide a chain of monotone outer operators.
        // Return only a composition verified on every fitting row.
        if (sorted[0]>=0 || sorted[n-1]<=0) {
            if (d<=3 && cap-spent>=8L*n) {
                var run=new InverseCompositionCandidates.Run(context,cap-spent,deadline);
                if (run.pay(8L*n)) run.probeInverses();
                return new SignalAllocation(spent+run.work.used,0,0,run.loss<1e-23 ? run.best : null);
            }
            return new SignalAllocation(spent,0,0,null);
        }
        if (n<48) return new SignalAllocation(spent,0,0,null);
        double[][] x=context.measurements();
        for (int i=0;i<n;i++) y[i]=Math.clamp((y[i]-mid)/radius,-1.08,1.08);
        // Examine each coordinate and its pairwise products. Require repeated crossings
        // and positive lag-one association to reject unordered noise.
        for (int j=0;j<d;j++) for (int k=j;k<d;k++) {
            if (spent+30L*n>cap || deadline.stopRequested()) return new SignalAllocation(spent,0,0,null);
            spent+=30L*n;
            var choice=inspectAxis(x,y,j,k,spent,units);
            if (choice!=null) return choice;
        }
        return new SignalAllocation(spent,0,0,null);
    }

    private static SignalAllocation inspectAxis(double[][] x,double[] y,int j,int k,long spent,long units) {
        int n=y.length;
        double[] time=new double[n];
        Integer[] order=new Integer[n];
        for (int i=0;i<n;i++) {
            time[i]=j==k ? x[i][j] : x[i][j]*x[i][k];
            order[i]=i;
        }
        Arrays.sort(order,Comparator.comparingDouble(i->time[i]));
        double span=time[order[n-1]]-time[order[0]];
        if (!(span>0) || !Double.isFinite(span)) return null;
        double rough=0,power=0;
        int changes=0;
        boolean ordered=true;
        for (int i=1;i<n;i++) {
            int a=order[i-1],b=order[i];
            double dt=time[b]-time[a];
            if (!(dt>0) || dt>.12*span) { ordered=false; break; }
            double delta=y[b]-y[a];
            rough+=delta*delta;
            power+=y[a]*y[a]+y[b]*y[b];
            if ((y[a]>0)!=(y[b]>0)) changes++;
        }
        if (!ordered || changes<7 || changes>.45*n || !(rough<.75*power)) return null;
        // The first plausible axis must also exceed 0.5 normalized lag-one
        // association (2*sum(a*b)/power). Avoid trying further projections
        // until a chance correlation succeeds.
        if (rough>=.5*power) return new SignalAllocation(spent,0,changes,null);
        // Allocate more for irregular trajectories. Cap at the provider's limit.
        double fraction=.04+.05*rough/(.75*power);
        return new SignalAllocation(spent,Math.min(4_000_000L,(long)(units*fraction)),changes,null);
    }
}
