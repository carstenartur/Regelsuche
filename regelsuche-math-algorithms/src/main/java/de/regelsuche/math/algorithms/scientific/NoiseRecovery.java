package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional second pass over one selected model's predictions on the observations.
 * No external observations or noise labels are needed. A proposal is selected
 * on two thirds of the rows and must also explain the reserved third. */
public final class NoiseRecovery {
    private static final int MAX_TRIALS=40_000;
    private double threshold=.003;
    private final double[][] x;
    private final double[] y;
    private final double scale;
    private final EquationSearchDeadline deadline;
    private final List<Feature> terms=new ArrayList<>();
    private int[] boundaries;
    private record Feature(ScientificFormula f,double[] values) {}
    private int trials;
    private ScientificFormula best;
    private double score;
    private final int fit;

    private NoiseRecovery(double[][] x,double[] y,double scale,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.scale=scale;
        this.deadline=deadline;
        fit=y.length-(y.length+2)/3;
    }

    /** Return a replacement only when both the fit and the reserved rows pass.
     * The incumbent may have used every row, so this is not an independent test. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] incumbent,
                                                      EquationSearchDeadline deadline) {
        return propose(x,y,incumbent,deadline,false);
    }

    /** Retain previous proposals, then try a robust affine fit on dispersed residuals. */
    public static Optional<ScientificFormula> proposeWithCoefficients(double[][] x,double[] y,double[] incumbent,
                                                                     EquationSearchDeadline deadline) {
        return propose(x,y,incumbent,deadline,true);
    }

    /** Try parameterized compositions and new structures only after both noise passes. */
    public static Optional<ScientificFormula> proposeWithStructure(double[][] x,double[] y,double[] incumbent,
                                                                  EquationSearchDeadline deadline) {
        var existing=proposeWithCoefficients(x,y,incumbent,deadline);
        if (existing.isPresent() || y.length<10 || y.length>1024 || deadline.stopRequested()) return existing;
        return Optional.ofNullable(new ComposedSearch(x,y,incumbent,deadline).search());
    }

