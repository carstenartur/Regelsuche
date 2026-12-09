import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.List;
import java.util.SplittableRandom;

public final class SharedControls {
    private enum Law { LOG_SUM, WAVE_PRODUCT, RATIO, THREE_BRANCHES, NOISE }

    private record Sample(double[][] inputs, double[] targets) {}
    private record Fit(List<RankedEquation> ranked, EquationModel selected, String status) {}

    private static Sample sample(int seed, Law law, boolean rotated, boolean external) {
        long key = 32L * seed + 4L * law.ordinal();
        var coefficients = new SplittableRandom(key);
        double a = coefficients.nextDouble(0.6, 1.8);
        double b = coefficients.nextDouble(-1.6, -0.5);
        double c = coefficients.nextDouble(0.3, 1.3);
        double d = coefficients.nextDouble(-0.5, 0.5);
        var random = new SplittableRandom(key + (external ? 2 : 1));
        var inputs = new double[external ? 200 : 168][];
        var targets = new double[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            double u = coordinate(random, external);
            double v = coordinate(random, external);
            double w = coordinate(random, external);
            inputs[i] = rotated ? new double[]{w, u, v} : new double[]{u, v, w};
            targets[i] = switch (law) {
                case LOG_SUM -> {
                    double z = u + Math.sin(v);
                    yield a * z + b * Math.log(z) + d;
                }
                case WAVE_PRODUCT -> {
                    double z = Math.log(u) + v;
                    yield a * z * Math.cos(z) + b * Math.sqrt(u) + d;
                }
                case RATIO -> {
                    double z = u / v;
                    yield (a * z + b * Math.sin(z)) / (z + c);
                }
                case THREE_BRANCHES -> {
                    double z = Math.sqrt(u) + v;
                    yield a * Math.sin(z) + b * Math.sqrt(z) + c * z + d;
                }
                case NOISE -> random.nextDouble(-1, 1);
            };
            if (!Double.isFinite(targets[i])) throw new IllegalStateException("Nonfinite target");
        }
        return new Sample(inputs, targets);
    }

    private static double coordinate(SplittableRandom random, boolean external) {
        if (!external) return random.nextDouble(0.65, 2.25);
        return random.nextBoolean() ? random.nextDouble(0.27, 0.60) : random.nextDouble(2.35, 3.1);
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
            if (!Double.isFinite(target)) throw new IllegalStateException("Nonfinite control target");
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
        var inner = EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                .withRecombinedResponses().withExpandedCoordinateLaws()
                .withProjectedCoordinateLaws().withShortDecimalCoefficients().withNestedCoordinateLaws()
                .withInnerCoordinateCoefficients();
        var shared = inner.withSharedSubexpressions();
        System.out.println("law\tseed\torder\tarm\tstatus\tranked\tavailable\tselected_pass\tfirst_rank"
                + "\tfirst_formula\tselected_family\tselected_formula");
        for (var law : Law.values()) {
            for (int seed : new int[]{1361, 4813, 9721}) {
                for (boolean rotated : new boolean[]{false, true}) {
                    var baseline = fit(sample(seed, law, rotated, false), inner);
                    var extended = fit(sample(seed, law, rotated, false), shared);
                    var external = sample(seed, law, rotated, true);
                    String key = law + "\t" + seed + "\t" + (rotated ? "wuv" : "uvw");
                    score(key, "inner", baseline, external);
                    score(key, "shared", extended, external);
                }
            }
        }
    }
}
