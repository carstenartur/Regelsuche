import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.SensorLag;
import de.regelsuche.math.algorithms.scientific.TransientEquationFit.Result;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public final class LagStudy {
    enum Mode { ZERO, REGULAR, UNEQUAL, JITTER, INVERTED, GAPS, FLAT, PERIODIC, UNRELATED, OUTSIDE }
    enum Case { SHARED, SINGLE_FAULT, COMMON_FAULT, MIXED }
    static final ScientificFormula T = ScientificFormula.input(0);
    static final List<ScientificFormula> TERMS = List.of(T, T.multiply(T));
    record Trace(double[] t, double[] y) {}
    record Events(double[][] x, double[] y) {
        Result fit() { return RegelsucheDiscovery.fitTransientEquation(x, y, 0, TERMS).orElseThrow(); }
    }

    static double bell(double t, double center, double width) {
        double u = (t-center)/width;
        return Math.exp(-.5*u*u);
    }

    record Calibration(int seed, Mode mode, double lag) {
        double marker(double t, boolean other) {
            if (mode == Mode.PERIODIC) return Math.sin(2*Math.PI*t/.14);
            var generator = new Random(seed + (other && mode == Mode.UNRELATED ? 98291 : 251));
            double sum = 0;
            for (int i=0; i<28; i++) {
                double center = -6.5 + 5*generator.nextDouble();
                double width = .015 + .055*generator.nextDouble();
                sum += (2*generator.nextDouble()-1)*bell(t, center, width);
            }
            return sum;
        }

        Trace trace(boolean other) {
            var random = new Random(seed + (other ? 163 : 101));
            int n = other && mode != Mode.ZERO && mode != Mode.REGULAR ? 401 : 513;
            double[] time = new double[n], value = new double[n];
            int k = 0;
            for (int i=0; i<n; i++) {
                double jitter = mode == Mode.JITTER ? .38*random.nextDouble()-.19 : 0;
                double t = -6 + 4*(i+jitter)/(n-1);
                boolean gap = (t > -4.7 && t < -4.41) || (t > -3.88 && t < -3.69);
                if (other && mode == Mode.GAPS && gap) continue;
                double gain = other ? (mode == Mode.INVERTED ? -1.32 : 1.32) : 1;
                double f = gain*marker(other ? t-lag : t, other);
                time[k] = t;
                value[k++] = mode == Mode.FLAT ? 1 : f + (other ? -.39 : .12) + .025*random.nextGaussian();
            }
            return new Trace(Arrays.copyOf(time,k), Arrays.copyOf(value,k));
        }

        Optional<SensorLag.Estimate> estimate() {
            Trace a = trace(false), b = trace(true);
            return SensorLag.estimate(a.t, a.y, b.t, b.y, .27);
        }
    }

    record Test(Calibration calibration, double center, double width, double amplitude) {
        double background(double t) { return .35 - .18*t - .28*t*t; }
        double pulse(double t) { return amplitude*bell(t,center,width); }

        Events observe(Case kind, boolean other, double correction) {
            int n = other ? 207 : 245;
            var random = new Random(calibration.seed + (other ? 27311 : 13759));
            double[][] x = new double[n][1];
            double[] y = new double[n];
            for (int i=0; i<n; i++) {
                double t = -1 + 2.0*i/(n-1);
                x[i][0] = t - correction;
                double signal = other ? referenceSignal(kind,t) : primarySignal(kind,t);
                double baseline = other ? -.27 + .42*t - .1*t*t : background(t);
                y[i] = baseline + signal + (other ? .015 : .012)*random.nextGaussian();
            }
            return new Events(x,y);
        }

        double primarySignal(Case kind, double t) {
            return kind == Case.MIXED ? pulse(t) - .8*pulse(t-.75) : pulse(t);
        }

        double referenceSignal(Case kind, double t) {
            if (kind == Case.SINGLE_FAULT) return 0;
            double gain = calibration.mode == Mode.INVERTED ? -1.32 : 1.32;
            return gain*pulse(t-calibration.lag);
        }

        double score(Case kind, Result result) {
            double sum=0;
            for (int i=0; i<512; i++) {
                double t = (i+.5)/256-1;
                boolean genuine = kind == Case.SHARED || kind == Case.MIXED;
                double target = background(t) + (genuine ? pulse(t) : 0);
                double error = result.fit().model().predict(new double[] {t}) - target;
                sum += error*error;
            }
            return Double.isFinite(sum) ? Math.sqrt(sum/512) : Double.POSITIVE_INFINITY;
        }

        void run(Case kind, Optional<SensorLag.Estimate> estimate) {
            var primary = observe(kind,false,0);
            var reference = observe(kind,true,0).fit();
            var corrected = observe(kind,true,calibration.lag).fit();
            var direct = primary.fit();
            var same = RegelsucheDiscovery.fitConfirmedTransientEquation(primary.x,primary.y,0,TERMS,reference).orElseThrow();
            var oracle = RegelsucheDiscovery.fitConfirmedTransientEquation(primary.x,primary.y,0,TERMS,corrected).orElseThrow();
            var aligned = estimate.map(e -> RegelsucheDiscovery.fitConfirmedTransientEquation(
                    primary.x,primary.y,0,TERMS,reference,e).orElseThrow()).orElse(same);
            var row = new StringBuilder().append(calibration.mode).append('\t').append(calibration.seed)
                    .append('\t').append(kind).append('\t').append(calibration.lag);
            if (estimate.isPresent()) {
                var e = estimate.get();
                row.append('\t').append(e.lag()).append('\t').append(e.correlation()).append('\t').append(e.overlap());
            } else row.append("\t-\t-\t-");
            for (var fit : List.of(direct,same,aligned,oracle)) {
                row.append('\t').append(fit.events().size()).append('\t').append(score(kind,fit));
            }
            System.out.println(row);
        }
    }

    public static void main(String[] args) {
        System.out.println("mode\tseed\tcase\ttrue_lag\tlag\tcorrelation\toverlap\tdirect_n\tdirect"
                + "\tsame_n\tsame\taligned_n\taligned\toracle_n\toracle");
        for (Mode mode : Mode.values()) for (int i=0; i<12; i++) {
            int seed = 1202309 + 1033*i;
            var random = new Random(seed);
            double distance = mode == Mode.OUTSIDE ? .41 : .078 + .1*random.nextDouble();
            double lag = mode == Mode.ZERO ? 0 : (i%2 == 0 ? distance : -distance);
            var calibration = new Calibration(seed,mode,lag);
            var estimate = calibration.estimate();
            var event = new Random(seed+42737);
            var trial = new Test(calibration,-.43+.23*event.nextDouble(),.023+.013*event.nextDouble(),
                    (i%3 == 0 ? 1 : -1)*(.61+.23*event.nextDouble()));
            for (Case kind : Case.values()) trial.run(kind,estimate);
        }
    }
}
