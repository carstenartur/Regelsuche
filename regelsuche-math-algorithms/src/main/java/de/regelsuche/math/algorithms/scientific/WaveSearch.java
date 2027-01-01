package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Bounded, nonuniform Fourier search. Frequencies are angular frequencies. */
public final class WaveSearch {
    public enum Noise { WHITE, CORRELATED, COLORED, MULTIPLICATIVE, UNRESOLVED }
    public record Profile(Noise noise,double graphEnergy,double lag,double amplitudeCorrelation) {}
    public record Proposal(ScientificFormula formula,String stage) {}
    private record Column(ScientificFormula f,double[] v,double mean,double norm,double cov,String type) {}
    private record Peak(int axis,double omega,double power,double[] s,double[] c) {}

    /** Directed nearest-neighbor edges, symmetrized by the Laplacian quadratic form.
     * Lag assumes acquisition order. Residual structure may also indicate model bias. */
    public static Profile profile(double[][] x,double[] y,double[] fitted) {
        EquationCandidateContext.checkObservations(x,y);
        int n=y.length,d=x[0].length;
        if(fitted.length!=n)throw new IllegalArgumentException("length");
        double[] r=new double[n],scale=new double[d];
        double mean=0,a=0,b=0;
        for(int i=0;i<n;i++) {
            if(!Double.isFinite(fitted[i]))throw new IllegalArgumentException("prediction");
            r[i]=y[i]-fitted[i];mean+=r[i];a+=Math.abs(fitted[i]);
        }
        mean/=n;a/=n;
        for(int i=0;i<n;i++){r[i]-=mean;b+=Math.abs(r[i]);}
        b/=n;
        for(int j=0;j<d;j++) {
            double lo=x[0][j],hi=lo;
            for(var row:x){lo=Math.min(lo,row[j]);hi=Math.max(hi,row[j]);}
            scale[j]=hi>lo?1/(hi-lo):0;
        }
        double ss=0,lag=0,energy=0,ab=0,aa=0,bb=0;
        for(int i=0;i<n;i++) {
            ss+=r[i]*r[i];if(i>0)lag+=r[i]*r[i-1];
            double u=Math.abs(fitted[i])-a,v=Math.abs(r[i])-b;
            ab+=u*v;aa+=u*u;bb+=v*v;
            int near=nearest(x,i,scale);
            double delta=r[i]-r[near];energy+=delta*delta;
        }
        if(!(ss>0 && Double.isFinite(ss)))return new Profile(Noise.UNRESOLVED,0,0,0);
        double g=energy/(2*ss),l=lag/ss,h=aa>0 && bb>0?ab/Math.sqrt(aa*bb):0;
        double threshold=Math.max(.28,2.4/Math.sqrt(n));
        Noise noise=h>Math.max(.45,threshold)?Noise.MULTIPLICATIVE:Math.abs(l)>threshold?
                Noise.CORRELATED:Math.abs(g-1)>1.5*threshold?Noise.COLORED:Noise.WHITE;
        return new Profile(noise,g,l,h);
    }

    /** Floating-mean Lomb-Scargle power via the centered sine/cosine Gram matrix. */
    public static double power(double[] y,double[] s,double[] c) {
        if(s.length!=y.length || c.length!=y.length || y.length<3)throw new IllegalArgumentException();
        double sy=0,ss=0,sc=0,yy=0,sv=0,cv=0,cs=0,ys=0,yc=0;
        for(int i=0;i<y.length;i++) {
            double t=y[i]-y[0],u=s[i],v=c[i];
            sy+=t;ss+=u;sc+=v;yy+=t*t;sv+=u*u;cv+=v*v;cs+=u*v;ys+=t*u;yc+=t*v;
        }
        double n=y.length;
        yy-=sy*sy/n;sv-=ss*ss/n;cv-=sc*sc/n;cs-=ss*sc/n;ys-=sy*ss/n;yc-=sy*sc/n;
        double det=sv*cv-cs*cs;
        if(!(sv>0 && cv>0 && det>1e-10*sv*cv && yy>0))return 0;
        return Math.max(0,Math.min(1,(ys*ys*cv+yc*yc*sv-2*ys*yc*cs)/(det*yy)));
    }

