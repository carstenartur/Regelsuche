package de.regelsuche.math.algorithms.polynomial;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Invert;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Multiply;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Square;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.QuadraticResidueDomain;
import de.regelsuche.polynomial.PolynomialWorkSink;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Bounded acquisition, independent replay and execution of common square/cube denominators. */
public final class RationalDenominatorSearch {
    private RationalDenominatorSearch() {}

    /** Ascending, monic coefficient arrays over (Z/modulus Z)[u]/(u^2 + 1).
     * Verification accepts only exact BigInteger instances, never numeric subclasses.
     */
    public record Request(List<Coefficient> squareDenominator, List<Coefficient> cubeDenominator,
            BigInteger modulus) {
        public Request {
            squareDenominator = List.copyOf(squareDenominator);
            cubeDenominator = List.copyOf(cubeDenominator);
            Objects.requireNonNull(modulus, "modulus");
        }
    }

    public record Result(Optional<Verified> verified, String reason, long work) {}

    public record Evaluation(Optional<List<Coefficient>> values, String reason, long work) {
        public Evaluation {
            values = values.map(List::copyOf);
        }
    }

    /** Immutable proof-issued plan. Execution requires the common denominator value to be a unit. */
    public static final class Verified {
        private final RationalDenominatorPlan certificate;

        private Verified(RationalDenominatorPlan certificate) {
            this.certificate = certificate;
        }

        public RationalDenominatorPlan certificate() { return certificate; }
        public int originalInversions() { return 2; }
        public int plannedInversions() { return 1; }
        public long plannedSquares() {
            return certificate.steps().stream().filter(Square.class::isInstance).count();
        }
        public long plannedMultiplications() {
            return certificate.steps().stream().filter(Multiply.class::isInstance).count();
        }
    }

