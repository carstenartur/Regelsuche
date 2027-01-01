package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import java.util.*;

/** Nearest-centroid ordering learned exclusively from independently solved
 * synthetic tasks. No target identifier or test observation is a feature. */
public final class LearnedSearchPolicy {
    public enum Path { EXPONENTIAL, OSCILLATOR, ADDITIVE, PRODUCT, SHIFTED_POWER, TREE }
    private final EnumMap<Path,double[]> centers=new EnumMap<>(Path.class);
    private final EnumMap<Path,Integer> counts=new EnumMap<>(Path.class);

    private static double[] features(double[][] x,double[] y) {
        double mean=0,variance=0,lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
        int n=0,positive=0,ints=0;
        for(int i=0;i<y.length;i++) {
            double v=y[i];double delta=v-mean;
            mean+=delta/++n;variance+=delta*(v-mean);
            if(v>0)positive++;
            if(Math.rint(x[i][0])==x[i][0])ints++;
            lo=Math.min(lo,v);hi=Math.max(hi,v);
        }
        double sd=Math.sqrt(variance/n);
        double[] f={Math.min(3,x[0].length),positive/(double)n,ints/(double)n,
            (mean-lo)/(hi-lo+1e-12),sd/(hi-lo+1e-12),0,0};
        for(int j=0;j<Math.min(2,x[0].length);j++){
            double sum=0,sq=0,cross=0;
            for(int i=0;i<n;i++) {
                double u=x[i][j];sum+=u;sq+=u*u;cross+=u*(y[i]-mean);
            }
            f[5+j]=Math.abs(cross)/Math.sqrt(Math.max(1e-20,(sq-sum*sum/n)*variance));
        }
        for(int i=0;i<f.length;i++)if(!Double.isFinite(f[i]))f[i]=0;
        return f;
    }
    public LearnedSearchPolicy(long seed) {
        var random=new SplittableRandom(seed);
        for(int trial=0;trial<32;trial++)for(var path:Path.values()){
            double a=random.nextInt(2,7),b=random.nextInt(1,6);
            int d=(path==Path.ADDITIVE||path==Path.PRODUCT)?2:1;
            var x=new double[48][d];var y=new double[48];
            for(int i=0;i<x.length;i++){
                double t=switch(path) {
                    case SHIFTED_POWER, EXPONENTIAL -> i%7;
                    case OSCILLATOR -> i*.1;
                    default -> random.nextDouble(.2,2);
                };
                x[i][0]=t;
                double z=random.nextDouble(.2,2);
                if(d==2)x[i][1]=z;
                y[i]=switch(path){
                    case EXPONENTIAL -> b*Math.pow(a,t)+t;
                    case OSCILLATOR -> a*Math.sin(b*t)+Math.cos(b*t);
                    case ADDITIVE -> a*t*t+b*Math.sin(z);
                    case PRODUCT -> a*t*t*Math.sin(z)+b;
                    case SHIFTED_POWER -> Math.pow(t+b,a);
                    case TREE -> Math.tanh(a*t+b);
                };
            }
            var model=solve(path,x,y,null,EquationSearchDeadline.unlimited());
            if(model==null || !TransformSearch.matches(model,x,y))continue;
            var feature=features(x,y);
            var mean=centers.computeIfAbsent(path,k->new double[feature.length]);
            int count=counts.merge(path,1,Integer::sum);
            for(int i=0;i<mean.length;i++)mean[i]+=(feature[i]-mean[i])/count;
        }
    }
    public Map<Path,Integer> support(){return Map.copyOf(counts);}
    public List<Path> order(double[][] x,double[] y) {
        var f=features(x,y);
        var order=new ArrayList<>(List.of(Path.values()));
        order.sort(Comparator.comparingDouble(p->{
            var mean=centers.get(p);
            if(mean==null)return 100;
            double sum=0;
            for(int i=0;i<f.length;i++)sum+=Math.pow(f[i]-mean[i],2);
            return sum;
        }));
        return order;
    }
    // Solutions of (x+h)y' = n(y-c) with integer shift in the independent
    // variable and a fitted vertical shift. Require four distinct arguments.
    private static ScientificFormula shifted(double[][] x,double[] y,int axis,EquationSearchDeadline deadline) {
        var support=new HashSet<Double>();
        for(var row:x) {
            double u=row[axis];
            if(u!=Math.rint(u)||Math.abs(u)>128)return null;
            support.add(u);
        }
        if(support.size()<4)return null;
        for(int power=2;power<=16 && !deadline.stopRequested();power++)for(int h=-12;h<=12;h++){
            if(h==0)continue;
            double c=y[0]-Math.pow(x[0][axis]+h,power);
            if(Math.abs(c)>1000 || c!=Math.rint(c))continue;
            boolean ok=true;
            for(int i=1;i<y.length;i++)
                if(Math.pow(x[i][axis]+h,power)+c!=y[i]){ok=false;break;}
            if(ok)return SeparableFit.shift(input(axis).add(literal(h)).pow(literal(power)),c);
        }
        return null;
    }
    private static List<ScientificFormula> terms(int axis) {
        var u=input(axis);
        return List.of(u,u.multiply(u),u.sin(),u.cos(),u.log(),u.sqrt(),u.exp(),u.tanh(),
            u.pow(literal(3)),literal(1).divide(u),u.add(literal(1)).sqrt(),u.add(literal(1)).log());
    }
    static ScientificFormula solve(Path path,double[][] x,double[] y,ScientificFormula incumbent,
                                    EquationSearchDeadline clock){
        int d=x[0].length;
        if(path==Path.TREE) {
            var seed=incumbent==null?input(0).multiply(literal(3.1)).add(literal(2.2)).tanh():incumbent;
            var fit=JointTreeFit.fit(seed,x,y,clock);
            if(clock.stopRequested() || fit.portableTree().isEmpty())return null;
            var exact=ExactStructureSearch.rewrite(fit.tree(),d,ExactStructureSearch.ALL);
            return TransformSearch.matches(exact,x,y)?exact:null;
        }
        if(path==Path.ADDITIVE || path==Path.PRODUCT) {
            return solveSeparable(path,x,y,d,clock);
        } else for(int j=0;j<d&&!clock.stopRequested();j++) {
            var model=switch(path) {
                case EXPONENTIAL -> RegionalLaws.exponential(x,y,j);
                case OSCILLATOR -> RegionalLaws.oscillator(x,y,j);
                case SHIFTED_POWER -> shifted(x,y,j,clock);
                default -> throw new IllegalStateException();
            };
            if(model!=null && TransformSearch.matches(model,x,y))return model;
        }
        return null;
    }
    public record Solution(ScientificFormula formula,Path path) {}
    public Optional<Solution> search(double[][] x,double[] y,ScientificFormula prior,
            EquationSearchDeadline clock,String omit) {
        if(x.length<8 || x[0].length>4 || clock.stopRequested())return Optional.empty();
        if(prior!=null && TransformSearch.matches(prior,x,y) && prior.boundedOperationCount()<=5)return Optional.empty();
        var paths=omit.equals("policy")?new ArrayList<>(List.of(Path.values())):order(x,y);
        if(!omit.equals("regions") && x[0].length==2 && y.length>=24) {
            var e=RegionalLaws.estimate(x,y,0,1,clock);
            if(e.regions()>=2 && Math.abs(e.additive()-e.product())>.2) {
                var preferred=e.additive()<e.product()?Path.ADDITIVE:Path.PRODUCT;
                paths.remove(preferred);paths.addFirst(preferred);
            }
        }
        boolean fits=prior!=null && TransformSearch.matches(prior,x,y);
        for(var p:paths) {
            if(clock.stopRequested())break;
            if(omit.equals(p.name()) || (fits && p!=Path.SHIFTED_POWER && p!=Path.EXPONENTIAL))continue;
            var f=solve(p,x,y,prior,clock);
            if(f!=null && (!fits || f.boundedOperationCount()+3<prior.boundedOperationCount()) && !clock.stopRequested())
                return Optional.of(new Solution(f,p));
        }
        return Optional.empty();
    }

    private static ScientificFormula solveSeparable(Path path,double[][] x,double[] y,int d,
        EquationSearchDeadline clock) {
        for(int j=0;j<d;j++)for(int k=0;k<j;k++) {
            var a=terms(k);var b=terms(j);
            for(var left:a)for(var right:b){
                if(clock.stopRequested())return null;
                var fit=SeparableFit.fit(x,y,left,right,path==Path.PRODUCT);
                if(fit.model()!=null && TransformSearch.matches(fit.model(),x,y))return fit.model();
            }
        }
        return null;
    }
}
