package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Backend comparison of two already checked candidates. This selector proves no program semantics. */
public final class PairedAllocationSelection {
    public static final int PAIRS = 5;
    public static final int REQUIRED_WINS = 4;
    /** Selection-owned trace cells; the callback receives the remaining workspace allowance. */
    public static final int TRACE_CELLS = 64;

    public record Pair(long baselineBytes, long proposedBytes) { }

    /** A negative byte count means unavailable. work includes unsuccessful measurement work. */
    public record Measurement(long allocatedBytes, long work) {
        public Measurement {
            if (work < 0) throw new IllegalArgumentException("NEGATIVE_MEASUREMENT_WORK");
        }
    }

    /** Use equivalent warmed-up batches and obey the supplied remaining limits. Arbitrary
     * external code cannot be forcibly interrupted; the callback must cooperate with cancellation.
     */
    @FunctionalInterface
    public interface Probe<T> {
        Measurement measure(T candidate, IterationLimits limits, BooleanSupplier cancellation);
    }

    public record Result<T>(Optional<T> value, List<Pair> samples, boolean complete, String reason, long work) {
        public Result { samples = List.copyOf(samples); }
    }

    private PairedAllocationSelection() {}

    public static <T> Result<T> choose(T baseline, T proposed, boolean identicalPlans, Probe<T> probe,
            IterationLimits limits, BooleanSupplier cancellation) {
        return choose(baseline, proposed, identicalPlans, probe, 2, limits, cancellation);
    }

    /** Five execution pairs alternate order. Four strict wins select proposed; otherwise
     * baseline wins. Incomplete measurements cannot select a winner. Identical plans need
     * no measurements. One shared ledger/deadline includes all callbacks and trace transport.
     */
    public static <T> Result<T> choose(T baseline, T proposed, boolean identicalPlans, Probe<T> probe,
            int maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(baseline, "baseline");
        Objects.requireNonNull(proposed, "proposed");
        Objects.requireNonNull(probe, "probe");
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var account = new CertificateWork(limits, cancellation);
        var samples = new ArrayList<Pair>(PAIRS);
        try {
            account.cells(TRACE_CELLS);
            account.charge(1L + 2L * PAIRS);
            if (identicalPlans) return new Result<>(Optional.of(baseline), samples, true, "IDENTICAL_PLANS", account.used());
            if (maximumCandidates < 2) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            int wins = 0;
            for (int pair = 0; pair < PAIRS; pair++) {
                boolean baselineFirst = pair % 2 == 0;
                long first = measure(baselineFirst ? baseline : proposed, probe, account, cancellation);
                long second = measure(baselineFirst ? proposed : baseline, probe, account, cancellation);
                account.charge(1);
                var sample = baselineFirst ? new Pair(first, second) : new Pair(second, first);
                samples.add(sample);
                if (sample.proposedBytes() < sample.baselineBytes()) wins++;
            }
            account.charge(0);
            boolean prefer = wins >= REQUIRED_WINS;
            return new Result<>(Optional.of(prefer ? proposed : baseline), samples, true,
                    prefer ? "MEASURED_PROPOSED" : "MEASURED_BASELINE", account.used());
        } catch (CertificateWork.Stop stop) {
            return new Result<>(Optional.empty(), samples, false, stop.getMessage(), account.used());
        }
    }

    private static <T> long measure(T candidate, Probe<T> probe, CertificateWork account,
            BooleanSupplier cancellation) {
        account.charge(1);
        var remaining = account.remainingLimits(TRACE_CELLS);
        Measurement result;
        try {
            result = Objects.requireNonNull(probe.measure(candidate, remaining, cancellation), "measurement");
        } catch (CertificateWork.Stop stop) {
            // A callback that stops without returning cannot report its incurred work.
            // Conservatively debit its complete allowance, never silently report zero.
            account.chargeCompleted(remaining.maximumWork());
            throw stop;
        }
        if (result.work() > remaining.maximumWork()) throw new IllegalStateException("INVALID_MEASUREMENT_WORK");
        account.chargeCompleted(result.work());
        account.charge(0);
        if (result.allocatedBytes() < 0) throw new CertificateWork.Stop("MEASUREMENT_UNAVAILABLE");
        return result.allocatedBytes();
    }
}
