package de.regelsuche.sdk.discovery;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.TWO;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.sdk.discovery.reference.OeisSequenceIndex;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OeisSequenceIndexTest {
    private static final String REVISION = "bad7b4f6390ba97a8a74ae5622c6dd7da5606216";
    private static final String BLOB = "e1d4182b881e036223dec2dced705bd96a5fdc5a";
    private static final String HEADER = "# OEIS-prefix-v1 " + REVISION + "\nid\toffset\tsource_blob\tterms\n";
    @TempDir Path temporary;

    @Test
    void retainsAllSixRealAlternativesAndThePublishedFibonacciBlob() throws IOException {
        var directory = Path.of(System.getProperty("regelsuche.repositoryRoot", ".")).toAbsolutePath();
        while (directory != null && !Files.isDirectory(directory.resolve("docs/research/oeis-recurrences"))) {
            directory = directory.getParent();
        }
        var catalog = java.util.Objects.requireNonNull(directory).resolve("docs/research/oeis-recurrences/catalog.tsv");
        var hits = new ArrayList<OeisSequenceIndex.Match>();
        var read = OeisSequenceIndex.find(catalog, List.of(ONE, ONE, TWO), Optional.of(ZERO), hits::add);
        assertEquals(new OeisSequenceIndex.Scan(REVISION, 15, 6), read);
        assertEquals(List.of("A000041", "A000085", "A000108", "A000142", "A001006", "A001181"),
                hits.stream().map(OeisSequenceIndex.Match::id).toList());
        hits.clear();
        OeisSequenceIndex.find(catalog, List.of(ZERO, ONE, ONE, TWO), Optional.empty(), hits::add);
        assertEquals(List.of(new OeisSequenceIndex.Match("A000045", ZERO, ZERO, BLOB, REVISION)), hits);
    }

    @Test
    void preservesOverlapsSignedArbitraryPrecisionAndIndicesOutsideTheMachineRange() throws IOException {
        var base = BigInteger.TEN.pow(65).negate();
        var huge = BigInteger.TEN.pow(94);
        var catalog = temporary.resolve("index.tsv");
        Files.writeString(catalog, HEADER + "A000001\t" + base + "\t" + BLOB + "\t-7,-7,-7," + huge + "\n");
        var hits = new ArrayList<OeisSequenceIndex.Match>();
        var minusSeven = BigInteger.valueOf(-7);
        OeisSequenceIndex.find(catalog, List.of(minusSeven, minusSeven), Optional.empty(), hits::add);
        assertEquals(List.of(base, base.add(ONE)), hits.stream().map(OeisSequenceIndex.Match::matchIndex).toList());
        hits.clear();
        OeisSequenceIndex.find(catalog, List.of(minusSeven, huge), Optional.of(base.add(TWO)), hits::add);
        assertEquals(List.of(new OeisSequenceIndex.Match("A000001", base, base.add(TWO), BLOB, REVISION)), hits);
        hits.clear();
        var none = OeisSequenceIndex.find(catalog, List.of(huge), Optional.of(huge), hits::add);
        assertEquals(new OeisSequenceIndex.Scan(REVISION, 1, 0), none);
        assertTrue(hits.isEmpty());
    }

    @Test
    void rejectsAnEmptyQueryAndMalformedRevisionColumnsIdentityOrNumericData() throws IOException {
        var catalog = temporary.resolve("index.tsv");
        assertThrows(IllegalArgumentException.class, () -> OeisSequenceIndex.find(catalog, List.of(), Optional.empty(), m -> {}));
        for (var malformed : List.of("", HEADER.replace(REVISION, "HEAD"), HEADER.replace("source_blob", "blob"),
                HEADER + "X000001\t0\t" + BLOB + "\t1", HEADER + "A000001\t0\tbad\t1",
                HEADER + "A000001\t1.0\t" + BLOB + "\t1", HEADER + "A000001\t0\t" + BLOB + "\t1,",
                HEADER + "A000001\t0\t" + BLOB + "\t1,NaN")) {
            Files.writeString(catalog, malformed);
            assertThrows(IOException.class, () -> OeisSequenceIndex.find(catalog, List.of(ONE), Optional.empty(), m -> {}));
        }
    }
}
