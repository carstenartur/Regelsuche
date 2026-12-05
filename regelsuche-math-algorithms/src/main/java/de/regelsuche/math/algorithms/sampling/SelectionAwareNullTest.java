package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Complete finite null comparison using the maximum over the same declared rule class at every configuration. */
public final class SelectionAwareNullTest {
    private SelectionAwareNullTest() {}

    /** A signed integer coefficient times the product of the listed Boolean coordinates; the empty product is one. */
    public record Monomial(BigInteger coefficient, List<Integer> variables) {
        public Monomial {
            Objects.requireNonNull(coefficient); variables = List.copyOf(variables);
            int previous = -1;
            for (int variable : variables) {
                if (variable <= previous) throw new IllegalArgumentException("UNSORTED_MONOMIAL_VARIABLES");
                previous = variable;
            }
        }
    }

    public record Rule(List<Monomial> terms) { public Rule { terms = List.copyOf(terms); } }

    /** The observation, full ordered family and complete null law are all part of the source. */
    public record Problem(ConditionalCountSampler.Law nullLaw, List<Boolean> observation, List<Rule> rules) {
        public Problem {
            Objects.requireNonNull(nullLaw); observation = List.copyOf(observation); rules = List.copyOf(rules);
            if (rules.isEmpty()) throw new IllegalArgumentException("EMPTY_RULE_FAMILY");
        }
    }

    public record Score(BigInteger maximum, List<Integer> maximizers) {
        public Score { Objects.requireNonNull(maximum); maximizers = List.copyOf(maximizers); }
    }

    public record Certificate(Problem source, Score observed, BigInteger totalMass,
            BigInteger tailMass, ExactRational tailProbability, long configurationsVisited) {
        public Certificate {
            Objects.requireNonNull(source); Objects.requireNonNull(observed); Objects.requireNonNull(totalMass);
            Objects.requireNonNull(tailMass); Objects.requireNonNull(tailProbability);
        }
    }

    public enum Status { EXACT, EMPTY, INVALID, UNAVAILABLE }
    public record Result(Status status, String reason, long work, long configurationsVisited,
                         Optional<Certificate> certificate) {}

    /** This record deliberately has no exact-null-probability field. Supplied samples may be dependent or hand selected. */
    public record EmpiricalResult(boolean verified, String reason, long work, int observations,
                                  Optional<ExactRational> tailFrequency) {}

