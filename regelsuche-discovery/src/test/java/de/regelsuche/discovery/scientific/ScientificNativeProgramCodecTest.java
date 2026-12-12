package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScientificNativeProgramCodecTest {
    @Test void expm1AndRemappedInputsSurviveTheCanonicalEnvelope() {
        var program = ScientificNativeProgram.input(0).requireFinite().expm1().remapColumns(1);
        byte[] bytes = ScientificNativeProgramCodec.encode(program, 2);
        var decoded = ScientificNativeProgramCodec.decode(bytes);
        assertArrayEquals(bytes, ScientificNativeProgramCodec.encode(decoded.program(), decoded.columns()));
        for (double value : new double[] {0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE, 1e-20, -1e-20,
                710, -745, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN}) {
            double expected = Double.isFinite(value) ? Math.expm1(value) : Double.NaN;
            assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(decoded.program().applyAsDouble(new double[] {9, value})));
        }
    }

    @Test void roundTripRetainsActualGuardedLogProductAndTraceWithoutDisplayParsing() {
        var x = ScientificNativeProgram.input(0);
        var factor = x.requireFinite().exp();
        var program = ScientificNativeProgram.signedLogProduct(-1,
                List.of(new ScientificNativeProgram.PowerFactor(factor, -1, 1)));
        byte[] bytes = ScientificNativeProgramCodec.encode(program, 1);
        var restored = ScientificNativeProgramCodec.decode(bytes);
        assertEquals(1, restored.columns());
        assertEquals(program.tree(), restored.program().tree());
        assertArrayEquals(bytes, ScientificNativeProgramCodec.encode(restored.program(), restored.columns()));
        for (double value : new double[] {0, -0.0, -745, 745, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            double[] row = {value};
            assertEquals(Double.doubleToLongBits(program.applyAsDouble(row)), Double.doubleToLongBits(restored.program().applyAsDouble(row)));
            assertEquals(program.trace(row, 100), restored.program().trace(row, 100));
        }
        assertTrue(Double.isNaN(restored.program().applyAsDouble(new double[] {1000})));
    }

    @Test void canonicalTransportRetainsAllLiteralBitsAndRejectsBadEnvelopeData() {
        double nan = Double.longBitsToDouble(0x7ff8000000000042L);
        for (double value : new double[] {-0.0, Double.MIN_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, nan}) {
            byte[] bytes = ScientificNativeProgramCodec.encode(ScientificNativeProgram.literal(value), 1);
            var decoded = ScientificNativeProgramCodec.decode(bytes);
            assertEquals(Double.doubleToRawLongBits(value), Double.doubleToRawLongBits(decoded.program().applyAsDouble(new double[] {0})));
            assertArrayEquals(bytes, ScientificNativeProgramCodec.encode(decoded.program(), 1));
        }
        byte[] valid = ScientificNativeProgramCodec.encode(ScientificNativeProgram.input(0), 1);
        var badVersion = valid.clone();
        badVersion[3]++;
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgramCodec.decode(badVersion));
        var badWidth = valid.clone();
        ByteBuffer.wrap(badWidth).putInt(4, 0);
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgramCodec.decode(badWidth));
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgramCodec.decode(Arrays.copyOf(valid, valid.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgramCodec.decode(Arrays.copyOf(valid, valid.length + 1)));
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgramCodec.decode(new byte[1_048_577]));
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgramCodec.encode(ScientificNativeProgram.input(1), 1));
    }
}
