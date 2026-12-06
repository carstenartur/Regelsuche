package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.SignalComponent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExternalOscillatorAcceptanceTest {
    private static final double OMEGA = 2 * Math.PI * 1.4;

    @Test void evaluatesFrozenFitOnFutureSensorReadings() throws IOException, NoSuchAlgorithmException {
        byte[] bytes;
        try (var input = Objects.requireNonNull(getClass().getResourceAsStream("/zenodo23121777/time-displacement.tsv"))) {
            bytes = input.readAllBytes();
        }
        assertEquals("ad4d060e250a61f0cb2a80f9d1f11eb812182a7edeedb7c38e2a03dde366bb6d",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        var lines = new String(bytes, StandardCharsets.US_ASCII).lines().skip(1).toList();
        double[] times = new double[lines.size()];
        double[] observed = new double[lines.size()];
        for (int i = 0; i < times.length; i++) {
            String[] row = lines.get(i).split("\t");
            times[i] = Double.parseDouble(row[0]);
            observed[i] = Double.parseDouble(row[1]);
            assertTrue(i == 0 || times[i] > times[i - 1]);
        }
        double cut = times[0] + .6 * (times[times.length - 1] - times[0]);
        int split = (int) Arrays.stream(times).filter(t -> t <= cut).count();
        var report = new StringBuilder("series\ttrain\tfuture\tfamily\tfuture_rmse\tsdk_decay\tsingle_rmse\tsingle_decay"
                + "\tcontrol_second\tcontrol_third\tfalse_positives\n");
        evaluate("record_fig4", times, observed, split, false, report);
        for (double phase : new double[]{.3, 1.7}) {
            var pure = Arrays.stream(times).map(t -> Math.sin(OMEGA * t + phase)).toArray();
            evaluate("pure_" + phase, times, pure, split, true, report);
        }
        var output = Path.of("target", "zenodo23121777", "results.tsv");
        Files.createDirectories(output.getParent());
        Files.writeString(output, report, StandardCharsets.UTF_8);
    }

    private static void evaluate(String title, double[] times, double[] y, int split,
                                 boolean control, StringBuilder report) {
        var trainT = Arrays.copyOf(times, split);
        var trainY = Arrays.copyOf(y, split);
        var x = Arrays.stream(trainT).mapToObj(t -> new double[]{t}).toArray(double[][]::new);
        var model = RegelsucheDiscovery.discoverEquationsWithOptions(x, trainY, EquationSearchOptions.broadSearch())
                .best().orElseThrow().model();
        DoubleUnaryOperator predict = t -> model.predict(new double[]{t});
        var baseline = ExternalOscillatorReference.damped(trainT, trainY);
        var futureT = Arrays.copyOfRange(times, split, times.length);
        var futureY = Arrays.copyOfRange(y, split, y.length);
        double modelError = rmse(futureT, futureY, predict);
        double baselineError = rmse(futureT, futureY, baseline::predict);
        assertTrue(Double.isFinite(modelError) && Double.isFinite(baselineError));
        var gamma = model.signalComponent().map(component -> switch (component) {
            case SignalComponent.Damped damped -> damped.decayRate();
            case SignalComponent.DampedChirp chirp -> chirp.decayRate();
            default -> null;
        }).map(Object::toString).orElse("NA");
        String harmonics = "NA\tNA\tNA";
        if (control) {
            var amplitudes = ExternalOscillatorReference.harmonicAmplitudes(futureT, predict, OMEGA);
            int count = (int) Arrays.stream(amplitudes).filter(a -> a > .01).count();
            harmonics = String.format(Locale.ROOT, "%.9g\t%.9g\t%d", amplitudes[0], amplitudes[1], count);
            assertEquals(0, count, "A single analytic tone has no second or third harmonic");
            assertTrue(modelError < .01, "The selected waveform should reproduce the held-out pure tone");
            assertTrue(baselineError < .0001, "Independent sinusoidal control fit must reproduce the generated data");
        }
        report.append(String.format(Locale.ROOT, "%s\t%d\t%d\t%s\t%.9g\t%s\t%.9g\t%.9g\t%s\n", title, split,
                futureT.length, model.family(), modelError, gamma, baselineError, baseline.gamma(), harmonics));
    }

    private static double rmse(double[] time, double[] samples, DoubleUnaryOperator predict) {
        double sum = 0;
        for (int i = 0; i < time.length; i++) {
            double residual = predict.applyAsDouble(time[i]) - samples[i];
            sum += residual * residual;
        }
        return Math.sqrt(sum / time.length);
    }
}
