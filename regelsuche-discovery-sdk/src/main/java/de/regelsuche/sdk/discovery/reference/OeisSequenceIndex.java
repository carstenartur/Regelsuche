package de.regelsuche.sdk.discovery.reference;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Exact, offline identification in a local OEIS-prefix-v1 TSV export. */
public final class OeisSequenceIndex {
    private static final String VERSION = "# OEIS-prefix-v1 ";
    private static final String COLUMNS = "id\toffset\tsource_blob\tterms";
    private static final Pattern GIT_SHA = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern IDENTIFIER = Pattern.compile("A[0-9]{6}");
    private static final Pattern DECIMAL = Pattern.compile("[+-]?[0-9]+");

    private OeisSequenceIndex() {}

    /** One exact alignment. Indices use the original OEIS coordinate, including negative offsets. */
    public record Match(String id, BigInteger offset, BigInteger matchIndex, String sourceBlob, String revision) {}

    /** Successful end-of-file summary. A valid catalog retains its revision even with zero matches. */
    public record Scan(String revision, long entries, long matches) {}

    /**
     * Reports overlapping matches to the sink in file and index order. An empty index searches every alignment.
     * Keeps one catalog row and the prefix in memory. The sink may have received earlier rows if a later row is
     * malformed. Only a successful return certifies that the whole catalog was read. Neither fitting nor online
     * access occurs. The revision and source blobs are the identities declared by the local catalog.
     */
    public static Scan find(Path catalog, List<BigInteger> prefix, Optional<BigInteger> at,
                            Consumer<Match> sink) throws IOException {
        var query = List.copyOf(prefix);
        if (query.isEmpty()) throw new IllegalArgumentException("prefix must contain an integer");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(sink, "sink");
        try (var input = Files.newBufferedReader(catalog)) {
            String revision = readHeader(input);
            long entries = 0;
            long matches = 0;
            String line;
            while ((line = input.readLine()) != null) {
                var entry = parse(line, entries + 3);
                matches += entry.report(query, at, revision, sink);
                entries++;
            }
            return new Scan(revision, entries, matches);
        }
    }

    private static String readHeader(BufferedReader input) throws IOException {
        String header = input.readLine();
        if (header == null || !header.startsWith(VERSION)) throw new IOException("expected OEIS-prefix-v1 header");
        String revision = header.substring(VERSION.length());
        if (!GIT_SHA.matcher(revision).matches()) throw new IOException("invalid OEIS Git revision on line 1");
        if (!COLUMNS.equals(input.readLine())) throw new IOException("unexpected OEIS columns on line 2");
        return revision;
    }

    private static Entry parse(String line, long lineNumber) throws IOException {
        String[] fields = line.split("\t", -1);
        if (fields.length != 4 || !IDENTIFIER.matcher(fields[0]).matches() || !GIT_SHA.matcher(fields[2]).matches()) {
            throw new IOException("invalid OEIS fields on line " + lineNumber);
        }
        var terms = new ArrayList<BigInteger>();
        for (String token : fields[3].split(",", -1)) terms.add(integer(token.strip(), lineNumber));
        return new Entry(fields[0], integer(fields[1], lineNumber), fields[2], terms);
    }

    private static BigInteger integer(String token, long lineNumber) throws IOException {
        if (!DECIMAL.matcher(token).matches()) throw new IOException("invalid integer on line " + lineNumber);
        return new BigInteger(token);
    }

    private record Entry(String id, BigInteger offset, String blob, List<BigInteger> terms) {
        long report(List<BigInteger> query, Optional<BigInteger> at, String revision, Consumer<Match> sink) {
            int first = 0;
            int last = terms.size() - query.size();
            if (at.isPresent()) {
                var position = at.orElseThrow().subtract(offset);
                if (position.signum() < 0 || position.compareTo(BigInteger.valueOf(last)) > 0) return 0;
                first = position.intValueExact();
                last = first;
            }
            long count = 0;
            for (int start = first; start <= last; start++) {
                if (terms.subList(start, start + query.size()).equals(query)) {
                    sink.accept(new Match(id, offset, offset.add(BigInteger.valueOf(start)), blob, revision));
                    count++;
                }
            }
            return count;
        }
    }
}
