package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.OscillatorBalance;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;
import de.regelsuche.math.algorithms.scientific.SinusoidalExcitation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class OscillatorStudyTest {
    private static final SinusoidalExcitation.State REST = new SinusoidalExcitation.State(0, 0);

    private record Observation(double amplitude, int direction, OscillatorBalance.Period period) {}

    private static List<Observation> read(Path file) throws Exception {
        var result = new ArrayList<Observation>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            double[] row =
                    Arrays.stream(line.split("\t")).mapToDouble(Double::parseDouble).toArray();
            double[] y = Arrays.copyOfRange(row, 3, row.length), u = new double[y.length];
            for (int i = 0; i < u.length; i++) u[i] = row[0] * Math.cos(2 * Math.PI * i / u.length);
            result.add(
                    new Observation(
                            row[0], (int) row[1], new OscillatorBalance.Period(row[2], u, y)));
        }
        return result;
    }

    @Test
    void inputOnlyPredictionAndDegenerateCandidates() {
        double[] coefficients = {.2, .4, .6, .5};
        var shape = new PolynomialFeedback.Shape(1, 0, 1, true);
        var model = new PolynomialFeedback.Model(shape, coefficients);
        coefficients[1] = 900;
        double[] u = new double[301];
        for (int i = 0; i < u.length; i++) u[i] = Math.cos(.23 * i) + .6 * Math.sin(.53 * i);
        double[] y = model.simulate(u, new double[] {.1});
        for (int i = 1; i < u.length; i++)
            assertEquals(.2 + .4 * u[i] + .6 * y[i - 1], y[i] + .5 * Math.pow(y[i], 3), 1e-11);
        var fit =
                RegelsucheDiscovery.discoverFeedbackLaw(u, y, 180, 10, List.of(shape), 0)
                        .orElseThrow();
        assertTrue(fit.validationRmse() < 1e-12);
        assertTrue(PolynomialFeedback.fit(new double[20], new double[20], shape).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> model.simulate(u, new double[0]));
        assertTrue(RegelsucheDiscovery.discoverOscillatorLaw(List.of(), true, true).isEmpty());
    }

    @Test
    void harmonicBalanceAndUninformativeExcitation() {
        int n = 128;
        List<OscillatorBalance.Period> periods = new ArrayList<>();
        for (double w : List.of(.9, 1.2, 1.4)) {
            double[] u = new double[n], y = new double[n];
            for (int j = 0; j < n; j++) {
                double t = 2 * Math.PI * j / n;
                y[j] = Math.cos(t) + .12 * Math.sin(3 * t);
                double velocity = w * (-Math.sin(t) + .36 * Math.cos(3 * t));
                double accel = w * w * (-Math.cos(t) - 1.08 * Math.sin(3 * t));
                u[j] = accel + .08 * velocity + 1.1 * y[j] + 1.3 * Math.pow(y[j], 3);
            }
            periods.add(new OscillatorBalance.Period(w, u, y));
        }
        var law = RegelsucheDiscovery.discoverOscillatorLaw(periods, true, true).orElseThrow();
        assertEquals(.08, law.damping(), 1e-9);
        assertEquals(1.3, law.cubic(), 1e-9);
        var drive = new SinusoidalExcitation.Drive(.1, 1, 30, 64);
        assertTrue(
                RegelsucheDiscovery.planOscillatorMeasurement(law, law, List.of(drive), REST, .01)
                        .isEmpty());
    }

    @Test
    @EnabledIfSystemProperty(named = "oscillatorSweep", matches = ".+")
    void extrapolateIndependentDriveSweepsAndChooseMeasurement() throws Exception {
        List<Observation> rows = read(Path.of(System.getProperty("oscillatorSweep")));
        var train =
                rows.stream()
                        .filter(o -> o.amplitude == .12 || o.amplitude == .30)
                        .map(Observation::period)
                        .toList();
        assertEquals(92, train.size());
        List<String> details = new ArrayList<>();
        details.add(
                "model\tdrive\tdirection\tomega\tmeasured_amp\tpredicted_amp\tmeasured_phase"
                    + "\tpredicted_phase");
        List<String> laws = new ArrayList<>();
        laws.add("model\tdamping\tstiffness\tcubic\tgain");
        var models =
                List.of(
                        RegelsucheDiscovery.discoverOscillatorLaw(train, false, false)
                                .orElseThrow(),
                        RegelsucheDiscovery.discoverOscillatorLaw(train, true, false).orElseThrow(),
                        RegelsucheDiscovery.discoverOscillatorLaw(train, true, true).orElseThrow());
        var names = List.of("linear", "cubic_fundamental", "cubic_joint");
        for (int k = 0; k < models.size(); k++) {
            var law = models.get(k);
            laws.add(
                    names.get(k)
                            + "\t"
                            + law.damping()
                            + "\t"
                            + law.stiffness()
                            + "\t"
                            + law.cubic()
                            + "\t"
                            + law.gain());
            for (double amplitude : List.of(.18, .22))
                for (int dir : List.of(1, -1)) {
                    var state = REST;
                    for (var o : rows)
                        if (o.amplitude == amplitude && o.direction == dir) {
                            var drive =
                                    new SinusoidalExcitation.Drive(
                                            amplitude, o.period.omega(), 40, 128);
                            var predicted =
                                    RegelsucheDiscovery.predictOscillator(law, drive, state).orElseThrow();
                            state = predicted.end();
                            double[] measured = harmonic(o.period.output());
                            details.add(
                                    names.get(k)
                                            + "\t"
                                            + amplitude
                                            + "\t"
                                            + dir
                                            + "\t"
                                            + o.period.omega()
                                            + "\t"
                                            + measured[0]
                                            + "\t"
                                            + predicted.amplitude()
                                            + "\t"
                                            + measured[1]
                                            + "\t"
                                            + predicted.phase());
                        }
                }
        }
        assertEquals(277, details.size());
        Path folder = Path.of(System.getProperty("oscillatorReport", "target/oscillator-sweep"));
        Files.createDirectories(folder);
        Files.write(folder.resolve("sweeps.tsv"), details, StandardCharsets.UTF_8);
        Files.write(folder.resolve("laws.tsv"), laws, StandardCharsets.UTF_8);
        active(models.get(0), models.get(2), folder);
    }

    private static double[] harmonic(double[] signal) {
        double x = 0, y = 0;
        for (int i = 0; i < signal.length; i++) {
            double phase = 2 * Math.PI * i / signal.length;
            x += signal[i] * Math.cos(phase);
            y -= signal[i] * Math.sin(phase);
        }
        return new double[] {2 * Math.hypot(x, y) / signal.length, Math.atan2(y, x)};
    }

    private static void active(
            OscillatorBalance.Law linear, OscillatorBalance.Law cubic, Path folder)
            throws Exception {
        List<Observation> rows = read(Path.of(System.getProperty("oscillatorActive")));
        List<SinusoidalExcitation.Drive> drives =
                rows.stream()
                        .map(
                                o ->
                                        new SinusoidalExcitation.Drive(
                                                o.amplitude, o.period.omega(), 40, 128))
                        .toList();
        double tolerance = .04;
        var chosen =
                RegelsucheDiscovery.planOscillatorMeasurement(
                                linear, cubic, drives, REST, tolerance)
                        .orElseThrow();
        List<String> report = new ArrayList<>();
        report.add("drive\tlinear\tcubic\tmeasured\tchosen\tidentified_at_absolute_error_0.04");
        for (int i = 0; i < drives.size(); i++) {
            double a =
                    RegelsucheDiscovery.predictOscillator(linear, drives.get(i), REST)
                            .orElseThrow()
                            .amplitude();
            double b =
                    RegelsucheDiscovery.predictOscillator(cubic, drives.get(i), REST)
                            .orElseThrow()
                            .amplitude();
            double measured = harmonic(rows.get(i).period.output())[0];
            boolean correct =
                    Math.abs(a - measured) > tolerance && Math.abs(b - measured) <= tolerance;
            report.add(
                    rows.get(i).amplitude
                            + "\t"
                            + a
                            + "\t"
                            + b
                            + "\t"
                            + measured
                            + "\t"
                            + (chosen.index() == i)
                            + "\t"
                            + correct);
        }
        Files.write(folder.resolve("active.tsv"), report, StandardCharsets.UTF_8);
    }
}
