package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PreparedEquationTest {
    private static PreparedEquation prepare(ScientificFormula formula) {
        return RegelsucheDiscovery.prepareEquation(new EquationModel("test", formula.expression(), 1, formula));
    }

    @Test void interpretsVerifiedSharedOperationsAndPreservesPrimitiveSemantics() {
        var x = ScientificFormula.input(0);
        var angle = x.multiply(ScientificFormula.literal(1.0));
        var tone = angle.cos();
        var formula = tone.multiply(tone).add(ScientificFormula.literal(2).add(ScientificFormula.literal(3)));
        var plan = prepare(formula);
        assertEquals(PreparedEquation.Representation.SHARED_PLAN, plan.representation());
        assertEquals(7, plan.sourceOperations().orElseThrow());
        assertEquals(3, plan.selectedOperations().orElseThrow());
        IntStream.range(-50, 50).parallel().forEach(i -> {
            double[] row = {i / 13.0};
            assertEquals(Double.doubleToLongBits(formula.applyAsDouble(row)), Double.doubleToLongBits(plan.predict(row)));
        });
        var firstStream = plan.newEvaluator();
        var secondStream = plan.newEvaluator();
        for (int i = 1; i <= 10; i++) {
            double[] a = {i}, b = {i + 0.5};
            assertEquals(formula.applyAsDouble(a), firstStream.applyAsDouble(a));
            assertEquals(formula.applyAsDouble(b), secondStream.applyAsDouble(b));
        }
        double[] probes = {+0.0, -0.0, Double.MIN_VALUE, Double.MIN_NORMAL, -Double.MAX_VALUE,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};
        for (var source : new ScientificFormula[]{formula, x.multiply(ScientificFormula.literal(1.0)),
                x.multiply(ScientificFormula.literal(0.0)), x.add(ScientificFormula.literal(+0.0)),
                x.add(ScientificFormula.literal(-0.0)), x.divide(x)}) {
            var prepared = prepare(source);
            for (var value : probes) {
                double[] row = {value};
                assertEquals(Double.doubleToLongBits(source.applyAsDouble(row)), Double.doubleToLongBits(prepared.predict(row)));
            }
        }
    }

    @Test void keepsDeepStructuredExpressionsExecutableWhenPreparationExceedsItsBounds() {
        var source = ScientificFormula.input(0);
        for (int i = 0; i < 130; i++) source = source.add(ScientificFormula.literal(1.0));
        var plan = prepare(source);
        assertEquals(PreparedEquation.Representation.DIRECT_FORMULA, plan.representation());
        assertEquals(132.0, plan.newEvaluator().applyAsDouble(new double[]{2.0}));
    }

    @Test void fitsAndPreparesOrdinaryScalarTemplatesAcrossColumns() {
        double[][] rows = new double[60][2];
        double[] targets = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i][0] = Math.sin(i);
            rows[i][1] = i * 0.125 - 2;
            targets[i] = 1.5 * rows[i][1] - 2;
        }
        var model = RegelsucheDiscovery.discoverEquations(rows, targets).best().orElseThrow().model();
        assertTrue(model.formula().isPresent(), model::family);
        var prepared = RegelsucheDiscovery.prepareEquation(model);
        assertEquals(10.0, prepared.predict(new double[]{-40.0, 8.0}), 1e-12);
    }

    @Test void usesOriginalOpaqueEvaluatorEvenWhenDisplayStringSuggestsAnotherFunction() {
        var model = new EquationModel("foreign", "x0 * 2", 3, row -> Math.copySign(1.0, row[0]));
        var plan = RegelsucheDiscovery.prepareEquation(model);
        assertEquals(PreparedEquation.Representation.ORIGINAL_EVALUATOR, plan.representation());
        assertTrue(plan.sourceOperations().isEmpty());
        assertEquals(-1.0, plan.predict(new double[]{-0.0}));
    }

    @Test void preparesTheSelectedFittedSpectrumAndReplaysNewObservations() {
        double[][] x = new double[360][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i * 0.027;
            y[i] = observation(x[i][0]);
        }
        var selected = RegelsucheDiscovery.discoverEquationsWithOptions(x, y,
                EquationSearchOptions.standard().withJointFrequencies()).best().orElseThrow().model();
        assertEquals(3, selected.tones().size());
        var plan = RegelsucheDiscovery.prepareEquation(selected);
        // The existing native spectral loop already shares the coordinate and each phase.
        assertEquals(47, selected.formula().orElseThrow().boundedOperationCount());
        assertEquals(PreparedEquation.Representation.DIRECT_FORMULA, plan.representation());
        assertEquals(28, plan.sourceOperations().orElseThrow());
        assertEquals(28, plan.selectedOperations().orElseThrow());
        for (int i = 0; i < 100; i++) {
            double[] row = {10.0 + i * 0.1};
            assertEquals(observation(row[0]), plan.predict(row), 1e-7);
            assertEquals(Double.doubleToLongBits(selected.predict(row)), Double.doubleToLongBits(plan.predict(row)));
        }
    }

    private static double observation(double t) {
        return 0.2 + Math.cos(5.1 * t + 0.32) + 0.55 * Math.cos(8.7 * t - 1.1) + 0.38 * Math.cos(17.8 * t + 2.1);
    }
}