    /** The quotient proposal and the independent final replay share one resource budget. */
    public static Result search(Request source, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source, "source");
        var work = new CertificateWork(limits, cancellation);
        try {
            String invalid = checkSource(source, work);
            if (invalid != null) return failure(invalid, work);
            var proposal = RationalDenominatorReduction.discover(source.squareDenominator(),
                source.cubeDenominator(), source.modulus(), sink(source, work));
            if (proposal.isEmpty()) return failure("NO_COMMON_SQUARE_CUBE_DENOMINATOR", work);
            return complete(source, proposal.orElseThrow(), work);
        } catch (CertificateWork.Stop stop) {
            return failure(stop.getMessage(), work);
        }
    }

    /**
     * Infers a modulus from integer coefficient residuals using the existing
     * bounded inference algorithm, then checks the complete execution plan.
     * Consumers must guard that their runtime modulus equals the modulus in
     * the returned certificate. Inference and replay share the same budget.
     */
    public static Result inferAndSearch(List<Coefficient> squareDenominator, List<Coefficient> cubeDenominator,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(squareDenominator, "squareDenominator");
        Objects.requireNonNull(cubeDenominator, "cubeDenominator");
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(sourceCells(squareDenominator.size(), cubeDenominator.size()));
            var square = List.copyOf(squareDenominator);
            var cube = List.copyOf(cubeDenominator);
            checkCoefficients(square, work);
            checkCoefficients(cube, work);
            var proposal = RationalDenominatorReduction.inferModulus(square, cube, sink(1, work));
            if (proposal.isEmpty()) return failure("NO_MODULUS_PROPOSAL", work);
            var guarded = proposal.orElseThrow();
            var source = new Request(square, cube, guarded.modulus());
            return complete(source, guarded.plan(), work);
        } catch (CertificateWork.Stop stop) {
            return failure(stop.getMessage(), work);
        }
    }

    private static Result complete(Request source, RationalDenominatorReduction.Plan commonBase,
            CertificateWork work) {
        work.cells(sourceCells(source) + 11 + 2L * commonBase.denominator().size());
        work.charge(5);
        var plan = new RationalDenominatorPlan(source, commonBase,
            List.of(new Invert(0), new Square(1), new Multiply(1, 2)), List.of(2, 3));
        return verify(source, plan, work);
    }

    /**
     * Checks the exact source binding, expands the proposed square and cube,
     * and independently replays the schedule as integer exponents of H(x).
     * No quotient search runs during verification.
     */
    public static Result verify(Request expected, RationalDenominatorPlan plan,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(plan, "plan");
        var work = new CertificateWork(limits, cancellation);
        try {
            return verify(expected, plan, work);
        } catch (CertificateWork.Stop stop) {
            return failure(stop.getMessage(), work);
        }
    }

    private static Result verify(Request expected, RationalDenominatorPlan plan, CertificateWork work) {
        String invalid = checkSource(expected, work);
        if (invalid != null) return failure(invalid, work);
        // The issued proof retains plan.source(), which may be a distinct, equal request.
        // Check its numeric types before equality can conceal an extensible BigInteger.
        if (plan.source() != expected) {
            invalid = checkSource(plan.source(), work);
            if (invalid != null) return failure(invalid, work);
        }
        work.cells(sourceCells(expected) + 3L * plan.steps().size() + plan.outputs().size()
            + 2L * plan.commonBase().denominator().size());
        work.charge(1L + expected.squareDenominator().size() + expected.cubeDenominator().size());
        if (!expected.equals(plan.source())) return failure("SOURCE_MISMATCH", work);
        checkCoefficients(plan.commonBase().denominator(), work);
        if (!RationalDenominatorReduction.verify(expected.squareDenominator(), expected.cubeDenominator(),
                expected.modulus(), plan.commonBase(), sink(expected, work))) {
            return failure("INVALID_COMMON_DENOMINATOR", work);
        }
        if (!validSchedule(plan, work)) return failure("INVALID_DENOMINATOR_SCHEDULE", work);
        work.charge(0);
        return new Result(Optional.of(new Verified(plan)), "VERIFIED_COMMON_DENOMINATOR", work.used());
    }

    private static boolean validSchedule(RationalDenominatorPlan plan, CertificateWork work) {
        if (plan.outputs().size() != 2) return false;
        var powers = new long[plan.steps().size() + 1];
        powers[0] = 1;
        int inversions = 0;
        for (int i = 0; i < plan.steps().size(); i++) {
            work.charge(1);
            var step = plan.steps().get(i);
            try {
                if (step instanceof Invert invert) {
                    if (!slot(invert.operand(), i + 1) || ++inversions > 1) return false;
                    powers[i + 1] = Math.negateExact(powers[invert.operand()]);
                } else if (step instanceof Square square) {
                    if (!slot(square.operand(), i + 1)) return false;
                    powers[i + 1] = Math.multiplyExact(2, powers[square.operand()]);
                } else if (step instanceof Multiply multiply) {
                    if (!slot(multiply.left(), i + 1) || !slot(multiply.right(), i + 1)) return false;
                    powers[i + 1] = Math.addExact(powers[multiply.left()], powers[multiply.right()]);
                }
            } catch (ArithmeticException overflow) {
                throw new CertificateWork.Stop("SCHEDULE_EXPONENT_LIMIT");
            }
        }
        work.charge(2);
        int squareOutput = plan.outputs().get(0), cubeOutput = plan.outputs().get(1);
        return inversions == 1 && slot(squareOutput, powers.length) && slot(cubeOutput, powers.length)
            && powers[squareOutput] == -2 && powers[cubeOutput] == -3;
    }

    /**
     * Evaluates H by Horner, then executes the exact checked slot program.
     * The two returned values are the original denominators' reciprocals.
     * A composite modulus is supported whenever H(x) is a unit. A non-unit
     * yields NON_UNIT_COMMON_DENOMINATOR and no partial outputs.
     */
    public static Evaluation evaluate(Verified verified, Coefficient point,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(verified, "verified");
        Objects.requireNonNull(point, "point");
        var work = new CertificateWork(limits, cancellation);
        try {
            var plan = verified.certificate();
            var source = plan.source();
            work.cells(sourceCells(source) + 4L * plan.steps().size()
                + 2L * plan.commonBase().denominator().size() + 8);
            checkScalar(point.real(), work);
            checkScalar(point.imaginary(), work);
            var domain = new QuadraticResidueDomain(source.modulus());
            var x = domain.canonical(point);
            var coefficients = plan.commonBase().denominator();
            Coefficient value = coefficients.getLast();
            for (int i = coefficients.size() - 2; i >= 0; i--) {
                work.charge(operationWork(source));
                value = domain.add(domain.multiply(value, x), coefficients.get(i));
            }
            var values = new ArrayList<Coefficient>(plan.steps().size() + 1);
            values.add(value);
            for (var step : plan.steps()) {
                work.charge(operationWork(source));
                if (step instanceof Invert invert) {
                    value = inverse(values.get(invert.operand()), source, domain, work);
                } else if (step instanceof Square square) {
                    Coefficient operand = values.get(square.operand());
                    value = domain.multiply(operand, operand);
                } else if (step instanceof Multiply multiply) {
                    value = domain.multiply(values.get(multiply.left()), values.get(multiply.right()));
                }
                values.add(value);
            }
            var outputs = List.of(values.get(plan.outputs().get(0)), values.get(plan.outputs().get(1)));
            work.charge(2);
            return new Evaluation(Optional.of(outputs), "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Evaluation(Optional.empty(), stop.getMessage(), work.used());
        } catch (ArithmeticException nonUnit) {
            return new Evaluation(Optional.empty(), "NON_UNIT_COMMON_DENOMINATOR", work.used());
        }
    }

    private static Coefficient inverse(Coefficient value, Request source, QuadraticResidueDomain domain,
            CertificateWork work) {
        work.charge(operationWork(source) * source.modulus().bitLength());
        BigInteger norm = value.real().multiply(value.real()).add(value.imaginary().multiply(value.imaginary()))
            .mod(source.modulus());
        BigInteger inverseNorm = norm.modInverse(source.modulus());
        return domain.canonical(new Coefficient(value.real().multiply(inverseNorm),
            value.imaginary().negate().multiply(inverseNorm)));
    }

    private static boolean slot(int index, int size) { return index >= 0 && index < size; }

    private static String checkSource(Request source, CertificateWork work) {
        work.cells(sourceCells(source));
        checkScalar(source.modulus(), work);
        if (source.modulus().compareTo(BigInteger.ONE) <= 0) return "INVALID_MODULUS";
        // A residue product and its two-component sum must fit the shared arithmetic bit limit.
        if (2L * source.modulus().bitLength() + 2 > IterationLimits.MAX_RUNTIME_BITS) {
            throw new CertificateWork.Stop("RUNTIME_BIT_LIMIT");
        }
        checkCoefficients(source.squareDenominator(), work);
        checkCoefficients(source.cubeDenominator(), work);
        return null;
    }

    private static void checkCoefficients(List<Coefficient> coefficients, CertificateWork work) {
        for (Coefficient coefficient : coefficients) {
            checkScalar(coefficient.real(), work);
            checkScalar(coefficient.imaginary(), work);
        }
    }

    private static void checkScalar(BigInteger value, CertificateWork work) {
        work.charge(1);
        // A subclass can override canonicalization or change its apparent value after replay.
        // Reject it before even the virtual abs()/bitLength() calls in the resource check.
        if (value.getClass() != BigInteger.class) throw new CertificateWork.Stop("UNSUPPORTED_INTEGER_TYPE");
        work.check(value);
    }

    private static long sourceCells(Request source) {
        return sourceCells(source.squareDenominator().size(), source.cubeDenominator().size());
    }

    private static long sourceCells(int squareCount, int cubeCount) {
        // Source and canonical arrays, monic division, square/cube replay, and local scalar temporaries.
        return 9L * (squareCount + (long) cubeCount) + 24;
    }

    private static long operationWork(Request source) {
        long words = 1L + source.modulus().bitLength() / Long.SIZE;
        return 1 + 8 * words * words;
    }

    private static PolynomialWorkSink sink(Request source, CertificateWork work) {
        return sink(operationWork(source), work);
    }

    private static PolynomialWorkSink sink(long cost, CertificateWork work) {
        return new PolynomialWorkSink() {
            @Override
            public void consume(String stage, long units) {
                work.charge(Math.multiplyExact(cost, units));
            }

            @Override
            public void checkpoint(String stage) {
                work.charge(0);
            }
        };
    }

    private static Result failure(String reason, CertificateWork work) {
        return new Result(Optional.empty(), reason, work.used());
    }
}
