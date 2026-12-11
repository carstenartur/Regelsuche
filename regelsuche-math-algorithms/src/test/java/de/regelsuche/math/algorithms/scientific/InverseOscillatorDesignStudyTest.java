package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed paired control-design qualification; no tuning or success-threshold changes during a run. */
@EnabledIfSystemProperty(named = "regelsuche.inverse.study", matches = "true")
class InverseOscillatorDesignStudyTest {
    private static final String PROTOCOL_SHA256 = "9dac58af880882c5b0bb873763f437ac2863a85b5e986e495bb5ccf8784e6c2d";
    private static final int KNOTS = 9;
    private static final double ERROR_TARGET = 1e-5;
    private static final double[] NO_PARAMETERS = new double[0];
    private static final MultipleShooting.Options FIT = new MultipleShooting.Options(
        80, 5_000, 32, 1_024, 2_000_000, .01, 1e4, 1e-8, 1e-5, 1e-12);
    private static final MultipleShooting.Options VALIDATE = new MultipleShooting.Options(
        1, 1, 32, 1_024, 10_000, .002, 1e4, 1e-8, 1e-5, 1e-12);
    private static final InverseOscillatorDesign.Options INVERSE = new InverseOscillatorDesign.Options(
        KNOTS, 2_304, new BoundedAffineProjection.Options(256, 1e-11, 1e-11));

    private record Case(String id, DoubleUnaryOperator displacement, DoubleUnaryOperator velocity,
                        DoubleUnaryOperator acceleration, DoubleUnaryOperator damping,
                        DoubleUnaryOperator stiffness, boolean varyingDamping) {
        double forcing(double time) {
            return acceleration.applyAsDouble(time) + damping.applyAsDouble(time) * velocity.applyAsDouble(time)
                + stiffness.applyAsDouble(time) * displacement.applyAsDouble(time);
        }
        double[] initial() { return new double[] {displacement.applyAsDouble(0), velocity.applyAsDouble(0)}; }
    }

    private record Row(String id, String kind, String arm, String designStatus, String validationStatus,
                       double fitRms, double denseRms, boolean passes, int fitEvaluations, int validationEvaluations,
                       long fitSteps, long validationSteps, int projectionEvaluations, double maximumPointResidual) {
        int forwardEvaluations() { return fitEvaluations + validationEvaluations; }
        String csv() {
            return String.format(Locale.ROOT, "%s,%s,%s,%s,%s,%s,%.17g,%.17g,%s,%d,%d,%d,%d,%d,%d,%.17g",
                PROTOCOL_SHA256, id, kind, arm, designStatus, validationStatus, fitRms, denseRms, passes,
                fitEvaluations, validationEvaluations, forwardEvaluations(), fitSteps, validationSteps,
                projectionEvaluations, maximumPointResidual);
        }
    }

    @Test
    void frozenSixCasePanelAndNegativeControls() throws IOException, NoSuchAlgorithmException {
        verifyFrozenProtocol();
        var rows = new ArrayList<Row>();
        for (var item : panel()) {
            var baseline = baseline(item);
            var inverse = inverse(item);
            rows.add(baseline);
            rows.add(inverse);
            System.out.printf(Locale.ROOT, "INVERSE_PAIR,%s,%s,%s,%d,%d,%.9g,%.9g%n", item.id(),
                baseline.passes(), inverse.passes(), baseline.forwardEvaluations(), inverse.forwardEvaluations(),
                baseline.denseRms(), inverse.denseRms());
        }
        Row unreachable = negativeControl(true);
        Row inconsistent = negativeControl(false);
        rows.add(unreachable);
        rows.add(inconsistent);
        write(rows);
        assertEquals("INFEASIBLE", unreachable.designStatus());
        assertEquals(0, unreachable.validationEvaluations());
        assertEquals("FEASIBLE", inconsistent.designStatus());
        assertFalse(inconsistent.passes());
        assertTrue(inconsistent.denseRms() > .1);
        // Accuracy outcomes of the six research cases are reported, never made into a post-hoc acceptance filter.
        assertEquals(14, rows.size());
    }