    private static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] incumbent,
                                                        EquationSearchDeadline deadline,boolean affine) {
        if (x.length!=y.length || y.length!=incumbent.length) throw new IllegalArgumentException("row count");
        if (y.length<10 || y.length>1024 || deadline.stopRequested()) return Optional.empty();
        int d=x[0].length;
        if (d<1 || d>MAX_INPUTS) return Optional.empty();
        double scale=0;
        boolean integral=true;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(incumbent[i])) return Optional.empty();
            integral &= y[i]==Math.rint(y[i]);
            if (i%3!=0) scale=Math.hypot(scale,y[i]);
        }
        if (integral || !Double.isFinite(scale) || scale==0) return Optional.empty();
        var run=new NoiseRecovery(x,y,scale/Math.sqrt(y.length-(y.length+2)/3),deadline);
        var result=run.search(incumbent);
        if (result!=null || deadline.stopRequested()) return Optional.ofNullable(result);
        return retryDispersed(x,y,incumbent,run,affine,deadline);
    }

    // Capped squared residuals bound the influence of isolated measurement errors.
    private double loss(double prediction,int i) {
        if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
        double e=(prediction-y[i])/scale;
        return Math.min(e*e,threshold==.003 ? .02*.02 : 16*threshold*threshold);
    }

    private void add(ScientificFormula f) {
        double[] values=new double[y.length];
        for (int i=0;i<y.length;i++) {
            if (i%3==0) continue;
            values[i]=f.applyAsDouble(x[i]);
            if (!Double.isFinite(values[i])) return;
        }
        var feature=new Feature(f,values);
        terms.add(feature);
        single(feature);
    }

    // A lower bound from the first fitting row avoids entering the full
    // evaluation loop for pairs that already exceed the incumbent loss.
    private void pair(Feature a,Op op,Feature b,double first) {
        trials++;
        double sum=loss(first,1);
        if (sum>=score) return;
        for (int i=2;i<y.length;i++) {
            if (i%3==0) continue;
            sum+=loss(op.evaluate(a.values[i],b.values[i]),i);
            if (sum>=score) return;
        }
        score=sum;
        best=a.f.binary(op,b.f);
    }

    private void single(Feature left) {
        double sum=0;
        trials++;
        for (int i=0;i<y.length;i++) {
            if (i%3==0) continue;
            double v=left.values[i];
            sum+=loss(v,i);
            if (sum>=score) return;
        }
        score=sum;
        best=left.f;
    }

    private void coordinates(int j) {
        var t=input(j);
        var one=literal(1);
        var square=t.multiply(t);
        add(t);
        add(square);
        add(square.multiply(t));
        add(square.multiply(square));
        add(t.sqrt());
        add(t.log());
        add(t.sin());
        add(t.cos());
        add(t.exp());
        add(literal(-1).multiply(t).exp());
        add(one.divide(t));
        add(one.divide(t.sqrt()));
        add(one.divide(square));
        add(t.abs());
        add(t.multiply(t.sqrt()));
        add(t.multiply(t.log()));
        add(t.log().sin());
        add(t.log().cos());
        add(t.sin().divide(t));
        add(one.divide(t).sin());
        add(one.divide(t).cos());
        add(one.add(t));
        add(one.subtract(t));
        add(t.subtract(one));
        add(t.add(t));
    }

    // Profile the leading quadratic coefficient on a small rational grid.
    // Conditional least squares estimates the linear term before rounding.
    private void quadratic(int j) {
        double xx=0,xxx=0,xy=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            double u=x[i][j];
            xx+=u*u;
            xxx+=u*u*u;
            xy+=u*y[i];
        }
        if (!(xx>0)) return;
        for (int k=-64;k<=64;k++) {
            if (k==0) continue;
            double b=Math.rint((2*xy-k*xxx)/xx);
            if (!Double.isFinite(b) || Math.abs(b)>128) continue;
            double sum=0;
            trials++;
            for (int i=0;i<y.length;i++) if (i%3!=0) {
                double u=x[i][j];
                sum+=loss(u*(k*u+b)/2,i);
                if (sum>=score) break;
            }
            if (sum<score) {
                var t=input(j);
                best=t.multiply(literal(k).multiply(t).add(literal(b))).divide(literal(2));
                score=sum;
            }
        }
    }

    private ScientificFormula search(double[] incumbent) {
        double prior=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) prior+=loss(incumbent[i],i);
        if (prior<fit*1e-20) return null;
        score=Math.min(fit*threshold*threshold,4*prior);
        trials=0;
        best=null;
        if (!scoreCoordinates()) return null;
        double cap=threshold==.003 ? .02*.02 : 16*threshold*threshold;
        // A saturated residual contributes exactly cap. Once the first
        // few rows already exceed the bound, skip the full evaluation.
        double limit=Math.sqrt(cap)*scale*1.00000001;
        if (limit<Double.MIN_NORMAL) limit=Double.POSITIVE_INFINITY;
        for (int j=0;j<terms.size() && trials<MAX_TRIALS;j++) {
            var a=terms.get(j);
            if (deadline.stopRequested()) return null;
            int count=score<=cap ? 1 : score<=cap+cap ? 2 : score<=cap+cap+cap ? 3 : 0;
            double radius=count==1 ? Math.sqrt(score)*scale*1.00000001 : limit;
            if (radius<Double.MIN_NORMAL) radius=Double.POSITIVE_INFINITY;
            scorePairs(j,a,count,radius,limit);
        }
        return validateWinner(incumbent,prior);
    }

    private ScientificFormula validateWinner(double[] incumbent,double prior) {
        if (best==null || deadline.stopRequested()) return null;
        double test=0,control=0,change=0;
        for (int i=0;i<y.length;i++) {
            double v=best.applyAsDouble(x[i]);
            if (!Double.isFinite(v)) return null;
            change=Math.max(change,Math.abs((v-incumbent[i])/scale));
            if (i%3==0) {
                test+=loss(v,i);
                control+=loss(incumbent[i],i);
            }
        }
        if (threshold!=.003) {
            if (score>2.25*prior || test>2.25*control) return null;
            // Systematic offsets or a few dominant errors do not look like noise.
            double signed=0,squared=0;
            for (int i=0;i<y.length;i++) {
                double e=(best.applyAsDouble(x[i])-y[i])/scale;
                if (Math.abs(e)>4*threshold) return null;
                signed+=e;
                squared+=e*e;
            }
            if (signed*signed>4*squared || squared>y.length*threshold*threshold) return null;
        }
        if (change<1e-10 || test>4*control || test>4*threshold*threshold*(y.length-fit)) return null;
        return best;
    }

    private void scorePairs(int j,Feature a,int count,double radius,double limit) {
        double u=a.values[1];
        for (int k=0;k<terms.size() && trials<MAX_TRIALS;k++) {
            var b=terms.get(k);
            double v=b.values[1];
            // Preserve trial positions even for symmetric operations.
            if (k>=j && (plausible(a,b,Op.ADD,count,radius,limit)))
                pair(a,Op.ADD,b,u+v);
            else trials++;
            if (plausible(a,b,Op.SUBTRACT,count,radius,limit))
                pair(a,Op.SUBTRACT,b,u-v);
            else trials++;
            if (k>=j && (plausible(a,b,Op.MULTIPLY,count,radius,limit)))
                pair(a,Op.MULTIPLY,b,u*v);
            else trials++;
            if (plausible(a,b,Op.DIVIDE,count,radius,limit))
                pair(a,Op.DIVIDE,b,u/v);
            else trials++;
        }
    }

    private boolean plausible(Feature a,Feature b,Op op,int count,double radius,double limit) {
        return count==0 || Math.abs(op.evaluate(a.values[1],b.values[1])-y[1])<=radius
                || count>=2 && Math.abs(op.evaluate(a.values[2],b.values[2])-y[2])<=limit
                || count==3 && Math.abs(op.evaluate(a.values[4],b.values[4])-y[4])<=limit;
    }

    private static Optional<ScientificFormula> retryDispersed(double[][] x,double[] y,
        double[] incumbent,NoiseRecovery run,boolean affine,EquationSearchDeadline deadline) {
        // Only widen the tolerance for dispersed residuals, never for a few bad points.
        double[] errors=new double[run.fit];
        double mean=0;
        int n=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            errors[n++]=Math.abs((y[i]-incumbent[i])/run.scale);
            mean+=y[i]/run.scale;
        }
        java.util.Arrays.sort(errors);
        double median=errors[n/2];
        if (median<.001 || median>.25 || errors[3*n/4]>4*median) return Optional.empty();
        mean/=n;
        double variance=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            double diff=y[i]/run.scale-mean;
            variance+=diff*diff;
        }
        if (variance/n>=25*median*median) {
            // The fitting rows and feature values are identical. Replay
            // singles and quadratics in their original order with the new loss.
            run.threshold=Math.min(.14,2.5*median);
            var proposal=run.search(incumbent);
            if (proposal!=null) return Optional.of(proposal);
        }
        if (!affine || median<.002 || variance/n<4*median*median || deadline.stopRequested())
            return Optional.empty();
        return Optional.ofNullable(new AffineNoiseFit(x,y,incumbent,run.scale,median,deadline).search());
    }

    private boolean scoreCoordinates() {
        if (boundaries==null) {
            boundaries=new int[x[0].length];
            add(literal(1));
            for (int j=0;j<boundaries.length;j++) {
                if (deadline.stopRequested()) return false;
                coordinates(j);
                boundaries[j]=terms.size();
                quadratic(j);
            }
        } else {
            int next=0;
            for (int j=0;j<boundaries.length;j++) {
                if (deadline.stopRequested()) return false;
                while (next<boundaries[j]) single(terms.get(next++));
                quadratic(j);
            }
        }
        return true;
    }
}