    public static Result compare(Problem source, int maximumCandidates, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        long visited = 0;
        try {
            long retained = inspect(source, work);
            int n = source.nullLaw().problem().variableCount();
            retained += 4L * n + 4L * source.rules().size() + 16;
            work.cells(retained);
            Score observed = score(source.rules(), source.observation(), work);
            BigInteger observedMass = SamplingSupport.weight(source.nullLaw().problem(), source.observation(), work);
            work.charge(n);
            var assignment = new ArrayList<>(Collections.nCopies(n, false));
            for (var fixed : source.nullLaw().problem().fixed().entrySet()) {
                work.charge(1); assignment.set(fixed.getKey(), fixed.getValue());
            }
            BigInteger total = BigInteger.ZERO, tail = BigInteger.ZERO;
            boolean more;
            do {
                work.charge(1);
                if (visited == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                visited++;
                var mass = SamplingSupport.weight(source.nullLaw().problem(), assignment, work);
                total = SamplingSupport.add(total, mass, work);
                if (mass.signum() > 0) {
                    // This is the identical full rule search used for the observation.
                    Score nullMaximum = score(source.rules(), assignment, work);
                    if (nullMaximum.maximum().compareTo(observed.maximum()) >= 0)
                        tail = SamplingSupport.add(tail, mass, work);
                }
                more = next(source, assignment, work);
            } while (more);
            if (total.signum() == 0) return new Result(Status.EMPTY, "ZERO_TOTAL_MASS", work.used(), visited, Optional.empty());
            if (observedMass.signum() == 0) throw new SamplingSupport.Invalid("OBSERVATION_OUTSIDE_NULL_SUPPORT");
            var probability = work.check(new ExactRational(tail, total));
            var certificate = new Certificate(source, observed, total, tail, probability, visited);
            var check = SelectionAwareNullVerifier.verify(source, certificate, maximumCandidates,
                work.remainingLimits(retained), cancellation);
            work.chargeCompleted(check.work());
            if (check.status() == SelectionAwareNullVerifier.Status.UNAVAILABLE) throw new CertificateWork.Stop(check.reason());
            if (!check.valid()) throw new IllegalStateException("NULL_CERTIFICATE_REJECTED: " + check.reason());
            work.charge(0);
            return new Result(Status.EXACT, "EXACT_SELECTION_AWARE_TAIL", work.used(), visited, Optional.of(certificate));
        } catch (SamplingSupport.Invalid invalid) {
            return new Result(Status.INVALID, invalid.getMessage(), work.used(), visited, Optional.empty());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), work.used(), visited, Optional.empty());
        }
    }

    /** Check sample feasibility and score the fixed family; report only a frequency, without a Monte Carlo or exact p-value claim. */
    public static EmpiricalResult summarizeSamples(Problem source, List<ConditionalCountSampler.Certificate> samples,
            int maximumSamples, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(samples);
        if (maximumSamples < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        int visited = 0;
        try {
            long retained = inspect(source, work) + 2L * samples.size() + 4L * source.rules().size() + 16;
            work.cells(retained);
            if (samples.isEmpty()) throw new SamplingSupport.Invalid("EMPTY_SAMPLE");
            work.charge(samples.size());
            samples = List.copyOf(samples);
            // Every supplied certificate remains live while another is verified.
            for (var sample : samples) {
                retained += SamplingSupport.sampleCells(sample, work);
                work.cells(retained);
            }
            var observed = score(source.rules(), source.observation(), work);
            if (SamplingSupport.weight(source.nullLaw().problem(), source.observation(), work).signum() == 0)
                throw new SamplingSupport.Invalid("OBSERVATION_OUTSIDE_NULL_SUPPORT");
            int tail = 0;
            for (var sample : samples) {
                if (visited == maximumSamples) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                var checked = ConditionalCountVerifier.verify(source.nullLaw(), sample, work.remainingLimits(retained), cancellation);
                work.chargeCompleted(checked.work());
                if (checked.status() == ConditionalCountVerifier.Status.UNAVAILABLE) throw new CertificateWork.Stop(checked.reason());
                if (!checked.valid()) throw new SamplingSupport.Invalid("SAMPLE_" + checked.reason());
                if (score(source.rules(), sample.assignment(), work).maximum().compareTo(observed.maximum()) >= 0) tail++;
                visited++;
            }
            var frequency = work.check(new ExactRational(BigInteger.valueOf(tail), BigInteger.valueOf(visited)));
            work.charge(0);
            return new EmpiricalResult(true, "EMPIRICAL_FREQUENCY_ONLY", work.used(), visited, Optional.of(frequency));
        } catch (SamplingSupport.Invalid | CertificateWork.Stop failure) {
            return new EmpiricalResult(false, failure.getMessage(), work.used(), visited, Optional.empty());
        }
    }

    static long inspect(Problem source, CertificateWork work) {
        int n = source.nullLaw().problem().variableCount();
        if (source.observation().size() != n) throw new SamplingSupport.Invalid("OBSERVATION_SHAPE");
        long retained = SamplingSupport.inspect(source.nullLaw(), work) + n + source.rules().size() + 1L;
        work.cells(retained); work.charge(n + source.rules().size());
        for (var rule : source.rules()) {
            retained += rule.terms().size(); work.cells(retained);
            for (var term : rule.terms()) {
                retained += 1L + term.variables().size(); work.cells(retained); work.check(term.coefficient());
                for (int variable : term.variables()) {
                    work.charge(1);
                    if (variable >= n) throw new SamplingSupport.Invalid("RULE_VARIABLE_OUT_OF_RANGE");
                }
            }
        }
        return retained;
    }

    private static Score score(List<Rule> rules, List<Boolean> assignment, CertificateWork work) {
        BigInteger maximum = null;
        var winners = new ArrayList<Integer>();
        for (int id = 0; id < rules.size(); id++) {
            work.charge(1);
            BigInteger value = BigInteger.ZERO;
            for (var term : rules.get(id).terms()) {
                boolean active = true;
                for (int variable : term.variables()) {
                    work.charge(1);
                    if (!assignment.get(variable)) { active = false; break; }
                }
                if (active) value = SamplingSupport.add(value, term.coefficient(), work);
            }
            if (maximum == null || value.compareTo(maximum) > 0) {
                maximum = value; winners.clear(); winners.add(id);
            } else if (value.equals(maximum)) winners.add(id);
        }
        work.charge(winners.size());
        return new Score(Objects.requireNonNull(maximum), winners);
    }

    private static boolean next(Problem source, List<Boolean> assignment, CertificateWork work) {
        for (int variable = assignment.size() - 1; variable >= 0; variable--) {
            work.charge(1);
            if (source.nullLaw().problem().fixed().containsKey(variable)) continue;
            if (!assignment.get(variable)) { assignment.set(variable, true); return true; }
            assignment.set(variable, false);
        }
        return false;
    }
}
