package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest.Certificate;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest.Problem;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest.Score;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Recomputes the full finite law in reverse traversal order, evaluating every monomial without the producer's scoring routine. */
public final class SelectionAwareNullVerifier {
    private SelectionAwareNullVerifier() {}
    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(Problem source, Certificate certificate, int maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(certificate);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = SelectionAwareNullTest.inspect(source, work)
                + SelectionAwareNullTest.inspect(certificate.source(), work) + 16;
            work.cells(retained); work.charge(retained);
            if (!source.equals(certificate.source())) throw new SamplingSupport.Invalid("SOURCE_MISMATCH");
            int n = source.observation().size();
            work.cells(retained + 4L * n + 6L * source.rules().size());
            work.check(certificate.totalMass()); work.check(certificate.tailMass()); work.check(certificate.tailProbability());
            work.check(certificate.observed().maximum());
            if (certificate.observed().maximizers().size() > source.rules().size())
                throw new SamplingSupport.Invalid("MAXIMIZERS_SHAPE");
            var observed = maximum(source, source.observation(), work);
            work.charge(observed.maximizers().size());
            if (!observed.equals(certificate.observed())) throw new SamplingSupport.Invalid("OBSERVED_SEARCH_MISMATCH");
            if (SamplingSupport.weight(source.nullLaw().problem(), source.observation(), work).signum() == 0)
                throw new SamplingSupport.Invalid("OBSERVATION_OUTSIDE_NULL_SUPPORT");
            var tally = enumerate(source, observed.maximum(), maximumCandidates, work);
            if (tally.visited() != certificate.configurationsVisited()) throw new SamplingSupport.Invalid("INCOMPLETE_TRAVERSAL");
            if (!tally.total().equals(certificate.totalMass()) || !tally.tail().equals(certificate.tailMass()) || tally.total().signum() <= 0)
                throw new SamplingSupport.Invalid("TAIL_MASS_MISMATCH");
            if (!work.check(new ExactRational(tally.tail(), tally.total())).equals(certificate.tailProbability()))
                throw new SamplingSupport.Invalid("TAIL_PROBABILITY_MISMATCH");
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED_COMPLETE_NULL_LAW", work.used());
        } catch (SamplingSupport.Invalid invalid) {
            return new Verification(Status.INVALID, invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private record Tally(BigInteger total, BigInteger tail, long visited) {}

    private static Tally enumerate(Problem source, BigInteger threshold, int maximumCandidates, CertificateWork work) {
        int n = source.observation().size();
        work.charge(n);
        var assignment = new ArrayList<>(Collections.nCopies(n, true));
        for (var fixed : source.nullLaw().problem().fixed().entrySet()) {
            work.charge(1); assignment.set(fixed.getKey(), fixed.getValue());
        }
        BigInteger total = BigInteger.ZERO, tail = BigInteger.ZERO;
        long visited = 0;
        do {
            work.charge(1);
            if (visited == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            visited++;
            var mass = SamplingSupport.weight(source.nullLaw().problem(), assignment, work);
            total = SamplingSupport.add(total, mass, work);
            if (mass.signum() > 0 && maximum(source, assignment, work).maximum().compareTo(threshold) >= 0)
                tail = SamplingSupport.add(tail, mass, work);
        } while (previous(source, assignment, work));
        return new Tally(total, tail, visited);
    }

    private static boolean previous(Problem source, List<Boolean> assignment, CertificateWork work) {
        for (int variable = assignment.size() - 1; variable >= 0; variable--) {
            work.charge(1);
            if (source.nullLaw().problem().fixed().containsKey(variable)) continue;
            if (assignment.get(variable)) { assignment.set(variable, false); return true; }
            assignment.set(variable, true);
        }
        return false;
    }

    private static Score maximum(Problem source, List<Boolean> assignment, CertificateWork work) {
        var scores = new ArrayList<BigInteger>(source.rules().size());
        for (var rule : source.rules()) {
            BigInteger sum = BigInteger.ZERO;
            for (var term : rule.terms()) {
                int product = 1;
                for (int coordinate : term.variables()) {
                    work.charge(1); product *= assignment.get(coordinate) ? 1 : 0;
                }
                sum = SamplingSupport.add(sum,
                    SamplingSupport.mul(term.coefficient(), BigInteger.valueOf(product), work), work);
            }
            scores.add(sum);
        }
        BigInteger best = scores.getFirst();
        for (var score : scores) { work.charge(1); if (score.compareTo(best) > 0) best = score; }
        var ties = new ArrayList<Integer>();
        for (int id = 0; id < scores.size(); id++) {
            work.charge(1); if (scores.get(id).equals(best)) ties.add(id);
        }
        work.charge(ties.size());
        return new Score(best, ties);
    }
}
