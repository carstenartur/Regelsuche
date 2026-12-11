package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Constructed study only. Truth structures are never passed to discovery. */
@EnabledIfSystemProperty(named = "capability.hinge.study", matches = "true")
class AdditiveKnotStudyTest {
    private static final EquationCandidateBudget BUDGET =
            new EquationCandidateBudget(768, 127, 16, 24, 30, 20_000_000, 32, 6, 4721);
    private static final String[] FAMILIES = {"one_knot", "two_knots", "additive_two_axes", "hinge_product",
        "gaussian_pulse", "wave_packet", "jump", "lazy_root", "affine", "quadratic", "stationary", "noise"};

    private record Case(int family, double[] parameters, double[][] trainX, double[] trainY,
                        double[][] innerX, double[] innerY, double[][] outerX, double[] outerY) {}
    private record Score(double inner, double outer, int nonfinite) {
        double maximum() { return Math.max(inner, outer); }
    }

    @Test void compareFrozenFamilies() throws IOException {
        boolean confirmation = System.getProperty("capability.hinge.phase", "development").equals("confirmation");
        long[] seeds = confirmation ? new long[]{61331, 61417} : new long[]{61103, 61141};
        var lines = new ArrayList<String>();
        var details = new ArrayList<String>();
        details.add("family\tseed\tnoise\tarm\tselected_complexity\tselected_parameters\tselected_inner\tselected_outer\texpression");
        lines.add("family\tseed\tnoise\tarm\tselected_inner\tselected_outer\toracle\tnonfinite\tcandidates"
                + "\tcommon_nodes\tpreprocessing_work\tqr_fits\tprovider_termination\tdiagnostic_fit\twall_nanos\texpression");
        for (int family = 0; family < FAMILIES.length; family++) {
            for (long seed : seeds) for (double noise : new double[]{0, .01}) {
                var sample = sample(family, seed, noise);
                String diagnostic = diagnostic(sample);
                lines.add(run(sample, seed, noise, false, diagnostic, details));
                lines.add(run(sample, seed, noise, true, diagnostic, details));
            }
        }
        Path output = Path.of(System.getProperty("capability.hinge.output", "target/additive-knot-study.tsv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, lines, StandardCharsets.UTF_8);
        Path companion = output.resolveSibling(output.getFileName() + ".complexity.tsv");
        Files.write(companion, details, StandardCharsets.UTF_8);
        assertEquals(97, lines.size());
        assertEquals(97, details.size());
    }

    private static String run(Case sample, long seed, double noise, boolean added, String diagnostic, List<String> details) {
        var work = new ArrayList<AdditiveKnotCandidates.Result>();
        EquationCandidateProvider recording = new EquationCandidateProvider() {
            @Override public String id() { return "additive_knots"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                var result = new AdditiveKnotCandidates().analyze(context);
                work.add(result);
                return result.proposals();
            }
        };
        long start = System.nanoTime();
        var result = ScientificEquationSearch.discoverWithOptions(sample.trainX(), sample.trainY(),
                EquationSearchOptions.broadSearch().withSearchDiagnostics(),
                added ? List.of(recording) : List.of(), BUDGET);
        long elapsed = System.nanoTime() - start;
        var selected = result.best();
        var score = selected.map(r -> score(r.model(), sample)).orElse(new Score(Double.POSITIVE_INFINITY,
                Double.POSITIVE_INFINITY, sample.innerX().length + sample.outerX().length));
        double oracle = result.ranked().stream().mapToDouble(r -> score(r.model(), sample).maximum()).min()
                .orElse(Double.POSITIVE_INFINITY);
        long nodes = result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
        var provider = work.isEmpty() ? null : work.getFirst();
        details.add(String.format(Locale.ROOT, "%s\t%d\t%s\t%s\t%d\t%d\t%.17g\t%.17g\t%s",
                FAMILIES[sample.family()], seed, noise, added ? "additive_knots" : "broad",
                selected.map(r -> r.model().complexity()).orElse(-1),
                selected.map(r -> r.model().fittedParameterCount()).orElse(-1), score.inner(), score.outer(),
                selected.map(r -> r.model().expression()).orElse("EMPTY")));
        return String.format(Locale.ROOT, "%s\t%d\t%s\t%s\t%.17g\t%.17g\t%.17g\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%d\t%s",
                FAMILIES[sample.family()], seed, noise, added ? "additive_knots" : "broad", score.inner(), score.outer(),
                oracle, score.nonfinite(), result.ranked().size(), nodes, provider == null ? 0 : provider.preprocessingWork(),
                provider == null ? 0 : provider.qrFits(), provider == null ? "NONE" : provider.termination(), diagnostic,
                elapsed, selected.map(r -> r.model().expression()).orElse("EMPTY"));
    }

    private static Case sample(int family, long seed, double noise) {
        var random = new SplittableRandom(seed + family * 1009L);
        double[] p = {random.nextDouble(-.6, -.2), random.nextDouble(.3, .7), random.nextDouble(1.1, 1.7),
            random.nextDouble(4.5, 6.5)};
        int dimensions = family == 2 ? 3 : family == 3 ? 2 : 1;
        var x = rows(160, dimensions, 1.5, random);
        var y = values(family, p, x, random);
        double sd = Math.sqrt(variance(y) / y.length);
        for (int i = 0; i < y.length; i++) y[i] += noise * sd * gaussian(random);
        var inner = rows(192, dimensions, 1.5, random);
        var outer = rows(192, dimensions, 2.25, random);
        return new Case(family, p, x, y, inner, values(family, p, inner, random),
                outer, values(family, p, outer, random));
    }

    private static double[][] rows(int count, int dimensions, double range, SplittableRandom random) {
        var x = new double[count][dimensions];
        for (var row : x) for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(-range, range);
        return x;
    }

    private static double[] values(int family, double[] p, double[][] x, SplittableRandom random) {
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            double t = x[i][0];
            y[i] = switch (family) {
                case 0 -> .6 + .2 * t + p[2] * Math.abs(t - p[0]);
                case 1 -> -.4 + .3 * t + p[2] * Math.abs(t - p[0]) - .8 * Math.abs(t - p[1]);
                case 2 -> .2 + .1 * t - .2 * x[i][1] + p[2] * Math.abs(t - p[0]) + 1.4 * Math.abs(x[i][1] - p[1]);
                case 3 -> .1 + p[2] * Math.max(0, t - p[0]) * Math.max(0, x[i][1] - p[1]);
                case 4 -> .2 + .1 * t + p[2] * Math.exp(-Math.pow((t - p[0]) / .24, 2));
                case 5 -> .2 + p[2] * Math.exp(-Math.pow((t - p[0]) / .45, 2)) * Math.cos(3 * p[3] * (t - p[0]));
                case 6 -> t < p[0] ? .4 + .2 * t : 2.1 - .6 * t;
                case 7 -> t >= 0 ? Math.sqrt(t) : -.7 * Math.sqrt(-t);
                case 8 -> .2 + p[2] * t;
                case 9 -> .4 + .3 * t + p[2] * t * t;
                case 10 -> .4 + .1 * t + p[2] * Math.cos(p[3] * t + .2);
                case 11 -> gaussian(random);
                default -> throw new IllegalArgumentException("unknown study family");
            };
        }
        return y;
    }

    private static double gaussian(SplittableRandom random) {
        return Math.sqrt(-2 * Math.log(Math.max(Double.MIN_VALUE, random.nextDouble())))
                * Math.cos(2 * Math.PI * random.nextDouble());
    }

    private static Score score(EquationModel model, Case sample) {
        int nonfinite = 0;
        for (var row : sample.innerX()) if (!Double.isFinite(model.predict(row))) nonfinite++;
        for (var row : sample.outerX()) if (!Double.isFinite(model.predict(row))) nonfinite++;
        return new Score(nmse(model::predict, sample.innerX(), sample.innerY()),
                nmse(model::predict, sample.outerX(), sample.outerY()), nonfinite);
    }

    private static double nmse(ToDoubleFunction<double[]> f, double[][] x, double[] y) {
        double error = 0;
        for (int i = 0; i < y.length; i++) {
            double prediction = f.applyAsDouble(x[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            double delta = prediction - y[i];
            error += delta * delta;
        }
        double denominator = variance(y);
        return denominator == 0 ? error == 0 ? 0 : Double.POSITIVE_INFINITY : error / denominator;
    }

    private static double variance(double[] y) {
        double mean = 0, result = 0;
        for (double v : y) mean += v / y.length;
        for (double v : y) result += (v - mean) * (v - mean);
        return result;
    }

    private static String diagnostic(Case sample) {
        Optional<ScientificFormula> structure = diagnosticStructure(sample.family(), sample.parameters());
        if (structure.isEmpty()) return "NOT_RUN";
        int[] fitRows = ValidationDesign.split(sample.trainX())[0];
        var x = new double[fitRows.length][];
        var y = new double[fitRows.length];
        for (int i = 0; i < fitRows.length; i++) { x[i] = sample.trainX()[fitRows[i]]; y[i] = sample.trainY()[fitRows[i]]; }
        var fitted = ScientificFormulaFit.fit(structure.orElseThrow(), x, y, BUDGET);
        return fitted.model().map(model -> score(model, sample).maximum() <= 1e-3 ? "PASS" : "FAIL")
                .orElse("NO_FIT_" + fitted.status());
    }

    private static Optional<ScientificFormula> diagnosticStructure(int family, double[] p) {
        var x = input(0);
        var kink1 = x.subtract(literal(p[0] + .18)).abs();
        return switch (family) {
            case 0 -> Optional.of(x.add(kink1));
            case 1 -> Optional.of(x.add(kink1).add(x.subtract(literal(p[1] - .14)).abs()));
            case 2 -> Optional.of(x.add(input(1)).add(kink1).add(input(1).subtract(literal(p[1] - .14)).abs()));
            case 8 -> Optional.of(x);
            case 9 -> Optional.of(x.add(x.pow(literal(2))));
            case 10 -> Optional.of(x.add(literal(.9 * p[3]).multiply(x).add(literal(.3)).cos()));
            default -> Optional.empty();
        };
    }
}
