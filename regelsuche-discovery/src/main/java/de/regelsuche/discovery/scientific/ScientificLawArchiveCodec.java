package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** Data-only snapshot of structured, scalar law winners. The embedded trees use the common canonical AST interchange. */
public final class ScientificLawArchiveCodec {
    private static final int MAGIC_V1 = 0x52534C31; // RSL1
    private static final int MAX_BYTES = 1_048_576;
    private static final int MAX_TEXT = 16_384;
    private static final int MAX_TREE = 262_144;
    private static final CompiledAstReplayCodec TREES = new CompiledAstReplayCodec();

    private ScientificLawArchiveCodec() {}

    /** Exports the whole archive or fails with the identifier of an unsupported model. */
    public static byte[] encode(ScientificLawArchive archive) {
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(MAGIC_V1);
            out.writeInt(archive.entries().size());
            for (var entry : archive.entries()) {
                var model = entry.model();
                var tree = model.archiveFormula().flatMap(ScientificFormula::portableTree)
                        .filter(ignored -> model.signalComponent().isEmpty())
                        .orElseThrow(() -> new IllegalArgumentException("cannot export opaque or annotated predictor: " + entry.id()));
                ScientificFormula.fromPortableTree(tree, entry.units().size());
                writeText(out, entry.id(), MAX_TEXT);
                out.writeInt(entry.units().size());
                for (var unit : entry.units()) {
                    writeText(out, unit.dimension(), MAX_TEXT);
                    out.writeDouble(unit.scale());
                    out.writeDouble(unit.offset());
                }
                writeText(out, model.family(), MAX_TEXT);
                out.writeInt(model.complexity());
                out.writeInt(model.fittedParameterCount());
                writeText(out, TREES.encodeExpression(tree), MAX_TREE);
                if (bytes.size() > MAX_BYTES) throw new IllegalArgumentException("archive exceeds one MiB");
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot encode law archive", e);
        }
    }

    /** Loads only version one, declared columns, and the finite set of supported numeric operators. */
    public static ScientificLawArchive decode(byte[] document) {
        if (document.length > MAX_BYTES) throw new IllegalArgumentException("archive exceeds one MiB");
        try {
            var in = new DataInputStream(new ByteArrayInputStream(document));
            if (in.readInt() != MAGIC_V1) throw new IllegalArgumentException("unsupported law archive version");
            int count = bounded(in.readInt(), 0, 64);
            var entries = new ArrayList<ScientificLawArchive.Entry>(count);
            for (int i = 0; i < count; i++) {
                String id = readText(in, MAX_TEXT);
                int columns = bounded(in.readInt(), 1, 8);
                var units = new ArrayList<ScientificLawArchive.Unit>(columns);
                for (int j = 0; j < columns; j++) {
                    units.add(new ScientificLawArchive.Unit(readText(in, MAX_TEXT), in.readDouble(), in.readDouble()));
                }
                String family = readText(in, MAX_TEXT);
                int complexity = in.readInt();
                int parameters = in.readInt();
                var tree = TREES.decodeExpression(readText(in, MAX_TREE));
                var formula = ScientificFormula.fromPortableTree(tree, columns);
                var model = new EquationModel(family, formula.expression(), complexity, parameters, formula);
                entries.add(new ScientificLawArchive.Entry(id, units, model));
            }
            if (in.read() != -1) throw new IllegalArgumentException("trailing law archive data");
            return new ScientificLawArchive(entries);
        } catch (IOException e) {
            throw new IllegalArgumentException("invalid law archive", e);
        }
    }

    private static int bounded(int number, int min, int max) {
        if (number < min || number > max) throw new IllegalArgumentException("law archive count outside range");
        return number;
    }

    private static void writeText(DataOutputStream out, String text, int limit) throws IOException {
        bounded(text.length(), 0, limit);
        var bytes = StandardCharsets.UTF_8.newEncoder().encode(java.nio.CharBuffer.wrap(text));
        byte[] encoded = new byte[bounded(bytes.remaining(), 0, limit)];
        bytes.get(encoded);
        out.writeInt(encoded.length);
        out.write(encoded);
    }

    private static String readText(DataInputStream in, int limit) throws IOException {
        int length = bounded(in.readInt(), 0, Math.min(in.available(), limit));
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(in.readNBytes(length))).toString();
    }
}
