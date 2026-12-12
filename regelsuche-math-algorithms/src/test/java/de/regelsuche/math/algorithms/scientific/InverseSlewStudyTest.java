package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed paired diagnostic; implementation correctness is independently covered in non-optional tests. */
@EnabledIfSystemProperty(named = "regelsuche.inverse.slew.study", matches = "true")
class InverseSlewStudyTest {
    private static final String PROTOCOL_SHA256 = "557c110b153b58df6802a6985547f919435983bc768872a4342e9998cfc38958";
    private static final String AMENDMENT_SHA256 = "554b38482ec9a8d0878b59f0da6608d44731411f2e450e06b0a477cfda10c0fb";
    private static final String CONFIRMATION_SHA256 = "dcc0206b1bbd0bf3e663048f0c47688251b6dc174accc59e579ed38663d4f171";
    private static final String FACE_CONFIRMATION_SHA256 = "49f1da90c0542ddd937e43d963b29ac7d3063c8df3a4556b83e96461a4e96c61";
    private static final IterationLimits DERIVATIVE_LIMITS = new IterationLimits(20_000_000, 100000, 30000);
    private static final String HEADER = "family,data,method,design_status,rate_qualified,accuracy_qualified,dense_status,dense_rms,refined_status,refined_rms,mismatch_status,mismatch_rms,projection_evaluations,forward_evaluations,integration_steps,max_rate_excess,max_affine_residual,wall_nanos";
    private record Family(String name, ScientificFormula x, ScientificFormula damping, ScientificFormula stiffness,
                          double end, BoxBounds bounds, InverseOscillatorDesign.Control reference,
                          InverseOscillatorDesign.Control scales, InverseOscillatorDesign.Control rates, double threshold) {}
    private record Source(Family family, ScientificDerivatives.Jet jet, ScientificFormula forcing) {}
    private record Evaluation(String status, double rms, long steps, int evaluations) {}

