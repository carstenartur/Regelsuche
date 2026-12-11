package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Explicit Maven experiment; never runs in ordinary regression qualification. */
@EnabledIfSystemProperty(named = "regelsuche.modulation.study", matches = "true")
class PolynomialModulationStudyTest {
    private static final String[] FAMILIES = {"quadratic_envelope_cubic", "linear_envelope_quartic", "two_separated_polynomial",
            "two_unequal_modulated", "changed_units", "nonpolynomial_periodic_phase", "nonpolynomial_exponential_phase",
            "crossing_frequencies", "near_modes", "stationary_control", "linear_chirp_control", "polynomial_control", "noise_control"};
    private record Data(double[][] x, double[] y, double[][] inside, double[] yi, double[][] outside, double[] yo) {}
    private record Score(double inside, double outside, int nonfinite) {
        double maximum() { return Math.max(inside, outside); }
    }

    private record StudyOutput(Path resultsFile, Path metadataFile, List<String> lines, List<String> details) {}

    @Test void runFrozenPairedConfirmation() throws IOException {
        var output = studyOutput();
        for (String family : FAMILIES) for (long seed : new long[]{71827, 93491}) for (int noisy = 0; noisy <= 1; noisy++) {
            compareCase(family, seed, noisy, output);
        }
        assertEquals(105, output.lines().size());
    }

    private static StudyOutput studyOutput() throws IOException {
        Path output = Path.of(System.getProperty("regelsuche.modulation.output", "target/modulation-study.tsv"));
        if (output.getParent() != null) Files.createDirectories(output.getParent());
        Path metadata = System.getProperty("regelsuche.modulation.metadata") == null ? null
                : Path.of(System.getProperty("regelsuche.modulation.metadata"));
        if (metadata != null && metadata.getParent() != null) Files.createDirectories(metadata.getParent());
        var details = new ArrayList<String>();
        details.add("family\tseed\tnoise\tarm\tselected_complexity\tselected_parameters\tselected_inside\tselected_outside\tformula");
        var lines = new ArrayList<String>();
        lines.add("family\tseed\tnoise\tarm\tselected_inside\tselected_outside\tselected_success\tavailable_success\tbest_available\tnonfinite\tcandidates\tcommon_evaluations\tprovider_work\tprovider_fits\tprovider_systems\tprovider_windows\tprovider_stop\telapsed_ns\tformula");
        return new StudyOutput(output, metadata, lines, details);
    }

