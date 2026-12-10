package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments.*;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ByteSequenceSegmentsTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 10_000, 5_000);
    @Test void allSplitPointsAcrossDigestBlockBoundariesPreserveTheCompleteBytes() throws Exception {
        byte[] bytes = new byte[257]; new Random(91).nextBytes(bytes);
        var source = new Input(List.of(new Segment("input-v1", bytes.length, 0, bytes.length)));
        for (int split = 0; split <= bytes.length; split++) {
            var target = new Input(List.of(new Segment("input-v1", bytes.length, 0, split),
                    new Segment("input-v1", bytes.length, split, bytes.length - split)));
            assertEquals(bytes.length, ByteSequenceSegments.verify(source, target, LIMITS, () -> false).value().orElseThrow().length());
            var joined = new ByteArrayOutputStream(); var digest = MessageDigest.getInstance("SHA-512");
            for (var segment : target.segments()) {
                joined.write(bytes, segment.offset(), segment.length());
                digest.update(bytes, segment.offset(), segment.length());
            }
            assertArrayEquals(bytes, joined.toByteArray());
            assertArrayEquals(MessageDigest.getInstance("SHA-512").digest(bytes), digest.digest());
        }
    }
    @Test void orderVersionCapacityAndJavaOverflowAreIndependentBoundaries() {
        var a = new Segment("a-before-callback", 3, 0, 3); var b = new Segment("b", 5, 0, 5);
        var source = new Input(List.of(a, b));
        for (var target : List.of(new Input(List.of(b, a)),
                new Input(List.of(new Segment("a-after-callback", 3, 0, 3), b)),
                new Input(List.of(new Segment("a-before-callback", 4, 0, 3), b)),
                new Input(List.of(new Segment("a-before-callback", 3, -1, 3), b))))
            assertTrue(ByteSequenceSegments.verify(source, target, LIMITS, () -> false).value().isEmpty());
        var oversized = new Input(List.of(new Segment("a", Integer.MAX_VALUE, 0, Integer.MAX_VALUE),
                new Segment("b", 1, 0, 1)));
        assertEquals("CONCATENATION_LENGTH_OVERFLOW", ByteSequenceSegments.verify(oversized, oversized, LIMITS, () -> false).reason());
    }
    @Test void doesNotMaterializeHugeValidStreamsAndChargesTheirDescription() {
        var source = new Input(List.of(new Segment("a", Integer.MAX_VALUE, 0, Integer.MAX_VALUE)));
        var parts = new ArrayList<Segment>();
        parts.add(new Segment("a", Integer.MAX_VALUE, 0, 17));
        parts.add(new Segment("a", Integer.MAX_VALUE, 17, Integer.MAX_VALUE - 17));
        var target = new Input(parts);
        var result = ByteSequenceSegments.verify(source, target, LIMITS, () -> false);
        assertEquals(Integer.MAX_VALUE, result.value().orElseThrow().length());
        assertTrue(ByteSequenceSegments.verify(source, target, LIMITS.withMaximumWork(result.work()), () -> false).value().isPresent());
        assertTrue(ByteSequenceSegments.verify(source, target, LIMITS.withMaximumWork(result.work() - 1), () -> false).value().isEmpty());
        assertTrue(ByteSequenceSegments.verify(source, target, LIMITS, () -> true).value().isEmpty());
    }
}
