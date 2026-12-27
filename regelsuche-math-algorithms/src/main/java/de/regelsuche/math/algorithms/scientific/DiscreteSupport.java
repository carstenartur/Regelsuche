package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import java.util.*;

/** A bounded version space for integer observations.
 * Repeat measurements cannot increase the number of independent arguments.
 * The search never resolves a tie by looking at an external data set. */
final class DiscreteSupport {
    private DiscreteSupport() {}
    record Choice(ScientificFormula formula,boolean ambiguous) {}
    private record Atom(int exponent,boolean geometric,double value) {
        ScientificFormula bind(ScientificFormula x) {
            var n=literal(exponent);
            return geometric?n.pow(x):x.pow(n);
        }
    }
    private static boolean same(double a,double b) {
        return Double.isFinite(a) && Math.abs(a-b)<=Math.max(1e-12,8*Math.ulp(b));
    }
    private static final class Pool {
        private ScientificFormula best;
        private boolean ambiguous;
        void offer(ScientificFormula f,double[][] x,double[] y) {
            if(best!=null && f.operationCount()>best.operationCount())return;
            for(int i=0;i<y.length;i++)if(!same(f.applyAsDouble(x[i]),y[i]))return;
            if(best==null || f.operationCount()<best.operationCount()) {
                best=f;
                ambiguous=false;
            } else if(!f.tree().equals(best.tree()))ambiguous=true;
        }
    }
    static Choice find(double[][] x,double[] y,EquationSearchDeadline clock) {
        int n=x.length,d=x[0].length;
        if(n>128 || d>4)return new Choice(null,false);
        int anchor=0;
        for(int i=0;i<n;i++) {
            if(y[i]!=Math.rint(y[i]) || Math.abs(y[i])>1e30)return new Choice(null,false);
            if(Math.abs(y[i])>Math.abs(y[anchor]))anchor=i;
        }
        if(Math.abs(y[anchor])<16)return new Choice(null,false);
        var pool=new Pool();
        for(int j=0;j<d;j++) {
            var support=new HashMap<Double,Double>();
            boolean valid=true;
            for(int i=0;i<n;i++) {
                double u=x[i][j];
                if(u!=Math.rint(u)||u<0||u>128){valid=false;break;}
                var prev=support.put(u,y[i]);
                if(prev!=null && !same(prev,y[i])){valid=false;break;}
            }
            if(!valid || support.size()<2 || new HashSet<>(support.values()).size()<2)continue;
            double u=x[anchor][j],target=y[anchor];
            var v=input(j);
            var atoms=new ArrayList<Atom>();
            for(int p=2;p<=64;p++) {
                atoms.add(new Atom(p,false,Math.pow(u,p)));
                if(p<=24)atoms.add(new Atom(p,true,Math.pow(p,u)));
            }
            for(int i=0;i<atoms.size();i++) {
                if(clock.stopRequested())return new Choice(null,true);
                var a=atoms.get(i);
                double av=a.value();
                if(same(av,target))pool.offer(a.bind(v),x,y);
                if(support.size()<3)continue;
                double shift=target-av;
                if(shift!=0 && Math.abs(shift)<=128 && shift==Math.rint(shift))
                    pool.offer(a.bind(v).add(literal(shift)),x,y);
                if(same(av+u,target))pool.offer(a.bind(v).add(v),x,y);
                if(same(av-u,target))pool.offer(a.bind(v).subtract(v),x,y);
                if(same(u-av,target))pool.offer(v.subtract(a.bind(v)),x,y);
                for(int k=0;k<i;k++) {
                    var b=atoms.get(k);
                    double bv=b.value();
                    if(same(av+bv,target))pool.offer(a.bind(v).add(b.bind(v)),x,y);
                    if(same(av-bv,target))pool.offer(a.bind(v).subtract(b.bind(v)),x,y);
                    if(same(bv-av,target))pool.offer(b.bind(v).subtract(a.bind(v)),x,y);
                    if(a.geometric()!=b.geometric() && same(av*bv,target))
                        pool.offer(a.bind(v).multiply(b.bind(v)),x,y);
                }
            }
            if(support.size()>=3 && target>0)for(int p=2;p<=20;p++) {
                if(clock.stopRequested())return new Choice(null,true);
                double root=Math.rint(Math.pow(target,1.0/p));
                if(!same(Math.pow(root,p),target))continue;
                for(int a=1;a<=16;a++) {
                    double b=root-u*a;
                    if(b==0 || Math.abs(b)>16)continue;
                    var base=a==1?v:v.multiply(literal(a));
                    pool.offer(base.add(literal(b)).pow(literal(p)),x,y);
                }
            }
        }
        return new Choice(pool.ambiguous?null:pool.best,pool.ambiguous);
    }
}
