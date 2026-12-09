import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.List;
import java.util.SplittableRandom;

public final class ProjectedControls {
    private enum Law { ADDITIVE, MIXED, UNANCHORED, ANCHORED, NOISE }

    private record Sample(double[][] inputs, double[] targets) {}
    private record Fit(List<RankedEquation> ranked, EquationModel selected, String status) {}

    private static Sample sample(int seed, Law law, boolean rotated, boolean external) {
        long key = 16L * seed + 3L * law.ordinal();
        var coefficients = new SplittableRandom(key);
        double a = coefficients.nextDouble(0.35, 1.65);
        double b = coefficients.nextDouble(0.35, 1.65);
        double c = coefficients.nextDouble(0.35, 1.65);
        double d = coefficients.nextDouble(0.35, 1.65);
        double e = coefficients.nextDouble(0.35, 1.65);
        var random = new SplittableRandom(key + (external ? 2 : 1));
        var inputs = new double[external ? 192 : 160][];
        var targets = new double[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            double u = coordinate(random, external);
            double v = coordinate(random, external);
            double w = coordinate(random, external);
            inputs[i] = rotated ? new double[]{v, w, u} : new double[]{u, v, w};
            targets[i] = switch (law) {
                case ADDITIVE -> a * Math.sin(u) - b * Math.log(v) + c * Math.sqrt(w) + d / u - e * Math.cos(v);
                case MIXED -> a * u * Math.cos(v) - b * Math.log(w) / u + c * Math.sqrt(v) - d * w;
                case UNANCHORED -> (a * Math.sin(v) + b * Math.sqrt(w) - c) / (u + d / v + e * Math.sqrt(w));
                case ANCHORED -> (a * Math.log(u) + b * v - c * Math.cos(w)) / (1 + d * Math.sqrt(v) + e * w);
                case NOISE -> random.nextDouble(-1, 1);
            };
        }
        return new Sample(inputs, targets);
    }

    private static double coordinate(SplittableRandom random, boolean external) {
        if (!external) return random.nextDouble(0.35, 2.4);
        return random.nextBoolean() ? random.nextDouble(0.06, 0.30) : random.nextDouble(2.5, 4);
    }

    private static Fit fit(Sample training, EquationSearchOptions options) {
        try {
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(training.inputs(), training.targets(), options);
            var choice = result.parsimonious().or(result::best).map(RankedEquation::model);
            return new Fit(result.ranked(), choice.orElse(null), choice.isPresent() ? "ok" : "empty");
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
        var expanded = EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                .withRecombinedResponses().withExpandedCoordinateLaws();
        var projected = expanded.withProjectedCoordinateLaws();
        System.out.println("law\tseed\torder\tarm\tstatus\tranked\tavailable\tselected_pass\tfirst_rank"
                + "\tfirst_formula\tselected_family\tselected_formula");
        for (var law : Law.values()) {
            for (int seed : new int[]{191, 1483, 5323}) {
                for (boolean rotated : new boolean[]{false, true}) {
                    var baseline = fit(sample(seed, law, rotated, false), expanded);
                    var extended = fit(sample(seed, law, rotated, false), projected);
                    var external = sample(seed, law, rotated, true);
                    String key = law + "\t" + seed + "\t" + (rotated ? "vwu" : "uvw");
                    score(key, "expanded", baseline, external);
                    score(key, "projected", extended, external);
                }
            }
        }
    }
}
