package de.regelsuche.math.algorithms.signals;

import java.math.BigInteger;
import java.util.Optional;

/** A mass-preserving proposal targeted at one signed shift. Certification scores all shifts separately. */
public final class OverlapExchange {
    private OverlapExchange() {}

    public record Move(int donor, int receiver, long units) {
        public Move {
            if (donor < 0 || receiver < 0 || donor == receiver || units <= 0) {
                throw new IllegalArgumentException("invalid transfer");
            }
        }

        public long[] apply(long[] heights, long denominator) {
            long[] changed = heights.clone();
            if (denominator <= 0 || units > denominator || donor >= changed.length || receiver >= changed.length
                    || changed[donor] < units || changed[donor] > denominator
                    || changed[receiver] < 0 || changed[receiver] > denominator - units) {
                throw new IllegalArgumentException("transfer exceeds height range");
            }
            changed[donor] -= units;
            changed[receiver] += units;
            return changed;
        }
    }

    /**
     * Apply one signed rational transfer fraction per contiguous band of adjacent pairs.
     * Each band starts at floor(band * pairCount / bandCount). Within a pair the
     * transferable amount is bounded by the headroom of both heights in both directions.
     * Division rounds toward zero. An unpaired final height is retained.
     */
    public static long[] refinePairs(long[] heights, long denominator, long scale, long... coefficients) {
        int pairs = heights.length / 2;
        if (denominator <= 0 || scale <= 0 || coefficients.length == 0 || coefficients.length > pairs) {
            throw new IllegalArgumentException("invalid pair count, band count or scale");
        }
        for (long height : heights) {
            if (height < 0 || height > denominator) throw new IllegalArgumentException("height outside [0,1]");
        }
        long[] result = heights.clone();
        BigInteger divisor = BigInteger.valueOf(scale);
        int begin = 0;
        for (int band = 0; band < coefficients.length; band++) {
            long coefficient = coefficients[band];
            if (coefficient < -scale || coefficient > scale) {
                throw new IllegalArgumentException("pair transfer fraction outside [-1,1]");
            }
            BigInteger multiplier = BigInteger.valueOf(coefficient);
            int end = (int) ((long) (band + 1) * pairs / coefficients.length);
            for (int pair = begin; pair < end; pair++) {
                int left = 2 * pair;
                long a = heights[left], b = heights[left + 1];
                long room = Math.min(Math.min(a, b), denominator - Math.max(a, b));
                long delta = BigInteger.valueOf(room).multiply(multiplier).divide(divisor).longValueExact();
                result[left] = a + delta;
                result[left + 1] = b - delta;
            }
            begin = end;
        }
        return result;
    }

    /** Move units from a maximum eligible derivative to a minimum eligible derivative. */
    public static Optional<Move> propose(long[] heights, long denominator, int lag, long units) {
        if (denominator <= 0 || units <= 0 || units > denominator || Math.abs((long) lag) >= heights.length) {
            throw new IllegalArgumentException("invalid denominator, signed shift or transfer");
        }
        for (long height : heights) {
            if (height < 0 || height > denominator) throw new IllegalArgumentException("height outside [0,1]");
        }
        long high = Long.MIN_VALUE, low = Long.MAX_VALUE;
        int donor = -1, receiver = -1;
        for (int i = 0; i < heights.length; i++) {
            long right = (long) i + lag, left = (long) i - lag;
            long slope = right >= 0 && right < heights.length ? denominator - heights[(int) right] : 0;
            if (left >= 0 && left < heights.length) slope -= heights[(int) left];
            if (heights[i] >= units && (donor < 0 || slope > high)) {
                high = slope;
                donor = i;
            }
            if (heights[i] <= denominator - units && (receiver < 0 || slope < low)) {
                low = slope;
                receiver = i;
            }
        }
        return donor >= 0 && receiver >= 0 && high > low
                ? Optional.of(new Move(donor, receiver, units)) : Optional.empty();
    }
}
