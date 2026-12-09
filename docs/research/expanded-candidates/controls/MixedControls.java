import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.List;
import java.util.SplittableRandom;

public final class MixedControls {
    private enum Law { NESTED, INTERACTIONS, OUTER, MULTIPLIER, NOISE }

    private record Sample(double[][] inputs, double[] targets) {}
    private record Fit(List<RankedEquation> ranked, EquationModel selected, String status) {}

    private static Sample sample(int seed, Law law, boolean rotated, boolean external) {
        var coefficients = new SplittableRandom(seed);
        double a = 2 + coefficients.nextDouble();
        double b = 0.4 + coefficients.nextDouble();
        double c = 0.25 + coefficients.nextDouble();
        var random = new SplittableRandom(2L * seed + (external ? 1 : 0));
        var inputs = new double[external ? 160 : 96][];
        var targets = new double[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            double u = coordinate(random, external);
            double v = coordinate(random, external);
            double w = coordinate(random, external);
            double noise = random.nextDouble(-1, 1);
            inputs[i] = rotated ? new double[]{w, u, v} : new double[]{u, v, w};
            targets[i] = switch (law) {
                case NESTED -> a + b * Math.cos(Math.sqrt(u)) - c * Math.log(v);
                case INTERACTIONS -> a + b * u * Math.sin(v) - c * Math.log(w) / v;
                case OUTER -> w * Math.log(a + b * Math.sqrt(u) + c * v / u);
                case MULTIPLIER -> Math.sqrt(v) * (a + b * Math.cos(u) - c / w);
                case NOISE -> noise;
            };
        }
        return new Sample(inputs, targets);
    }

    private static double coordinate(SplittableRandom random, boolean external) {
        if (!external) return random.nextDouble(0.65, 1.85);
        return random.nextBoolean() ? random.nextDouble(0.16, 0.60) : random.nextDouble(1.95, 2.95);
    }

    private static Fit fit(Sample training, EquationSearchOptions options) {
        try {
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(training.inputs(), training.targets(), options);
            var selected = result.parsimonious().or(result::best).map(RankedEquation::model);
            return new Fit(result.ranked(), selected.orElse(null), selected.isPresent() ? "ok" : "empty");
        } catch (RuntimeException failure) {
            return new Fit(List.of(), null, failure.getClass().getName());
        }
    }

    private static boolean passes(EquationModel model, Sample external) {
        for (int i = 0; i < external.inputs().length; i++) {
            double prediction = model.predict(external.inputs()[i]);
            double target = external.targets()[i];
            if (!Double.isFinite(prediction) || Math.abs(prediction - target) > 1e-8 + 1e-6 * Math.abs(target)) {
                return false;
            }
        }
        return true;
    }

    private static void score(String key, String arm, Fit fit, Sample external) {
        int first = 0;
        String passing = "-";
        for (int i = 0; i < fit.ranked().size(); i++) {
            var model = fit.ranked().get(i).model();
            if (passes(model, external)) {
                first = i + 1;
                passing = model.expression();
                break;
            }
        }
        var choice = fit.selected();
        boolean selectedPass = choice != null && passes(choice, external);
        System.out.printf("%s\t%s\t%s\t%d\t%b\t%b\t%d\t%s\t%s\t%s%n",
                key, arm, fit.status(), fit.ranked().size(), first != 0, selectedPass, first, passing,
                choice == null ? "-" : choice.family(), choice == null ? "-" : choice.expression());
    }

    public static void main(String[] args) {
        var baseline = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses();
        var expanded = baseline.withExpandedCoordinateLaws();
        System.out.println("law\tseed\torder\tarm\tstatus\tranked\tavailable\tselected_pass\tfirst_rank"
                + "\tfirst_formula\tselected_family\tselected_formula");
        for (var law : Law.values()) {
            for (int seed : new int[]{293, 1069, 4013}) {
                for (boolean rotated : new boolean[]{false, true}) {
                    var training = sample(seed, law, rotated, false);
                    var original = fit(training, baseline);
                    var extended = fit(training, expanded);
                    var external = sample(seed, law, rotated, true);
                    String key = law + "\t" + seed + "\t" + (rotated ? "wuv" : "uvw");
                    score(key, "recombined", original, external);
                    score(key, "expanded", extended, external);
                }
            }
        }
    }
}
