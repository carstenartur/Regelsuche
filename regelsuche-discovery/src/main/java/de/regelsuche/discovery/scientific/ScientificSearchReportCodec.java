package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Versioned data-only report around the unchanged law archive format. It preserves provider
 * configuration and invocation evidence, not data, unknown base-search options or proof claims.
 */
public final class ScientificSearchReportCodec {
    private static final int MAGIC = 0x52535131; // RSQ1
    private static final int MAX_BYTES = 4_194_304;
    private ScientificSearchReportCodec() {}

    public record Snapshot(EquationProviderConfiguration providers, ScientificLawArchive laws,
                           List<EquationSearchEvidence> searches) {
        public Snapshot {
            Objects.requireNonNull(providers, "providers");
            Objects.requireNonNull(laws, "laws");
            searches = List.copyOf(searches);
            bounded(searches.size(), 1024);
            for (var search : searches) {
                search.configuration().ifPresent(value -> {
                    if (!value.equals(providers.canonical())) {
                        throw new IllegalArgumentException("report configuration differs from invocation evidence");
                    }
                });
                if (providers.enabled() && search.configuration().isEmpty()) {
                    throw new IllegalArgumentException("configured report requires invocation-bound configuration");
                }
            }
        }
    }

    public static byte[] encode(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(MAGIC);
            writeText(out, snapshot.providers().canonical());
            byte[] laws = ScientificLawArchiveCodec.encode(snapshot.laws());
            out.writeInt(laws.length);
            out.write(laws);
            out.writeInt(snapshot.searches().size());
            for (var search : snapshot.searches()) {
                ScientificSearchDiagnosticsCodec.write(out, search, snapshot.providers());
                bounded(bytes.size(), MAX_BYTES);
            }
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new IllegalArgumentException("cannot encode scientific search report", ex);
        }
    }

    public static Snapshot decode(byte[] document) {
        Objects.requireNonNull(document, "document");
        bounded(document.length, MAX_BYTES);
        try {
            var in = new DataInputStream(new ByteArrayInputStream(document));
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("unsupported scientific search report");
            var providers = EquationProviderConfiguration.parse(readText(in));
            int length = bounded(in.readInt(), Math.min(1_048_576, in.available()));
            var laws = ScientificLawArchiveCodec.decode(in.readNBytes(length));
            int count = bounded(in.readInt(), 1024);
            var searches = new ArrayList<EquationSearchEvidence>(count);
            for (int i = 0; i < count; i++) searches.add(ScientificSearchDiagnosticsCodec.read(in, providers));
            if (in.read() != -1) throw new IllegalArgumentException("trailing scientific search report data");
            var snapshot = new Snapshot(providers, laws, searches);
            if (!java.util.Arrays.equals(document, encode(snapshot))) {
                throw new IllegalArgumentException("noncanonical scientific search report");
            }
            return snapshot;
        } catch (IOException ex) {
            throw new IllegalArgumentException("invalid scientific search report", ex);
        }
    }

    static int bounded(int number, int maximum) {
        if (number < 0 || number > maximum) throw new IllegalArgumentException("scientific report count outside range");
        return number;
    }

    static void writeText(DataOutputStream out, String text) throws IOException {
        var encoded = StandardCharsets.UTF_8.newEncoder().encode(java.nio.CharBuffer.wrap(text));
        byte[] bytes = new byte[bounded(encoded.remaining(), 16_384)];
        encoded.get(bytes);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    static String readText(DataInputStream in) throws IOException {
        int count = bounded(in.readInt(), Math.min(16_384, in.available()));
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(in.readNBytes(count))).toString();
    }
}
