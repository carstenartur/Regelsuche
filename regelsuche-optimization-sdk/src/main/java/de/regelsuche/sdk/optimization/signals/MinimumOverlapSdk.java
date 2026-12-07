package de.regelsuche.sdk.optimization.signals;

import de.regelsuche.math.algorithms.signals.CompactOverlapSearch;
import de.regelsuche.math.algorithms.signals.MinimumOverlap;
import de.regelsuche.math.algorithms.signals.LongOverlapVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.math.algorithms.signals.OverlapExchange;
import java.math.BigInteger;
import java.util.Optional;
import java.util.List;

/** Search compact density rules and independently score an arbitrary equal-cell rational witness. */
public final class MinimumOverlapSdk {
    private MinimumOverlapSdk() {}

    public static CompactOverlapSearch.Result search(int cells, int knots, int evaluations, long seed,
            CancellationToken cancellation) {
        return CompactOverlapSearch.search(cells, knots, evaluations, seed, cancellation::isCancelled);
    }

    public static Optional<OverlapExchange.Move> proposeExchange(long[] heights, long denominator,
            int signedShift, long units) {
        return OverlapExchange.propose(heights, denominator, signedShift, units);
    }

    public static long[] refinePairs(long[] heights, long denominator, long scale, long... coefficients) {
        return OverlapExchange.refinePairs(heights, denominator, scale, coefficients);
    }

    public static MinimumOverlap.Certificate certify(long[] heights, long denominator, long maxWorkspaceBytes) {
        return LongOverlapVerifier.certify(heights, denominator, maxWorkspaceBytes);
    }

    public static MinimumOverlap.Certificate certify(List<BigInteger> heights, BigInteger denominator,
            long maxPackedBytes) {
        return MinimumOverlap.certify(heights, denominator, maxPackedBytes);
    }
}
