package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentArchive;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificSearchMemory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Bounded, data-only fragment and action snapshot; uses the existing canonical law/tree transport. */
public final class ScientificLearningCodec {
    private static final int MAGIC = 0x52534631; // RSF1
    private static final int MAX_BYTES = 4_194_304;
    private static final int MAX_LAWS = 1_048_576;
    private ScientificLearningCodec() {}

    public record Snapshot(ScientificFragmentArchive fragments, ScientificSearchMemory memory) {
        public Snapshot { Objects.requireNonNull(fragments); Objects.requireNonNull(memory); }
    }

    public static byte[] encode(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(MAGIC);
            var entries = snapshot.fragments().fragments().stream().map(ScientificLearningCodec::law).toList();
            byte[] laws = ScientificLawArchiveCodec.encode(new ScientificLawArchive(entries));
            out.writeInt(laws.length);
            out.write(laws);
            for (var fragment : snapshot.fragments().fragments()) {
                out.writeInt(fragment.sourceIds().size());
                for (var source : fragment.sourceIds()) writeText(out, source);
                bounded(bytes.size(), MAX_BYTES);
            }
            out.writeInt(snapshot.memory().statistics().size());
            for (var statistic : snapshot.memory().statistics()) {
                out.writeInt(statistic.action().ordinal());
                out.writeLong(statistic.attempts());
                out.writeDouble(statistic.qualitySum());
                out.writeLong(statistic.evaluations());
            }
            bounded(bytes.size(), MAX_BYTES);
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new IllegalArgumentException("cannot encode scientific learning snapshot", ex);
        }
    }

    public static Snapshot decode(byte[] document) {
        Objects.requireNonNull(document, "document");
        bounded(document.length, MAX_BYTES);
        try {
            var in = new DataInputStream(new ByteArrayInputStream(document));
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("unsupported scientific learning snapshot");
            int length = bounded(in.readInt(), Math.min(MAX_LAWS, in.available()));
            var laws = ScientificLawArchiveCodec.decode(in.readNBytes(length));
            var fragments = new ArrayList<ScientificFragmentArchive.Fragment>();
            for (var entry : laws.entries()) fragments.add(fragment(entry, in));
            int count = bounded(in.readInt(), ScientificSearchMemory.Action.values().length);
            var statistics = new ArrayList<ScientificSearchMemory.Statistic>();
            for (int i = 0; i < count; i++) {
                int action = bounded(in.readInt(), ScientificSearchMemory.Action.values().length - 1);
                statistics.add(new ScientificSearchMemory.Statistic(ScientificSearchMemory.Action.values()[action],
                        in.readLong(), in.readDouble(), in.readLong()));
            }
            if (in.read() != -1) throw new IllegalArgumentException("trailing scientific learning data");
            return new Snapshot(new ScientificFragmentArchive(fragments), new ScientificSearchMemory(statistics));
        } catch (IOException ex) {
            throw new IllegalArgumentException("invalid scientific learning snapshot", ex);
        }
    }

    private static ScientificLawArchive.Entry law(ScientificFragmentArchive.Fragment fragment) {
        return new ScientificLawArchive.Entry(fragment.key(), fragment.units(), new EquationModel("learned_fragment",
                fragment.formula().expression(), fragment.nodes(), 0, fragment.formula()));
    }

    private static ScientificFragmentArchive.Fragment fragment(ScientificLawArchive.Entry entry, DataInputStream in)
            throws IOException {
        if (!entry.model().family().equals("learned_fragment") || entry.model().fittedParameterCount() != 0) {
            throw new IllegalArgumentException("invalid fragment transport metadata");
        }
        int count = bounded(in.readInt(), 64);
        var sources = new ArrayList<String>();
        for (int i = 0; i < count; i++) sources.add(readText(in));
        return new ScientificFragmentArchive.Fragment(entry.id(), entry.model().archiveFormula().orElseThrow(),
                entry.units(), sources, entry.model().complexity());
    }

    private static int bounded(int value, int maximum) {
        if (value < 0 || value > maximum) throw new IllegalArgumentException("scientific learning count outside range");
        return value;
    }

    private static void writeText(DataOutputStream out, String value) throws IOException {
        var encoded = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(value));
        byte[] bytes = new byte[bounded(encoded.remaining(), 2048)];
        encoded.get(bytes);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readText(DataInputStream in) throws IOException {
        int count = bounded(in.readInt(), Math.min(2048, in.available()));
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(in.readNBytes(count))).toString();
    }
}
