package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Independent, irregularly sampled laws and counterexamples; training sees only its own range. */
class ScientificSignalTransferTest {
    private enum Law {
        QUADRATIC, SHIFTED_RESPONSE_POWER, SHIFTED_RESPONSE_EXPONENTIAL, TREND_WITH_HARMONIC,
        TWO_FREQUENCIES, DAMPED, CHIRP, SHORT_ARC, SATURATING, WHITE_NOISE
    }

    private record Sample(double[][] x, double[] y) {}
    private record Parameters(double phase, double rate, double frequency, double amplitude) {}

    @Test
    @EnabledIfSystemProperty(named = "scientificSignalTransfer", matches = ".+")
    void measuresTransferAndMisspecification() throws IOException {
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions();
        compareTransfer(before, before.withSignalDiagnostics(), "scientificSignalTransfer", "signals");
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificDynamicTransfer", matches = ".+")
    void measuresDynamicTransferAgainstStationarySignals() throws IOException {
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3)
                .withOuterFunctions().withSignalDiagnostics();
        compareTransfer(before, before.withDynamicSignalDiagnostics(), "scientificDynamicTransfer", "dynamics");
    }

    private static void compareTransfer(EquationSearchOptions before, EquationSearchOptions after,
                                        String property, String option) throws IOException {
        var strategies = List.of(before, after);
        Path directory = Path.of(System.getProperty(property));
        Files.createDirectories(directory);
        try (var out = Files.newBufferedWriter(directory.resolve("controls.tsv"), StandardCharsets.UTF_8)) {
            line(out, "law", "seed", option, "standard_family", "relative_family", "standard_inside",
                    "standard_outside", "relative_inside", "relative_outside", "diagnostic_candidates");
            for (Law law : Law.values()) {
                for (int seed = 0; seed < 8; seed++) {
                    var random = new Random(1638049L + 31L * seed);
                    var parameters = new Parameters(random.nextDouble() * 2 * Math.PI, 0.16 + 0.12 * random.nextDouble(),
                            1.8 + 0.5 * random.nextDouble(), 0.6 + 0.32 * random.nextDouble());
                    var train = sample(law, parameters, 144, 1, 10, random);
                    var inside = sample(law, parameters, 128, 1, 10, random);
                    var outside = sample(law, parameters, 128, 10, 14, random);
                    for (var options : strategies) {
                        var fit = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
                        var standard = fit.best().orElseThrow().model();
                        var relative = fit.relativeErrorSelection().orElseThrow().model();
                        line(out, law, seed, options == after ? 1 : 0, standard.family(), relative.family(),
                                error(standard, inside), error(standard, outside), error(relative, inside), error(relative, outside),
                                fit.signalDiagnostics().size());
                    }
                }
            }
        }
    }

    private static double error(EquationModel model, Sample sample) {
        double worst = 0;
        double amplitude = 0;
        for (int i = 0; i < sample.x.length; i++) {
            double prediction = model.predict(sample.x[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            worst = Math.max(worst, Math.abs(prediction - sample.y[i]));
            amplitude = Math.max(amplitude, Math.abs(sample.y[i]));
        }
        return worst / amplitude;
    }

    private static Sample sample(Law law, Parameters p, int count, double low, double high, Random random) {
        double[][] x = new double[count][1];
        double[] y = new double[count];
        for (int i = 0; i < count; i++) {
            double t = low + (high - low) * random.nextDouble();
            x[i][0] = t;
            y[i] = target(law, p, t, random);
        }
        return new Sample(x, y);
    }

    private static double target(Law law, Parameters p, double t, Random random) {
        double wave = p.amplitude * Math.sin(p.frequency * t + p.phase);
        return switch (law) {
            case QUADRATIC -> 1.7 - .32 * t + .037 * t * t;
            case SHIFTED_RESPONSE_POWER -> 1.7 + .25 * Math.pow(t, 1.12 + p.rate);
            case SHIFTED_RESPONSE_EXPONENTIAL -> 1.7 - .6 * Math.exp(p.rate * t);
            case TREND_WITH_HARMONIC -> 1.7 + .17 * t - .012 * t * t + wave;
            case TWO_FREQUENCIES -> 1.7 + .12 * t + wave + .45 * Math.cos(1.84 * p.frequency * t - .5 * p.phase);
            case DAMPED -> 1.7 + Math.exp(-.12 * t) * wave;
            case CHIRP -> 1.7 + p.amplitude * Math.sin(.13 * t * t + p.frequency * t + p.phase);
            case SHORT_ARC -> 1.7 + p.amplitude * Math.sin(.12 * t + p.phase);
            case SATURATING -> 1.7 + 1 / (1 + Math.exp(-.65 * (t - 5.2)));
            case WHITE_NOISE -> 1.7 + .3 * (2 * random.nextDouble() - 1);
        };
    }
}
