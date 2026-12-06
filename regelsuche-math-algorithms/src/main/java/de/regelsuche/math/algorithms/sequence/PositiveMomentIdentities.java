package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Exact limits of polynomial continued fractions witnessed by a strictly positive moment solution. */
public final class PositiveMomentIdentities {
    private PositiveMomentIdentities() {}

    /** Exponents of y^p (1-y)^q / (1+y)^r, with y=u² and integration over 0..1. */
    public record Factors(int p, int q, int r) {
        public Factors {
            if (p < 0 || q < 0 || r < 0 || p > 4 || q > 4 || r > 4) {
                throw new IllegalArgumentException("moment exponents must be between 0 and 4");
            }
        }
    }

    /** J_m is the integral of weight times step^m. X_(m-1) = S_m J_m with S_0=1. */
    public record Witness(Factors weight, Factors step, List<BigInteger> scale) {
        public Witness {
            Objects.requireNonNull(weight);
            Objects.requireNonNull(step);
            if (scale.isEmpty() || scale.size() > 9) {
                throw new IllegalArgumentException("scale requires 1..9 coefficients");
            }
            scale = List.copyOf(scale);
            if (scale.stream().anyMatch(c -> c.abs().bitLength() > 512)) {
                throw new IllegalArgumentException("scale coefficient exceeds 512 bits");
            }
        }
    }

    /** Exact value constant + piCoefficient * π. */
    public record PiLinear(ExactRational constant, ExactRational piCoefficient) {
        public PiLinear {
            Objects.requireNonNull(constant);
            Objects.requireNonNull(piCoefficient);
        }

        PiLinear plus(PiLinear other) {
            return new PiLinear(constant.add(other.constant), piCoefficient.add(other.piCoefficient));
        }

        PiLinear times(ExactRational scalar) {
            return new PiLinear(constant.multiply(scalar), piCoefficient.multiply(scalar));
        }

        ExactRational determinant(PiLinear other) {
            return constant.multiply(other.piCoefficient).subtract(piCoefficient.multiply(other.constant));
        }
    }

    /** Quotient of exact affine forms in π. */
    public record Value(PiLinear numerator, PiLinear denominator) {
        public Value {
            Objects.requireNonNull(numerator);
            Objects.requireNonNull(denominator);
            if (denominator.constant.isZero() && denominator.piCoefficient.isZero()) {
                throw new IllegalArgumentException("zero denominator");
            }
        }

        /** Equality by the three exact coefficients of the cross products. */
        public boolean equalsValue(Value other) {
            return product(numerator, other.denominator).equals(product(other.numerator, denominator));
        }

        private static List<ExactRational> product(PiLinear x, PiLinear y) {
            return List.of(x.constant.multiply(y.constant),
                    x.constant.multiply(y.piCoefficient).add(x.piCoefficient.multiply(y.constant)),
                    x.piCoefficient.multiply(y.piCoefficient));
        }
    }

    /** Only the proof checker can issue a certificate. Retains its inputs for independent replay. */
    public static final class Certificate {
        private final Witness witness;
        private final Value value;
        private final PolynomialContinuedFraction.Convergence convergence;
        private final List<BigInteger> a;
        private final List<BigInteger> b;

        private Certificate(Witness witness, Value value, PolynomialContinuedFraction.Convergence convergence,
                            List<BigInteger> a, List<BigInteger> b) {
            this.witness = witness;
            this.value = value;
            this.convergence = convergence;
            this.a = a;
            this.b = b;
        }

        public Witness witness() { return witness; }
        public Value value() { return value; }
        public PolynomialContinuedFraction.Convergence convergence() { return convergence; }
        public List<BigInteger> partialDenominators() { return a; }
        public List<BigInteger> partialNumerators() { return b; }
    }

