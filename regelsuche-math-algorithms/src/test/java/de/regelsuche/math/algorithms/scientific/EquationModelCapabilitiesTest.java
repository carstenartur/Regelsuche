package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.EquationModelCapabilities.Capability.ARCHIVE_FORMULA;
import static de.regelsuche.math.algorithms.scientific.EquationModelCapabilities.Capability.NATIVE_PROGRAM;
import static de.regelsuche.math.algorithms.scientific.EquationModelCapabilities.Capability.ORDERED_EXPRESSION;
import static de.regelsuche.math.algorithms.scientific.EquationModelCapabilities.Capability.STRUCTURED_FORMULA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class EquationModelCapabilitiesTest {
    @Test void pureFormulaAndWrappedArchiveSourceRemainDifferentCapabilities() {
        var formula = ScientificFormula.input(0).add(ScientificFormula.literal(1));
        var model = new EquationModel("pure", "unrelated display", 2, formula);
        assertEquals(Set.of(STRUCTURED_FORMULA, ARCHIVE_FORMULA, NATIVE_PROGRAM, ORDERED_EXPRESSION),
                model.capabilities().available());
        var wrapped = SimpleConstantSearch.withVariant(model, () -> model);
        assertEquals(Set.of(ARCHIVE_FORMULA, NATIVE_PROGRAM, ORDERED_EXPRESSION), wrapped.capabilities().available());
        assertEquals(formula, wrapped.capabilities().archiveFormula().orElseThrow());
    }

    @Test void opaqueAndGuardedPredictorsNeverGainPortableAuthorityFromTheirDisplayText() {
        var opaque = new EquationModel("opaque", "x0", 1, row -> row[0] + 1);
        assertTrue(opaque.capabilities().available().isEmpty());
        assertEquals(Set.of(ScientificExpressionExport.Limitation.OPAQUE_PREDICTOR),
                opaque.capabilities().expressionExport().limitations());
        var guarded = new EquationModel("guarded", "x0", 1, ScientificNativeProgram.input(0).requireFinite());
        assertEquals(Set.of(NATIVE_PROGRAM), guarded.capabilities().available());
        assertTrue(guarded.capabilities().expressionExport().orderedFormula().isEmpty());
        assertTrue(Double.isNaN(guarded.predict(new double[] {Double.POSITIVE_INFINITY})));
    }

    @Test void aStructuredDirectCallbackIsNotNecessarilyAPortableFormula() {
        var direct = ScientificFormula.input(0).withDirectEvaluator(row -> row[0] + 1, 1);
        var capabilities = new EquationModel("direct", "x0", 1, direct).capabilities();
        assertEquals(Set.of(STRUCTURED_FORMULA), capabilities.available());
        assertTrue(capabilities.archiveFormula().isEmpty());
        assertTrue(capabilities.nativeProgram().isEmpty());
    }

    @Test void nativeWidthAndDepthDoNotImplyTheNarrowerArchiveCapability() {
        var wide = new EquationModel("wide", "x8", 1, ScientificFormula.input(8));
        assertEquals(Set.of(STRUCTURED_FORMULA, NATIVE_PROGRAM, ORDERED_EXPRESSION), wide.capabilities().available());
        var deep = ScientificFormula.input(0);
        for (int i = 0; i < 65; i++) deep = deep.add(ScientificFormula.literal(1));
        var capabilities = new EquationModel("deep", "display", 66, deep).capabilities();
        assertEquals(Set.of(STRUCTURED_FORMULA, NATIVE_PROGRAM, ORDERED_EXPRESSION), capabilities.available());
    }

    @Test void orderedRepresentationRetainsNonfinitePredictionsWithoutClaimingExternalEquivalence() {
        var input = ScientificFormula.input(0);
        var original = ScientificFormula.literal(1000).subtract(input.multiply(ScientificFormula.literal(1000))).exp();
        var model = new EquationModel("outer-exp", "wrong display", 4, original);
        var exported = model.capabilities().expressionExport().orderedFormula().orElseThrow();
        for (double value : new double[] {0, 0.5, 1, 2, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertEquals(Double.doubleToLongBits(model.predict(new double[] {value})),
                    Double.doubleToLongBits(exported.applyAsDouble(new double[] {value})));
        }
        assertFalse(Double.isFinite(model.predict(new double[] {0})));
        assertEquals(1, model.predict(new double[] {1}));
    }
}
