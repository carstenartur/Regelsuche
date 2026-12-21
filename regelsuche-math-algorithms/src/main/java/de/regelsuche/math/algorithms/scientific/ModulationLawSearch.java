package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.numeric.RadixTwoFourier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Single real carrier on a uniform grid. Time is in seconds from sample zero. */
public final class ModulationLawSearch {
    private static final double TAU=2*Math.PI;
    private ModulationLawSearch() {}

    public enum Method { BISECTION, OVERLAP, ANALYTIC, BISECTION_PHASE, OVERLAP_SHORT, PHASE_TREE, TWO_TONE_TREE, DENSE_PHASE, COMBINED, FIXED_COMBINED }
    public enum Family { CONSTANT, LINEAR, QUADRATIC, PERIODIC, EXPONENTIAL, TWO_TONE }
    public record Point(double time,double hz,int samples) {}
    /** With x=t/duration, periodic terms are b cos(rate*x)+c sin(rate*x).
     * Exponential uses b exp(rate*x). The other laws use a+b*x+c*x*x. */
    public record Law(Family family,double duration,double a,double b,double c,double rate,
                      double b2,double c2,double rate2) {
        private Law(Family family,double duration,double a,double b,double c,double rate) {
            this(family,duration,a,b,c,rate,0,0,0);
        }
        public double frequency(double t) {
            double x=t/duration;
            return a+switch (family) {
                case PERIODIC -> b*Math.cos(rate*x)+c*Math.sin(rate*x);
                case TWO_TONE -> b*Math.cos(rate*x)+c*Math.sin(rate*x)+b2*Math.cos(rate2*x)+c2*Math.sin(rate2*x);
                case EXPONENTIAL -> b*Math.exp(rate*x);
                default -> x*(b+c*x);
            };
        }
        /** Recover the driving signal given the calibrated carrier and deviation per unit. */
        public double modulation(double t,double carrier,double sensitivity) {
            if (!Double.isFinite(carrier) || !Double.isFinite(sensitivity) || sensitivity==0)
                throw new IllegalArgumentException("carrier or sensitivity");
            return (frequency(t)-carrier)/sensitivity;
        }
        public double cycles(double t) {
            double x=t/duration;
            return a*t+duration*switch (family) {
                case PERIODIC -> (b*Math.sin(rate*x)+c*(1-Math.cos(rate*x)))/rate;
                case TWO_TONE -> (b*Math.sin(rate*x)+c*(1-Math.cos(rate*x)))/rate
                        +(b2*Math.sin(rate2*x)+c2*(1-Math.cos(rate2*x)))/rate2;
                case EXPONENTIAL -> b*Math.expm1(rate*x)/rate;
                default -> x*x*(b/2+c*x/3);
            };
        }
        public ScientificFormula formula() {
            var x=ScientificFormula.input(0).divide(ScientificFormula.literal(duration));
            var arg=ScientificFormula.literal(rate).multiply(x);
            var first=ScientificFormula.literal(a);
            var second=ScientificFormula.literal(b);
            var third=ScientificFormula.literal(c);
            return switch (family) {
                case CONSTANT -> first;
                case LINEAR -> first.add(second.multiply(x));
                case QUADRATIC -> first.add(second.add(third.multiply(x)).multiply(x));
                case PERIODIC -> first.add(second.multiply(arg.cos())).add(third.multiply(arg.sin()));
                case TWO_TONE -> {
                    var secondArg=ScientificFormula.literal(rate2).multiply(x);
                    yield first.add(second.multiply(arg.cos())).add(third.multiply(arg.sin()))
                            .add(ScientificFormula.literal(b2).multiply(secondArg.cos()))
                            .add(ScientificFormula.literal(c2).multiply(secondArg.sin()));
                }
                case EXPONENTIAL -> first.add(second.multiply(arg.exp()));
            };
        }
    }
    public record Result(Law law,List<Point> trace,int transforms,double traceRmse,
                         double waveformNmse) {
        public Result { trace=List.copyOf(trace); }
    }

