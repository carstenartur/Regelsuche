package de.regelsuche.math.algorithms.signals;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.scalar.ExactRational;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.GZIPInputStream;

class LongOverlapVerifierTest {
    @Test
    void matchesSignedLagReferenceAcrossSeveralModulusCounts() {
        var random = new Random(1221);
        for (long denominator : new long[] {2, 1024, 1L << 31, 1L << 50, Long.MAX_VALUE - 1}) {
            for (int n : new int[] {1, 2, 4, 7, 15, 28, 64, 123}) {
                long[] heights = new long[n];
                for (int i = 0; i + 1 < n; i += 2) {
                    heights[i] = random.nextLong(denominator);
                    heights[i + 1] = denominator - heights[i];
                }
                if ((n & 1) == 1) heights[n - 1] = denominator / 2;
                for (int i = n - 1; i > 0; i--) {
                    int j = random.nextInt(i + 1);
                    long v = heights[i];
                    heights[i] = heights[j];
                    heights[j] = v;
                }
                var source = Arrays.stream(heights).mapToObj(BigInteger::valueOf).toList();
                assertEquals(
                        MinimumOverlap.certify(source, BigInteger.valueOf(denominator), 50000),
                        LongOverlapVerifier.certify(
                                heights,
                                denominator,
                                LongOverlapVerifier.requiredWorkspaceBytes(n, denominator)));
            }
        }
    }

    @Test
    void rejectsMassRangeAndWorkspaceErrors() {
        assertThrows(
                IllegalArgumentException.class,
                () -> LongOverlapVerifier.certify(new long[] {1, 0}, 4, 2048));
        assertThrows(
                IllegalArgumentException.class,
                () -> LongOverlapVerifier.certify(new long[] {5, -1}, 4, 2048));
        assertThrows(
                IllegalArgumentException.class,
                () -> LongOverlapVerifier.requiredWorkspaceBytes(0, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> LongOverlapVerifier.requiredWorkspaceBytes((1 << 24) + 1, 2));
        long bytes = LongOverlapVerifier.requiredWorkspaceBytes(2, 4);
        assertThrows(
                IllegalArgumentException.class,
                () -> LongOverlapVerifier.certify(new long[] {4, 0}, 4, bytes - 1));
        // The asymmetric optimum is positive for [1,0]; reversing the vector reverses the sign.
        assertEquals(1, LongOverlapVerifier.certify(new long[] {4, 0}, 4, bytes).signedCellShift());
        assertEquals(
                -1, LongOverlapVerifier.certify(new long[] {0, 4}, 4, bytes).signedCellShift());
        assertEquals(
                -1,
                LongOverlapVerifier.certify(new long[] {0, 4, 0, 4}, 4, 4096).signedCellShift());
        assertEquals(
                -2,
                LongOverlapVerifier.certify(new long[] {0, 4, 4, 0}, 4, 4096).signedCellShift());
    }

    @Test
    @EnabledIfSystemProperty(named = "originalOverlapGzip", matches = ".+")
    void replayFengAndRefinementFromRawCells() throws Exception {
        checkFile(
                Path.of(System.getProperty("originalOverlapGzip")),
                true,
                780144,
                "28664718063427003272977060178822533352377",
                "75264000000000000000000000000000000000000");
        checkFile(
                Path.of(System.getProperty("refinedOverlapBinary")),
                false,
                -986480,
                "229317744507415841391549930477472709402929",
                "602112000000000000000000000000000000000000");
    }

    private static void checkFile(Path path, boolean gzip, int shift, String num, String den)
            throws Exception {
        long[] cells = new long[2408448];
        try (InputStream stream = Files.newInputStream(path);
                var input =
                        new DataInputStream(
                                new BufferedInputStream(
                                        gzip ? new GZIPInputStream(stream) : stream))) {
            for (int i = 0; i < cells.length; i++) cells[i] = Long.reverseBytes(input.readLong());
            assertEquals(-1, input.read());
        }
        long d = 1_000_000_000_000_000_000L;
        long budget = LongOverlapVerifier.requiredWorkspaceBytes(cells.length, d);
        var certificate = LongOverlapVerifier.certify(cells, d, budget);
        assertEquals(
                new ExactRational(new BigInteger(num), new BigInteger(den)), certificate.maximum());
        assertEquals(shift, certificate.signedCellShift());
    }
}
