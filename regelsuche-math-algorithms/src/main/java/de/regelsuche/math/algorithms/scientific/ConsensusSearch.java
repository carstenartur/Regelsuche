package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.StructureSearch.*;

/** Selection around the island stage. Hints and predictions must be aligned. */
public final class ConsensusSearch {
    public record Assessment(int distinct,boolean contradictory) {}
    public record Choice(ScientificFormula formula,String stage,boolean skipIslands) {}
    private record Rule(Op op,int exponent) {}
    private final List<Rule> rules;
    private final boolean geometric;

    /** Learn a frequency-ordered restricted grammar of transforms of affine terms. */
    public ConsensusSearch(List<ScientificFormula> solved) {
        var counts=new LinkedHashMap<Rule,Integer>();
        for (var f:solved) collect(f.tree(),counts);
        geometric=solved.stream().anyMatch(f -> hasGeometricSum(f.tree()));
        rules=counts.entrySet().stream().sorted(Comparator.comparingInt(e -> -e.getValue()))
                .map(e -> e.getKey()).limit(32).toList();
    }

    private static boolean hasGeometricSum(Expr tree) {
        if (!(tree instanceof FunctionExpr f) || isLiteral(f) || operation(f)!=Op.ADD) return false;
        for (var child:f.arguments()) {
            if (child instanceof FunctionExpr g && !isLiteral(g) && operation(g)==Op.POWER
                    && g.argument() instanceof FunctionExpr v && isLiteral(v)) return true;
        }
        return false;
    }

    private static void collect(Expr tree,LinkedHashMap<Rule,Integer> counts) {
        if (!(tree instanceof FunctionExpr f) || isLiteral(f)) return;
        var op=operation(f);
        if (f.argument() instanceof FunctionExpr arg && !isLiteral(arg)
                && (operation(arg)==Op.ADD || operation(arg)==Op.SUBTRACT)) {
            if (op==Op.POWER && f.arguments().get(1) instanceof FunctionExpr v && isLiteral(v)) {
                double n=literalValue(v);
                if (n==Math.rint(n) && n>=2 && n<=32) counts.merge(new Rule(op,(int)n),1,Integer::sum);
            } else if (op==Op.LOG || op==Op.EXP || op==Op.SQRT) counts.merge(new Rule(op,0),1,Integer::sum);
        }
        for (var child:f.arguments()) collect(child,counts);
    }

    /** Necessary sampling conditions only. Passing is no uniqueness proof. */
    public static Assessment assess(double[][] x,double[] y) {
        if (x.length!=y.length) throw new IllegalArgumentException("row count");
        var seen=new java.util.TreeMap<double[],Double>(java.util.Arrays::compare);
        boolean contradiction=false;
        for (int i=0;i<y.length;i++) {
            var old=seen.putIfAbsent(x[i],y[i]);
            if (old!=null && old.doubleValue()!=y[i]) contradiction=true;
        }
        return new Assessment(seen.size(),contradiction);
    }

    private static boolean fits(double[] y,double[] values,double tolerance) {
        if (y.length!=values.length) throw new IllegalArgumentException("row count");
        for (int i=0;i<y.length;i++) if (!Double.isFinite(values[i]) ||
                Math.abs(values[i]-y[i])>tolerance*Math.abs(y[i])+1e-280) return false;
        return true;
    }

    // Count poorly resolved literals, ignoring small exact integers.
    // More than two of them can fit accidental cancellations.
    private static int free(Expr tree) {
        if (!(tree instanceof FunctionExpr f)) return 0;
        if (isLiteral(f)) {
            double v=literalValue(f);
            return v==Math.rint(v*1000000)/1000000 ? 0 : 1;
        }
        int count=0;
        for (var child:f.arguments()) count+=free(child);
        return count;
    }

