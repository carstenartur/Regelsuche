package de.regelsuche.math.algorithms.linalg;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Certificate;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Infeasible;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch.Result;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Reconstructs candidate LP witnesses from binary64 hints and checks them against the exact source. */
public final class LinearProgramReconstruction {
    private LinearProgramReconstruction() {}

    /** Tries increasingly fine bounded-denominator approximations to a primal point and dual multipliers. */
    public static Result optimal(Problem problem, List<Double> primal, List<Double> dual,
            int maxDenominator, IterationLimits limits) {
        return optimal(problem, primal, dual, maxDenominator, limits, () -> false);
    }

    public static Result optimal(Problem problem, List<Double> primal, List<Double> dual,
            int maxDenominator, IterationLimits limits, BooleanSupplier cancellation) {
        return optimal(problem, primal, dual, maxDenominator, Integer.SIZE, limits, cancellation);
    }

    /** Each tested pair of simultaneously reconstructed vectors counts as one candidate. */
    public static Result optimal(Problem problem, List<Double> primal, List<Double> dual,
            int maxDenominator, int maxCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        return reconstruct(problem, primal, dual, true, maxDenominator, maxCandidates, limits, cancellation);
    }

    /** Tries to reconstruct nonnegative Farkas multipliers. Their scale need not be normalized. */
    public static Result infeasible(Problem problem, List<Double> dual, int maxDenominator,
            IterationLimits limits) {
        return infeasible(problem, dual, maxDenominator, limits, () -> false);
    }

    public static Result infeasible(Problem problem, List<Double> dual, int maxDenominator,
            IterationLimits limits, BooleanSupplier cancellation) {
        return infeasible(problem, dual, maxDenominator, Integer.SIZE, limits, cancellation);
    }

    /** Each tested multiplier vector counts as one candidate. */
    public static Result infeasible(Problem problem, List<Double> dual, int maxDenominator,
            int maxCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        return reconstruct(problem, List.of(), dual, false, maxDenominator, maxCandidates, limits, cancellation);
    }

    private static Result reconstruct(Problem problem, List<Double> primal, List<Double> dual, boolean optimal,
            int maxDenominator, int maxCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(problem);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            if (maxDenominator < 1) return unavailable("INVALID_DENOMINATOR_LIMIT", work);
            if (maxCandidates < 1) return unavailable("CANDIDATE_LIMIT", work);
            if (primal == null || primal.size() != (optimal ? problem.variables() : 0)
                    || dual == null || dual.size() != problem.constraints()) {
                return unavailable("HINT_SHAPE", work);
            }
            long coordinates = (long) primal.size() + dual.size();
            // Original hints, exact inputs, candidate buffers, immutable certificate copies and CF scratch.
            long retained = 2 * coordinates + 24;
            work.cells(problem.storageCells() + retained + 2 * coordinates);
            var pointHints = exactHints(primal, work);
            var multiplierHints = exactHints(dual, work);
            int cap = 1;
            for (int attempt = 0; attempt < maxCandidates; attempt++) {
                var bound = BigInteger.valueOf(cap);
                var y = approximate(multiplierHints, bound, work);
                Certificate candidate = optimal
                    ? new Optimal(problem, approximate(pointHints, bound, work), y)
                    : new Infeasible(problem, y);
                var verification = LinearProgramVerifier.verify(problem, candidate, false, retained, work);
                work.charge(0);
                if (verification.valid()) {
                    return new Result(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(candidate));
                }
                if (cap == maxDenominator) return unavailable("NO_VERIFIED_RECONSTRUCTION", work);
                cap = (int) Math.min(maxDenominator, 2L * cap);
            }
            return unavailable("CANDIDATE_LIMIT", work);
        } catch (CertificateWork.Stop stop) {
            return unavailable(stop.getMessage(), work);
        }
    }

    private static Result unavailable(String reason, CertificateWork work) {
        return new Result(Status.UNAVAILABLE, reason, work.used(), Optional.empty());
    }

    private static List<ExactRational> exactHints(List<Double> hints, CertificateWork work) {
        var values = new ArrayList<ExactRational>(hints.size());
        for (Double hint : hints) {
            work.charge(1);
            if (hint == null || !Double.isFinite(hint)) throw new CertificateWork.Stop("NONFINITE_HINT");
            if (hint == 0.0) {
                values.add(ExactRational.ZERO);
                continue;
            }
            // Binary64 has 52 fraction bits; subnormal values have the smallest normal's unit of scale.
            int exponent = Math.max(Math.getExponent(hint), Double.MIN_EXPONENT) - 52;
            var significand = BigInteger.valueOf((long) Math.scalb(hint, -exponent));
            var value = exponent < 0 ? new ExactRational(significand, BigInteger.ONE.shiftLeft(-exponent))
                : ExactRational.integer(significand.shiftLeft(exponent));
            values.add(work.check(value));
        }
        return values;
    }

    private static List<ExactRational> approximate(List<ExactRational> hints, BigInteger bound, CertificateWork work) {
        var values = new ArrayList<ExactRational>(hints.size());
        for (var hint : hints) values.add(nearest(hint, bound, work));
        return values;
    }

    /** The closest fraction is either the last convergent or the boundary semiconvergent. */
    private static ExactRational nearest(ExactRational hint, BigInteger bound, CertificateWork work) {
        work.check(hint);
        if (hint.denominator().compareTo(bound) <= 0) return hint;
        var target = hint.abs();
        var numerator = target.numerator();
        var denominator = target.denominator();
        var previousTop = BigInteger.ZERO;
        var previousBottom = BigInteger.ONE;
        var top = BigInteger.ONE;
        var bottom = BigInteger.ZERO;
        while (true) {
            work.check(numerator);
            work.check(denominator);
            var division = numerator.divideAndRemainder(denominator);
            var nextBottom = work.check(previousBottom.add(division[0].multiply(bottom)));
            if (nextBottom.compareTo(bound) > 0) break;
            var nextTop = work.check(previousTop.add(division[0].multiply(top)));
            previousTop = top;
            previousBottom = bottom;
            top = nextTop;
            bottom = nextBottom;
            numerator = denominator;
            denominator = division[1];
        }
        var steps = bound.subtract(previousBottom).divide(bottom);
        var boundary = work.check(new ExactRational(previousTop.add(steps.multiply(top)),
            previousBottom.add(steps.multiply(bottom))));
        var last = work.check(new ExactRational(top, bottom));
        var boundaryError = work.sub(target, boundary).abs();
        var lastError = work.sub(target, last).abs();
        var best = lastError.compareTo(boundaryError) <= 0 ? last : boundary;
        return hint.signum() < 0 ? best.negate() : best;
    }
}
