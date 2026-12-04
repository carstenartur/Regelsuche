package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Source-driven search for polynomial observations separating two chemical jump generators. */
public final class JumpObservationSearch {
    private JumpObservationSearch() {}

    /** All coordinate monomials of total degree at most maximumDegree, including 1. */
    public record ObservationClass(int maximumDegree) {
        public ObservationClass {
            if (maximumDegree < 0) throw new IllegalArgumentException("NEGATIVE_OBSERVATION_DEGREE");
        }
    }

    public record Request(ChemicalJumpProcess left, ChemicalJumpProcess right,
            ObservationClass observations) {
        public Request {
            Objects.requireNonNull(left);
            Objects.requireNonNull(right);
            Objects.requireNonNull(observations);
            if (!left.species().equals(right.species())) {
                throw new IllegalArgumentException("SPECIES_ORDER_MISMATCH");
            }
        }
    }

    public enum Outcome { SEPARATING_OBSERVABLE, EQUAL_THROUGH_DEGREE, INCOMPLETE }

    /** The two values are generator values, not the value of the observable itself. */
    public record Witness(Monomial observable, List<BigInteger> population,
            ExactRational leftValue, ExactRational rightValue) {
        public Witness {
            Objects.requireNonNull(observable);
            population = List.copyOf(population);
            Objects.requireNonNull(leftValue);
            Objects.requireNonNull(rightValue);
        }
    }

    /** Equality concerns this finite-degree observation class, never all stochastic laws. */
    public record Certificate(Request source, Outcome conclusion, Optional<Witness> witness) {
        public Certificate {
            Objects.requireNonNull(source);
            Objects.requireNonNull(conclusion);
            Objects.requireNonNull(witness);
        }
    }

    public record Result(Outcome outcome, Optional<Certificate> certificate,
            long candidates, String reason, long work) {}

    /** Search in increasing total degree; maximumCandidates counts the constant monomial too. */
    public static Result search(Request request, int maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("NONPOSITIVE_CANDIDATE_LIMIT");
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancellation);
        long candidates = 0;
        try {
            long sourceCells = JumpObservationSupport.validate(request, work);
            int dimension = request.left().species().size();
            work.cells(sourceCells + 6L * dimension + 12);
            var cursor = new JumpObservationSupport.GradedMonomials(dimension,
                request.observations().maximumDegree());
            do {
                if (candidates == maximumCandidates) {
                    return new Result(Outcome.INCOMPLETE, Optional.empty(), candidates,
                        "CANDIDATE_LIMIT", work.used());
                }
                work.charge(1L + dimension);
                var observable = cursor.current();
                candidates++;
                var difference = JumpPolynomials.difference(request, observable, sourceCells, work);
                if (!difference.isZero()) {
                    var population = JumpPolynomials.nonzeroPoint(difference, sourceCells, work);
                    var left = JumpObservationVerifier.generator(request.left(), observable, population,
                        sourceCells + 6L * dimension + JumpPolynomials.cells(difference), work);
                    var right = JumpObservationVerifier.generator(request.right(), observable, population,
                        sourceCells + 6L * dimension + JumpPolynomials.cells(difference), work);
                    var witness = new Witness(observable, population, left, right);
                    var certificate = new Certificate(request, Outcome.SEPARATING_OBSERVABLE,
                        Optional.of(witness));
                    // The expansion can remain live during the independent direct checker.
                    verify(request, certificate, 2L * dimension + JumpPolynomials.cells(difference),
                        work, cancellation);
                    return new Result(Outcome.SEPARATING_OBSERVABLE, Optional.of(certificate),
                        candidates, "VERIFIED_SEPARATION", work.used());
                }
            } while (cursor.advance(work));
            var certificate = new Certificate(request, Outcome.EQUAL_THROUGH_DEGREE, Optional.empty());
            verify(request, certificate, 2L * dimension, work, cancellation);
            return new Result(Outcome.EQUAL_THROUGH_DEGREE, Optional.of(certificate),
                candidates, "VERIFIED_FINITE_DEGREE_EQUALITY", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Outcome.INCOMPLETE, Optional.empty(), candidates, stop.getMessage(), work.used());
        }
    }

    private static void verify(Request request, Certificate certificate, long retained,
            CertificateWork work, BooleanSupplier cancellation) {
        var checked = JumpObservationVerifier.verify(request, certificate,
            work.remainingLimits(retained), cancellation);
        work.chargeCompleted(checked.work());
        work.charge(0);
        if (checked.status() == JumpObservationVerifier.Status.UNAVAILABLE) {
            throw new CertificateWork.Stop(checked.reason());
        }
        if (!checked.valid()) throw new IllegalStateException("JUMP_CERTIFICATE_REJECTED: " + checked.reason());
    }
}
