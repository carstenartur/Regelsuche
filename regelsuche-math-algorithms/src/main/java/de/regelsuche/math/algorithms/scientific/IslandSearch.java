package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.SplittableRandom;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.StructureSearch.*;

/** Optional search after the deterministic portfolio. All observations are fitting rows. */
public final class IslandSearch {
    private static final EquationCandidateBudget FIT=new EquationCandidateBudget(1,63,12,10,12,150000,32,1,4721);
    private record Parent(ScientificFormula f,double loss) {}
    private final double[][] x;
    private final double[] y,prior,low,high;
    private final double scale, targetMean;
    // Each search owns its workspace. No proposal retains the prediction vector.
    private final double[] predictions;
    private final EquationSearchDeadline limit;
    private final SplittableRandom random=new SplittableRandom(4721);
    private final ArrayList<ArrayList<Parent>> groups=new ArrayList<>();
    private final int width;
    private double best;
    private Proposal winner;
    private boolean exact;

    private IslandSearch(double[][] x,double[] y,double[] prior,EquationSearchDeadline limit) {
        this.x=x;
        this.y=y;
        predictions=new double[y.length];
        double sum=0;
        for (double value:y) sum+=value;
        targetMean=sum/y.length;
        this.prior=prior;
        this.limit=limit;
        low=x[0].clone();
        high=low.clone();
        double[] abs=new double[y.length];
        for (int i=0;i<y.length;i++) {
            abs[i]=Math.abs(y[i]);
            for (int j=0;j<low.length;j++) {
                low[j]=Math.min(low[j],x[i][j]);
                high[j]=Math.max(high[j],x[i][j]);
            }
        }
        Arrays.sort(abs);
        scale=Math.max(1e-100,abs[abs.length*3/4]);
        width=Math.min(36,16+4*low.length);
        for (int i=0;i<3;i++) groups.add(new ArrayList<>());
        for (int i=0;i<y.length;i++) best+=error(prior[i],i);
        best*=.65;
    }

