package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class NativePredictorDiscoveryTest {
    @Test void preparedAndImportedNativePredictorsRetainBitsGuardsAndTraceResults() {
        var x = ScientificNativeProgram.input(0);
        var denominator = ScientificNativeProgram.guardedDenominator(
                x.subtract(ScientificNativeProgram.literal(1)), x.abs().add(ScientificNativeProgram.literal(1)), true);
        var programs = List.of(x.cbrt(), x.log1p(), x.exp().requireFinite(),
                ScientificNativeProgram.literal(1).divide(denominator).requireFinite(),
                ScientificNativeProgram.signedLogProduct(2, List.of(new ScientificNativeProgram.PowerFactor(x, 3, 1))));
        double[] probes = {0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE, Double.MIN_NORMAL,
                .5, 1, -1, 2, -2, 710, Double.MAX_VALUE, -Double.MAX_VALUE,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};
        for (var program : programs) {
            var model = new EquationModel("native-control", "display-is-not-source", 1, program);
            var prepared = RegelsucheDiscovery.prepareEquation(model);
            assertEquals(PreparedEquation.Representation.NATIVE_PROGRAM, prepared.representation());
            assertTrue(prepared.sourceOperations().isEmpty());
            assertTrue(model.formula().isEmpty());
            assertTrue(model.archiveFormula().isEmpty());
            byte[] encoded = RegelsucheDiscovery.encodeNativeProgram(prepared.sourceNativeProgram().orElseThrow(), 1);
            var imported = RegelsucheDiscovery.decodeNativeProgram(encoded);
            assertEquals(1, imported.columns());
            assertArrayEquals(encoded, RegelsucheDiscovery.encodeNativeProgram(imported.program(), imported.columns()));
            for (double value : probes) {
                double[] row = {value};
                long expected = Double.doubleToRawLongBits(model.predict(row));
                assertEquals(expected, Double.doubleToRawLongBits(prepared.predict(row)));
                assertEquals(expected, Double.doubleToRawLongBits(prepared.newEvaluator().applyAsDouble(row)));
                assertEquals(expected, Double.doubleToRawLongBits(imported.program().applyAsDouble(row)));
                var trace = prepared.traceSource(row, 100).orElseThrow();
                assertEquals(expected, trace.predictionBits());
                assertEquals(trace, imported.program().trace(row, 100));
                var truncated = prepared.traceSource(row, 0).orElseThrow();
                assertEquals(expected, truncated.predictionBits());
                assertTrue(truncated.truncated());
                assertTrue(truncated.events().isEmpty());
            }
        }
        var guarded = RegelsucheDiscovery.prepareEquation(new EquationModel("guard", "exp(x0)", 1, x.exp().requireFinite()));
        assertTrue(guarded.traceSource(new double[]{710}, 100).orElseThrow().events().stream()
                .anyMatch(event -> event.kind() == ScientificNativeProgram.EventKind.GUARD && event.rejected()));
    }

    @Test void opaqueAndOversizedSourcesRemainUsableWithoutInventedPrograms() {
        var opaque = RegelsucheDiscovery.prepareEquation(new EquationModel("external", "x0 * 2", 1,
                row -> Math.copySign(1, row[0])));
        assertEquals(PreparedEquation.Representation.ORIGINAL_EVALUATOR, opaque.representation());
        assertEquals(-1, opaque.predict(new double[]{-0.0}));
        assertTrue(opaque.sourceNativeProgram().isEmpty());
        assertTrue(opaque.traceSource(new double[]{-0.0}, 100).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> opaque.traceSource(new double[]{0}, -1));
        assertThrows(IllegalArgumentException.class, () -> opaque.traceSource(new double[]{0}, 65_537));
        assertThrows(NullPointerException.class, () -> opaque.traceSource(null, 0));
        var formula = ScientificFormula.input(0);
        for (int i = 0; i < 130; i++) formula = formula.add(ScientificFormula.literal(1));
        var prepared = RegelsucheDiscovery.prepareEquation(new EquationModel("deep", formula.expression(), 1, formula));
        assertTrue(prepared.sourceNativeProgram().isEmpty());
        assertTrue(prepared.traceSource(new double[]{2}, 10).isEmpty());
        assertEquals(132, prepared.predict(new double[]{2}));
    }

    @Test void sourceTraceIsNotMistakenForTheSelectedSharedPlanWork() {
        var x = ScientificFormula.input(0);
        var repeated = x.sin();
        var formula = repeated.multiply(repeated).add(repeated);
        var prepared = RegelsucheDiscovery.prepareEquation(new EquationModel("shared", formula.expression(), 1, formula));
        assertEquals(PreparedEquation.Representation.SHARED_PLAN, prepared.representation());
        assertTrue(prepared.selectedOperations().orElseThrow() < prepared.sourceOperations().orElseThrow());
        var trace = prepared.traceSource(new double[]{.5}, 100).orElseThrow();
        assertEquals(Double.doubleToRawLongBits(prepared.predict(new double[]{.5})), trace.predictionBits());
        assertEquals(3, trace.events().stream().filter(event -> event.operation().equals("sin")).count());
        assertFalse(trace.truncated());
    }

    @Test void sdkDecodeRetainsBoundedDataOnlyInputValidation() {
        byte[] encoded = RegelsucheDiscovery.encodeNativeProgram(ScientificNativeProgram.input(0), 1);
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.decodeNativeProgram(Arrays.copyOf(encoded, encoded.length + 1)));
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.decodeNativeProgram(new byte[1_048_577]));
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.encodeNativeProgram(ScientificNativeProgram.input(1), 1));
    }
}