    public Proposal propose(double[][] x,double[] y,double[] prior,String incumbent,EquationSearchDeadline limit) {
        EquationCandidateContext.checkObservations(x,y);
        if(y.length!=prior.length)throw new IllegalArgumentException();
        int n=y.length,d=x[0].length;
        if(n<16 || n>100 || d>8 || limit.stopRequested())return null;
        double sum=0,loss=0,lo=y[0],hi=lo;
        boolean integral=true;
        double[] residual=new double[n];
        for(int i=0;i<n;i++) {
            integral&=Math.rint(x[i][0])==x[i][0];
            lo=Math.min(lo,y[i]);hi=Math.max(hi,y[i]);sum+=y[i];
            residual[i]=y[i]-prior[i];loss+=residual[i]*residual[i];
        }
        double range=hi-lo;
        if(integral || !(range>0 && loss>1e-15*n*range*range && Double.isFinite(sum+loss)))return null;
        // Leave nearly exact non-periodic fits to the previous stages.
        if(loss<1e-10*n*range*range && !incumbent.contains("sin") && !incumbent.contains("cos"))return null;
        int ops=0;
        for(int i=0;i<incumbent.length();i++) {
            char c=incumbent.charAt(i);
            if("+-*/".indexOf(c)>=0 || c=='(' && i>0 && Character.isLetter(incumbent.charAt(i-1)))ops++;
        }
        // Compare both models on the same description-length scale.
        double adjusted=loss*Math.exp(Math.min(ops,10)*Math.log(n)/n);
        var result=new Run(x,y,residual,sum/n,adjusted,profile(x,y,prior),limit).search();
        return validateWave(x,y,result,ops,loss);
    }