    private static final class Analysis {
        final double[] y;
        final double fs;
        final double duration;
        final double[] analytic;
        int transforms;
        final List<Point> trace=new ArrayList<>();
        Analysis(double[] samples,double fs,Method method) {
            this.fs=fs;
            duration=samples.length/fs;
            y=samples.clone();
            double mean=Arrays.stream(y).average().orElseThrow();
            double peak=0;
            for (int i=0;i<y.length;i++) peak=Math.max(peak,Math.abs(y[i]-=mean));
            if (!Double.isFinite(peak) || peak==0) throw new IllegalArgumentException("no finite signal");
            for (int i=0;i<y.length;i++) y[i]/=peak;
            analytic=method==Method.ANALYTIC || method==Method.BISECTION_PHASE
                    || method==Method.PHASE_TREE || method==Method.TWO_TONE_TREE || method==Method.DENSE_PHASE ? quadrature() : null;
        }
        // H(x): rotate positive bins by -i and negative bins by +i, then invert via conjugation.
        double[] quadrature() {
            int n=y.length;
            double[] real=y.clone(),imag=new double[n];
            RadixTwoFourier.forward(real,imag);
            for (int i=0;i<n;i++) {
                int sign=i==0 || i==n/2 ? 0 : i<n/2 ? 1 : -1;
                double r=real[i];
                real[i]=sign*imag[i];
                imag[i]=sign*r;
            }
            RadixTwoFourier.forward(real,imag);
            transforms+=2;
            for (int i=0;i<n;i++) real[i]/=n;
            return real;
        }
        Point phase(int from,int size,double prior) {
            double sum=0,weight=0;
            for (int i=from+1;i<from+size;i++) {
                double cross=analytic[i]*y[i-1]-y[i]*analytic[i-1];
                double dot=y[i]*y[i-1]+analytic[i]*analytic[i-1];
                double f=Math.atan2(cross,dot)*fs/TAU;
                double w=Math.hypot(cross,dot)*(.5-.5*Math.cos(TAU*(i-from)/size));
                if (prior>0) w/=1+Math.pow((f-prior)*size/(3*fs),2);
                sum+=w*f;
                weight+=w;
            }
            return new Point((from+(size-1)*.5)/fs,weight>0?sum/weight:prior,size);
        }
        Point peak(int from,int size) {
            int n=y.length;
            double[] re=new double[n],im=new double[n];
            for (int j=0;j<size;j++) re[j]=y[from+j]*(.5-.5*Math.cos(TAU*j/(size-1)));
            RadixTwoFourier.forward(re,im);
            transforms++;
            int bin=1;
            for (int i=0;i<=n/2;i++) {
                re[i]=Math.hypot(re[i],im[i]);
                if (i>0 && i<n/2 && re[i]>re[bin]) bin=i;
            }
            double a=Math.log(re[bin-1]+1e-30),b=Math.log(re[bin]+1e-30),c=Math.log(re[bin+1]+1e-30);
            double bend=a-2*b+c;
            double delta=bend<0 ? Math.max(-.5,Math.min(.5,.5*(a-c)/bend)) : 0;
            return new Point((from+(size-1)*.5)/fs,(bin+delta)*fs/n,size);
        }
        void bisect(int start,int length,Point root,int level) {
            int half=length/2;
            if (level>=4 || half<32 || root.hz*half/fs<3) {
                trace.add(analytic==null ? root : phase(start,length,root.hz));
                return;
            }
            var left=peak(start,half);
            var right=peak(start+half,half);
            // After three levels keep a longer window where neither slope nor curvature is resolved.
            if (level>=3 && Math.max(Math.abs(left.hz-right.hz),
                    Math.abs(left.hz+right.hz-2*root.hz))<.10*fs/half) {
                trace.add(analytic==null ? root : phase(start,length,root.hz));
                return;
            }
            bisect(start,half,left,level+1);
            bisect(start+half,half,right,level+1);
        }
        // Resolve quick modulation even when an FFT of a child contains too few carrier cycles.
        // Look at both slope and curvature. A terminal interval always contains at least eight samples.
        void phaseTree(int start,int length,Point root,int level) {
            int half=length/2;
            if (half<8 || level>=6) {
                trace.add(root);
                return;
            }
            var left=phase(start,half,0);
            var right=phase(start+half,half,0);
            double bend=Math.abs(left.hz+right.hz-2*root.hz);
            double change=Math.abs(left.hz-right.hz);
            if (level>=4 && Math.max(change,bend)<.04*fs/length) {
                trace.add(root);
                return;
            }
            phaseTree(start,half,left,level+1);
            phaseTree(start+half,half,right,level+1);
        }
        void measure(Method method) {
            int n=y.length;
            if (method==Method.DENSE_PHASE) {
                int width=Math.max(8,n/64);
                for (int i=0;i<n;i+=width) trace.add(phase(i,width,0));
            } else if (method==Method.PHASE_TREE || method==Method.TWO_TONE_TREE)
                phaseTree(0,n,phase(0,n,0),0);
            else if (method==Method.BISECTION || method==Method.BISECTION_PHASE)
                bisect(0,n,peak(0,n),0);
            else {
                int width=method==Method.OVERLAP ? n/8 : n/16;
                for (int j=0;j<31;j++) {
                    int start=(int)Math.round((n-width)*j/30.);
                    trace.add(analytic==null ? peak(start,width) : phase(start,width,0));
                }
            }
        }
        double replay(Law law) {
            var m=new double[3][y.length];
            for (int i=0;i<y.length;i++) {
                double t=i/fs,f=law.frequency(t);
                if (!(f>0 && f<fs/2)) return Double.POSITIVE_INFINITY;
                double theta=TAU*law.cycles(t);
                m[0][i]=1;
                m[1][i]=Math.cos(theta);
                m[2][i]=Math.sin(theta);
            }
            var p=CenteredLeastSquares.solveUncenteredFullRank(m,y.clone());
            if (p==null) return Double.POSITIVE_INFINITY;
            double energy=0,loss=0;
            for (int i=0;i<y.length;i++) {
                double theta=TAU*law.cycles(i/fs);
                double e=y[i]-p[0]-p[1]*Math.cos(theta)-p[2]*Math.sin(theta);
                energy+=y[i]*y[i];
                loss+=e*e;
            }
            return loss/energy;
        }
        Fit fit(Family family,double rate) {
            int width=switch (family) {
                case CONSTANT -> 1;
                case LINEAR,EXPONENTIAL -> 2;
                default -> 3;
            };
            var design=new double[width][trace.size()];
            double[] z=new double[trace.size()];
            for (int i=0;i<z.length;i++) {
                var point=trace.get(i);
                double x=point.time/duration;
                z[i]=point.hz;
                design[0][i]=1;
                if (width>=2) design[1][i]=switch (family) {
                    case PERIODIC -> Math.cos(rate*x);
                    case EXPONENTIAL -> Math.exp(rate*x);
                    default -> x;
                };
                if (width==3) design[2][i]=family==Family.PERIODIC ? Math.sin(rate*x) : x*x;
            }
            var p=CenteredLeastSquares.solveUncenteredFullRank(design,z);
            if (p==null) return null;
            var law=new Law(family,duration,p[0],width>1?p[1]:0,width>2?p[2]:0,rate);
            double loss=0;
            for (var point:trace) {
                double e=point.hz-law.frequency(point.time);
                loss+=e*e;
            }
            int parameters=width+(rate!=0 ? 1 : 0);
            double mse=loss/trace.size();
            double score=trace.size()*Math.log(Math.max(1e-12,mse))+parameters*Math.log(trace.size());
            return Double.isFinite(score) ? new Fit(law,Math.sqrt(mse),score) : null;
        }
        Fit pair(double r,double s) {
            if (Math.abs(r-s)<Math.PI || Math.min(r,s)<Math.PI) return null;
            var m=new double[5][trace.size()];
            double[] z=new double[trace.size()];
            for (int i=0;i<z.length;i++) {
                var point=trace.get(i);
                double x=point.time/duration;
                z[i]=point.hz;
                m[0][i]=1;
                m[1][i]=Math.cos(r*x);
                m[2][i]=Math.sin(r*x);
                m[3][i]=Math.cos(s*x);
                m[4][i]=Math.sin(s*x);
            }
            var p=CenteredLeastSquares.solveUncenteredFullRank(m,z);
            if (p==null) return null;
            var law=new Law(Family.TWO_TONE,duration,p[0],p[1],p[2],r,p[3],p[4],s);
            double loss=0;
            for (var point:trace) {
                double e=point.hz-law.frequency(point.time);
                loss+=e*e;
            }
            double mse=loss/trace.size();
            return new Fit(law,Math.sqrt(mse),trace.size()*Math.log(Math.max(1e-12,mse))+7*Math.log(trace.size()));
        }
        Fit twoTones(Fit first) {
            if (first.law.family!=Family.PERIODIC || first.rmse<.1) return first;
            Fit best=null;
            for (int j=4;j<=Math.min(96,trace.size()*4-1);j++)
                best=better(best,pair(first.law.rate,j*TAU/8));
            if (best==null) return first;
            double step=TAU/8;
            for (int i=0;i<24;i++) {
                var old=best;
                double r=old.law.rate,s=old.law.rate2;
                best=better(best,pair(r-step,s));
                best=better(best,pair(r+step,s));
                best=better(best,pair(r,s-step));
                best=better(best,pair(r,s+step));
                if (best==old) step*=.5;
            }
            return best.rmse<.6*first.rmse && best.score<first.score && replay(best.law)<replay(first.law)
                    ? best : first;
        }
        Fit sweep(Family family,int start,int end,double step) {
            Fit best=null;
            for (int j=start;j<=end;j++) if (j!=0)
                best=better(best,fit(family,j*step));
            for (int j=0;best!=null && j<24;j++) {
                double center=best.law.rate;
                step*=.5;
                for (double rate:new double[]{center-step,center+step}) {
                    if (Math.abs(rate)<.01 || (family==Family.PERIODIC && rate<=0)) continue;
                    best=better(best,fit(family,rate));
                }
            }
            return best;
        }
    }
    private record Fit(Law law,double rmse,double score) {}
    private static Fit better(Fit a,Fit b) {
        return b!=null && (a==null || b.score<a.score) ? b : a;
    }
    /** Uniformly sampled single-channel input, 256 to 1024 samples in powers of two. */
    public static Result estimate(double[] samples,double sampleRate,Method method) {
        if (samples.length<256 || samples.length>1024 || Integer.bitCount(samples.length)!=1
                || !Double.isFinite(sampleRate) || sampleRate<=0 || method==null)
            throw new IllegalArgumentException("sampling grid");
        if (method==Method.COMBINED || method==Method.FIXED_COMBINED) {
            Result best=null;
            int transforms=0;
            var paths=method==Method.COMBINED ? List.of(Method.BISECTION,Method.OVERLAP_SHORT,Method.TWO_TONE_TREE)
                    : List.of(Method.OVERLAP,Method.OVERLAP_SHORT,Method.DENSE_PHASE);
            for (var candidate:paths) {
                Result result;
                try {
                    result=estimate(samples,sampleRate,candidate);
                } catch (IllegalArgumentException unavailable) {
                    // Report a conservative upper bound for unsuccessful analyses.
                    transforms+=(candidate==Method.TWO_TONE_TREE || candidate==Method.DENSE_PHASE) ? 2 : 31;
                    continue;
                }
                transforms+=result.transforms;
                if (best==null || result.waveformNmse<best.waveformNmse) best=result;
            }
            if (best==null) throw new IllegalArgumentException("no usable carrier");
            return new Result(best.law,best.trace,transforms,best.traceRmse,best.waveformNmse);
        }
        var a=new Analysis(samples,sampleRate,method);
        a.measure(method);
        if (a.trace.size()<5) throw new IllegalArgumentException("too few resolved cycles");
        var best=a.fit(Family.CONSTANT,0);
        best=better(best,a.fit(Family.LINEAR,0));
        best=better(best,a.fit(Family.QUADRATIC,0));
        best=better(best,a.sweep(Family.EXPONENTIAL,-32,32,.125));
        best=better(best,a.sweep(Family.PERIODIC,4,Math.min(96,a.trace.size()*4-1),TAU/8));
        if (best==null) throw new IllegalArgumentException("no usable modulation law");
        if (method==Method.TWO_TONE_TREE || method==Method.DENSE_PHASE) best=a.twoTones(best);
        double nmse=a.replay(best.law);
        if (!Double.isFinite(nmse)) throw new IllegalArgumentException("invalid frequency range");
        return new Result(best.law,a.trace,a.transforms,best.rmse,nmse);
    }
}
