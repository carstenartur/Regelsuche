package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Problem;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Exact conditional-count intervals and fair-bit rejection ranks under an explicitly declared target law. */
public final class ConditionalCountSampler {
    private ConditionalCountSampler() {}

    public enum Weighting { UNIFORM_FEASIBLE, INTEGER_PRODUCT }

    /** INTEGER_PRODUCT assigns mass equal to the product of the original nonnegative integer factors. */
    public record Law(Problem problem, Weighting weighting) {
        public Law { Objects.requireNonNull(problem); Objects.requireNonNull(weighting); }
    }

    /** Both disjoint children of the current prefix are independently counted. */
    public record Branch(int variable, FiniteConstraintCounter.Certificate whenFalse,
                         FiniteConstraintCounter.Certificate whenTrue) {
        public Branch { Objects.requireNonNull(whenFalse); Objects.requireNonNull(whenTrue); }
    }

    /** All attempts except the last must lie outside [0,total). Fair independent bits are an external assumption. */
    public record RankDraw(int width, List<BigInteger> attempts) {
        public RankDraw { attempts = List.copyOf(attempts); }
    }

    /** The assignment occupies exactly [firstRank, firstRank+mass) in lexicographic variable order. */
    public record Certificate(Law source, BigInteger rank, List<Boolean> assignment,
            BigInteger firstRank, BigInteger mass, FiniteConstraintCounter.Certificate total,
            List<Branch> branches, Optional<RankDraw> draw) {
        public Certificate {
            Objects.requireNonNull(source); Objects.requireNonNull(rank);
            assignment = List.copyOf(assignment);
            Objects.requireNonNull(firstRank); Objects.requireNonNull(mass); Objects.requireNonNull(total);
            branches = List.copyOf(branches); draw = Objects.requireNonNull(draw);
        }
    }

    /** VERIFIED means checked feasibility and trace consistency, not a distributional claim about successful bounded returns. */
    public enum Status { VERIFIED, EMPTY, INVALID, UNAVAILABLE }

    public record Result(Status status, String reason, long work, int countsStarted,
                         long randomBits, Optional<Certificate> certificate) {}

    public static Result unrank(Law law, BigInteger rank, int maximumCounts,
            IterationLimits limits, BooleanSupplier cancellation) {
        return run(law, Objects.requireNonNull(rank), null, null, maximumCounts, limits, cancellation);
    }

    public static Result rank(Law law, List<Boolean> assignment, int maximumCounts,
            IterationLimits limits, BooleanSupplier cancellation) {
        return run(law, null, Objects.requireNonNull(assignment), null, maximumCounts, limits, cancellation);
    }

    /**
     * Each requested random bit is charged before invoking the caller. Rejection, never remainder reduction, chooses the rank.
     * With fair independent bits and uncensored completion the assignment has the declared law. Rank-dependent resource
     * failures can bias the collection of successful returns: a checked trace does not certify RNG fairness or remove that bias.
     */
    public static Result sample(Law law, BooleanSupplier randomBit, int maximumCounts,
            IterationLimits limits, BooleanSupplier cancellation) {
        return run(law, null, null, Objects.requireNonNull(randomBit), maximumCounts, limits, cancellation);
    }