    /** Relative work request for a caller distributing a fixed batch budget. */
    public static int weight(double[] y,double[] prior) {
        if (y.length!=prior.length) throw new IllegalArgumentException("row count");
        double worst=0;
        for (int i=0;i<y.length;i++) {
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return 0;
            worst=Math.max(worst,Math.abs(y[i]-prior[i])/(Math.abs(y[i])+1e-100));
        }
        if (worst<1e-11) return 0;
        return worst>100 ? 5 : worst<.01 ? 2 : 4;
    }

    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] prior,String text,
                                                     EquationSearchDeadline deadline) {
        var old=PopulationSearch.propose(x,y,prior,text,deadline);
        if (old.isPresent()) return old;
        var p=find(x,y,prior,text,deadline);
        return p==null ? Optional.empty() : Optional.of(p.formula());
    }

    static Proposal find(double[][] x,double[] y,double[] prior,String text,EquationSearchDeadline deadline) {
        var raw=searchWindow(x,y,prior,text,deadline);
        return raw==null ? null : finish(x,y,raw.formula().expression(),raw,deadline);
    }

    // Batch users may reserve a separate finalization window.
    static Proposal searchWindow(double[][] x,double[] y,double[] prior,String text,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (x.length<10 || x.length>512 || deadline.stopRequested() || weight(y,prior)==0) return null;
        EquationCandidateContext.checkObservations(x,y);
        var s=new IslandSearch(x,y,prior,deadline);
        s.search(text);
        return s.winner;
    }

    // Reject underdetermined extrapolation. On sparse axes retain only
    // short arithmetic laws that replay exactly after rounding constants.
    static Proposal finish(double[][] x,double[] y,String expression,Proposal original,EquationSearchDeadline limit) {
        if (limit.stopRequested() && limit.termination()!=EquationSearchDiagnostics.Termination.TIME_LIMIT) return null;
        boolean sparse=false;
        for (int j=0;j<x[0].length;j++) {
            if (!expression.contains("x"+j)) continue;
            var distinct=new java.util.HashSet<Double>();
            for (double[] row:x) {
                distinct.add(row[j]);
                if (distinct.size()>=8) break;
            }
            if (distinct.size()<8) sparse=true;
        }
        if (expression.length()<=400 && expression.indexOf('.')>=0) {
            var simple=jointHint(x,y,expression,limit);
            if (simple!=null && (!sparse || simple.boundedOperationCount()<=4 && !expression.contains("/")
                    && !expression.contains("exp") && !expression.contains("log") && !expression.contains("sin")
                    && !expression.contains("cos") && !expression.contains("sqrt"))) {
                boolean same=true;
                for (int i=0;i<y.length;i++) same &= simple.applyAsDouble(x[i])==y[i];
                if (same) return new Proposal(simple,"rounded");
            }
        }
        return sparse ? null : original;
    }

    private double error(double v,int i) {
        double e=(v-y[i])/scale;
        return Math.min(1,e*e);
    }

    private ScientificFormula fit(ScientificFormula t,double[][] rows,double[] targets) {
        if (limit.stopRequested()) return null;
        var ledger=new FormulaSearchWork(EquationCandidateWorkBudget.from(FIT),limit);
        if (!ledger.candidate()) return null;
        var result=ScientificFormulaFit.fit("island",t,rows,targets,FIT,ledger);
        return result.model().flatMap(EquationModel::formula).orElse(null);
    }

    // Refit parameters on two folds and score the third. The structure was
    // screened on all rows, so this measures parameter stability only.
    private boolean stable(ScientificFormula f) {
        if (y.length<18 || f.boundedOperationCount()>14) return false;
        for (int k=0;k<3;k++) {
            int n=y.length-(y.length+2-k)/3;
            var rows=new double[n][];
            var targets=new double[n];
            int pos=0;
            for (int i=0;i<y.length;i++) if (i%3!=k) {
                rows[pos]=x[i];
                targets[pos++]=y[i];
            }
            var fitted=fit(f,rows,targets);
            if (fitted==null) return false;
            double loss=0,base=0;
            for (int i=k;i<y.length;i+=3) {
                double v=fitted.applyAsDouble(x[i]);
                if (!Double.isFinite(v)) return false;
                loss+=error(v,i);
                base+=error(prior[i],i);
            }
            if (!(loss*(1+.04*f.boundedOperationCount())<.7*base)) return false;
        }
        return true;
    }

    private void consider(ScientificFormula f,String stage) {
        if (f==null || exact || limit.stopRequested() || f.boundedOperationCount()>35) return;
        double loss=0;
        boolean matches=true;
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v)) return;
            matches &= Math.abs(v-y[i])<=1e-11*Math.abs(y[i])+1e-280;
            loss+=error(v,i);
        }
        loss*=1+.04*f.boundedOperationCount();
        if (!matches && !(loss<best && loss<.005*y.length)) return;
        if (!FormulaDomain.finiteOn(f,low,high)) return;
        if (!matches) {
            // Reject explosive extrapolation on one-axis probes.
            for (int j=0;j<low.length;j++) for (int sign:new int[]{-1,1}) {
                double[] probe=x[0].clone();
                probe[j]=(sign<0 ? low[j] : high[j])+sign*(high[j]-low[j])*.25;
                double v=f.applyAsDouble(probe);
                if (!Double.isFinite(v) || Math.abs(v)/scale>1e5) return;
            }
            if (!stable(f)) return;
        }
        exact=matches;
        best=loss;
        winner=new Proposal(f,matches ? stage : "validated");
    }

    private void enter(ArrayList<Parent> group,ScientificFormula t) {
        if (exact || limit.stopRequested() || t.boundedOperationCount()>22 || t.depth()>10) return;
        double u=0;
        double[] v=predictions;
        for (int i=0;i<x.length;i++) {
            v[i]=t.applyAsDouble(x[i]);
            if (!Double.isFinite(v[i])) return;
            u+=v[i];
        }
        u/=x.length;
        double b=targetMean;
        double cov=0,var=0;
        for (int i=0;i<x.length;i++) {
            cov+=(v[i]-u)*(y[i]-b);
            var+=(v[i]-u)*(v[i]-u);
        }
        double slope=cov/var,offset=b-u*slope;
        if (!Double.isFinite(slope+offset) || slope==0) return;
        double penalty=1+.01*t.boundedOperationCount();
        double cutoff=group.size()==width ? group.getLast().loss : Double.POSITIVE_INFINITY;
        double loss=0;
        for (int i=0;i<x.length;i++) {
            loss+=error(slope*v[i]+offset,i);
            // Remaining errors are nonnegative and equal scores never displace a parent.
            if (loss>=cutoff) return;
        }
        double rank=loss*penalty;
        if (!(rank<cutoff)) return;
        int pos=0;
        while (pos<group.size() && group.get(pos).loss<rank) pos++;
        if (pos<group.size() && group.get(pos).loss==rank) return;
        group.add(pos,new Parent(t,rank));
        if (group.size()>width) group.removeLast();
        if (loss<1e-13*x.length || rank<best) {
            consider(t,"island");
            var a=rational(slope);
            if (a!=null) {
                var scaled=slope==1 ? t : a.multiply(t);
                consider(scaled,"affine");
                var c=rational(offset);
                if (c!=null) consider(scaled.add(c),"affine");
            }
        }
    }

    private ScientificFormula mutate(ScientificFormula a,ScientificFormula b,int group) {
        int op=random.nextInt(14);
        return switch (op) {
            case 0 -> a.add(b);
            case 1 -> a.subtract(b);
            case 2 -> a.multiply(b);
            case 3 -> a.divide(b);
            case 4 -> a.multiply(a);
            case 5 -> literal(1).divide(a);
            case 6 -> a.add(literal(random.nextInt(1,6)));
            case 7 -> a.sqrt();
            case 8 -> a.log();
            case 9 -> a.exp();
            case 10 -> a.sin();
            case 11 -> a.cos();
            default -> group==0 ? a.add(b) : group==1 ? a.multiply(b) : a.divide(b);
        };
    }

    private void search(String text) {
        if (text.length()<=320) {
            var hint=signedHint(x,y,text,limit);
            if (hint!=null) {
                consider(fit(hint,x,y),"nonlinear");
                enter(groups.getFirst(),hint);
            }
        }
        for (int j=0;j<low.length;j++) {
            var t=input(j);
            for (var group:groups) {
                enter(group,t);
                enter(group,t.multiply(t));
                enter(group,t.log());
                enter(group,t.sqrt());
                enter(group,t.sin());
                enter(group,t.cos());
                enter(group,t.exp());
                enter(group,literal(1).divide(t));
            }
        }
        for (int round=0;round<2048 && !exact && !limit.stopRequested();round++) {
            for (int g=0;g<groups.size();g++) {
                var group=groups.get(g);
                if (group.isEmpty()) continue;
                if (round%4==0) {
                    var next=groups.get((g+1)%groups.size());
                    enter(next,group.getFirst().f);
                    var t=group.get(random.nextInt(Math.min(group.size(),5))).f;
                    consider(fit(t,x,y),"nonlinear");
                    if (round%8==0) consider(fit(t.multiply(literal(1)).add(literal(.1)).sin(),x,y),"nonlinear");
                }
                for (int k=0;k<width*2;k++) {
                    if (exact || limit.stopRequested()) return;
                    var a=group.get(random.nextInt(group.size())).f;
                    var b=random.nextInt(3)==0 ? input(random.nextInt(low.length))
                            : group.get(random.nextInt(group.size())).f;
                    enter(group,mutate(a,b,g));
                }
            }
        }
    }
}