    private static final class Run {
        final double[][] x;
        final double[] y,res,scratch;
        final double mean,variance;
        final int n;
        final Profile profile;
        final EquationSearchDeadline limit;
        final List<Column> terms=new ArrayList<>();
        final Peak[][] grid=new Peak[2][9];
        final List<Peak> peaks=new ArrayList<>();
        double best;
        Proposal result;
        Run(double[][] x,double[] y,double[] res,double mean,double loss,Profile profile,EquationSearchDeadline limit) {
            this.x=x;this.y=y;this.res=res;scratch=new double[y.length];this.mean=mean;this.profile=profile;this.limit=limit;n=y.length;
            double v=0;
            for(double t:y)v+=(t-mean)*(t-mean);
            variance=v;
            double threshold=switch(profile.noise()) {
                case MULTIPLICATIVE -> .025;
                case CORRELATED,COLORED -> .014;
                default -> .018;
            };
            best=Math.min(v*threshold*1.8,loss*1.12);
        }
        static ScientificFormula scaled(double m,ScientificFormula f) {
            return m==1?f:literal(m).multiply(f);
        }
        void add(ScientificFormula f,double[] v,String type) {
            double avg=0;
            if(v==null) {
                v=new double[n];
                for(int i=0;i<n;i++)v[i]=f.applyAsDouble(x[i]);
            }
            for(double t:v)avg+=t;
            avg/=n;
            double norm=0,cov=0;
            for(int i=0;i<n;i++){double a=v[i]-avg;norm+=a*a;cov+=a*(y[i]-mean);}
            if(norm>0 && Double.isFinite(norm+cov))terms.add(new Column(f,v,avg,norm,cov,type));
        }
        void scan(int j) {
            double lo=x[0][j],hi=lo;
            for(var row:x){lo=Math.min(lo,row[j]);hi=Math.max(hi,row[j]);}
            double span=hi-lo;
            if(!(span>0 && span<1e5))return;
            double[] sin=new double[n],cos=new double[n];
            for(int i=0;i<n;i++){sin[i]=Math.sin(x[i][j]);cos[i]=Math.cos(x[i][j]);}
            double[] s=sin,c=cos;
            for(int k=1;k<=(x[0].length<=2?16:6);k++) {
                if(k>1) {
                    double[] a=new double[n],b=new double[n];
                    for(int i=0;i<n;i++) {
                        a[i]=s[i]*cos[i]+c[i]*sin[i];b[i]=c[i]*cos[i]-s[i]*sin[i];
                    }
                    s=a;c=b;
                }
                if(k<=8 && x[0].length==2)grid[j][k]=new Peak(j,k,0,s,c);
                check(j,k,s,c);
            }
            // Additional non-integer grid measured in cycles per observed span.
            for(int k=1;k<=(x[0].length<=2?4:1);k++) {
                double w=k*2*Math.PI/span;
                if(!Double.isFinite(w))continue;
                s=new double[n];c=new double[n];
                for(int i=0;i<n;i++){s[i]=Math.sin(w*x[i][j]);c[i]=Math.cos(w*x[i][j]);}
                check(j,w,s,c);
            }
        }
        void check(int j,double w,double[] s,double[] c) {
            double p=Math.max(power(y,s,c),power(res,s,c));
            if(p>Math.max(.105,4.0/n))peaks.add(new Peak(j,w,p,s,c));
        }
        void fit(Column a,Column b) {
            double m=a.cov/a.norm,k=0;
            if(b!=null) {
                double dot=0;
                for(int i=0;i<n;i++)dot+=(a.v[i]-a.mean)*(b.v[i]-b.mean);
                double det=a.norm*b.norm-dot*dot;
                if(!(det>.0001*a.norm*b.norm))return;
                m=(a.cov*b.norm-b.cov*dot)/det;k=(b.cov*a.norm-a.cov*dot)/det;
            }
            double off=mean-m*a.mean-(b==null?0:k*b.mean);
            for(int pass=0;pass<2;pass++) {
                double err=0;
                for(int i=0;i<n;i++){
                    double e=y[i]-m*a.v[i]-off-(b==null?0:k*b.v[i]);err+=e*e;
                }
                if(pass==0) {
                    if(!(err<best))return;
                    double sigma=Math.sqrt(err/(n-3));
                    m=snap(m,sigma/Math.sqrt(a.norm));
                    if(b!=null)k=snap(k,sigma/Math.sqrt(b.norm));
                    off=snap(mean-m*a.mean-(b==null?0:k*b.mean),sigma/Math.sqrt(n));
                } else {
                    if(m==0 || b!=null && k==0 || !simple(m) || !simple(k) || !simple(off))return;
                    var f=scaled(m,a.f);
                    if(b!=null)f=f.add(scaled(k,b.f));
                    if(off!=0)f=f.add(literal(off));
                    double score=err*Math.exp(f.boundedOperationCount()*Math.log(n)/n);
                    if(!(score<best))return;
                    double actual=0;
                    for(int i=0;i<n;i++){double e=y[i]-f.applyAsDouble(x[i]);actual+=e*e;}
                    if(!(actual<=err*1.00001+1e-23*variance))return;
                    best=score;result=new Proposal(f,b==null?a.type:"pair");
                }
            }
        }
        static boolean simple(double a){return Math.abs(a)<=32 && a==Math.rint(4*a)/4;}
        static double snap(double a,double se) {
            for(int k=1;k<=4;k*=2){
                double z=Math.rint(k*a)/k;
                if(Math.abs(z-a)<=Math.max(1e-10,Math.min(.105,3*se)))return z;
            }
            return a;
        }
        // Screen modulated and nonlinear phases with a simple scale.
        // Use the physical axis as an envelope instead of requiring a
        // marginal Fourier peak, which may cancel for signed amplitudes.
        void atom(ScientificFormula f,String type,double[] line,int h,int l,int mode) {
            double dot=0,ss=0;
            for(int i=0;i<n;i++) {
                double u=x[i][h],t=line[i];
                double v=scratch[i]=switch(mode) {
                    case 0 -> u*t;
                    case 1 -> u*(1-t);
                    case 2 -> u*(1+t);
                    case 3 -> t*Math.log(u);
                    case 4 -> t/u;
                    case 5 -> t*Math.sin(u);
                    case 6 -> u*x[i][l]*t;
                    default -> u/(x[i][l]*t);
                };
                dot+=v*y[i];ss+=v*v;
            }
            if(!(ss>0 && Double.isFinite(dot+ss)))return;
            double m=Math.rint(4*dot/ss)*.25;
            if(m==0 || !simple(m) || Math.abs(dot/ss-m)>.08)return;
            double err=0;
            for(int i=0;i<n;i++){
                double e=y[i]-m*scratch[i];err+=e*e;
                if(err>=best)return;
            }
            var term=scaled(m,f);
            double score=err*Math.exp(term.boundedOperationCount()*Math.log(n)/n);
            if(score<best){best=score;result=new Proposal(term,type);}
        }
        void envelopes(int j) {
            var t=input(j);
            for(var phase:x[0].length>2?List.of(t):List.of(t,t.sqrt(),t.log(),t.multiply(t))) {
                for(var line:List.of(phase.sin(),phase.cos())) {
                    if(phase!=t) {
                        if(x[0].length<=2)add(line,null,"warped");
                        continue;
                    }
                    double[] values=new double[n];
                    for(int i=0;i<n;i++)values[i]=line.applyAsDouble(x[i]);
                    if(x[0].length<=3)add(line,values,"warped");
                    for(int h=0;h<x[0].length;h++)if(h!=j) {
                        var u=input(h);
                        atom(u.multiply(line),"amplitude",values,h,0,0);
                        atom(u.multiply(literal(1).subtract(line)),"amplitude",values,h,0,1);
                        atom(u.multiply(literal(1).add(line)),"amplitude",values,h,0,2);
                        atom(line.multiply(u.log()),"amplitude",values,h,0,3);
                        atom(line.divide(u),"amplitude",values,h,0,4);
                        atom(line.multiply(u.sin()),"amplitude",values,h,0,5);
                        for(int l=0;l<h;l++)if(l!=j) {
                            var v=input(l);
                            atom(u.multiply(v).multiply(line),"amplitude",values,h,l,6);
                            if(x[0].length<=4) {
                                atom(u.divide(v.multiply(line)),"amplitude",values,h,l,7);
                                atom(v.divide(u.multiply(line)),"amplitude",values,l,h,7);
                            }
                        }
                    }
                }
            }
        }
        void planes() {
            if(x[0].length!=2 || grid[0][1]==null || grid[1][1]==null)return;
            double[] s=new double[n],c=new double[n];
            for(int k=1;k<=8;k++)for(int l=1;l<=8;l++){
                var a=grid[0][k];var b=grid[1][l];
                for(int sign:new int[]{1,-1}) {
                    for(int h=0;h<n;h++) {
                        s[h]=a.s[h]*b.c[h]+sign*a.c[h]*b.s[h];
                        c[h]=a.c[h]*b.c[h]-sign*a.s[h]*b.s[h];
                    }
                    if(power(y,s,c)>.64) {
                        var phase=scaled(k,input(0)).add(scaled(sign*l,input(1)));
                        add(phase.sin(),s.clone(),"plane");add(phase.cos(),c.clone(),"plane");
                    }
                }
            }
        }
        Proposal search() {
            if(x[0].length>4 || x[0].length>=3 && best<variance*1e-4) {
                for(int j=0;j<x[0].length;j++) {
                    if(limit.stopRequested())return null;
                    envelopes(j);
                }
                return result;
            }
            for(int j=0;j<x[0].length;j++){if(limit.stopRequested())return null;scan(j);}
            peaks.sort(Comparator.comparingDouble(Peak::power).reversed());
            planes();
            int count=Math.min(6,peaks.size());
            for(int i=0;i<count;i++) {
                Peak p=peaks.get(i);
                var phase=scaled(p.omega,input(p.axis));
                add(phase.sin(),p.s,"line");add(phase.cos(),p.c,"line");
                if(i<2 && x[0].length==1 && p.omega==Math.rint(p.omega)) {
                    for(int k=1;k<=4;k++) {
                        var mod=phase.add(scaled(k,input(p.axis)).sin());
                        add(mod.sin(),null,"fm");add(mod.cos(),null,"fm");
                    }
                }
            }
            // Nonuniform multidimensional Fourier projections and sidebands.
            for(int i=0;i<count;i++)for(int j=0;j<i;j++){
                Peak a=peaks.get(i),b=peaks.get(j);
                var u=scaled(a.omega,input(a.axis));var v=scaled(b.omega,input(b.axis));
                if(a.axis==b.axis && x[0].length==1) {
                    var carrier=scaled((a.omega+b.omega)/2,input(a.axis));
                    var mod=scaled(Math.abs(a.omega-b.omega)/2,input(a.axis));
                    add(carrier.sin().multiply(mod.cos()),null,"sideband");
                    add(carrier.cos().multiply(mod.sin()),null,"sideband");
                } else if(a.axis!=b.axis) {
                    for(int sign:new int[]{1,-1}) {
                        var phase=sign==1?u.add(v):u.subtract(v);
                        double[] s=new double[n],c=new double[n];
                        for(int h=0;h<n;h++) {
                            s[h]=a.s[h]*b.c[h]+sign*a.c[h]*b.s[h];
                            c[h]=a.c[h]*b.c[h]-sign*a.s[h]*b.s[h];
                        }
                        if(Math.max(power(y,s,c),power(res,s,c))>.25) {
                            add(phase.sin(),s,"plane");add(phase.cos(),c,"plane");
                        }
                    }
                }
            }
            int pairs=terms.size();
            for(int j=0;j<x[0].length;j++)envelopes(j);
            int periodic=terms.size();
            for(int j=0;j<x[0].length;j++){
                var t=input(j);add(t,null,"trend");add(t.multiply(t),null,"trend");add(t.log(),null,"trend");
            }
            for(int i=0;i<periodic;i++) {
                if(limit.stopRequested())return null;
                var a=terms.get(i);fit(a,null);
                int start=i<pairs?i+1:periodic;
                if(i<pairs && i>=2*count+16)continue;
                for(int j=start;j<terms.size();j++)fit(a,terms.get(j));
            }
            return result;
        }
    }

    private static int nearest(double[][] x,int i,double[] scale) {
        int n=x.length,d=scale.length;
        int near=i;
        double best=Double.POSITIVE_INFINITY;
        for(int k=0;k<n;k++)if(i!=k) {
            double dist=0;
            for(int j=0;j<d;j++){double z=(x[i][j]-x[k][j])*scale[j];dist+=z*z;}
            if(dist<best){best=dist;near=k;}
        }
        return near;
    }

    private Proposal validateWave(double[][] x,double[] y,Proposal result,int ops,double loss) {
        int n=y.length,d=x[0].length;
        if(result!=null && ops<=5 && result.formula.boundedOperationCount()>=ops) {
            double err=0;
            for(int i=0;i<n;i++) {
                double e=y[i]-result.formula.applyAsDouble(x[i]);
                err+=e*e;
            }
            if(!(err<.4*loss))return null;
        }
        if(result!=null) {
            double[] lower=x[0].clone(),upper=x[0].clone();
            for(var row:x)for(int j=0;j<d;j++) {
                lower[j]=Math.min(lower[j],row[j]);
                upper[j]=Math.max(upper[j],row[j]);
            }
            if(!FormulaDomain.finiteOn(result.formula,lower,upper))return null;
        }
        return result;
    }
}
