package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/** Fixed synthetic transfer panel: model selection finishes before held-out initial states are generated. */
public final class ParticleDynamicsStudy {
    private static final List<String> VARIANTS = List.of("full", "uniform_no_field");

    private ParticleDynamicsStudy() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("expected output directory");
        var output = Path.of(args[0]);
        Files.createDirectories(output);
        var results = new ArrayList<String>();
        var models = new ArrayList<String>();
        results.add("family\tnoise_sd\tcase\tvariant\tstatus\tposition_mse\tballistic_mse");
        models.add("family\tnoise_sd\tvariant\tstatus\tvalidation_error\tparameters\tcandidates\tpower\tsoftening\tmass_power\tsource_weights\tlinear\tdrift\tfixed\tfit_seconds");
        for (String family : List.of("uniform_harmonic", "anchored_affine", "nonlinear_heterogeneous")) {
            for (double noise : new double[] {0, 1e-4}) {
                var fits = fitVariants(family, noise, models);
                evaluateCases(family, noise, fits, results);
            }
        }
        Files.write(output.resolve("transfer.tsv"), results);
        Files.write(output.resolve("models.tsv"), models);
    }

    private static List<Optional<ParticleDynamics.Fit>> fitVariants(String family, double noise, List<String> models) {
        var training = new ArrayList<ParticleDynamics.Trajectory>();
        var random = new Random(20261210);
        var noiseRandom = new Random(20261212);
        for (int i = 0; i < 4; i++) training.add(noisy(trajectory(family, random, false), noise, noiseRandom));
        var fits = new ArrayList<Optional<ParticleDynamics.Fit>>();
        for (String variant : VARIANTS) {
            boolean full = variant.equals("full");
            var options = new ParticleDynamics.Options(new double[] {1, -1}, new double[] {0, .1}, 2, 128, .05, full, full);
            long start = System.nanoTime();
            var fit = ParticleDynamics.fit(training, options);
            double elapsed = (System.nanoTime() - start) * 1e-9;
            fits.add(fit);
            models.add(modelRow(family, noise, variant, fit, elapsed));
        }
        return fits;
    }

    private static String modelRow(String family, double noise, String variant,
                                   Optional<ParticleDynamics.Fit> fit, double elapsed) {
        if (fit.isEmpty()) return family + "\t" + noise + "\t" + variant + "\tabstained\t\t\t\t\t\t\t\t\t\t\t" + elapsed;
        var f = fit.orElseThrow(); var law = f.law();
        return String.format(Locale.ROOT, "%s\t%.8g\t%s\tfitted\t%.17g\t%d\t%d\t%.17g\t%.17g\t%d\t%s\t%.17g\t%s\t%s\t%.8g",
                family, noise, variant, f.validationError(), f.fittedParameters(), f.examinedCandidates(),
                law.radialPower(), law.softening(), law.massPower(), Arrays.toString(law.sourceWeights()),
                law.linear(), Arrays.toString(law.drift()), Arrays.toString(law.fixed()), elapsed);
    }

    private static void evaluateCases(String family, double noise, List<Optional<ParticleDynamics.Fit>> fits,
                                      List<String> results) {
        // Independent state seed is first consumed only after both fitted models are frozen.
        var testRandom = new Random(20261211);
        for (int k = 0; k < 8; k++) {
            var heldOut = trajectory(family, testRandom, true);
            var state = new ParticleDynamics.State(heldOut.positions()[0], heldOut.velocities()[0], heldOut.masses());
            double[][] actual = heldOut.positions()[60];
            double ballistic = ParticleDynamicsTest.error(ParticleDynamicsTest.ballistic(state, 2.4), actual);
            for (int variant = 0; variant < fits.size(); variant++) {
                results.add(family + "\t" + noise + "\t" + k + "\t" + VARIANTS.get(variant) + "\t"
                        + evaluation(fits.get(variant), state, actual) + "\t" + ballistic);
            }
        }
    }

    private static String evaluation(Optional<ParticleDynamics.Fit> fit, ParticleDynamics.State state, double[][] actual) {
        if (fit.isEmpty()) return "abstained\t";
        try {
            var prediction = fit.orElseThrow().law().simulate(state, 2.4, .002);
            double mse = ParticleDynamicsTest.error(prediction.positions(), actual);
            return Double.isFinite(mse) ? "finite\t" + Double.toString(mse) : "nonfinite\t";
        } catch (ArithmeticException | IllegalArgumentException failure) {
            return "failed\t";
        }
    }

    private static ParticleDynamics.Trajectory trajectory(String family, Random random, boolean heldOut) {
        return switch (family) {
            case "uniform_harmonic" -> ParticleDynamicsTest.harmonic(random, 3, 61);
            case "anchored_affine" -> ParticleDynamicsTest.anchored(random, 61,
                    heldOut ? new double[] {50, .8, 1.8, 3.2} : new double[] {100, 1, 2, 4});
            case "nonlinear_heterogeneous" -> ParticleDynamicsTest.nonlinear(random, 61,
                    heldOut ? new double[] {.8, 1.7, 2.5, 3.5} : new double[] {1, 1.5, 2, 3});
            default -> throw new IllegalArgumentException("unknown synthetic family");
        };
    }

    private static ParticleDynamics.Trajectory noisy(ParticleDynamics.Trajectory source, double sd, Random random) {
        var x = source.positions(); var v = source.velocities();
        for (int t = 0; t < x.length; t++) for (int i = 0; i < x[t].length; i++) for (int a = 0; a < x[t][i].length; a++) {
            x[t][i][a] += sd * random.nextGaussian();
            v[t][i][a] += sd * random.nextGaussian();
        }
        return new ParticleDynamics.Trajectory(source.times(), x, v, source.masses());
    }
}
