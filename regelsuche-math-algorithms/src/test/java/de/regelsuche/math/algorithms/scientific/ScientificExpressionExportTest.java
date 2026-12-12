package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScientificExpressionExportTest {
    @Test void pureProjectionPreservesOrderedOperationsAndDoesNotTrustDisplay() {
        var x = ScientificNativeProgram.input(0);
        var program = x.add(ScientificNativeProgram.literal(1)).subtract(x).divide(x);
        var model = new EquationModel("control", "1/x0", 1, program);
        var exported = ScientificExpressionExport.inspect(model);
        assertTrue(exported.limitations().isEmpty());
        var formula = exported.orderedFormula().orElseThrow();
        assertFalse(formula.expression().equals(model.expression()));
        for (double value : new double[] {0., -0., 1., -1., 1e20, Double.MIN_VALUE, Double.MAX_VALUE,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN}) {
            double[] row = {value};
            assertEquals(Double.doubleToLongBits(program.applyAsDouble(row)),
                    Double.doubleToLongBits(formula.applyAsDouble(row)));
        }
        assertTrue(model.formula().isEmpty(), "inspection must not admit new search seeds");
    }

    @Test void runtimeGuardsAndNativeAliasesCannotSilentlyBecomeOrdinaryFormulas() {
        var x = ScientificNativeProgram.input(0);
        var guarded = ScientificNativeProgram.guardedDenominator(x.requireFinite(), x.abs(), true);
        var program = ScientificNativeProgram.signedLogProduct(1, List.of(
                new ScientificNativeProgram.PowerFactor(guarded, 2, 0)))
                .add(x.cbrt()).add(x.log1p()).add(x.negate());
        var exported = program.expressionExport();
        assertTrue(exported.orderedFormula().isEmpty());
        assertEquals(Set.of(ScientificExpressionExport.Limitation.FINITE_GUARD,
                ScientificExpressionExport.Limitation.DENOMINATOR_GUARD,
                ScientificExpressionExport.Limitation.SIGNED_LOG_PRODUCT,
                ScientificExpressionExport.Limitation.CBRT, ScientificExpressionExport.Limitation.LOG1P,
                ScientificExpressionExport.Limitation.NEGATE), exported.limitations());
    }

    @Test void missingNativeDescriptionAndNonfiniteLiteralsRemainExplicit() {
        var opaque = new EquationModel("opaque", "x0", 1, row -> row[0] + 1);
        assertEquals(Set.of(ScientificExpressionExport.Limitation.OPAQUE_PREDICTOR),
                ScientificExpressionExport.inspect(opaque).limitations());
        assertEquals(Set.of(ScientificExpressionExport.Limitation.NONFINITE_LITERAL),
                ScientificNativeProgram.literal(Double.POSITIVE_INFINITY).expressionExport().limitations());
    }

    @Test void coupledDictionaryRetainsLog1pInTheDisplayedExpression() {
        double[][] x = new double[128][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = (i % 16 - 7.5) / 2;
            x[i][1] = (i / 16 - 3.5) / 2;
            y[i] = x[i][1] * Math.log1p(Math.abs(x[i][0]));
        }
        var models = CoupledTermSearch.fit(x, y).stream()
                .filter(model -> model.nativeProgram().map(program -> program.expressionExport().limitations()
                        .contains(ScientificExpressionExport.Limitation.LOG1P)).orElse(false)).toList();
        assertFalse(models.isEmpty(), "the real family must produce a log1p predictor");
        for (var model : models) {
            assertTrue(model.expression().contains("log1p(Abs("), model.expression());
            assertFalse(model.expression().contains("log(1+Abs("), model.expression());
        }
    }
}