    private static void compareCase(String family, long seed, int noisy, StudyOutput output) throws IOException {
        Data data = data(family, seed, noisy == 1);
        for (String arm : new String[]{"broad", "broad_plus_modulation"}) {
            var provider = new PolynomialModulationCandidates();
            long start = System.nanoTime();
            var result = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(), EquationSearchOptions.broadSearch(),
                    arm.equals("broad") ? List.of() : List.of(provider), PolynomialModulationCandidatesTest.budget());
            long elapsed = System.nanoTime() - start;
            var selected = result.best().orElseThrow().model();
            Score selectedScore = score(selected, data);
            int passing = 0, nonfinite = 0;
            double best = Double.POSITIVE_INFINITY;
            for (var candidate : result.ranked()) {
                Score measured = score(candidate.model(), data);
                if (measured.maximum() <= 1e-3) passing++;
                nonfinite += measured.nonfinite();
                best = Math.min(best, measured.maximum());
            }
            long evaluations = result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
            var diagnostics = provider.lastResult().map(PolynomialModulationCandidates.Result::diagnostics).orElse(null);
            output.lines().add(String.join("\t", family, Long.toString(seed), Integer.toString(noisy), arm,
                    number(selectedScore.inside()), number(selectedScore.outside()), Boolean.toString(selectedScore.maximum() <= 1e-3),
                    Integer.toString(passing), number(best), Integer.toString(nonfinite), Integer.toString(result.ranked().size()),
                    Long.toString(evaluations), diagnostics == null ? "0" : Long.toString(diagnostics.workUnits()),
                    diagnostics == null ? "0" : Integer.toString(diagnostics.refinements()),
                    diagnostics == null ? "0" : Integer.toString(diagnostics.linearSystems()),
                    diagnostics == null ? "0" : Integer.toString(diagnostics.windows()), diagnostics == null ? "NONE" : diagnostics.termination().name(),
                    Long.toString(elapsed), selected.expression()));
            Files.write(output.resultsFile(), output.lines(), StandardCharsets.UTF_8);
            if (output.metadataFile() != null) {
                output.details().add(String.join("\t", family, Long.toString(seed), Integer.toString(noisy), arm,
                        Integer.toString(selected.complexity()), Integer.toString(selected.fittedParameterCount()),
                        number(selectedScore.inside()), number(selectedScore.outside()), selected.expression()));
                Files.write(output.metadataFile(), output.details(), StandardCharsets.UTF_8);
            }
        }
    }

    private static Data data(String family, long seed, boolean noisy) {
        Random coefficients = new Random(seed);
        double[] a = new double[16];
        for (int i = 0; i < a.length; i++) a[i] = .85 + .3 * coefficients.nextDouble();
        double phase = (2 * coefficients.nextDouble() - 1) * Math.PI;
        double intercept = .2 * coefficients.nextDouble() - .1, slope = .2 * coefficients.nextDouble() - .1;
        DoubleUnaryOperator raw = law(family, a, phase);
        boolean control = family.endsWith("control");
        DoubleUnaryOperator law = control ? raw : t -> intercept + slope * t + raw.applyAsDouble(t);
        Random coordinates = new Random(seed + 401);
        double[][] x = new double[192][1];
        double[] clean = new double[x.length];
        double origin = family.equals("changed_units") ? 1000 : 0;
        double scale = family.equals("changed_units") ? .02 : 1;
        Random noise = new Random(seed + 971 + (noisy ? 1 : 0));
        for (int i = 0; i < x.length; i++) {
            double t = i == 0 ? -1 : i == 1 ? 1 : 2 * coordinates.nextDouble() - 1;
            x[i][0] = origin + scale * t;
            clean[i] = family.equals("noise_control") ? noise.nextGaussian() : law.applyAsDouble(t);
        }
        double mean = Arrays.stream(clean).average().orElseThrow();
        double sd = Math.sqrt(Arrays.stream(clean).map(v -> (v - mean) * (v - mean)).average().orElseThrow());
        double[] y = clean.clone();
        if (noisy && !family.equals("noise_control")) for (int i = 0; i < y.length; i++) y[i] += .01 * sd * noise.nextGaussian();
        // A Fisher-Yates permutation is shared by the compared arms.
        for (int i = x.length - 1; i > 0; i--) {
            int j = coordinates.nextInt(i + 1);
            double[] row = x[i]; x[i] = x[j]; x[j] = row;
            double value = y[i]; y[i] = y[j]; y[j] = value;
        }
        double[][] inside = new double[128][1], outside = new double[128][1];
        double[] yi = new double[128], yo = new double[128];
        Random external = new Random(seed + 12347);
        for (int i = 0; i < inside.length; i++) {
            double ti = 2 * external.nextDouble() - 1, to = 1 + .35 * external.nextDouble();
            inside[i][0] = origin + scale * ti; outside[i][0] = origin + scale * to;
            yi[i] = family.equals("noise_control") ? external.nextGaussian() : law.applyAsDouble(ti);
            yo[i] = family.equals("noise_control") ? external.nextGaussian() : law.applyAsDouble(to);
        }
        return new Data(x, y, inside, yi, outside, yo);
    }

    private static DoubleUnaryOperator law(String family, double[] a, double p) {
        return switch (family) {
            case "quadratic_envelope_cubic", "changed_units" -> t -> a[0] * (1 + .25 * a[1] * t + .15 * a[2] * t * t)
                    * Math.cos(16 * a[3] * t + 2 * a[4] * t * t + 3 * a[5] * t * t * t + p);
            case "linear_envelope_quartic" -> t -> a[0] * (1 + .3 * a[1] * t)
                    * Math.cos(18 * a[2] * t - 2 * a[3] * t * t + 2 * a[4] * Math.pow(t, 4) + p);
            case "two_separated_polynomial" -> t -> a[0] * Math.cos(12 * a[1] * t + 1.1 * a[2] * t * t * t + p)
                    + .6 * a[3] * Math.cos(29 * a[4] * t - 2 * a[5] * t * t + .8 * a[6] * Math.pow(t, 4) - p);
            case "two_unequal_modulated" -> t -> a[0] * (1 + .2 * a[1] * t) * Math.cos(13 * a[2] * t + 1.4 * a[3] * t * t * t + p)
                    + .3 * a[4] * (1 - .15 * a[5] * t) * Math.cos(31 * a[6] * t + 1.1 * a[7] * t * t - p);
            case "nonpolynomial_periodic_phase" -> t -> a[0] * Math.cos(18 * a[1] * t + .8 * a[2] * Math.sin(2.4 * a[3] * t) + p);
            case "nonpolynomial_exponential_phase" -> t -> a[0] * Math.cos(8 * a[1] * Math.exp(.7 * a[2] * t) + p);
            case "crossing_frequencies" -> t -> a[0] * Math.cos(21 * a[1] * t + 6 * a[2] * t * t + p)
                    + .8 * a[3] * Math.cos(21 * a[4] * t - 6 * a[5] * t * t - p);
            case "near_modes" -> t -> a[0] * Math.cos(18 * a[1] * t + .6 * a[2] * t * t * t + p)
                    + .8 * a[3] * Math.cos(19 * a[4] * t + .7 * a[5] * t * t * t - p);
            case "stationary_control" -> t -> a[0] * Math.cos(17 * a[1] * t + p) + .5 * a[2] * Math.cos(25 * a[3] * t - p);
            case "linear_chirp_control" -> t -> a[0] * Math.exp(-.3 * a[1] * t) * Math.cos(18 * a[2] * t + 3 * a[3] * t * t + p);
            case "polynomial_control" -> t -> .6 * a[0] + .3 * a[1] * t - .2 * a[2] * t * t;
            case "noise_control" -> t -> 0;
            default -> throw new IllegalArgumentException(family);
        };
    }

    private static Score score(EquationModel model, Data data) {
        return new Score(nmse(model, data.inside(), data.yi()), nmse(model, data.outside(), data.yo()),
                (int) Arrays.stream(data.inside()).filter(x -> !Double.isFinite(model.predict(x))).count()
                + (int) Arrays.stream(data.outside()).filter(x -> !Double.isFinite(model.predict(x))).count());
    }

    private static double nmse(EquationModel model, double[][] x, double[] y) {
        double mean = Arrays.stream(y).average().orElseThrow();
        double variance = 0, sse = 0;
        for (int i = 0; i < y.length; i++) {
            double prediction = model.predict(x[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            double error = y[i] - prediction;
            sse += error * error;
            variance += (y[i] - mean) * (y[i] - mean);
        }
        return variance > 0 ? sse / variance : sse == 0 ? 0 : Double.POSITIVE_INFINITY;
    }

    private static String number(double value) { return String.format(Locale.ROOT, "%.17g", value); }
}
