import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.RobustEquationFit;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.TransientEquationFit;
import java.util.List;
import java.util.Random;

public final class SensorStudy {
    enum Case { QUIET, SHARED, SINGLE_FAULT, COMMON_FAULT, DELAYED, MISSING, MIXED, PARTIAL }
    static final ScientificFormula T = ScientificFormula.input(0);
    static final List<ScientificFormula> TERMS = List.of(T,T.multiply(T));
    record Data(double[][] x, double[] y) {}
    record Trial(Case kind, int seed, double center, double width, double height, double gain) {
        double base(double t) { return .13 + .36*t - .28*t*t; }
        double pulse(double t) {
            double u = (t-center)/width;
            return height*Math.exp(-.5*u*u);
        }
        double second(double t) { return -.84*pulse(t-.72); }
        double truth(double t) {
            return base(t) + switch (kind) {
                case QUIET, SINGLE_FAULT, COMMON_FAULT -> 0;
                case PARTIAL -> pulse(t) + second(t);
                default -> pulse(t);
            };
        }
        Data observe(boolean other) {
            int n = other ? 202 : 257;
            var x = new double[n][1];
            double[] y = new double[n];
            var noise = new Random(seed+(other ? 2 : 1));
            for (int i=0; i<n; i++) {
                double t = x[i][0] = 2.0*i/(n-1)-1;
                double signal = other ? switch (kind) {
                    case QUIET, MISSING, SINGLE_FAULT -> 0;
                    case DELAYED -> gain*pulse(t-.21);
                    default -> gain*pulse(t);
                } : switch (kind) {
                    case QUIET -> 0;
                    case MIXED, PARTIAL -> pulse(t)+second(t);
                    default -> pulse(t);
                };
                double trend = other ? -.35 -.58*t + .17*t*t : base(t);
                y[i] = trend + signal + (other ? .019 : .015)*noise.nextGaussian();
            }
            return new Data(x,y);
        }
        double score(EquationModel model) {
            double sum=0;
            for (int i=0; i<512; i++) {
                double t=(i+.5)/256-1;
                double e=model == null ? Double.NaN : model.predict(new double[]{t})-truth(t);
                sum += e*e;
            }
            return Double.isFinite(sum) ? Math.sqrt(sum/512) : Double.POSITIVE_INFINITY;
        }
        void run() {
            var primary=observe(false);
            var other=observe(true);
            var reference=TransientEquationFit.fit(other.x,other.y,0,TERMS).orElseThrow();
            var huber=RobustEquationFit.fit(primary.x,primary.y,0,TERMS);
            var event=TransientEquationFit.fit(primary.x,primary.y,0,TERMS);
            var confirmed=TransientEquationFit.fitConfirmed(primary.x,primary.y,0,TERMS,reference);
            System.out.printf("%s\t%d\t%d\t%d\t%d\t%s\t%s\t%s%n",kind,seed,reference.events().size(),
                    event.map(f->f.events().size()).orElse(-1),confirmed.map(f->f.events().size()).orElse(-1),
                    score(huber.map(RobustEquationFit.Result::model).orElse(null)),
                    score(event.map(f->f.fit().model()).orElse(null)),
                    score(confirmed.map(f->f.fit().model()).orElse(null)));
        }
    }

    public static void main(String[] args) {
        System.out.println("case\tseed\tother_count\tevent_count\tconfirmed_count\tHUBER\tEVENT\tREFERENCE");
        for (Case kind : Case.values()) for (int i=0;i<8;i++) {
            int seed=402013+991*i;
            var random=new Random(seed);
            new Trial(kind,seed,-.52+.44*random.nextDouble(),.02+.016*random.nextDouble(),
                    (i%2==0 ? 1 : -1)*(.5+.32*random.nextDouble()),
                    (i%3==0 ? 1 : -1)*(.68+.55*random.nextDouble())).run();
        }
    }
}
