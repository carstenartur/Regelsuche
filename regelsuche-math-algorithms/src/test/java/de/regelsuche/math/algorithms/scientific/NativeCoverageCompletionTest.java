package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NativeCoverageCompletionTest {
    @Test void separableNativeFactorsRemainTransportableThroughComposition() { check(0); }
    @Test void profiledGrowthRetainsItsFiniteGuardAndExpm1Evaluation() { check(1); check(2); }
    @Test void factoredModelsRetainColumnBindingAndOriginalArithmetic() { check(3); }
    @Test void residualRefinementRetainsEachSourceDescriptionAndArithmetic() {
        for (int kind = 5; kind < 10; kind++) check(kind);
    }
    @Test void directSpectralLoopsRetainNativeTransportWithoutAddingAlgebraicSeeds() {
        check(4);
        for (var model : NativeCoverageReplay.models(4)) {
            assertTrue(model.formula().isPresent());
            assertTrue(model.archiveFormula().orElseThrow().portableTree().isEmpty());
        }
    }

    @Test void typedSpectralFactoryCopiesCoefficientsAndNeverTrustsAnOpaqueCoordinate() {
        double[] b = {.3, -.17, 1.3, -.4}, frequencies = {7};
        var coordinate = ScientificFormula.normalizedInput(0, .6, 1.7);
        var formula = ScientificFormula.spectralTrend(coordinate, .8, b, frequencies);
        var nativeProgram = ScientificNativeProgram.fromFormula(formula).orElseThrow();
        var composed = formula.add(ScientificFormula.literal(.3)).sin();
        var composedProgram = ScientificNativeProgram.fromFormula(composed).orElseThrow();
        b[0] = 999;
        frequencies[0] = 999;
        for (double[] row : NativeCoverageReplay.probes(1)) {
            double t = (row[0] - .6) / 1.7;
            double expected = .8 + .3 * t + -.17 * t * t;
            double phase = 7 * t;
            expected += 1.3 * Math.sin(phase) + -.4 * Math.cos(phase);
            ScientificNativeProgramTest.assertBits(expected, formula.applyAsDouble(row));
            ScientificNativeProgramTest.assertBits(expected, nativeProgram.applyAsDouble(row));
            ScientificNativeProgramTest.assertBits(Math.sin(expected + .3), composedProgram.applyAsDouble(row));
        }
        assertTrue(formula.portableTree().isEmpty());
        assertTrue(composed.portableTree().isEmpty());
        long replayOperations = nativeProgram.trace(new double[] {1.1}, 1000).events().stream()
                .filter(event -> event.kind() == ScientificNativeProgram.EventKind.OPERATION).count();
        assertTrue(replayOperations > formula.directOperationCount(), "expanded replay work is not the optimized loop's work");
        assertTrue(ScientificNativeProgram.fromFormula(formula.withDirectEvaluator(row -> 42, 0)).isEmpty());
        var opaque = coordinate.withDirectEvaluator(row -> 42, 0);
        var untrusted = ScientificFormula.spectralTrend(opaque, .8, b, frequencies);
        assertTrue(ScientificNativeProgram.fromFormula(untrusted).isEmpty());
        assertTrue(ScientificNativeProgram.fromFormula(untrusted.add(formula)).isEmpty());
    }

    @Test void overlargeTypedDescriptionRetainsTheOriginalDirectPredictor() {
        var coordinate = ScientificFormula.input(0);
        for (int i = 0; i < ScientificNativeProgram.MAX_DEPTH; i++) coordinate = coordinate.add(ScientificFormula.literal(0));
        var formula = ScientificFormula.spectralTrend(coordinate, .8, new double[] {.3, -.17, 1.3, -.4}, new double[] {7});
        assertTrue(ScientificNativeProgram.fromFormula(formula).isEmpty());
        double t = 1.25;
        double expected = .8 + .3 * t + -.17 * t * t;
        expected += 1.3 * Math.sin(7 * t) + -.4 * Math.cos(7 * t);
        ScientificNativeProgramTest.assertBits(expected, formula.applyAsDouble(new double[] {t}));
        assertTrue(ScientificNativeProgram.fromFormula(formula.add(ScientificFormula.literal(1)).sin()).isEmpty());
    }

    private static void check(int kind) {
        var models = NativeCoverageReplay.models(kind);
        assertFalse(models.isEmpty(), "fixture must exercise its source family");
        for (var model : models) {
            var program = model.nativeProgram().orElseThrow(() -> new AssertionError("case " + kind + " missing native " + model.family()));
            var replay = ScientificNativeProgram.fromTree(program.tree(), NativeCoverageReplay.dimensions(kind));
            assertEquals(program.tree(), replay.tree());
            for (double[] row : NativeCoverageReplay.probes(kind)) {
                ScientificNativeProgramTest.assertBits(model.predict(row), replay.applyAsDouble(row));
                ScientificNativeProgramTest.assertBits(model.predict(row), replay.trace(row, 2).prediction());
            }
        }
    }
}