    private static Result run(Law law, BigInteger rank, List<Boolean> requested, BooleanSupplier randomBit,
            int maximumCounts, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(law);
        if (maximumCounts < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        var session = new Session(maximumCounts, work, cancellation);
        try {
            int n = law.problem().variableCount();
            session.retained = SamplingSupport.inspect(law, work) + 10L * n + 16;
            work.cells(session.retained);
            if (requested != null) {
                if (requested.size() != n) throw new SamplingSupport.Invalid("ASSIGNMENT_SHAPE");
                work.charge(n);
                requested = List.copyOf(requested);
                if (SamplingSupport.weight(law.problem(), requested, work).signum() == 0)
                    throw new SamplingSupport.Invalid("ZERO_WEIGHT_ASSIGNMENT");
            }
            var total = session.count(law.problem());
            if (total.total().signum() == 0) return session.result(Status.EMPTY, "ZERO_TOTAL_MASS", null);
            Optional<RankDraw> draw = Optional.empty();
            if (randomBit != null) {
                var drawn = session.draw(total.total(), randomBit);
                draw = Optional.of(drawn);
                rank = drawn.attempts().getLast();
            }
            if (rank != null) {
                work.check(rank);
                if (rank.signum() < 0 || rank.compareTo(total.total()) >= 0)
                    throw new SamplingSupport.Invalid("RANK_OUT_OF_RANGE");
            }
            var certificate = path(law, total, rank, requested, draw, session);
            var verification = ConditionalCountVerifier.verify(law, certificate,
                work.remainingLimits(session.retained), cancellation);
            work.chargeCompleted(verification.work());
            if (verification.status() == ConditionalCountVerifier.Status.UNAVAILABLE)
                throw new CertificateWork.Stop(verification.reason());
            if (!verification.valid()) throw new IllegalStateException("SAMPLE_CERTIFICATE_REJECTED: " + verification.reason());
            work.charge(0);
            return session.result(Status.VERIFIED, randomBit == null ? "VERIFIED_RANK_INTERVAL" : "VERIFIED_RANDOM_RANK_TRACE", certificate);
        } catch (SamplingSupport.Invalid invalid) {
            return session.result(Status.INVALID, invalid.getMessage(), null);
        } catch (CertificateWork.Stop stop) {
            return session.result(Status.UNAVAILABLE, stop.getMessage(), null);
        }
    }

    private static Certificate path(Law law, FiniteConstraintCounter.Certificate total, BigInteger rank,
            List<Boolean> requested, Optional<RankDraw> draw, Session session) {
        int n = law.problem().variableCount();
        var work = session.work;
        work.charge(n + law.problem().fixed().size());
        var assignment = new ArrayList<>(Collections.nCopies(n, false));
        var prefix = new LinkedHashMap<>(law.problem().fixed());
        for (var entry : prefix.entrySet()) assignment.set(entry.getKey(), entry.getValue());
        var branches = new ArrayList<Branch>();
        BigInteger first = BigInteger.ZERO, mass = total.total();
        for (int variable = 0; variable < n; variable++) {
            work.charge(1);
            if (law.problem().fixed().containsKey(variable)) continue;
            prefix.put(variable, false); work.charge(prefix.size());
            var zero = session.count(new Problem(n, law.problem().factors(), prefix));
            prefix.put(variable, true); work.charge(prefix.size());
            var one = session.count(new Problem(n, law.problem().factors(), prefix));
            if (!SamplingSupport.add(zero.total(), one.total(), work).equals(mass))
                throw new IllegalStateException("CONDITIONAL_PARTITION_MISMATCH");
            BigInteger boundary = SamplingSupport.add(first, zero.total(), work);
            boolean bit = requested != null ? requested.get(variable) : rank.compareTo(boundary) >= 0;
            assignment.set(variable, bit); prefix.put(variable, bit);
            if (bit) first = boundary;
            mass = bit ? one.total() : zero.total();
            branches.add(new Branch(variable, zero, one));
            session.retained += 3; work.cells(session.retained);
        }
        work.charge(n + branches.size());
        return new Certificate(law, rank == null ? first : rank, assignment, first, mass, total, branches, draw);
    }

    private static final class Session {
        private final int maximumCounts;
        private final CertificateWork work;
        private final BooleanSupplier cancellation;
        private int counts;
        private long bits;
        private long retained;

        private Session(int maximumCounts, CertificateWork work, BooleanSupplier cancellation) {
            this.maximumCounts = maximumCounts; this.work = work; this.cancellation = cancellation;
        }

        private FiniteConstraintCounter.Certificate count(Problem problem) {
            work.charge(0);
            if (counts == maximumCounts) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            counts++;
            var result = FiniteConstraintCounter.count(problem, work.remainingLimits(retained), cancellation);
            work.chargeCompleted(result.work());
            if (result.status() != FiniteConstraintCounter.Status.EXACT) throw new CertificateWork.Stop(result.reason());
            var certificate = result.certificate().orElseThrow();
            retained += SamplingSupport.certificateCells(certificate, work);
            work.cells(retained);
            return certificate;
        }

        private RankDraw draw(BigInteger total, BooleanSupplier randomBit) {
            int width = SamplingSupport.sub(total, BigInteger.ONE, work).bitLength();
            var attempts = new ArrayList<BigInteger>();
            while (true) {
                work.cells(retained + 2L * attempts.size() + 4);
                BigInteger candidate = BigInteger.ZERO;
                for (int bit = 0; bit < width; bit++) {
                    work.charge(1); bits++;
                    boolean value = randomBit.getAsBoolean();
                    work.charge(0);
                    candidate = work.check(candidate.shiftLeft(1));
                    if (value) candidate = SamplingSupport.add(candidate, BigInteger.ONE, work);
                }
                work.charge(1); attempts.add(candidate);
                if (candidate.compareTo(total) < 0) {
                    retained += 2L * attempts.size() + 2;
                    work.cells(retained); work.charge(attempts.size());
                    return new RankDraw(width, attempts);
                }
            }
        }

        private Result result(Status status, String reason, Certificate certificate) {
            return new Result(status, reason, work.used(), counts, bits, Optional.ofNullable(certificate));
        }
    }
}
