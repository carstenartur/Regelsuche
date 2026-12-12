package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NativeFamilyProgramTest {
    @Test void unsupportedNativeWidthDoesNotRestrictExistingDiscovery() {
        double[][] x = new double[16][65];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            java.util.Arrays.fill(x[i], 1);
            x[i][0] = 1 + i / 16.0;
            y[i] = 2 * x[i][0];
        }
        var result = assertDoesNotThrow(() -> ScientificEquationSearch.discover(x, y));
        var model = result.best().orElseThrow().model();
        for (int i = 0; i < x.length; i++) assertEquals(y[i], model.predict(x[i]), 1e-12);
    }

    @Test void overlargeNativeCompositionRetainsTheOriginalOpaqueRefinement() {
        var deep = ScientificNativeProgram.input(0);
        for (int i = 0; i < ScientificNativeProgram.MAX_DEPTH; i++) deep = deep.add(ScientificNativeProgram.literal(0));
        var program = deep;
        var nativeSource = new EquationModel("source", "x0", 1, 0, program);
        var opaqueSource = new EquationModel("source", "x0", 1, 0, program::applyAsDouble);
        double[][] x = new double[24][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) { x[i][0] = 1 + i / 24.0; y[i] = 2 * x[i][0] + 1; }
        var reference = ResidualEquationSearch.fit(x, y, List.of(opaqueSource), opaqueSource);
        var described = assertDoesNotThrow(() -> ResidualEquationSearch.fit(x, y, List.of(nativeSource), nativeSource));
        assertFalse(reference.isEmpty());
        assertEquals(reference.size(), described.size());
        assertTrue(described.stream().anyMatch(model -> model.nativeProgram().isEmpty()));
        for (int i = 0; i < reference.size(); i++) {
            assertEquals(reference.get(i).expression(), described.get(i).expression());
            for (double[] row : x) ScientificNativeProgramTest.assertBits(reference.get(i).predict(row), described.get(i).predict(row));
        }
    }

    @Test void coveredFamiliesRetainExecutableNativeProgramsAndOpaqueSearchIdentity() {
        var observed = new HashSet<String>();
        for (int kind : new int[] {0, 1, 2, 3, 4}) {
            double[][] x = NativeEvaluationCompatibilityReplay.observations(kind);
            double[] y = NativeEvaluationCompatibilityReplay.targets(x, kind);
            var models = new ArrayList<EquationModel>();
            models.addAll(PowerProductSearch.fit(x, y));
            models.addAll(PowerProductSearch.fitElementary(x, y));
            models.addAll(PowerProductSearch.fitSimplePowers(x, y));
            models.addAll(OuterFunctionSearch.fit(x, y, new EquationSearchOptions.ForwardSearch(5, 1e-12)));
            models.addAll(CoupledTermSearch.fit(x, y));
            models.addAll(SparseRationalSearch.fit(x, y));
            var forward = ForwardEquationSearch.fit(x, y, 1e-12, 5, 3);
            models.addAll(forward.path());
            models.addAll(forward.alternatives().stream().map(ForwardEquationSearch.Stage::model).toList());
            models.addAll(ResidualEquationSearch.fit(x, y, List.copyOf(models), null));
            for (var model : models) {
                observed.add(model.family());
                var program = model.nativeProgram().orElseThrow(() -> new AssertionError("missing native program for " + model.family()));
                var restored = ScientificNativeProgram.fromTree(program.tree(), 2);
                for (double[] probe : NativeEvaluationCompatibilityReplay.probes()) {
                    ScientificNativeProgramTest.assertBits(model.predict(probe), restored.applyAsDouble(probe));
                }
                if (model.evaluator() instanceof ScientificNativeProgram) {
                    assertTrue(model.formula().isEmpty());
                    assertTrue(model.archiveFormula().isEmpty());
                }
            }
        }
        assertTrue(observed.containsAll(Set.of("forward_additive", "forward_beam", "negative_exp_forward",
                "coupled_terms", "simple_power_product", "simple_elementary_power_product",
                "sparse_rational", "linked_rational", "residual_refinement", "residual_recalibration")), observed::toString);
    }

    @Test void elementaryFactorsArchiveTheirActualFiniteInputGuards() {
        var factors = ElementaryFactors.forFeatures(2);
        assertFalse(factors.isEmpty());
        for (var factor : factors) {
            var program = ScientificNativeProgram.of(factor.value()).orElseThrow();
            var restored = ScientificNativeProgram.fromTree(program.tree(), 2);
            for (double[] row : NativeEvaluationCompatibilityReplay.probes()) {
                ScientificNativeProgramTest.assertBits(factor.value().applyAsDouble(row), restored.applyAsDouble(row));
            }
        }
        var expQuotient = factors.stream().filter(f -> f.text().equals("exp((x0/x1))")).findFirst().orElseThrow();
        var nativeProgram = ScientificNativeProgram.of(expQuotient.value()).orElseThrow();
        assertTrue(Double.isNaN(nativeProgram.applyAsDouble(new double[] {-1, 0})));
        assertTrue(nativeProgram.trace(new double[] {-1, 0}, 100).events().stream().anyMatch(ScientificNativeProgram.Event::rejected));
    }
}
