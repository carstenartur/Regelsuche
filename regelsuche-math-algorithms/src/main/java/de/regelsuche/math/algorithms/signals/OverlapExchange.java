package de.regelsuche.math.algorithms.signals;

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
