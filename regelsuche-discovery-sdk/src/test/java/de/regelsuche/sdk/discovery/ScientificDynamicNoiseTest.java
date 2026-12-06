package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Noisy, off-grid records, a later observation window and physically equivalent time coordinates. */
class ScientificDynamicNoiseTest {
    private enum Law { DAMPED, DRIFT, DAMPED_DRIFT, BEATING, STATIONARY, CUBIC_PHASE }
    private record Parameters(double phase, double frequency, double decay, double drift, double amplitude) {}
    private record Sample(double[] time, double[] target) {
        double[][] coordinates(boolean milliseconds) {
            double[][] x = new double[time.length][1];
            for (int i = 0; i < x.length; i++) x[i][0] = milliseconds ? 6_000 + 1_000 * time[i] : time[i];
            return x;
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificDynamicNoise", matches = ".+")
    void comparesOutOfWindowAccuracyAndTimeUnits() throws IOException {
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3)
                .withOuterFunctions().withSignalDiagnostics();
        compareScans(Path.of(System.getProperty("scientificDynamicNoise")), "dynamics", before,
                before.withDynamicSignalDiagnostics());
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificJointNoise", matches = ".+")
    void comparesJointModesOnTheSameNoisyRecords() throws IOException {
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3)
                .withOuterFunctions().withDynamicSignalDiagnostics();
        compareScans(Path.of(System.getProperty("scientificJointNoise")), "joint", before, before.withJointFrequencies());
    }

    private static void compareScans(Path output, String variant, EquationSearchOptions before,
                                     EquationSearchOptions after) throws IOException {
        Files.createDirectories(output);
        try (var writer = Files.newBufferedWriter(output.resolve("noisy.tsv"), StandardCharsets.UTF_8)) {
            line(writer, "law", "seed", "time_unit", variant, "policy", "family", "dynamic_candidates",
                    "inside_max_error_per_amplitude", "outside_max_error_per_amplitude");
            for (Law law : Law.values()) {
                for (int seed = 0; seed < 8; seed++) {
                    compareDraw(writer, law, seed, before, after);
                }
            }
        }
    }

    private static void compareDraw(BufferedWriter writer, Law law, int seed, EquationSearchOptions before,
                                    EquationSearchOptions after) throws IOException {
        var random = new Random(7145831L + 13L * seed);
        double signedDrift = (seed % 2 == 0 ? 1 : -1) * (.065 + .055 * random.nextDouble());
        var p = new Parameters(2 * Math.PI * random.nextDouble(), 2.85 + .5 * random.nextDouble(),
                .055 + .09 * random.nextDouble(), signedDrift, .55 + .8 * random.nextDouble());
        var draw = new Draw(law, seed, p.amplitude(), sample(law, p, 176, 0, 14, true, random),
                sample(law, p, 128, 0, 14, false, random), sample(law, p, 128, 14, 18, false, random));
        for (boolean millis : new boolean[] {false, true}) {
            draw.evaluate(writer, millis, before, false);
            draw.evaluate(writer, millis, after, true);
        }
    }

    private record Draw(Law law, int seed, double amplitude, Sample train, Sample inside, Sample outside) {
        private static final Set<String> DYNAMIC = Set.of("linear_chirp", "damped_harmonic", "damped_chirp");

        void evaluate(BufferedWriter out, boolean millis, EquationSearchOptions options, boolean dynamic) throws IOException {
            var fit = RegelsucheDiscovery.discoverEquationsWithOptions(train.coordinates(millis), train.target(), options);
            long count = fit.ranked().stream().filter(item -> DYNAMIC.contains(item.model().family())).count();
            write(out, millis, dynamic, count, "standard", fit.best().orElseThrow().model());
            write(out, millis, dynamic, count, "relative", fit.relativeErrorSelection().orElseThrow().model());
        }

        void write(BufferedWriter out, boolean millis, boolean dynamic, long count, String policy, EquationModel model)
                throws IOException {
            line(out, law, seed, millis ? "shifted_ms" : "s", dynamic ? 1 : 0, policy, model.family(), count,
                    maxError(model, inside, amplitude, millis), maxError(model, outside, amplitude, millis));
        }
    }

    private static Sample sample(Law law, Parameters p, int count, double low, double high, boolean noisy, Random random) {
        double[] times = new double[count];
        double[] y = new double[count];
        for (int i = 0; i < count; i++) {
            double t = low + (high - low) * random.nextDouble();
            times[i] = t;
            double phase = p.phase() + p.frequency() * t;
            double drifting = Math.sin(phase + .5 * p.drift() * t * t);
            double signal = switch (law) {
                case DAMPED -> Math.exp(-p.decay() * t) * Math.sin(phase);
                case DRIFT -> drifting;
                case DAMPED_DRIFT -> Math.exp(-p.decay() * t) * drifting;
                case BEATING -> .6 * Math.sin(phase) + .4 * Math.sin(phase + .23 * t - .3);
                case STATIONARY -> Math.sin(phase);
                case CUBIC_PHASE -> Math.sin(phase + .0028 * t * t * t);
            };
            y[i] = -.7 + .035 * t + p.amplitude() * (signal + (noisy ? .02 * random.nextGaussian() : 0));
        }
        return new Sample(times, y);
    }

    private static double maxError(EquationModel model, Sample data, double amplitude, boolean millis) {
        double max = 0;
        double[][] coordinates = data.coordinates(millis);
        for (int i = 0; i < data.target().length; i++) {
            double prediction = model.predict(coordinates[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            max = Math.max(max, Math.abs(prediction - data.target()[i]));
        }
        return max / amplitude;
    }
}
