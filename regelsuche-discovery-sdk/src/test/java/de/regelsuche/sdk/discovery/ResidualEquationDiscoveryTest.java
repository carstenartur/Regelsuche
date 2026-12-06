package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ResidualEquationDiscoveryTest {
    @Test
    void refinesAFrozenNonlinearModelAndExecutesItsSelectedCorrectionOnFreshRows() {
        var product = ScientificFormula.input(0).multiply(ScientificFormula.input(1));
        var shape = product.add(product.multiply(product).multiply(ScientificFormula.literal(0.13))).sin();
        var source = new EquationModel("source", shape.expression(), 11, 0, shape);
        var random = new Random(354119);
        double[][] rows = new double[256][];
        double[] targets = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = point(random);
            targets[i] = response(source, rows[i]);
        }
        var result = RegelsucheDiscovery.refineEquation(source, rows, targets);
        assertTrue(result.ranked().stream().anyMatch(entry -> entry.model() == source));
        var selected = result.relativeErrorSelection().orElseThrow().model();
        assertEquals("residual_refinement", selected.family());
        assertTrue(selected.formula().isPresent());
        var prepared = RegelsucheDiscovery.prepareEquation(selected).newEvaluator();
        for (int i = 0; i < 128; i++) {
            double[] next = point(random);
            assertEquals(response(source, next), selected.predict(next), 1e-12);
            assertEquals(Double.doubleToLongBits(selected.predict(next)),
                    Double.doubleToLongBits(prepared.applyAsDouble(next)));
        }
    }

    @Test
    void learnsAnOffsetFromConstantResidualsOfAnOpaqueSource() {
        var source = new EquationModel("external", "floor(4*sin(x0*x1))", 5, 0,
                xs -> Math.floor(4 * Math.sin(xs[0] * xs[1])));
        var random = new Random(17643);
        double[][] rows = new double[128][];
        double[] targets = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = point(random);
            targets[i] = source.predict(rows[i]) + 5;
        }
        var result = RegelsucheDiscovery.refineEquation(source, rows, targets);
        var repaired = result.ranked().stream().map(entry -> entry.model())
                .filter(model -> model.family().equals("residual_refinement") && model.expression().contains("floor"))
                .filter(model -> model.fittedParameterCount() == 1).findFirst().orElseThrow();
        for (int i = 0; i < 64; i++) {
            double[] extra = point(random);
            assertEquals(source.predict(extra) + 5, repaired.predict(extra), 1e-13);
        }
    }

    @Test
    void undefinedSeedLeavesOtherHypothesesAvailable() {
        var undefined = new EquationModel("external", "sqrt(-x0)", 2, xs -> Math.sqrt(-xs[0]));
        var random = new Random(450519);
        double[][] rows = new double[96][];
        double[] targets = new double[rows.length];
        long[] groups = new long[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = point(random);
            targets[i] = rows[i][0];
            groups[i] = i / 8;
        }
        var result = RegelsucheDiscovery.refineEquation(undefined, rows, targets, groups);
        assertTrue(result.ranked().stream().noneMatch(entry -> entry.model() == undefined));
        assertEquals(1.5, result.relativeErrorSelection().orElseThrow().model().predict(new double[]{1.5, 1, 1}), 1e-12);
    }

    private static double[] point(Random random) {
        return new double[]{0.5 + 3 * random.nextDouble(), 0.2 + 3 * random.nextDouble(), 0.7 + 2 * random.nextDouble()};
    }

    private static double response(EquationModel source, double[] point) {
        return source.predict(point) + (0.75 * point[1] / point[2] - 0.19);
    }
}