    /** Checks the all-index derivative identity, boundary terms, signs, contraction and both anchors. */
    public static Optional<Certificate> verify(List<BigInteger> a, List<BigInteger> b, Witness witness) {
        a = PolynomialContinuedFraction.checkedPolynomial(a);
        b = PolynomialContinuedFraction.checkedPolynomial(b);
        Objects.requireNonNull(witness);
        var contraction = PolynomialContinuedFraction.proveConvergence(a, b);
        if (contraction.isEmpty() || evaluate(a, 1).signum() >= 0 || !positiveScale(witness.scale)) {
            return Optional.empty();
        }
        if (!MomentTelescoping.proves(a, b, witness)) return Optional.empty();
        var integrals = new RationalMoments();
        var previous = integrals.moment(witness.weight, witness.step, 0);
        var current = integrals.moment(witness.weight, witness.step, 1).times(ExactRational.integer(witness.scale.getFirst()));
        var top = previous.times(ExactRational.integer(a.getFirst())).plus(current.times(ExactRational.NEGATIVE_ONE));
        return Optional.of(new Certificate(witness, new Value(top, previous), contraction.orElseThrow(), a, b));
    }

    public record Bounds(int maximumExponent, int maximumScaleDegree, int maximumFamilies) {
        public Bounds {
            if (maximumExponent < 0 || maximumExponent > 4 || maximumScaleDegree < 0 || maximumScaleDegree > 8
                    || maximumFamilies < 1 || maximumFamilies > 15625) {
                throw new IllegalArgumentException("expected exponent 0..4, degree 0..8 and family budget 1..15625");
            }
        }
    }

    public enum Status { PROVED, FAMILY_BUDGET, NO_MATCH, UNSUPPORTED_CONVERGENCE }

    public record Search(Status status, int examinedFamilies, Optional<Certificate> certificate) {}

    /** Searches a bounded exponent box, infers polynomial scales and submits candidates to the exact checker. */
    public static Search discover(List<BigInteger> a, List<BigInteger> b, Bounds bounds) {
        a = PolynomialContinuedFraction.checkedPolynomial(a);
        b = PolynomialContinuedFraction.checkedPolynomial(b);
        Objects.requireNonNull(bounds);
        if (PolynomialContinuedFraction.proveConvergence(a, b).isEmpty() || evaluate(a, 1).signum() >= 0) {
            return new Search(Status.UNSUPPORTED_CONVERGENCE, 0, Optional.empty());
        }
        var integrals = new RationalMoments();
        var choices = new ArrayList<Factors>();
        for (int p = 0; p <= bounds.maximumExponent; p++) {
            for (int q = 0; q <= bounds.maximumExponent; q++) {
                for (int r = 0; r <= bounds.maximumExponent; r++) choices.add(new Factors(p, q, r));
            }
        }
        int examined = 0;
        for (var weight : choices) {
            for (var step : choices) {
                if (step.p == 0 && step.q == 0 && step.r == 0) continue;
                if (examined == bounds.maximumFamilies) return new Search(Status.FAMILY_BUDGET, examined, Optional.empty());
                examined++;
                var scale = MomentScaleSearch.fit(integrals, a, b, weight, step, bounds.maximumScaleDegree);
                if (scale.isPresent()) {
                    var proof = verify(a, b, new Witness(weight, step, scale.orElseThrow()));
                    if (proof.isPresent()) return new Search(Status.PROVED, examined, proof);
                }
            }
        }
        return new Search(Status.NO_MATCH, examined, Optional.empty());
    }

    static BigInteger evaluate(List<BigInteger> coefficients, int n) {
        var result = BigInteger.ZERO;
        for (int i = coefficients.size() - 1; i >= 0; i--) {
            result = result.multiply(BigInteger.valueOf(n)).add(coefficients.get(i));
        }
        return result;
    }

    private static boolean positiveScale(List<BigInteger> scale) {
        if (scale.getFirst().signum() <= 0) return false;
        var row = new BigInteger[scale.size()];
        Arrays.setAll(row, i -> evaluate(scale, i + 1));
        if (row[0].signum() <= 0) return false;
        for (int width = row.length - 1; width > 0; width--) {
            for (int i = 0; i < width; i++) row[i] = row[i + 1].subtract(row[i]);
            if (row[0].signum() < 0) return false;
        }
        return true;
    }
}
