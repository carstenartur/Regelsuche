package de.regelsuche.sdk.discovery.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EquationNativeExportTest {
    @Test void selectedNativeProgramSurvivesCliReplayIncludingGuardsAndNonfiniteValues() throws IOException {
        var x = ScientificNativeProgram.input(0);
        var programs = List.of(x.add(ScientificNativeProgram.literal(1)).subtract(x),
                x.requireFinite().exp(), x.abs().log1p(), x.cbrt(), x.requireFinite().expm1(),
                ScientificNativeProgram.literal(1).divide(
                        ScientificNativeProgram.guardedDenominator(x, x.abs(), true)),
                ScientificNativeProgram.signedLogProduct(1, List.of(
                        new ScientificNativeProgram.PowerFactor(x, 2, 0))));
        double[] inputs = {0, -0.0, 1, -1, 1e-20, -1e-20, Double.MIN_VALUE, Double.MAX_VALUE,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};
        for (var program : programs) {
            var model = new EquationModel("constructed", "deliberately unrelated display", 1, program);
            var fields = export(model);
            assertEquals("available", fields.get("NATIVE_STATUS"));
            byte[] encoded = Base64.getDecoder().decode(fields.get("NATIVE_PROGRAM"));
            byte[] response = replay(request(encoded, inputs));
            try (var results = new DataInputStream(new ByteArrayInputStream(response))) {
                assertEquals(EquationPredictCli.RESPONSE_MAGIC, results.readInt());
                assertEquals(inputs.length, results.readInt());
                for (double value : inputs) {
                    assertEquals(Double.doubleToLongBits(program.applyAsDouble(new double[] {value})),
                            Double.doubleToLongBits(Double.longBitsToDouble(results.readLong())));
                }
                assertEquals(-1, results.read());
            }
        }
    }

    @Test void exportDoesNotEraseGuardsOrInventAnOpaquePredictor() {
        var x = ScientificNativeProgram.input(0);
        var pure = export(new EquationModel("pure", "other", 1, x));
        assertEquals("NATIVE_PROGRAM,ORDERED_EXPRESSION", pure.get("MODEL_CAPABILITIES"));
        assertEquals("x0", pure.get("ORDERED_FORMULA"));
        assertEquals("", pure.get("NATIVE_LIMITATIONS"));
        var guarded = export(new EquationModel("guarded", "x0", 1, x.requireFinite()));
        assertEquals("NATIVE_PROGRAM", guarded.get("MODEL_CAPABILITIES"));
        assertEquals("FINITE_GUARD", guarded.get("NATIVE_LIMITATIONS"));
        assertFalse(guarded.containsKey("ORDERED_FORMULA"));
        var opaque = export(new EquationModel("opaque", "x0", 1, row -> row[0] + 1));
        assertEquals("", opaque.get("MODEL_CAPABILITIES"));
        assertEquals("unavailable", opaque.get("NATIVE_STATUS"));
        assertEquals("OPAQUE_PREDICTOR", opaque.get("NATIVE_LIMITATIONS"));
        assertFalse(opaque.containsKey("NATIVE_PROGRAM"));
    }

    @Test void nativeReplayRejectsTrailingTruncatedAndUnboundedInput() throws IOException {
        byte[] encoded = RegelsucheDiscovery.encodeNativeProgram(ScientificNativeProgram.input(0), 1);
        byte[] request = request(encoded, new double[] {1});
        assertThrows(IllegalArgumentException.class, () -> replay(java.util.Arrays.copyOf(request, request.length + 1)));
        assertThrows(IOException.class, () -> replay(java.util.Arrays.copyOf(request, request.length - 1)));
        byte[] invalidLength = request.clone();
        java.nio.ByteBuffer.wrap(invalidLength).putInt(4, EquationPredictCli.MAX_PROGRAM_BYTES + 1);
        assertThrows(IllegalArgumentException.class, () -> replay(invalidLength));
        byte[] invalidRows = request.clone();
        java.nio.ByteBuffer.wrap(invalidRows).putInt(8 + encoded.length, EquationPredictCli.MAX_ROWS + 1);
        assertThrows(IllegalArgumentException.class, () -> replay(invalidRows));
    }

    @Test void nativeExportFlagIsExplicitAndRejectsDuplicateOrInvalidValues() {
        assertFalse(EquationFitCli.Settings.parse().exportNative());
        assertTrue(EquationFitCli.Settings.parse("--export-native", "true").exportNative());
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--export-native", "maybe"));
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse(
                "--export-native", "true", "--export-native", "false"));
    }

    private static Map<String, String> export(EquationModel model) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) { EquationNativeExport.print(model, 1, out); }
        var fields = new LinkedHashMap<String, String>();
        bytes.toString(StandardCharsets.UTF_8).lines().forEach(line -> {
            String[] pair = line.split("\t", 2);
            assertEquals(null, fields.put(pair[0], pair[1]));
        });
        return fields;
    }

    private static byte[] request(byte[] encoded, double[] rows) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(EquationPredictCli.REQUEST_MAGIC);
            out.writeInt(encoded.length);
            out.write(encoded);
            out.writeInt(rows.length);
            out.writeInt(1);
            for (double value : rows) out.writeDouble(value);
        }
        return bytes.toByteArray();
    }

    private static byte[] replay(byte[] request) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var in = new DataInputStream(new ByteArrayInputStream(request)); var out = new DataOutputStream(bytes)) {
            EquationPredictCli.predict(in, out);
        }
        return bytes.toByteArray();
    }
}
