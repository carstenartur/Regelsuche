package de.regelsuche.math.algorithms.scientific;

import java.util.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Noise-aware structure selection from a learned dictionary of small compositions. */
public final class SpectralSearch {
    public record Proposal(ScientificFormula formula,String stage) {}
    private record Column(ScientificFormula f,double[] v,double mean,double norm,double cov) {}
    private record Fit(ScientificFormula f,double score,String stage) {}
    private final int[] rules;
    private record Join(Op left,Op op,Op right) {}
    private final List<Join> joins;
    private static final Op[] JOINS={Op.ADD,Op.SUBTRACT,Op.MULTIPLY,Op.DIVIDE};

    /** Learn common compositions of unary operators from example subtrees. */
    public SpectralSearch(List<ScientificFormula> examples) {
        Map<Integer,Integer> counts=new TreeMap<>();
        Map<Join,Integer> binary=new LinkedHashMap<>();
        for(var f:examples)mine(f.tree(),counts,binary);
        joins=binary.entrySet().stream().sorted(Map.Entry.<Join,Integer>comparingByValue().reversed())
                .limit(6).map(Map.Entry::getKey).toList();
        rules=counts.entrySet().stream().sorted(Map.Entry.<Integer,Integer>comparingByValue().reversed())
                .limit(10).mapToInt(Map.Entry::getKey).toArray();
    }
    private static void mine(de.regelsuche.ast.Expr tree,Map<Integer,Integer> counts,Map<Join,Integer> binary) {
        if (!(tree instanceof de.regelsuche.ast.FunctionExpr f) || isLiteral(f))return;
        if(f.arguments().size()==1 && f.argument() instanceof de.regelsuche.ast.FunctionExpr g &&
                !isLiteral(g) && g.arguments().size()==1)
            counts.merge(operation(f).ordinal()*32+operation(g).ordinal(),1,Integer::sum);
        if ((operation(f)==Op.DIVIDE || operation(f)==Op.MULTIPLY)
                && f.arguments().get(0) instanceof de.regelsuche.ast.FunctionExpr a
                && f.arguments().get(1) instanceof de.regelsuche.ast.FunctionExpr b
                && !isLiteral(a) && !isLiteral(b) && a.arguments().size()==1 && b.arguments().size()==1)
            binary.merge(new Join(operation(a),operation(f),operation(b)),1,Integer::sum);
        for(var child:f.arguments())mine(child,counts,binary);
    }
    public static SpectralSearch generated(long seed) {
        var random=new SplittableRandom(seed);
        Op[] ops={Op.SIN,Op.COS,Op.LOG,Op.SQRT,Op.EXP};
        var examples=new ArrayList<ScientificFormula>();
        for(int i=0;i<4096;i++) {
            var a=input(0).unary(ops[random.nextInt(5)]).unary(ops[random.nextInt(5)]);
            var b=input(1).unary(ops[random.nextInt(5)]);
            var f=a.binary(JOINS[random.nextInt(4)],b);
            if(Double.isFinite(f.applyAsDouble(new double[]{1.3,1.6})))examples.add(f);
        }
        return new SpectralSearch(examples);
    }

