package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Problem;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Certificate;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Law;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Independently checks each source-conditioned partition and the resulting rank interval; it does not certify RNG fairness. */
public final class ConditionalCountVerifier {
    private ConditionalCountVerifier() {}
    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(Law source, Certificate certificate, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(certificate);
        var work = new CertificateWork(limits, cancellation);
        try {
            if (!SamplingSupport.sameLaw(source, certificate.source(), work)) throw new SamplingSupport.Invalid("SOURCE_MISMATCH");
            int n = source.problem().variableCount();
            if (certificate.assignment().size() != n) throw new SamplingSupport.Invalid("ASSIGNMENT_SHAPE");
            if (certificate.branches().size() != n - source.problem().fixed().size())
                throw new SamplingSupport.Invalid("BRANCH_COUNT");
            long retained = SamplingSupport.inspect(source, work) + 10L * n + 16
                + SamplingSupport.sampleCells(certificate, work);
            work.cells(retained);
            checkCount(source.problem(), certificate.total(), retained, work, cancellation);
            BigInteger parent = certificate.total().total();
            if (parent.signum() <= 0) throw new SamplingSupport.Invalid("NONPOSITIVE_TOTAL");
            work.check(certificate.rank()); work.check(certificate.firstRank()); work.check(certificate.mass());
            if (certificate.rank().signum() < 0 || certificate.rank().compareTo(parent) >= 0)
                throw new SamplingSupport.Invalid("RANK_OUT_OF_RANGE");
            checkPath(source, certificate, retained, work, cancellation);
            var weight = SamplingSupport.weight(source.problem(), certificate.assignment(), work);
            if (weight.signum() <= 0 || !weight.equals(certificate.mass())) throw new SamplingSupport.Invalid("LEAF_WEIGHT");
            if (certificate.draw().isPresent()) checkDraw(certificate, work);
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED_INTERVAL_AND_PARTITIONS", work.used());
        } catch (SamplingSupport.Invalid invalid) {
            return new Verification(Status.INVALID, invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static void checkPath(Law source, Certificate certificate, long retained, CertificateWork work,
            BooleanSupplier cancellation) {
        int n = source.problem().variableCount();
        var prefix = new LinkedHashMap<>(source.problem().fixed());
        work.charge(prefix.size());
        BigInteger first = BigInteger.ZERO, parent = certificate.total().total();
        int branchIndex = 0;
        for (int variable = 0; variable < n; variable++) {
            work.charge(1);
            boolean bit = certificate.assignment().get(variable);
            if (source.problem().fixed().containsKey(variable)) {
                if (bit != source.problem().fixed().get(variable)) throw new SamplingSupport.Invalid("FIXED_ASSIGNMENT_MISMATCH");
                continue;
            }
            var branch = certificate.branches().get(branchIndex++);
            if (branch.variable() != variable) throw new SamplingSupport.Invalid("BRANCH_VARIABLE");
            prefix.put(variable, false); work.charge(prefix.size());
            checkCount(new Problem(n, source.problem().factors(), prefix), branch.whenFalse(), retained, work, cancellation);
            prefix.put(variable, true); work.charge(prefix.size());
            checkCount(new Problem(n, source.problem().factors(), prefix), branch.whenTrue(), retained, work, cancellation);
            var left = branch.whenFalse().total();
            var right = branch.whenTrue().total();
            if (!SamplingSupport.add(left, right, work).equals(parent)) throw new SamplingSupport.Invalid("PARTITION_MASS");
            if (bit) first = SamplingSupport.add(first, left, work);
            parent = bit ? right : left;
            prefix.put(variable, bit);
            var end = SamplingSupport.add(first, parent, work);
            if (certificate.rank().compareTo(first) < 0 || certificate.rank().compareTo(end) >= 0)
                throw new SamplingSupport.Invalid("RANK_BRANCH_MISMATCH");
        }
        if (!first.equals(certificate.firstRank()) || !parent.equals(certificate.mass()))
            throw new SamplingSupport.Invalid("INTERVAL_MISMATCH");
    }

    private static void checkCount(Problem source, FiniteConstraintCounter.Certificate certificate,
            long retained, CertificateWork work, BooleanSupplier cancellation) {
        var check = FiniteConstraintVerifier.verify(source, certificate, work.remainingLimits(retained), cancellation);
        work.chargeCompleted(check.work());
        if (check.status() == FiniteConstraintVerifier.Status.UNAVAILABLE) throw new CertificateWork.Stop(check.reason());
        if (!check.valid()) throw new SamplingSupport.Invalid("COUNT_" + check.reason());
    }

    private static void checkDraw(Certificate certificate, CertificateWork work) {
        var draw = certificate.draw().orElseThrow();
        var total = certificate.total().total();
        int width = SamplingSupport.sub(total, BigInteger.ONE, work).bitLength();
        if (draw.width() != width || draw.attempts().isEmpty()) throw new SamplingSupport.Invalid("RANDOM_DRAW_SHAPE");
        for (int i = 0; i < draw.attempts().size(); i++) {
            var attempt = work.check(draw.attempts().get(i));
            if (attempt.signum() < 0 || attempt.bitLength() > width) throw new SamplingSupport.Invalid("RANDOM_DRAW_BITS");
            boolean accepted = attempt.compareTo(total) < 0;
            if (accepted != (i == draw.attempts().size() - 1)) throw new SamplingSupport.Invalid("RANDOM_REJECTION_TRACE");
        }
        if (!draw.attempts().getLast().equals(certificate.rank())) throw new SamplingSupport.Invalid("RANDOM_RANK_MISMATCH");
    }
}
