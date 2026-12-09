import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RobustEquationFit;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.TransientEquationFit;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.List;
import java.util.Random;

public final class EventStudy {
    enum Case { CLEAN, WHITE, AR, SPIKES, BLOCK, BURST,
        GAUSSIAN, SECH, ASYMMETRIC, DOUBLE, MIXED, JITTER, SMOOTH_FAULT }
    enum Base { QUADRATIC, HARMONIC }
    static final int N = 288;

    record Trial(Base base, Case kind, int seed, double center, double width, double height) {
        double background(double t) {
            return base == Base.QUADRATIC ? .41 - .73*t + .29*t*t
                    : -.27 + .23*t + .39*Math.sin(13.6*t) + .58*Math.cos(23.1*t);
        }
        double pulse(double t) {
            double u = (t-center)/width;
            double v = (t-center-(center < 0 ? .43 : -.43))/(.81*width);
            double b = (u+1.6)/6.4;
            return height * switch (kind) {
                case GAUSSIAN, MIXED, SMOOTH_FAULT -> Math.exp(-.5*u*u);
                case SECH -> 1/Math.pow(Math.cosh(.79*u), 2);
                case ASYMMETRIC, JITTER -> b > 0 && b < 1 ? Math.pow(b/.25, 2)*Math.pow((1-b)/.75, 6) : 0;
                case DOUBLE -> Math.exp(-.5*u*u) - .78*Math.exp(-.5*v*v);
                default -> 0;
            };
        }
        double target(double t) { return background(t) + (kind == Case.SMOOTH_FAULT ? 0 : pulse(t)); }
        boolean active(double t) { return kind != Case.SMOOTH_FAULT && Math.abs(pulse(t)) >= .1*Math.abs(height); }
        List<ScientificFormula> basis() {
            var t = ScientificFormula.input(0);
            return base == Base.QUADRATIC ? List.of(t, t.multiply(t))
                    : List.of(t, t.multiply(ScientificFormula.literal(13.6)).sin(),
                            t.multiply(ScientificFormula.literal(23.1)).cos());
        }
    }

    record Sample(double[][] x, double[] y, boolean[] fault) {}
    static Sample sample(Trial s) {
        var noise = new Random(s.seed+1);
        var spikes = new Random(s.seed+2);
        var jitter = new Random(s.seed+3);
        double[][] x = new double[N][1];
        double[] y = new double[N];
        boolean[] fault = new boolean[N];
        double ar = noise.nextGaussian();
        for (int i=0; i<N; i++) {
            double offset = s.kind == Case.JITTER && i>0 && i<N-1 ? .7*(jitter.nextDouble()-.5) : 0;
            double t = x[i][0] = 2*(i+offset)/(N-1)-1;
            double white = noise.nextGaussian();
            ar = .87*ar + Math.sqrt(1-.87*.87)*white;
            double error = s.kind == Case.CLEAN ? 0 : .018*(s.kind == Case.AR ? ar : white);
            int k = i-(int)Math.round(.5*(1+s.center)*(N-1));
            if ((s.kind == Case.SPIKES || s.kind == Case.MIXED) && spikes.nextDouble() < .035) {
                error += (spikes.nextBoolean() ? 1 : -1)*(.45+.6*spikes.nextDouble());
                fault[i] = true;
            }
            if ((s.kind == Case.BLOCK || s.kind == Case.BURST) && Math.abs(k)<=5) {
                error += s.kind == Case.BURST && k%2 != 0 ? -s.height : s.height;
                fault[i] = true;
            }
            if (s.kind == Case.SMOOTH_FAULT) fault[i] = Math.abs(s.pulse(t)) >= .1*Math.abs(s.height);
            y[i] = (s.background(t)+s.pulse(t))+error;
        }
        return new Sample(x,y,fault);
    }

    record Prediction(EquationModel model, double[] weights, int events) {
        static Prediction from(RobustEquationFit.Result fit, int events) {
            return fit == null ? new Prediction(null, null, -1) : new Prediction(fit.model(), fit.weights(), events);
        }
    }

