package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Versioned, data-only transport of an actual native predictor, separate from algebraic law archives. */
public final class ScientificNativeProgramCodec {
    private static final int MAGIC_V1 = 0x524E5031; // RNP1, scientific-native-binary64/v1
    private static final int MAX_BYTES = 1_048_576;
    private static final CompiledAstReplayCodec TREES = new CompiledAstReplayCodec();

    public record Decoded(int columns, ScientificNativeProgram program) {
        public Decoded {
            width(columns);
            Objects.requireNonNull(program, "program");
        }
    }

    private ScientificNativeProgramCodec() {}

    public static byte[] encode(ScientificNativeProgram program, int columns) {
        width(columns);
        var tree = Objects.requireNonNull(program, "program").tree();
        ScientificNativeProgram.fromTree(tree, columns);
        byte[] text = TREES.encodeExpression(tree).getBytes(StandardCharsets.UTF_8);
        if (text.length > MAX_BYTES - 12) throw invalid();
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(MAGIC_V1);
            out.writeInt(columns);
            out.writeInt(text.length);
            out.write(text);
            return bytes.toByteArray();
        } catch (IOException ex) { throw new IllegalStateException("in-memory native program encoding failed", ex); }
    }

    public static Decoded decode(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes");
        if (bytes.length < 12 || bytes.length > MAX_BYTES) throw invalid();
        try {
            var in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (in.readInt() != MAGIC_V1) throw invalid();
            int columns = in.readInt();
            width(columns);
            int length = in.readInt();
            if (length < 0 || length != in.available()) throw invalid();
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(in.readNBytes(length))).toString();
            var tree = TREES.decodeExpression(text);
            var program = ScientificNativeProgram.fromTree(tree, columns);
            if (!TREES.encodeExpression(program.tree()).equals(text)) throw invalid();
            return new Decoded(columns, program);
        } catch (IOException ex) { throw new IllegalArgumentException("invalid native program data", ex); }
    }

    private static void width(int columns) {
        if (columns < 1 || columns > ScientificNativeProgram.MAX_COLUMNS) throw invalid();
    }

    private static IllegalArgumentException invalid() { return new IllegalArgumentException("invalid bounded native program data"); }
}
