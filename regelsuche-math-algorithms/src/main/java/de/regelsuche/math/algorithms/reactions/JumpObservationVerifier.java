package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Certificate;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Outcome;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Request;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;
import java.util.function.BooleanSupplier;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

/**
 * Directly evaluates the original enabled jumps without using the search expansion.
 * Finite-degree equality is checked on a tensor grid whose coordinate degree bounds
 * follow from the original reactants and observation. Polynomial interpolation then
 * implies equality on every nonnegative integer population for this declared class.
 */
public final class JumpObservationVerifier {
    private JumpObservationVerifier() {}

    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(Request request, Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            if (certificate == null) return invalid("MISSING_CERTIFICATE", work);
            long base = JumpObservationSupport.validate(request, work);
            int dimension = request.left().species().size();
            if (request != certificate.source()) {
                long supplied = JumpObservationSupport.validate(certificate.source(), work);
                work.cells(base + supplied);
                work.charge(base + supplied);
                if (!request.equals(certificate.source())) return invalid("SOURCE_OR_CLASS_MISMATCH", work);
                base += supplied;
            }
            work.cells(base + 10L * dimension + 24);
            if (certificate.conclusion() == Outcome.SEPARATING_OBSERVABLE) {
                verifyWitness(request, certificate, base, work);
            } else if (certificate.conclusion() == Outcome.EQUAL_THROUGH_DEGREE) {
                verifyEquality(request, certificate, base, work);
            } else return invalid("INCOMPLETE_IS_NOT_A_CERTIFICATE", work);
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        } catch (IllegalArgumentException invalid) {
            return invalid(invalid.getMessage(), work);
        }
    }

    private static void verifyWitness(Request request, Certificate certificate, long base, CertificateWork work) {
        if (certificate.witness().isEmpty()) throw new IllegalArgumentException("MISSING_WITNESS");
        var witness = certificate.witness().orElseThrow();
        int dimension = request.left().species().size();
        work.cells(base + 10L * dimension + witness.population().size() + witness.observable().arity() + 24);
        if (witness.observable().arity() != dimension || witness.population().size() != dimension) {
            throw new IllegalArgumentException("WITNESS_DIMENSION");
        }
        long degree = 0;
        for (int index = 0; index < dimension; index++) {
            work.charge(1);
            degree += witness.observable().exponent(index);
            if (work.check(witness.population().get(index)).signum() < 0) {
                throw new IllegalArgumentException("NEGATIVE_POPULATION");
            }
        }
        if (degree > request.observations().maximumDegree()) throw new IllegalArgumentException("OBSERVATION_OUTSIDE_CLASS");
        work.check(witness.leftValue());
        work.check(witness.rightValue());
        var left = generator(request.left(), witness.observable(), witness.population(), base + 6L * dimension, work);
        var right = generator(request.right(), witness.observable(), witness.population(), base + 6L * dimension, work);
        if (!left.equals(witness.leftValue()) || !right.equals(witness.rightValue())) {
            throw new IllegalArgumentException("GENERATOR_VALUE_MISMATCH");
        }
        if (left.equals(right)) throw new IllegalArgumentException("NO_SEPARATION");
    }

    private static void verifyEquality(Request request, Certificate certificate, long base, CertificateWork work) {
        if (certificate.witness().isPresent()) throw new IllegalArgumentException("UNEXPECTED_WITNESS");
        // This lexicographic bounded-sum enumeration is independent of the graded search cursor.
        int dimension = request.left().species().size();
        var powers = new int[dimension];
        do {
            work.charge(dimension + 1L);
            if (!equalOnGrid(request, Monomial.of(powers), base, work)) {
                throw new IllegalArgumentException("GENERATORS_DIFFER_IN_CLASS");
            }
        } while (advanceObservations(powers, request.observations().maximumDegree(), work));
    }

    private static boolean equalOnGrid(Request request, Monomial observation, long base, CertificateWork work) {
        int dimension = observation.arity();
        boolean constant = true;
        for (int exponent : observation.exponents()) {
            work.charge(1);
            if (exponent != 0) constant = false;
        }
        if (constant) return true; // Every jump annihilates the constant function exactly.
        work.cells(base + 10L * dimension + 24);
        var bounds = new int[dimension];
        for (var process : List.of(request.left(), request.right())) {
            for (var reaction : process.reactions()) {
                work.charge(dimension + 1L);
                if (reaction.rate().isZero() || reaction.reactants().equals(reaction.products())) continue;
                for (int index = 0; index < dimension; index++) {
                    work.charge(1);
                    long bound = (long) reaction.reactants().exponent(index) + observation.exponent(index);
                    if (bound > Integer.MAX_VALUE) throw new CertificateWork.Stop("EXPONENT_LIMIT");
                    bounds[index] = Math.max(bounds[index], (int) bound);
                }
            }
        }
        var point = new int[dimension];
        do {
            var population = JumpObservationSupport.population(point, work);
            var left = generator(request.left(), observation, population, base + 6L * dimension, work);
            var right = generator(request.right(), observation, population, base + 6L * dimension, work);
            if (!left.equals(right)) return false;
        } while (JumpObservationSupport.advanceGrid(point, bounds, work));
        return true;
    }

    /** Evaluates only feasible successors; falling factorial intensities vanish at the boundary. */
    static ExactRational generator(ChemicalJumpProcess process, Monomial observation,
            List<BigInteger> population, long retained, CertificateWork work) {
        int dimension = process.species().size();
        work.cells(retained + 4L * dimension + 12);
        var before = ONE;
        for (int index = 0; index < dimension; index++) {
            before = work.mul(before, JumpObservationSupport.power(population.get(index), observation.exponent(index), work));
        }
        var total = ZERO;
        for (var reaction : process.reactions()) {
            work.charge(1);
            if (reaction.rate().isZero()) continue;
            boolean enabled = true;
            for (int index = 0; index < dimension; index++) {
                work.charge(1);
                if (population.get(index).compareTo(BigInteger.valueOf(reaction.reactants().exponent(index))) < 0) {
                    enabled = false;
                    break;
                }
            }
            if (!enabled) continue;
            var propensity = reaction.rate();
            var after = ONE;
            for (int index = 0; index < dimension; index++) {
                var count = population.get(index);
                for (int factor = 0; factor < reaction.reactants().exponent(index); factor++) {
                    work.charge(1);
                    var value = work.check(count.subtract(BigInteger.valueOf(factor)));
                    propensity = work.mul(propensity, ExactRational.integer(value));
                }
                var next = work.check(count.add(BigInteger.valueOf(
                    (long) reaction.products().exponent(index) - reaction.reactants().exponent(index))));
                if (next.signum() < 0) throw new IllegalArgumentException("NEGATIVE_ENABLED_SUCCESSOR");
                after = work.mul(after, JumpObservationSupport.power(next, observation.exponent(index), work));
            }
            total = work.add(total, work.mul(propensity, work.sub(after, before)));
        }
        return total;
    }

    private static boolean advanceObservations(int[] powers, int maximum, CertificateWork work) {
        int total = 0;
        for (int power : powers) {
            work.charge(1);
            total += power;
        }
        for (int index = powers.length - 1; index >= 0; index--) {
            work.charge(1);
            if (total < maximum) {
                powers[index]++;
                return true;
            }
            total -= powers[index];
            powers[index] = 0;
        }
        return false;
    }

    private static Verification invalid(String reason, CertificateWork work) {
        return new Verification(Status.INVALID, reason, work.used());
    }
}