    static Prediction fit(Trial s, String arm, Sample data) {
        return switch (arm) {
            case "LS" -> new Prediction(RobustEquationFit.leastSquares(data.x,data.y,s.basis()).orElse(null), null, -1);
            case "HUBER" -> Prediction.from(RobustEquationFit.fit(data.x,data.y,0,s.basis()).orElse(null), -1);
            case "EVENT" -> TransientEquationFit.fit(data.x,data.y,0,s.basis())
                    .map(r -> Prediction.from(r.fit(), r.events().size())).orElse(new Prediction(null, null, -1));
            case "SEARCH", "SEARCH_EVENT" -> {
                var options = EquationSearchOptions.standard();
                options = arm.equals("SEARCH") ? options.withRobustFitting() : options.withTransientFitting();
                var model = RegelsucheDiscovery.discoverEquationsWithOptions(data.x,data.y,options)
                        .best().map(r -> r.model()).orElse(null);
                yield new Prediction(model, null, -1);
            }
            default -> throw new IllegalArgumentException(arm);
        };
    }

    record Counts(int eventN, int eventLow, int faultN, int faultLow) {}

    static Counts counts(Trial s, Sample data, double[] weights) {
        int eventN=0, eventLow=0, faultN=0, faultLow=0;
        if (weights != null && weights.length != N) throw new AssertionError();
        for (int i=0; i<N; i++) {
            if (weights != null && !(weights[i]>=0 && weights[i]<=1)) throw new AssertionError();
            boolean low = weights != null && weights[i]<.25;
            if (data.fault[i]) { faultN++; if (low) faultLow++; }
            else if (s.active(data.x[i][0])) { eventN++; if (low) eventLow++; }
        }
        return new Counts(eventN, eventLow, faultN, faultLow);
    }

    static void run(Trial s, String arm) {
        if (s.base != Base.QUADRATIC && arm.startsWith("SEARCH")) return;
        Sample data = sample(s);
        var fit = fit(s,arm,data);
        var model = fit.model();
        var counts = counts(s,data,fit.weights());
        double inside=0, outside=0;
        int count=0;
        for (int i=0; i<2*N; i++) {
            double t = (i+.5)/N-1;
            double prediction = model == null ? Double.NaN : model.predict(new double[]{t});
            double err = prediction - s.target(t);
            if (s.active(t)) { inside += err*err; count++; }
            else outside += err*err;
        }
        System.out.println(String.join("\t", s.base.name(), s.kind.name(), Integer.toString(s.seed), arm,
                model == null ? "-" : model.family(), fit.events < 0 ? "-" : Integer.toString(fit.events),
                rmse(inside+outside,2*N),rmse(inside,count),rmse(outside,2*N-count),
                Integer.toString(counts.eventN), fit.weights == null ? "-" : Integer.toString(counts.eventLow),
                Integer.toString(counts.faultN), fit.weights == null ? "-" : Integer.toString(counts.faultLow)));
    }

    static String rmse(double sum,int count) {
        return count == 0 ? "-" : Double.toString(Double.isFinite(sum) ? Math.sqrt(sum/count) : Double.POSITIVE_INFINITY);
    }

    public static void main(String[] args) {
        System.out.println("base\tcase\tseed\tarm\tfamily\tevents\trmse\tinside\toutside\teventN\teventLow\tfaultN\tfaultLow");
        for (Base base : Base.values()) for (Case kind : Case.values()) for (int i=0;i<12;i++) {
            int seed=863101+2053*i;
            var random = new Random(seed);
            var s = new Trial(base,kind,seed,.8*random.nextDouble()-.4,.016+.022*random.nextDouble(),
                    (random.nextBoolean() ? 1 : -1)*(.32+.45*random.nextDouble()));
            for (String arm : List.of("LS","HUBER","EVENT","SEARCH","SEARCH_EVENT")) run(s,arm);
        }
    }
}
