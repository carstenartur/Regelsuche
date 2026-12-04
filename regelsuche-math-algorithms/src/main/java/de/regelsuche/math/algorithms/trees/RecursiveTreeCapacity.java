package de.regelsuche.math.algorithms.trees;

import static de.regelsuche.scalar.ExactRational.ONE;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Conserved flows on infinite trees with branching promotions at geometrically spaced depths. */
public final class RecursiveTreeCapacity {
    private RecursiveTreeCapacity() {}

    /**
     * At depth n>=1 there are b^n c^(1+floor(log_q(n))) vertices. Each vertex receives
     * rootMass divided by that count. At depth q^k its parent has b*c children; otherwise b.
     * The claim is that every ray has sum (lambda^(-2n) flow(n))^2 <= 1.
     */
    public record Family(int baseBranching, int promotion, int spacing,
                         ExactRational lambda, ExactRational rootMass) {
        public Family {
            Objects.requireNonNull(lambda);
            Objects.requireNonNull(rootMass);
            if (baseBranching < 1 || promotion < 1 || spacing < 2
                    || lambda.signum() <= 0 || lambda.compareTo(ONE) >= 0 || rootMass.signum() <= 0)
                throw new IllegalArgumentException("INVALID_TREE_FAMILY");
        }
        public long maximumBranching() { return (long) baseBranching * promotion; }
    }

    public enum Kind { CRITICAL_GEOMETRIC_BLOCKS, SUPERCRITICAL_GEOMETRIC_MAJORANT }
    public record Certificate(Family source, Kind kind, ExactRational potentialUpperBound) {
        public Certificate { Objects.requireNonNull(source); Objects.requireNonNull(kind); Objects.requireNonNull(potentialUpperBound); }
    }
    public record Request(List<Integer> baseBranchings, List<Integer> promotions, List<Integer> spacings,
                          ExactRational lambda, ExactRational rootMass, long maximumBranching) {
        public Request {
            baseBranchings = List.copyOf(baseBranchings);
            promotions = List.copyOf(promotions);
            spacings = List.copyOf(spacings);
            Objects.requireNonNull(lambda); Objects.requireNonNull(rootMass);
            if (maximumBranching < 1) throw new IllegalArgumentException("INVALID_BRANCHING_LIMIT");
            for (int b : baseBranchings) if (b < 1) throw new IllegalArgumentException("INVALID_BRANCHING");
            for (int c : promotions) if (c < 1) throw new IllegalArgumentException("INVALID_PROMOTION");
            for (int q : spacings) if (q < 2) throw new IllegalArgumentException("INVALID_SPACING");
            new Family(1, 1, 2, lambda, rootMass);
        }
    }
    /** Complete concerns this finite grammar and these sufficient proof rules, not all infinite trees. */
    public record Result(Optional<Certificate> certificate, boolean complete, String reason,
                         long work, int candidatesChecked) {}

    public static Result certify(Family source, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var certificate = construct(source, work, cancellation, 0);
            return new Result(Optional.ofNullable(certificate), true,
                certificate == null ? "NO_CAPACITY_CERTIFICATE" : "VERIFIED_ALL_DEPTHS", work.used(), 1);
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), false, stop.getMessage(), work.used(), 0);
        }
    }

    /** Chooses the smallest maximum branching among candidates accepted by the declared proof rules. */
    public static Result search(Request request, int maximumCandidates, IterationLimits limits,
                                BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        Certificate best = null;
        int checked = 0;
        try {
            long retained = (long) request.baseBranchings().size() + request.promotions().size()
                + request.spacings().size() + 24;
            work.cells(retained);
            work.charge(retained);
            for (int b : request.baseBranchings()) for (int c : request.promotions()) for (int q : request.spacings()) {
                work.charge(1);
                if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                var family = new Family(b, c, q, request.lambda(), request.rootMass());
                Certificate candidate = family.maximumBranching() > request.maximumBranching() ? null
                    : construct(family, work, cancellation, retained);
                checked++;
                if (candidate != null && (best == null || family.maximumBranching() < best.source().maximumBranching())) best = candidate;
            }
            work.charge(0);
            return new Result(Optional.ofNullable(best), true, "COMPLETE_DECLARED_PROOF_GRAMMAR", work.used(), checked);
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.ofNullable(best), false, stop.getMessage(), work.used(), checked);
        }
    }

    private static Certificate construct(Family source, CertificateWork work, BooleanSupplier cancellation, long retained) {
        Objects.requireNonNull(source);
        work.cells(retained + 32);
        var bLambdaSquared = work.mul(ExactRational.integer(source.baseBranching()), work.mul(source.lambda(), source.lambda()));
        var cSquared = work.mul(ExactRational.integer(source.promotion()), ExactRational.integer(source.promotion()));
        var massSquared = work.mul(source.rootMass(), source.rootMass());
        ExactRational bound;
        Kind kind;
        if (bLambdaSquared.equals(ONE)) {
            var denominator = work.sub(cSquared, ExactRational.integer(source.spacing()));
            if (denominator.signum() <= 0) return null;
            bound = work.div(work.mul(massSquared, ExactRational.integer(source.spacing() - 1L)), denominator);
            kind = Kind.CRITICAL_GEOMETRIC_BLOCKS;
        } else if (bLambdaSquared.compareTo(ONE) > 0) {
            var ratio = work.div(ONE, work.mul(bLambdaSquared, bLambdaSquared));
            bound = work.div(work.mul(massSquared, ratio), work.mul(cSquared, work.sub(ONE, ratio)));
            kind = Kind.SUPERCRITICAL_GEOMETRIC_MAJORANT;
        } else return null;
        if (bound.compareTo(ONE) > 0) return null;
        var evidence = new Certificate(source, kind, bound);
        var verified = RecursiveTreeCapacityVerifier.verify(source, evidence, work.remainingLimits(retained + 16), cancellation);
        work.chargeCompleted(verified.work());
        if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
        work.charge(0);
        return evidence;
    }
}
