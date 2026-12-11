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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Frozen paired mechanism panel; explicitly enabled so ordinary qualification does not rerun a study. */
class NoiseAwareDynamicsStudyTest {
    private static final List<String> ARMS = List.of("velocity_legacy", "weak_ols", "covariance", "spectral", "sparse",
            "rollout", "shooting", "combined_weak", "combined");
    private static final ParticleDynamics.Options STRUCTURE = new ParticleDynamics.Options(
            new double[] {-1, 1}, new double[] {.1}, 16, 64, .02, true, false, true);

    @Test
    @EnabledIfSystemProperty(named = "dynamics.study", matches = "true")
    void pairedComponentAndCombinedAblations() throws IOException {
        Path output = Path.of(System.getProperty("dynamics.study.output", "target/noise-aware-dynamics-study"));
        Files.createDirectories(output);
        var rows = new ArrayList<String>();
        rows.add("family\tseed\tposition_sigma\tarm\texternal_mse\tradial_power\tsource_weights\tparameters\tcandidates"
                + "\tselected_gls_iterations\tmaximum_row_correlation\tselection_steps\tshooting_steps\tshooting_failures\tstatus\tmilliseconds");
        for (String family : List.of("mobile_harmonic", "sparse_source", "nonlinear_mass"))
            for (long seed : new long[] {20261220, 20261221}) for (double noise : new double[] {0, .01}) {
                var fitting = List.of(observed(family, seed * 100 + 1, noise, 49), observed(family, seed * 100 + 2, noise, 49));
                var selection = List.of(observed(family, seed * 100 + 3, noise, 49));
                // This clean trajectory is only consumed after each fit and selection are complete.
                var external = truth(family, seed * 100 + 4, 97);
                for (String arm : ARMS) {
                    long begin = System.nanoTime();
                    var measurement = measure(arm, noise, fitting, selection, external);
                    double milliseconds = (System.nanoTime() - begin) / 1e6;
                    rows.add(String.format(Locale.ROOT, "%s\t%d\t%.8g\t%s\t%.12g\t%.8g\t%s\t%d\t%d\t%d\t%.12g\t%d\t%d\t%d\t%s\t%.3f",
                            family, seed, noise, arm, measurement.error, measurement.power, measurement.sources,
                            measurement.parameters, measurement.candidates, measurement.iterations, measurement.correlation,
                            measurement.selectionSteps, measurement.shootingSteps, measurement.shootingFailures, measurement.status, milliseconds));
                }
                Files.write(output.resolve("paired-results.tsv"), rows, StandardCharsets.UTF_8);
            }
        assertEquals(109, rows.size());
    }

    private record Measurement(double error, double power, String sources, int parameters, int candidates,
                               int iterations, double correlation, long selectionSteps, long shootingSteps,
                               int shootingFailures, String status) {}

    private static Measurement measure(String arm, double noise, List<ParticleDynamics.Trajectory> fitting,
                                       List<ParticleDynamics.Trajectory> selection, ParticleDynamics.Trajectory external) {
        if (arm.equals("velocity_legacy")) {
            var old = new ParticleDynamics.Options(STRUCTURE.radialPowers(), STRUCTURE.softenings(), 16, 64, .02, true, false, false);
            var result = ParticleDynamics.fit(fitting, old);
            if (result.isEmpty()) return missing("NO_IDENTIFIABLE_CANDIDATE", 0, 0, 0, 0);
            var value = result.orElseThrow();
            return new Measurement(error(value.law(), external), value.law().radialPower(), Arrays.toString(value.law().sourceWeights()),
                    value.fittedParameters(), value.examinedCandidates(), 0, 0, 0, 0, 0, "COMPLETE");
        }
        var options = NoiseAwareParticleDynamics.Options.defaults(STRUCTURE, noise).withCovariance(false)
                .withSelection(NoiseAwareParticleDynamics.Selection.WEAK_BALANCE);
        if (arm.equals("covariance") || arm.startsWith("combined")) options = options.withCovariance(true);
        if (arm.equals("spectral") || arm.startsWith("combined")) options = options.withSpectral(1);
        if (arm.equals("sparse") || arm.startsWith("combined")) options = options.withSparseSources(1, fitting.get(0).masses().length);
        if (arm.equals("rollout") || arm.startsWith("combined")) options = options.withSelection(NoiseAwareParticleDynamics.Selection.ROLLOUT);
        if (arm.equals("shooting") || arm.equals("combined")) options = options.withRefinement(
                new NoiseAwareParticleDynamics.Refinement(24, MultipleShooting.Options.defaults(), 10, 100));
        var result = ParticleDynamics.fit(fitting, selection, options);
        var diagnostics = result.diagnostics();
        if (result.selected().isEmpty()) return missing(result.status().name(), diagnostics.examinedCandidates(),
                diagnostics.rolloutSteps(), diagnostics.refinementSteps(), diagnostics.refinementFailures());
        var value = result.selected().orElseThrow();
        return new Measurement(error(value.law(), external), value.law().radialPower(), Arrays.toString(value.law().sourceWeights()),
                value.fittedParameters(), diagnostics.examinedCandidates(), value.regression().diagnostics().iterations(),
                value.regression().diagnostics().maximumCorrelation(), diagnostics.rolloutSteps(), diagnostics.refinementSteps(),
                diagnostics.refinementFailures(), result.status().name());
    }

    private static Measurement missing(String status, int candidates, long selectionSteps, long shootingSteps, int failures) {
        return new Measurement(Double.POSITIVE_INFINITY, Double.NaN, "[]", 0, candidates, 0, 0, selectionSteps, shootingSteps, failures, status);
    }

    private static double error(ParticleDynamics.Law law, ParticleDynamics.Trajectory external) {
        var result = NoiseAwareParticleDynamics.selectRollouts(List.of(law), List.of(external),
                new NoiseAwareParticleDynamics.RolloutOptions(.002, 1_000_000, false));
        return result.errors()[0];
    }

    private static ParticleDynamics.Trajectory truth(String family, long seed, int samples) {
        return switch (family) {
            case "mobile_harmonic" -> ParticleDynamicsTest.harmonic(new Random(seed), 4, samples);
            case "sparse_source" -> NoiseAwareParticleDynamicsTest.anchored(seed, 0, samples);
            case "nonlinear_mass" -> ParticleDynamicsTest.nonlinear(new Random(seed), samples);
            default -> throw new IllegalArgumentException("unknown study family");
        };
    }

    private static ParticleDynamics.Trajectory observed(String family, long seed, double sigma, int samples) {
        var clean = truth(family, seed, samples);
        var positions = clean.positions();
        var velocities = clean.velocities();
        var random = new Random(seed + 10_000_000);
        for (int k = 0; k < samples; k++) for (int p = 0; p < positions[k].length; p++) for (int a = 0; a < positions[k][p].length; a++) {
            positions[k][p][a] += sigma * random.nextGaussian();
            velocities[k][p][a] += 5 * sigma * random.nextGaussian();
        }
        return new ParticleDynamics.Trajectory(clean.times(), positions, velocities, clean.masses());
    }
}