    private static List<Case> panel() {
        return List.of(
            new Case("polynomial-stiffness", t -> 1 + .15 * t + .04 * t * t, t -> .15 + .08 * t,
                t -> .08, t -> .4, t -> 2 + .25 * t, false),
            new Case("sine-stiffness", t -> 1 + .2 * Math.sin(1.3 * t), t -> .26 * Math.cos(1.3 * t),
                t -> -.338 * Math.sin(1.3 * t), t -> .3, t -> 2.2 - .15 * t, false),
            new Case("exponential-offset-stiffness", t -> .5 + Math.exp(-.2 * t), t -> -.2 * Math.exp(-.2 * t),
                t -> .04 * Math.exp(-.2 * t), t -> .6, t -> 1.5 + .2 * t, false),
            new Case("cosine-stiffness", t -> 1 + .1 * Math.cos(2 * t), t -> -.2 * Math.sin(2 * t),
                t -> -.4 * Math.cos(2 * t), t -> .2, t -> 3 - .25 * t, false),
            new Case("decay-increasing-damping", t -> Math.exp(-.5 * t), t -> -.5 * Math.exp(-.5 * t),
                t -> .25 * Math.exp(-.5 * t), t -> .4 + .2 * t, t -> 2, true),
            new Case("decay-decreasing-damping", t -> Math.exp(-.3 * t), t -> -.3 * Math.exp(-.3 * t),
                t -> .09 * Math.exp(-.3 * t), t -> .8 - .2 * t, t -> 2, true));
    }

    private static Row baseline(Case item) {
        double[] seed = new double[KNOTS];
        Arrays.fill(seed, item.varyingDamping() ? .5 : 2);
        var bounds = MultipleShooting.Bounds.uniform(KNOTS, item.varyingDamping() ? .1 : .5,
            item.varyingDamping() ? 1.5 : 4);
        var problem = problem(new ParameterizedSchedule(item), item.displacement(), item.initial(),
            129, seed, bounds);
        var fit = MultipleShooting.fit(problem, FIT);
        if (fit.estimate().isEmpty()) {
            return new Row(item.id(), "paired", "simulation", fit.status().name(), "UNAVAILABLE",
                Double.NaN, Double.NaN, false, fit.evaluations(), 0, fit.integrationSteps(), 0, 0, Double.NaN);
        }
        var estimate = fit.estimate().orElseThrow();
        var validation = evaluate(schedule(item, estimate.parameters()), item::forcing,
            item.displacement(), item.initial());
        double rms = validation.estimate().map(MultipleShooting.Estimate::observationRms).orElse(Double.NaN);
        return new Row(item.id(), "paired", "simulation", fit.status().name(), validation.status().name(),
            estimate.observationRms(), rms, passes(validation, rms), fit.evaluations(), validation.evaluations(),
            fit.integrationSteps(), validation.integrationSteps(), 0, Double.NaN);
    }

    private static Row inverse(Case item) {
        var samples = new ArrayList<InverseOscillatorDesign.Sample>();
        for (double t : times(KNOTS)) {
            samples.add(new InverseOscillatorDesign.Sample(t, item.displacement().applyAsDouble(t),
                item.velocity().applyAsDouble(t), item.acceleration().applyAsDouble(t), item.forcing(t)));
        }
        double fixed = item.varyingDamping() ? item.stiffness().applyAsDouble(0) : item.damping().applyAsDouble(0);
        var bounds = item.varyingDamping()
            ? new MultipleShooting.Bounds(new double[] {.1, fixed}, new double[] {1.5, fixed})
            : new MultipleShooting.Bounds(new double[] {fixed, .5}, new double[] {fixed, 4});
        var nominal = item.varyingDamping() ? new InverseOscillatorDesign.Control(.5, fixed)
            : new InverseOscillatorDesign.Control(fixed, 2);
        var result = InverseOscillatorDesign.design(new InverseOscillatorDesign.Problem(samples, bounds, nominal,
            new InverseOscillatorDesign.Control(1, 1)), INVERSE);
        return inverseRow(item.id(), "paired", result, item::forcing, item.displacement(), item.initial());
    }

    private static Row negativeControl(boolean unreachable) {
        DoubleUnaryOperator forcing = t -> .4 + (2 + .2 * t) * (1 + t);
        var samples = new ArrayList<InverseOscillatorDesign.Sample>();
        double[] knots = times(KNOTS);
        for (int i = 0; i < knots.length; i++) {
            double t = knots[i];
            samples.add(unreachable && i == 4 ? new InverseOscillatorDesign.Sample(t, 0, 0, 0, 1)
                : new InverseOscillatorDesign.Sample(t, 1 + t, unreachable ? 1 : 0, 0, forcing.applyAsDouble(t)));
        }
        var bounds = new MultipleShooting.Bounds(new double[] {.4, 1}, new double[] {.4, 4});
        var result = InverseOscillatorDesign.design(new InverseOscillatorDesign.Problem(samples, bounds,
            new InverseOscillatorDesign.Control(.4, 2), new InverseOscillatorDesign.Control(1, 1)), INVERSE);
        return inverseRow(unreachable ? "unreachable-row" : "inconsistent-derivatives", "negative-control", result,
            forcing, t -> 1 + t, new double[] {1, unreachable ? 1 : 0});
    }

