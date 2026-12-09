import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RobustEquationFit;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class NoiseStudy {
    private enum Law { QUADRATIC, HARMONIC }
    private enum Case { CLEAN, WHITE, SPIKES, COLORED, GAPS, JITTER, BIAS, TRANSIENT }
    private record Row(double time, double value, boolean spike) {}
    private record Trial(Law law, Case scenario, long seed, double scale, boolean shuffle) {}

    private static double signal(Trial s, double t) {
        double base = switch (s.law()) {
            case QUADRATIC -> .36 + .92 * t - .47 * t * t;
            case HARMONIC -> -.25 + .16 * t + .8 * Math.sin(17.3 * t) - .55 * Math.cos(41.8 * t);
        };
        double u = (t - .22) / .018;
        return s.scenario() == Case.TRANSIENT ? base + .65 * Math.exp(-.5 * u * u) : base;
    }

    private static List<ScientificFormula> basis(Law law) {
        var t = ScientificFormula.input(0);
        return law == Law.QUADRATIC ? List.of(t, t.multiply(t))
                : List.of(t, t.multiply(ScientificFormula.literal(17.3)).sin(),
                        t.multiply(ScientificFormula.literal(41.8)).cos());
    }

    private static List<Row> sample(Trial s) {
        var noise = new Random(s.seed());
        var times = new Random(s.seed() + 1);
        var spikes = new Random(s.seed() + 2);
        var rows = new ArrayList<Row>();
        double previous = noise.nextGaussian();
        for (int i = 0; i < 256; i++) {
            double t = (i + (s.scenario() == Case.JITTER ? .4 * times.nextDouble() - .2 : 0)) * 2 / 255 - 1;
            double normal = noise.nextGaussian();
            previous = .9 * previous + Math.sqrt(.19) * normal;
            double error = .02 * (s.scenario() == Case.COLORED ? previous : normal);
            if (s.scenario() == Case.CLEAN) error = 0;
            if (s.scenario() == Case.BIAS) error += .10;
            if (s.scenario() == Case.GAPS && i % 7 == 3) continue;
            boolean spike = switch (s.scenario()) {
                case SPIKES, GAPS, JITTER -> spikes.nextDouble() < .04;
                default -> false;
            };
            if (spike) error += (spikes.nextBoolean() ? 1 : -1) * (.6 + .8 * spikes.nextDouble());
            rows.add(new Row(t, (signal(s, t) + error) * s.scale(), spike));
        }
        if (s.shuffle()) Collections.shuffle(rows, new Random(s.seed() + 3));
        return rows;
    }

    private static void run(Trial s) {
        var rows = sample(s);
        var terms = basis(s.law());
        for (String arm : List.of("LS", "MAD", "AUTO", "STANDARD", "ROBUST")) {
            double[][] x = rows.stream().map(r -> new double[]{r.time()}).toArray(double[][]::new);
            double[] y = rows.stream().mapToDouble(Row::value).toArray();
            EquationModel model;
            RobustEquationFit.Result fit = null;
            if (arm.equals("LS")) {
                model = RobustEquationFit.leastSquares(x, y, terms).orElse(null);
            } else if (arm.equals("AUTO") || arm.equals("MAD")) {
                fit = RobustEquationFit.fit(x, y, arm.equals("AUTO") ? 0 : -1, terms).orElse(null);
                model = fit == null ? null : fit.model();
            } else {
                if (s.law() != Law.QUADRATIC) continue;
                var options = EquationSearchOptions.standard();
                if (arm.equals("ROBUST")) options = options.withRobustFitting();
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
                model = result.parsimonious().or(result::best).map(r -> r.model()).orElse(null);
            }
            report(s, rows, arm, model, fit);
        }
    }

    private static void report(Trial s, List<Row> rows, String arm, EquationModel model, RobustEquationFit.Result fit) {
        int spikes = 0, reduced = 0, heavy = 0, spikeHeavy = 0;
        double[] weights = fit == null ? null : fit.weights();
        if (weights != null && weights.length != rows.size()) throw new IllegalStateException("weight count");
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).spike()) spikes++;
            if (weights == null) continue;
            if (!(weights[i] >= 0 && weights[i] <= 1)) throw new IllegalStateException("invalid weight");
            if (weights[i] < 1 - 1e-9) reduced++;
            if (weights[i] < .25) {
                heavy++;
                if (rows.get(i).spike()) spikeHeavy++;
            }
        }
        double sum = 0;
        for (int i = 0; i < 512; i++) {
            double t = -1.25 + 2.5 * (i + .5) / 512;
            double prediction = model == null ? Double.NaN : model.predict(new double[]{t}) / s.scale();
            double error = prediction - signal(s, t);
            sum += error * error;
        }
        double rmse = Double.isFinite(sum) ? Math.sqrt(sum / 512) : Double.POSITIVE_INFINITY;
        System.out.println(String.join("\t", s.law().name(), s.scenario().name(), Long.toString(s.seed()),
                Double.toString(s.scale()), s.shuffle() ? "shuffled" : "ordered", arm,
                model == null ? "-" : model.family(), Double.toString(rmse), Integer.toString(rows.size()),
                Integer.toString(spikes), fit == null ? "-" : fit.source().toString(),
                fit == null ? "-" : Double.toString(fit.sigma() / s.scale()),
                fit == null ? "-" : Integer.toString(fit.iterations()), fit == null ? "-" : Integer.toString(reduced),
                fit == null ? "-" : Integer.toString(heavy), fit == null ? "-" : Integer.toString(spikeHeavy)));
    }

    public static void main(String[] args) {
        System.out.println("law\tscenario\tseed\tscale\torder\tarm\tfamily\trmse\tn\tspikes\tsource\tsigma\titerations"
                + "\treduced\theavy\tspikeHeavy");
        for (Law law : Law.values()) for (Case scenario : Case.values()) {
            for (int i = 0; i < 12; i++) run(new Trial(law, scenario, 15013 + i * 1009L, 1, false));
            run(new Trial(law, scenario, 15013, 1e-9, false));
            run(new Trial(law, scenario, 15013, 1e9, false));
            run(new Trial(law, scenario, 15013, 1, true));
        }
    }
}
