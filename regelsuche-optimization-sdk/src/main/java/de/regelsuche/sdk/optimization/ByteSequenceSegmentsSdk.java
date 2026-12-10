package de.regelsuche.sdk.optimization;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;

/** Byte-order proof only: the source consumer still supplies snapshot, effect and chunking laws. */
public final class ByteSequenceSegmentsSdk {
    private ByteSequenceSegmentsSdk() { }
    public static ByteSequenceSegments.Result verify(ByteSequenceSegments.Input source, ByteSequenceSegments.Input target,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ByteSequenceSegments.verify(source, target,
                new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis()),
                cancellation::isCancelled);
    }
}