    private static Row inverseRow(String id, String kind, InverseOscillatorDesign.Result result,
                                  DoubleUnaryOperator forcing, DoubleUnaryOperator target, double[] initial) {
        if (result.schedule().isEmpty()) {
            return new Row(id, kind, "inverse", result.status().name(), "UNAVAILABLE", Double.NaN, Double.NaN,
                false, 0, 0, 0, 0, result.projectionEvaluations(), result.maximumResidual());
        }
        var validation = evaluate(result.schedule().orElseThrow(), forcing, target, initial);
        double rms = validation.estimate().map(MultipleShooting.Estimate::observationRms).orElse(Double.NaN);
        return new Row(id, kind, "inverse", result.status().name(), validation.status().name(), Double.NaN,
            rms, passes(validation, rms), 0, validation.evaluations(), 0, validation.integrationSteps(),
            result.projectionEvaluations(), result.maximumResidual());
    }

    private static boolean passes(MultipleShooting.ForwardEvaluation validation, double rms) {
        return validation.status() == MultipleShooting.EvaluationStatus.EVALUATED && rms <= ERROR_TARGET;
    }

    private static MultipleShooting.ForwardEvaluation evaluate(InverseOscillatorDesign.Schedule schedule,
            DoubleUnaryOperator forcing, DoubleUnaryOperator target, double[] initial) {
        return MultipleShooting.evaluate(problem(schedule.model(forcing), target, initial, 513,
            NO_PARAMETERS, MultipleShooting.Bounds.uniform(0, 0, 0)), VALIDATE);
    }

    private static MultipleShooting.Problem problem(MultipleShooting.Model model, DoubleUnaryOperator target,
            double[] initial, int samples, double[] parameters, MultipleShooting.Bounds bounds) {
        double[] grid = times(samples);
        double[][] observations = new double[samples][1];
        for (int i = 0; i < samples; i++) observations[i][0] = target.applyAsDouble(grid[i]);
        var segment = new MultipleShooting.Segment(grid, observations, initial);
        return new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(List.of(segment))),
            parameters, bounds, new MultipleShooting.Bounds(initial, initial));
    }

    private static InverseOscillatorDesign.Schedule schedule(Case item, double[] parameters) {
        var controls = new ArrayList<InverseOscillatorDesign.Control>();
        for (double parameter : parameters) {
            controls.add(item.varyingDamping()
                ? new InverseOscillatorDesign.Control(parameter, item.stiffness().applyAsDouble(0))
                : new InverseOscillatorDesign.Control(item.damping().applyAsDouble(0), parameter));
        }
        return new InverseOscillatorDesign.Schedule(times(KNOTS), controls);
    }

    /** Reuses the production schedule interpolation and model; caches only a deterministic parameter conversion. */
    private static final class ParameterizedSchedule implements MultipleShooting.Model {
        private final Case item;
        private double[] previous;
        private MultipleShooting.Model current;
        ParameterizedSchedule(Case item) { this.item = item; }
        @Override public int stateDimension() { return 2; }
        @Override public int parameterDimension() { return KNOTS; }
        @Override public int outputDimension() { return 1; }
        @Override public double[] derivative(double time, double[] state, double[] parameters) {
            if (!Arrays.equals(previous, parameters)) {
                previous = parameters.clone();
                current = schedule(item, parameters).model(item::forcing);
            }
            return current.derivative(time, state, NO_PARAMETERS);
        }
        @Override public double[] output(double time, double[] state, double[] parameters) {
            return new double[] {state[0]};
        }
    }

    private static double[] times(int count) {
        double[] result = new double[count];
        for (int i = 0; i < count; i++) result[i] = 2.0 * i / (count - 1);
        return result;
    }

    private static void verifyFrozenProtocol() throws IOException, NoSuchAlgorithmException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.isRegularFile(root.resolve("AGENTS.md"))) root = root.getParent();
        if (root == null) throw new IOException("repository root unavailable");
        byte[] protocol = Files.readAllBytes(root.resolve("docs/research/inverse-control-design/PROTOCOL.md"));
        String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(protocol));
        assertEquals(PROTOCOL_SHA256, actual, "Frozen protocol changed; do not overwrite the original study contract");
    }

    private static void write(List<Row> rows) throws IOException {
        Path output = Path.of(System.getProperty("regelsuche.inverse.study.output",
            "target/inverse-control-design-results.csv")).toAbsolutePath();
        Files.createDirectories(output.getParent());
        var lines = new ArrayList<String>();
        lines.add("protocol_sha256,case,kind,arm,design_status,validation_status,fit_rms,dense_rms,meets_1e_5,"
            + "fit_forward_evaluations,validation_forward_evaluations,total_forward_evaluations,fit_integration_steps,"
            + "validation_integration_steps,projection_evaluations,maximum_point_residual");
        rows.forEach(row -> lines.add(row.csv()));
        Files.write(output, lines, StandardCharsets.UTF_8);
        System.out.println("INVERSE_STUDY_CSV," + output);
    }
}
