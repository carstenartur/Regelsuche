package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.information.FiniteInformation.Evidence;
import de.regelsuche.math.algorithms.information.FiniteInformation.Interval;
import de.regelsuche.math.algorithms.information.FiniteInformation.Observation;
import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

/**
 * Constructs Boolean truth tables maximizing I(f(X);Y) for a supplied finite rational law.
 * The exact finite class contains every truth table on the source alphabet. Enumerating
 * f(0)=false covers one representative of each complement pair, since relabeling the two
 * rows of a joint distribution leaves mutual information unchanged.
 */
public final class InformationSynthesis {
    private InformationSynthesis() {}

    public enum ObservationClass { ALL_BOOLEAN_TRUTH_TABLES }
    public enum Status { COMPLETE, INCOMPLETE }

    public record Request(Source source, ObservationClass observations, int logarithmTerms,
            ExactRational epsilon) {
        public Request {
            Objects.requireNonNull(source);
            Objects.requireNonNull(observations);
            Objects.requireNonNull(epsilon);
            if (logarithmTerms < 1) throw new IllegalArgumentException("NONPOSITIVE_LOG_TERMS");
            if (epsilon.signum() < 0) throw new IllegalArgumentException("NEGATIVE_EPSILON");
        }

        public Request(Source source, int logarithmTerms, ExactRational epsilon) {
            this(source, ObservationClass.ALL_BOOLEAN_TRUTH_TABLES, logarithmTerms, epsilon);
        }
    }

    /**
     * candidates is a canonical prefix of the complement representatives. The interval
     * encloses the best value over the entire requested class: an unfinished prefix uses
     * the universal upper bound one bit. epsilonOptimal refers to that full-class bound.
     * Strict optimality is stated only modulo complement and only for a complete class.
     */
    public record Certificate(Request source, List<Evidence> candidates, int bestIndex,
            Interval optimum, boolean classComplete, boolean epsilonOptimal,
            boolean strictlyBestModuloComplement) {
        public Certificate {
            Objects.requireNonNull(source);
            candidates = List.copyOf(candidates);
            Objects.requireNonNull(optimum);
        }

        public Evidence best() { return candidates.get(bestIndex); }
    }

    public record Result(Status status, Optional<Certificate> certificate,
            int evaluatedCandidates, String reason, long work) {}

    /** Candidate, arithmetic, retained-cell, deadline and cancellation limits are all separate. */
    public static Result search(Request request, int maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("NONPOSITIVE_CANDIDATE_LIMIT");
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancellation);
        var candidates = new ArrayList<Evidence>();
        try {
            int size = request.source().probabilities().size();
            work.cells(request.source().cells() + 3L * size + 16);
            work.check(request.epsilon());
            var bits = new boolean[size];
            boolean complete;
            do {
                long retained = InformationSynthesisSupport.proofCells(request.source(), candidates.size())
                    + 3L * size + 16;
                work.cells(request.source().cells() + retained);
                work.charge(size + 1L);
                var values = new ArrayList<Boolean>(size);
                for (boolean bit : bits) values.add(bit);
                var observation = new Observation(values);
                var evaluated = FiniteInformation.analyze(request.source(), observation,
                    request.logarithmTerms(), work.remainingLimits(retained), cancellation);
                work.chargeCompleted(evaluated.work());
                work.charge(0);
                if (evaluated.evidence().isEmpty()) throw new CertificateWork.Stop(evaluated.reason());
                work.cells(request.source().cells()
                    + InformationSynthesisSupport.proofCells(request.source(), candidates.size() + 1)
                    + 3L * size + 16);
                candidates.add(evaluated.evidence().orElseThrow());
                complete = !advance(bits, work);
            } while (!complete && candidates.size() < maximumCandidates);

            var certificate = summarize(request, candidates, complete, work);
            long retained = 3L * size + candidates.size() + 16;
            var checked = InformationSynthesisVerifier.verify(request, certificate,
                work.remainingLimits(retained), cancellation);
            work.chargeCompleted(checked.work());
            work.charge(0);
            if (checked.status() == InformationSynthesisVerifier.Status.UNAVAILABLE) {
                throw new CertificateWork.Stop(checked.reason());
            }
            if (!checked.valid()) throw new IllegalStateException("SYNTHESIS_CERTIFICATE_REJECTED: " + checked.reason());
            return new Result(complete ? Status.COMPLETE : Status.INCOMPLETE, Optional.of(certificate),
                candidates.size(), complete ? "VERIFIED_FULL_CLASS" : "CANDIDATE_LIMIT", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.INCOMPLETE, Optional.empty(), candidates.size(), stop.getMessage(), work.used());
        }
    }

    private static Certificate summarize(Request request, List<Evidence> candidates,
            boolean complete, CertificateWork work) {
        int best = 0;
        var lower = ZERO;
        var upper = ZERO;
        for (int index = 0; index < candidates.size(); index++) {
            var interval = candidates.get(index).bits();
            if (work.sub(interval.lower(), lower).signum() > 0) {
                lower = interval.lower();
                best = index;
            }
            if (work.sub(interval.upper(), upper).signum() > 0) upper = interval.upper();
        }
        if (!complete || work.sub(upper, ONE).signum() > 0) upper = ONE;
        boolean strict = complete;
        for (int index = 0; index < candidates.size(); index++) {
            if (index != best && work.sub(lower, candidates.get(index).bits().upper()).signum() <= 0) strict = false;
        }
        boolean epsilonOptimal = work.sub(upper, lower).compareTo(request.epsilon()) <= 0;
        return new Certificate(request, candidates, best, new Interval(lower, upper), complete, epsilonOptimal, strict);
    }

    /** Binary increment with the first output fixed false; no candidate functions are preselected. */
    private static boolean advance(boolean[] bits, CertificateWork work) {
        for (int index = 1; index < bits.length; index++) {
            work.charge(1);
            bits[index] = !bits[index];
            if (bits[index]) return true;
        }
        return false;
    }
}