    @Test void writesEveryFrozenPairIncludingUnsuccessfulAndNoisyCases() throws Exception {
        Path root = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (!Files.exists(root.resolve("docs/research/inverse-slew-20261212/protocol.md"))) root = root.getParent();
        byte[] protocol = Files.readAllBytes(root.resolve("docs/research/inverse-slew-20261212/protocol.md"));
        assertEquals(PROTOCOL_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(protocol)));
        byte[] amendment = Files.readAllBytes(root.resolve("docs/research/inverse-slew-20261212/protocol-amendment-1.md"));
        assertEquals(AMENDMENT_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(amendment)));
        List<String> rows = new ArrayList<>();
        rows.add(HEADER);
        var families = families();
        for (int i = 0; i < families.size(); i++) {
            Source source = source(families.get(i));
            for (String mode : List.of("analytic", "difference-clean", "difference-noise-1e-4", "difference-noise-1e-3")) {
                List<InverseOscillatorDesign.Sample> samples = samples(source, mode, i);
                rows.add(run(source, mode, samples, false));
                rows.add(run(source, mode, samples, true));
            }
        }
        for (boolean variable : new boolean[]{false, true}) {
            Source source = source(acoustic(variable));
            var samples = samples(source, "analytic", 0);
            rows.add(run(source, "analytic", samples, false));
            rows.add(run(source, "analytic", samples, true));
        }
        assertEquals(53, rows.size());
        Path output = Path.of(System.getProperty("regelsuche.inverse.slew.output", "target/inverse-slew-results.csv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, rows, StandardCharsets.UTF_8);
        System.out.println("Frozen inverse slew panel: 52 rows at " + output.toAbsolutePath());
    }

    @Test void writesTheSeparatelyFrozenFreshBlockConfirmation() throws Exception {
        Path root = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (!Files.exists(root.resolve("docs/research/inverse-slew-20261212/protocol-block-confirmation.md"))) root = root.getParent();
        byte[] protocol = Files.readAllBytes(root.resolve("docs/research/inverse-slew-20261212/protocol-block-confirmation.md"));
        assertEquals(CONFIRMATION_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(protocol)));
        List<String> rows = new ArrayList<>();
        rows.add(HEADER);
        for (Family family : confirmationFamilies()) {
            Source source = source(family);
            var samples = samples(source, "analytic", 0);
            rows.add(run(source, "analytic", samples, false));
            rows.add(run(source, "analytic", samples, true));
        }
        assertEquals(7, rows.size());
        Path output = Path.of(System.getProperty("regelsuche.inverse.slew.confirmation.output", "target/inverse-slew-confirmation.csv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, rows, StandardCharsets.UTF_8);
        System.out.println("Frozen block confirmation: 6 rows at " + output.toAbsolutePath());
    }

    @Test void writesTheSeparatelyFrozenSeededFaceConfirmation() throws Exception {
        Path root = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (!Files.exists(root.resolve("docs/research/inverse-slew-20261212/protocol-face-confirmation.md"))) root = root.getParent();
        byte[] protocol = Files.readAllBytes(root.resolve("docs/research/inverse-slew-20261212/protocol-face-confirmation.md"));
        assertEquals(FACE_CONFIRMATION_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(protocol)));
        List<String> rows = new ArrayList<>();
        rows.add(HEADER);
        for (Family family : faceConfirmationFamilies()) {
            Source source = source(family);
            var samples = samples(source, "analytic", 0);
            rows.add(run(source, "analytic", samples, false));
            rows.add(run(source, "analytic", samples, true));
        }
        assertEquals(17, rows.size());
        Path output = Path.of(System.getProperty("regelsuche.inverse.slew.face.output", "target/inverse-slew-face-confirmation.csv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, rows, StandardCharsets.UTF_8);
        System.out.println("Frozen face confirmation: 16 rows at " + output.toAbsolutePath());
    }

    @Test void writesKnownAnalyticFeasibilityWitnessesWithoutSupplyingThemToEitherArm() throws Exception {
        var all = new ArrayList<>(families());
        all.add(acoustic(false)); all.add(acoustic(true));
        all.addAll(confirmationFamilies()); all.addAll(faceConfirmationFamilies());
        List<String> rows = new ArrayList<>();
        rows.add("family,max_box_excess,max_rate_excess,max_affine_residual,refined_status,refined_rms");
        for (Family family : all) rows.add(witness(source(family)));
        assertEquals(20, rows.size());
        Path output = Path.of(System.getProperty("regelsuche.inverse.slew.witness.output", "target/inverse-slew-witnesses.csv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, rows, StandardCharsets.UTF_8);
    }

    private static String witness(Source source) {
        double[] times = new double[65];
        var controls = new ArrayList<InverseOscillatorDesign.Control>();
        double boxExcess = 0, residual = 0;
        for (int i = 0; i < times.length; i++) {
            times[i] = source.family.end * i / (times.length - 1);
            double gamma = value(source.family.damping, times[i]), stiffness = value(source.family.stiffness, times[i]);
            controls.add(new InverseOscillatorDesign.Control(gamma, stiffness));
            double[] lo = source.family.bounds.lower(), hi = source.family.bounds.upper();
            boxExcess = Math.max(boxExcess, Math.max(Math.max(lo[0] - gamma, gamma - hi[0]), Math.max(lo[1] - stiffness, stiffness - hi[1])));
            double equation = value(source.jet.acceleration(), times[i]) + gamma * value(source.jet.velocity(), times[i])
                    + stiffness * value(source.jet.displacement(), times[i]);
            residual = Math.max(residual, Math.abs(equation - value(source.forcing, times[i])));
        }
        var schedule = new InverseOscillatorDesign.Schedule(times, controls);
        double excess = rateExcess(schedule, source.family.rates);
        Evaluation evaluation = evaluate(source, schedule, 1023, 8192, 1);
        assertEquals(0, boxExcess, source.family.name);
        assertTrue(excess <= 1e-8, source.family.name);
        assertEquals("EVALUATED", evaluation.status, source.family.name);
        assertTrue(evaluation.rms <= source.family.threshold, source.family.name);
        return source.family.name + "," + number(boxExcess) + "," + number(excess) + "," + number(residual)
                + "," + evaluation.status + "," + number(evaluation.rms);
    }

    private static List<Family> faceConfirmationFamilies() {
        var random = new Random(145172);
        var t = ScientificFormula.input(0);
        var result = new ArrayList<Family>();
        for (int i = 0; i < 8; i++) {
            double phase = random.nextDouble(), frequency = 2 + 8 * random.nextDouble();
            double amplitude = .1 + .3 * random.nextDouble(), base = 1.4 + .4 * random.nextDouble();
            double gamma = .3 + .2 * random.nextDouble(), gammaRate = .02 + .06 * random.nextDouble();
            double stiffness = 1.8 + .4 * random.nextDouble(), stiffnessRate = -.08 + .16 * random.nextDouble();
            result.add(family("face-confirm-" + i,
                    literal(base).add(literal(amplitude).multiply(literal(frequency).multiply(t).add(literal(phase)).sin())),
                    literal(gamma).add(literal(gammaRate).multiply(t)), literal(stiffness).add(literal(stiffnessRate).multiply(t))));
        }
        return List.copyOf(result);
    }

    private static List<Family> confirmationFamilies() {
        var t = ScientificFormula.input(0);
        return List.of(
                family("confirm-phase", literal(1.7).add(literal(.25).multiply(literal(5).multiply(t).add(literal(.2)).sin())),
                        literal(.35).add(literal(.03).multiply(t)), literal(2.2).subtract(literal(.04).multiply(t))),
                family("confirm-fast", literal(1.2).add(literal(.15).multiply(literal(9).multiply(t).cos()))
                                .add(literal(.05).multiply(t.pow(literal(2)))),
                        literal(.45).subtract(literal(.05).multiply(t)), literal(1.9).add(literal(.06).multiply(t))),
                family("confirm-mixture", literal(.8).add(literal(-.6).multiply(t).exp())
                                .add(literal(.08).multiply(literal(4).multiply(t).sin())),
                        literal(.55).add(literal(.04).multiply(t)), literal(2.05).subtract(literal(.03).multiply(t))));
    }

    private static String run(Source source, String mode, List<InverseOscillatorDesign.Sample> samples, boolean coupled) {
        Family family = source.family;
        var problem = new InverseOscillatorDesign.Problem(samples, MultipleShooting.Bounds.fromBoxBounds(family.bounds),
                family.reference, family.scales);
        var limits = new InverseOscillatorDesign.Options(65, 4_000_000,
                new BoundedAffineProjection.Options(256, 1e-9, 1e-9));
        var rates = new InverseOscillatorDesign.RateConstraints(family.rates,
                new BoundedAffineScheduleProjection.Options(100_000, 4_000_000, 1e-9, 1e-9, 1e-9));
        long start = System.nanoTime();
        var design = coupled ? InverseOscillatorDesign.designWithRates(problem, limits, rates)
                : InverseOscillatorDesign.design(problem, limits);
        String prefix = family.name + "," + mode + "," + (coupled ? "coupled" : "independent") + "," + design.status();
        if (design.schedule().isEmpty()) return prefix + ",false,false,NOT_RUN,,NOT_RUN,,NOT_RUN,,"
                + design.projectionEvaluations() + ",0,0,," + number(design.maximumResidual()) + "," + (System.nanoTime() - start);
        var schedule = design.schedule().orElseThrow();
        double excess = rateExcess(schedule, family.rates);
        double allowed = Math.max(family.rates.damping(), family.rates.stiffness()) * family.end / 64;
        boolean ratesPass = excess <= 1e-8 * Math.max(1, allowed);
        Evaluation dense = evaluate(source, schedule, 513, 4096, 1);
        Evaluation refined = evaluate(source, schedule, 1023, 8192, 1);
        Evaluation mismatch = evaluate(source, schedule, 1023, 8192, 1.05);
        boolean accuracy = dense.status.equals("EVALUATED") && refined.status.equals("EVALUATED")
                && dense.rms <= family.threshold && refined.rms <= family.threshold;
        return prefix + "," + ratesPass + "," + accuracy + "," + dense.status + "," + number(dense.rms)
                + "," + refined.status + "," + number(refined.rms) + "," + mismatch.status + "," + number(mismatch.rms)
                + "," + design.projectionEvaluations() + "," + (dense.evaluations + refined.evaluations + mismatch.evaluations)
                + "," + (dense.steps + refined.steps + mismatch.steps) + "," + number(excess)
                + "," + number(design.maximumResidual()) + "," + (System.nanoTime() - start);
    }

    private static Evaluation evaluate(Source source, InverseOscillatorDesign.Schedule schedule,
                                       int count, int substeps, double forcingMultiplier) {
        double[] times = new double[count];
        double[][] observations = new double[count][1];
        for (int i = 0; i < count; i++) {
            times[i] = source.family.end * i / (count - 1);
            observations[i][0] = value(source.jet.displacement(), times[i]);
        }
        var segment = new MultipleShooting.Segment(times, observations,
                new double[]{value(source.jet.displacement(), 0), value(source.jet.velocity(), 0)});
        var model = schedule.model(t -> forcingMultiplier * value(source.forcing, t));
        var problem = new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(List.of(segment))),
                new double[0], MultipleShooting.Bounds.uniform(0, 0, 0),
                new MultipleShooting.Bounds(segment.initialState(), segment.initialState()));
        var result = MultipleShooting.evaluate(problem,
                new MultipleShooting.EvaluationOptions(2, 2048, 200000, source.family.end / substeps, 1, 1e-8));
        return new Evaluation(result.status().name(), result.estimate().map(MultipleShooting.Estimate::observationRms)
                .orElse(Double.NaN), result.integrationSteps(), result.evaluations());
    }

    private static List<InverseOscillatorDesign.Sample> samples(Source source, String mode, int familyIndex) {
        int count = 65;
        double[] positions = new double[count];
        Random noise = new Random(601229 + familyIndex);
        double sigma = mode.endsWith("1e-4") ? 1e-4 : mode.endsWith("1e-3") ? 1e-3 : 0;
        for (int i = 0; i < count; i++) positions[i] = value(source.jet.displacement(), source.family.end * i / (count - 1))
                + sigma * noise.nextGaussian();
        double step = source.family.end / (count - 1);
        var result = new ArrayList<InverseOscillatorDesign.Sample>();
        for (int i = 0; i < count; i++) {
            double time = source.family.end * i / (count - 1);
            double velocity = mode.equals("analytic") ? value(source.jet.velocity(), time) : difference(positions, i, step, 1);
            double acceleration = mode.equals("analytic") ? value(source.jet.acceleration(), time) : difference(positions, i, step, 2);
            result.add(new InverseOscillatorDesign.Sample(time, positions[i], velocity, acceleration, value(source.forcing, time)));
        }
        return result;
    }

    private static double difference(double[] x, int i, double step, int order) {
        int last = x.length - 1;
        if (i == 0) return order == 1 ? (-3*x[0] + 4*x[1] - x[2]) / (2*step)
                : (2*x[0] - 5*x[1] + 4*x[2] - x[3]) / (step*step);
        if (i == last) return order == 1 ? (3*x[last] - 4*x[last-1] + x[last-2]) / (2*step)
                : (2*x[last] - 5*x[last-1] + 4*x[last-2] - x[last-3]) / (step*step);
        return order == 1 ? (x[i+1] - x[i-1]) / (2*step) : (x[i+1] - 2*x[i] + x[i-1]) / (step*step);
    }

    private static double rateExcess(InverseOscillatorDesign.Schedule schedule, InverseOscillatorDesign.Control rates) {
        double excess = 0;
        double[] times = schedule.times();
        for (int i = 1; i < times.length; i++) {
            var a = schedule.controls().get(i - 1); var b = schedule.controls().get(i);
            double step = times[i] - times[i-1];
            excess = Math.max(excess, Math.abs(b.damping() - a.damping()) - rates.damping() * step);
            excess = Math.max(excess, Math.abs(b.stiffness() - a.stiffness()) - rates.stiffness() * step);
        }
        return excess;
    }

    private static Source source(Family family) {
        var derivatives = ScientificDerivatives.differentiate(family.x, 0, family.end, DERIVATIVE_LIMITS);
        assertEquals(ScientificDerivatives.Status.SUPPORTED, derivatives.status(), family.name + ": " + derivatives.reason());
        var jet = derivatives.jet().orElseThrow();
        ScientificFormula forcing = jet.acceleration().add(family.damping.multiply(jet.velocity()))
                .add(family.stiffness.multiply(jet.displacement()));
        return new Source(family, jet, forcing);
    }

    private static List<Family> families() {
        var t = ScientificFormula.input(0);
        var gamma = literal(.4).add(literal(.05).multiply(t));
        var k = literal(2).add(literal(.08).multiply(t));
        return List.of(
                family("sine", literal(2).add(literal(.4).multiply(literal(6).multiply(t).sin())), gamma, k),
                family("cosine", literal(1.5).add(literal(.3).multiply(literal(4).multiply(t).cos())),
                        literal(.5).subtract(literal(.06).multiply(t)), literal(1.8).add(literal(.07).multiply(t))),
                family("mixed", literal(2).add(literal(.3).multiply(literal(3).multiply(t).sin()))
                        .add(literal(.1).multiply(literal(7).multiply(t).cos())), gamma, k),
                family("decay", literal(1).add(literal(-.8).multiply(t).exp()),
                        literal(.3).add(literal(.04).multiply(t)), literal(2.1).subtract(literal(.05).multiply(t))),
                family("polynomial", literal(1).add(literal(.4).multiply(t)).add(literal(.2).multiply(t.pow(literal(2)))),
                        literal(.4).add(literal(.1).multiply(t)), literal(2).subtract(literal(.08).multiply(t))),
                family("unobservable-damping", literal(1), gamma, k));
    }
    private static Family family(String name, ScientificFormula x, ScientificFormula damping, ScientificFormula stiffness) {
        return new Family(name, x, damping, stiffness, 1, new BoxBounds(new double[]{.05, 1}, new double[]{1, 3}),
                new InverseOscillatorDesign.Control(.1, 1.2), new InverseOscillatorDesign.Control(.3, 1),
                new InverseOscillatorDesign.Control(.3, .3), 1e-4);
    }
    private static Family acoustic(boolean variable) {
        var t = ScientificFormula.input(0);
        var x = literal(1e-4).multiply(literal(2*Math.PI*400).multiply(t).sin());
        var gamma = variable ? literal(500).add(literal(2500).multiply(t)) : literal(500);
        var k = variable ? literal(1e7).add(literal(1e7).multiply(t)) : literal(1e7);
        return new Family(variable ? "acoustic-variable" : "acoustic-constant", x, gamma, k, .02,
                new BoxBounds(new double[]{100, 7e6}, new double[]{1000, 1.3e7}),
                new InverseOscillatorDesign.Control(500, 1e7), new InverseOscillatorDesign.Control(500, 1e7),
                new InverseOscillatorDesign.Control(5000, 2e7), 1e-8);
    }
    private static double value(ScientificFormula formula, double time) { return formula.applyAsDouble(new double[]{time}); }
    private static String number(double value) { return Double.isFinite(value) ? String.format(Locale.ROOT, "%.17g", value) : ""; }
}