    public Proposal propose(double[][] x,double[] y,double[] prior,String incumbent,EquationSearchDeadline limit) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (x.length<18 || x.length>128 || x[0].length>5 || limit.stopRequested())return null;
        EquationCandidateContext.checkObservations(x,y);
        double mean=0,err=0,low=y[0],high=y[0];
        boolean integral=true;
        for(int i=0;i<x.length;i++) {
            if (!Double.isFinite(prior[i])) return null;
            mean+=y[i];low=Math.min(low,y[i]);high=Math.max(high,y[i]);
            double e=prior[i]-y[i];err+=e*e;
            integral &= x[i][0]==Math.rint(x[i][0]);
        }
        double range=high-low;
        if(integral || !(range>0) || !Double.isFinite(err+mean+range) || err<1e-16*range*range*y.length)return null;
        double noise=MeasurementNoise.estimate(x,y).sigma();
        if(!(noise>0 && noise<.25*range))return null;
        var result=new Run(x,y,mean/x.length,range,noise,err,limit).search();
        if(result==null)return null;
        return validateSpectrum(x,incumbent,result);
    }

    private static int poorlyResolved(de.regelsuche.ast.Expr node) {
        if(!(node instanceof de.regelsuche.ast.FunctionExpr f))return 0;
        if(isLiteral(f)) {
            double v=literalValue(f);
            return Math.abs(v)>1e6 || v!=Math.rint(v*100000)/100000 ? 1:0;
        }
        int count=0;
        for(var child:f.arguments())count+=poorlyResolved(child);
        return count;
    }

    private final class Run {
        final double[][] x;
        final double[] y,lo,hi;
        final double mean,range,sigma;
        final EquationSearchDeadline limit;
        final ArrayList<Column> columns=new ArrayList<>();
        Fit best;
        Run(double[][] x,double[] y,double mean,double range,double noise,double err,EquationSearchDeadline limit) {
            this.x=x;this.y=y;this.mean=mean;this.range=range;this.limit=limit;
            lo=x[0].clone();hi=lo.clone();
            for(var row:x)for(int j=0;j<lo.length;j++){lo[j]=Math.min(lo[j],row[j]);hi[j]=Math.max(hi[j],row[j]);}
            sigma=Math.min(noise,Math.sqrt(err/y.length)*1.5);
            best=new Fit(null,Math.min(.002*y.length*range*range,Math.min(err*1.6,9*noise*noise*y.length)),"none");
        }
        void add(ScientificFormula f) {
            double[] v=new double[x.length];
            double avg=0;
            for(int i=0;i<x.length;i++){v[i]=f.applyAsDouble(x[i]);avg+=v[i];}
            if(!Double.isFinite(avg))return;
            avg/=v.length;
            double norm=0,cov=0;
            for(int i=0;i<x.length;i++){double a=v[i]-avg;norm+=a*a;cov+=a*(y[i]-mean);}
            if(!(norm>0 && Double.isFinite(norm+cov)))return;
            columns.add(new Column(f,v,avg,norm,cov));
        }
        double snap(double a,double se) {
            double tolerance=Math.min(2.5*se,Math.max(1,Math.abs(a))*.08);
            for(int k=1;k<=8;k++) {
                double z=Math.rint(k*a)/k;
                if(Math.abs(z-a)<=tolerance)return z;
            }
            return a;
        }
        ScientificFormula scale(double a,ScientificFormula f) {
            if(a==1)return f;
            var r=StructureSearch.rational(a);
            return (r==null?literal(a):r).multiply(f);
        }
        void trial(Column a,Column b,double m,double n,String stage) {
            if(!Double.isFinite(m+n))return;
            double inflation=1;
            if(b!=null) {
                double dot=0;
                for(int i=0;i<y.length;i++)dot+=(a.v[i]-a.mean)*(b.v[i]-b.mean);
                inflation=1/Math.sqrt(1-dot*dot/(a.norm*b.norm));
            }
            double se=inflation*sigma/Math.sqrt(a.norm);
            m=snap(m,se);
            if(b!=null)n=snap(n,inflation*sigma/Math.sqrt(b.norm));
            if(m==0 || b!=null && n==0)return;
            double offset=mean-m*a.mean-(b==null?0:n*b.mean);
            if(Math.abs(offset)<3*sigma/Math.sqrt(y.length))offset=0;
            else offset=snap(offset,sigma/Math.sqrt(y.length));
            double loss=0;
            for(int i=0;i<y.length;i++) {
                double e=m*a.v[i]+offset+(b==null?0:n*b.v[i])-y[i];
                loss+=e*e;
                if(loss>=best.score)return;
            }
            if(!Double.isFinite(loss))return;
            var f=scale(m,a.f);
            if(b!=null)f=f.add(scale(n,b.f));
            if(offset!=0)f=f.add(literal(offset));
            // Profile Gaussian likelihood with a description-length penalty
            // for each operation and fitted parameter, on the SSE scale.
            int complexity=f.boundedOperationCount()+(b==null?1:2)+(offset==0?0:1);
            double score=loss*Math.exp(complexity*Math.log(y.length)/y.length);
            if(score>=best.score || !FormulaDomain.finiteOn(f,lo,hi))return;
            // Each training chord supplies a directional derivative and a
            // noise-derived uncertainty. Curvature cancels by using secants
            // for the proposed expression too.
            double width=Math.min(sigma,Math.sqrt(loss/y.length));
            int misses=0;
            for(int i=1;i<y.length;i++) {
                double dist=0;
                for(int j=0;j<lo.length;j++)dist=Math.hypot(dist,x[i][j]-x[i-1][j]);
                if(dist==0)continue;
                var slope=MeasurementNoise.slope(y[i-1],y[i],dist,width);
                double predicted=(f.applyAsDouble(x[i])-f.applyAsDouble(x[i-1]))/dist;
                if(Math.abs(predicted-slope.value())>3*slope.standardError()+1e-11*range/dist)misses++;
            }
            if(misses<=y.length/12)best=new Fit(f,score,stage);
        }
        Proposal search() {
            int d=lo.length;
            for(int j=0;j<d;j++) {
                var t=input(j);
                add(t);add(t.multiply(t));add(t.log());add(t.sqrt());add(t.sin());add(t.cos());
                add(t.exp());add(literal(1).divide(t));add(literal(1).divide(t.sqrt()));add(t.multiply(t).sin());add(t.multiply(t).cos());
                add(t.add(literal(1)).log());add(literal(-1).multiply(t).exp());
                for(int k=2;k<=5;k++){add(literal(k).multiply(t).sin());add(literal(k).multiply(t).cos());}
                for(int code:rules)add(t.unary(Op.values()[code%32]).unary(Op.values()[code/32]));
                for(int k=0;k<j;k++) {
                    var u=input(k);
                    add(t.add(u).sin());add(t.subtract(u).cos());add(u.multiply(t));
                    add(t.divide(u));add(u.divide(t));add(u.multiply(t.log()));add(t.multiply(u.log()));
                    add(u.divide(literal(1).add(t.multiply(t))));
                    add(t.divide(literal(1).add(u.multiply(u))));
                    for(var rule:joins) {
                        add(t.unary(rule.left).binary(rule.op,u.unary(rule.right)));
                        add(u.unary(rule.left).binary(rule.op,t.unary(rule.right)));
                    }
                }
            }
            columns.sort(Comparator.comparingDouble(a->-Math.abs(a.cov)/Math.sqrt(a.norm)));
            for(var a:columns) {
                trial(a,null,a.cov/a.norm,0,"single");
                // Estimate the multiplier from response differences alone.
                // The additive offset cancels. Ignore chords below noise.
                double uv=0,uu=0;
                for(int h=1;h<y.length;h+=2) {
                    double dy=y[h]-y[h-1],du=a.v[h]-a.v[h-1];
                    if(Math.abs(dy)<3*Math.sqrt(2)*sigma)continue;
                    uv+=du*dy;uu+=du*du;
                }
                if(uu>0)trial(a,null,uv/uu,0,"derivative");
            }
            int size=Math.min(12,columns.size());
            for(int i=0;i<size;i++) {
                if(limit.stopRequested())return null;
                var a=columns.get(i);
                for(int j=i+1;j<columns.size();j++) {
                    var b=columns.get(j);
                    double dot=0;
                    for(int k=0;k<y.length;k++)dot+=(a.v[k]-a.mean)*(b.v[k]-b.mean);
                    double det=a.norm*b.norm-dot*dot;
                    if(det>1e-6*a.norm*b.norm)
                        trial(a,b,(a.cov*b.norm-b.cov*dot)/det,(b.cov*a.norm-a.cov*dot)/det,"joint");
                }
            }
            if(best.f==null)return null;
            return new Proposal(best.f,best.stage);
        }
    }

    private Proposal validateSpectrum(double[][] x,String incumbent,Proposal result) {
        var f=result.formula();
        String text=f.expression();
        if (text.contains("exp(")) for (var row:x) for(double v:row) if(Math.abs(v)>12)return null;
        // A flexible fit can match noise while losing a stable, simpler law.
        // Count operation symbols rather than the number of printed digits.
        int ops=0;
        for(int i=0;i<incumbent.length();i++) {
            char c=incumbent.charAt(i);
            if ("+-*/".indexOf(c)>=0 || c=='(' && i>0 && Character.isLetter(incumbent.charAt(i-1)))ops++;
        }
        if (ops<=5 && f.boundedOperationCount()>=ops)return null;
        if (ops<=5 && incumbent.contains("x")) for(int j=0;j<x[0].length;j++)
            if(incumbent.contains("x"+j) && !text.contains("x"+j))return null;
        if(f.boundedOperationCount()>2 && poorlyResolved(f.tree())>0)return null;
        return result;
    }
}
