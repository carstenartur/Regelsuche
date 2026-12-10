package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Proves byte order for concatenation versus segmented consumption without materializing bytes.
 * Source versions identify stable complete array contents, not just Java references. Consumers must
 * separately prove chunk-invariant consumption and retain null/range/overflow checks and effects.
 */
public final class ByteSequenceSegments {
    public record Segment(String version, int capacity, int offset, int length) {
        public Segment { Objects.requireNonNull(version); }
    }
    public record Input(List<Segment> segments) {
        public Input { segments = List.copyOf(segments); }
    }
    public record Result(Optional<Verified> value, String reason, long work) { }
    public static final class Verified {
        private final Input source;
        private final Input target;
        private final int length;
        private Verified(Input source, Input target, int length) {
            this.source = source; this.target = target; this.length = length;
        }
        public Input source() { return source; }
        public Input target() { return target; }
        public int length() { return length; }
    }
    private ByteSequenceSegments() { }

    public static Result verify(Input source, Input target, IterationLimits limits, BooleanSupplier cancelled) {
        Objects.requireNonNull(source); Objects.requireNonNull(target);
        var work = new CertificateWork(limits, cancelled);
        try {
            work.cells(4L * (source.segments().size() + target.segments().size()));
            int length = length(source, work);
            require(length == length(target, work), "SEQUENCE_LENGTH");
            int left = 0, right = 0, leftOffset = 0, rightOffset = 0;
            while (left < source.segments().size() && right < target.segments().size()) {
                work.charge(1);
                Segment a = source.segments().get(left), b = target.segments().get(right);
                int remainingA = a.length() - leftOffset, remainingB = b.length() - rightOffset;
                if (remainingA == 0) { left++; leftOffset = 0; continue; }
                if (remainingB == 0) { right++; rightOffset = 0; continue; }
                work.charge(1L + a.version().length() + b.version().length());
                require(a.version().equals(b.version()) && a.capacity() == b.capacity()
                        && a.offset() + leftOffset == b.offset() + rightOffset, "SEQUENCE_VALUE_OR_ORDER");
                int consumed = Math.min(remainingA, remainingB);
                leftOffset += consumed; rightOffset += consumed;
            }
            work.charge(0);
            return new Result(Optional.of(new Verified(source, target, length)), "VERIFIED", work.used());
        } catch (IllegalArgumentException invalid) {
            return new Result(Optional.empty(), invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }
    private static int length(Input input, CertificateWork work) {
        long length = 0;
        for (Segment segment : input.segments()) {
            work.charge(1L + segment.version().length());
            require(!segment.version().isEmpty() && segment.capacity() >= 0 && segment.offset() >= 0
                    && segment.length() >= 0 && segment.offset() <= segment.capacity()
                    && segment.length() <= segment.capacity() - segment.offset(), "SEQUENCE_RANGE");
            length += segment.length();
            require(length <= Integer.MAX_VALUE, "CONCATENATION_LENGTH_OVERFLOW");
        }
        return (int) length;
    }
    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }
}