    private static boolean supported(ScientificFormula f,double[][] x) {
        int complexity=f.operationCount();
        if (free(f.tree())>2) return false;
        String text=f.expression();
        for (int j=0;j<x[0].length;j++) {
            if (!text.contains("x"+j)) continue;
            var distinct=new java.util.HashSet<Double>();
            for (var row:x) distinct.add(row[j]);
            if (distinct.size()<3+complexity/4) return false;
        }
        return true;
    }

    private static boolean replay(ScientificFormula f,double[][] x,double[] y) {
        if (f==null || f.operationCount()>32) return false;
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-12*Math.abs(y[i])+1e-280) return false;
        }
        double[] lo=x[0].clone(),hi=lo.clone();
        for (var row:x) for (int j=0;j<lo.length;j++) {
            lo[j]=Math.min(lo[j],row[j]);
            hi[j]=Math.max(hi[j],row[j]);
        }
        return FormulaDomain.finiteOn(f,lo,hi);
    }

    /** Call after PopulationSearch has declined. Keep the existing island proposal if present. */
    public Choice select(double[][] x,double[] y,List<String> expressions,List<double[]> predictions,
                         EquationSearchDeadline deadline) {
        EquationCandidateContext.checkObservations(x,y);
        if (expressions.isEmpty() || expressions.size()!=predictions.size()) throw new IllegalArgumentException("ranking");
        var a=assess(x,y);
        if (a.distinct<3) return new Choice(null,"sparse",true);
        if (a.contradictory || deadline.stopRequested()) return new Choice(null,"defer",false);
        var incumbent=predictions.getFirst();
        if (!fits(y,incumbent,1e-12)) {
            var f=geometric ? recurrence(x,y,deadline) : null;
            if (f!=null) return new Choice(f,"recurrence",false);
            f=invert(x,y,deadline);
            if (f!=null) return new Choice(f,"grammar",false);
        }
        if (a.distinct>=8 && fits(y,incumbent,1e-4) &&
                (!fits(y,incumbent,1e-12) || expressions.getFirst().contains("bs("))) {
            var contenders=contenders(x,y,expressions,predictions,incumbent,deadline);
            if (!contenders.isEmpty()) {
                return consensus(x,contenders);
            }
        }
        return new Choice(null,"none",false);
    }

    // A second difference removes the affine background. Consecutive
    // second differences of the remaining geometric law have constant ratio.
    private ScientificFormula recurrence(double[][] x,double[] y,EquationSearchDeadline limit) {
        for (int j=0;j<x[0].length;j++) {
            if (limit.stopRequested()) break;
            double low=x[0][j];
            for (var row:x) low=Math.min(low,row[j]);
            if (low!=Math.rint(low) || Math.abs(low)>1000) continue;
            double[] v=new double[5];
            int seen=0;
            for (int i=0;i<y.length;i++) {
                double d=x[i][j]-low;
                if (d>=5 || d!=Math.rint(d)) continue;
                seen|=1<<(int)d;
                v[(int)d]=y[i];
            }
            if (seen!=31) continue;
            var model=geometricModel(x,y,j,low,v);
            if (model!=null) return model;
        }
        return null;
    }

    private static double inverse(Rule rule,double v) {
        return switch (rule.op) {
            case POWER -> v<0 && rule.exponent%2==0 ? Double.NaN
                    : Math.copySign(Math.pow(Math.abs(v),1.0/rule.exponent),v);
            case LOG -> Math.exp(v);
            case EXP -> Math.log(v);
            case SQRT -> v*v;
            default -> throw new IllegalArgumentException();
        };
    }

    private ScientificFormula invert(double[][] x,double[] y,EquationSearchDeadline limit) {
        for (int j=0;j<x[0].length;j++) {
            int b=1;
            while (b<x.length && x[b][j]==x[0][j]) b++;
            if (b==x.length) continue;
            int c=b+1;
            while (c<x.length && (x[c][j]==x[0][j] || x[c][j]==x[b][j])) c++;
            if (c==x.length) continue;
            for (var rule:rules) {
                if (limit.stopRequested()) return null;
                var f=invertRule(x,y,j,b,c,rule);
                if (f!=null) return f;
            }
        }
        return null;
    }

    private List<ScientificFormula> contenders(double[][] x,double[] y,List<String> expressions,
        List<double[]> predictions,double[] incumbent,EquationSearchDeadline deadline) {
        var contenders=new ArrayList<ScientificFormula>();
        for (int i=1;i<Math.min(9,expressions.size());i++) {
            if (deadline.stopRequested()) break;
            String text=expressions.get(i);
            if (text.length()>300 || !fits(y,predictions.get(i),1e-4)
                    || !fits(incumbent,predictions.get(i),2e-4)) continue;
            var f=jointHint(x,y,text,deadline);
            if (f==null) f=signedHint(x,y,text,deadline);
            if (replay(f,x,y) && supported(f,x) && !f.expression().contains("abs(")) contenders.add(f);
        }
        return contenders;
    }

    private static Choice consensus(double[][] x,List<ScientificFormula> contenders) {
        contenders.sort(Comparator.comparingInt(ScientificFormula::operationCount));
        var simplest=contenders.getFirst();
        // Interpolate between observed rows to detect competing continuations.
        for (int i=1;i<Math.min(x.length,9);i++) {
            double[] probe=x[0].clone();
            for (int j=0;j<probe.length;j++) probe[j]=.5*probe[j]+.5*x[i][j];
            double v=simplest.applyAsDouble(probe);
            for (var f:contenders) {
                double u=f.applyAsDouble(probe);
                if (!Double.isFinite(u) || Math.abs(u-v)>1e-8*(1+Math.abs(v)))
                    return new Choice(null,"ambiguous",false);
            }
        }
        return new Choice(simplest,"consensus",false);
    }

    private ScientificFormula geometricModel(double[][] x,double[] y,int j,double low,double[] v) {
        double a=v[2]-2*v[1]+v[0],b=v[3]-2*v[2]+v[1],c=v[4]-2*v[3]+v[2];
        double base=b/a;
        if (!(base>0 && base<1e6 && Math.abs(base-1)>1e-6 && Math.abs(c-base*b)<1e-8*Math.abs(c))) return null;
        var q=rational(base);
        if (q==null) return null;
        base=q.applyAsDouble(x[0]);
        double first=a/((base-1)*(base-1));
        double m=v[1]-v[0]-first*(base-1),n=v[0]-first-low*m;
        var factor=rational(first/Math.pow(base,low));
        if (factor==null) return null;
        var z=input(j);
        var f=factor.multiply(q.pow(z));
        if (Math.abs(m)>1e-9) {
            var slope=rational(m);
            if (slope==null) return null;
            f=f.add(slope.multiply(z));
        }
        if (Math.abs(n)>1e-9) {
            var offset=rational(n);
            if (offset==null) return null;
            f=f.add(offset);
        }
        if (replay(f,x,y)) return f;
        return null;
    }

    private ScientificFormula invertRule(double[][] x,double[] y,int j,int b,int c,Rule rule) {
        double u=inverse(rule,y[0]),v=inverse(rule,y[b]),w=inverse(rule,y[c]);
        double m=(v-u)/(x[b][j]-x[0][j]),n=u-m*x[0][j];
        if (!Double.isFinite(m+n+w) || m==0 || Math.abs(m*x[c][j]+n-w)>1e-9*(1+Math.abs(w))) return null;
        var slope=rational(m);
        var offset=Math.abs(n)<1e-9 ? literal(0) : rational(n);
        if (slope==null || offset==null) return null;
        var z=slope.multiply(input(j)).add(offset);
        var f=rule.op==Op.POWER ? z.pow(literal(rule.exponent)) : z.unary(rule.op);
        return replay(f,x,y) ? f : null;
    }
}
