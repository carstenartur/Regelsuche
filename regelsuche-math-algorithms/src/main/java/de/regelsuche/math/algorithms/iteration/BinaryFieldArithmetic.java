package de.regelsuche.math.algorithms.iteration;

import de.regelsuche.math.algorithms.power.FixedPowerOptimizer;
import de.regelsuche.math.algorithms.power.FixedPowerPlan;
import de.regelsuche.math.algorithms.power.FixedPowerVerifier;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import static de.regelsuche.math.algorithms.iteration.IterationPolynomial.Unavailable;
import static de.regelsuche.math.algorithms.iteration.IterationPolynomial.Work;

/** Checked, table-free polynomial-basis arithmetic for fields of degree two through eight.
 * Source effects, Java bindings and secrecy of any caller-selected control flow remain frontend obligations.
 */
public final class BinaryFieldArithmetic {
    private BinaryFieldArithmetic() { }

    /** A public proposal: neither its columns nor its multiplication schedule are trusted. */
    public record Plan(int modulus, List<Integer> squareColumns, FixedPowerPlan inverse) {
        public Plan {
            Objects.requireNonNull(squareColumns);
            var bounded = new ArrayList<Integer>();
            for (Integer column : squareColumns) {
                if (bounded.size() == 8) throw new IllegalArgumentException("BINARY_FIELD_COLUMN_LIMIT");
                bounded.add(Objects.requireNonNull(column));
            }
            squareColumns = List.copyOf(bounded);
            Objects.requireNonNull(inverse);
        }
    }

    public record Result(Optional<Verified> verified, String reason, long work) { }
    public record DomainResult(Optional<Domain> verified, String reason, long work) { }
    public record MapVerification(boolean verified, String reason, long work) { }

    /** Independently checked polynomial-basis field identity. It makes no source-effect claim. */
    public static final class Domain {
        private final int modulus, degree, mask;
        private Domain(int modulus, int degree) { this.modulus = modulus; this.degree = degree; this.mask = (1 << degree) - 1; }
        public int modulus() { return modulus; }
        public int degree() { return degree; }
        public int mask() { return mask; }
        public int multiply(int left, int right) {
            int x = left & mask, y = right & mask, result = 0;
            for (int bit = 0; bit < degree; bit++) {
                result ^= x & -(y & 1); y >>>= 1;
                x = ((x << 1) ^ (modulus & -(x >>> (degree - 1)))) & mask;
            }
            return result;
        }
    }

    /** Validate a caller-declared degree and polynomial without synthesizing any power chain. */
    public static DomainResult verifyDomain(int modulus, int expectedDegree, IterationLimits limits,
            BooleanSupplier cancellation) {
        var work = new Work(limits, cancellation, 0);
        try {
            Domain domain = checkDomain(modulus, work);
            if (domain.degree() != expectedDegree) throw new Unavailable("BINARY_FIELD_DEGREE_DIFFERS");
            if (domain.degree() > limits.maximumTerms()) throw new Unavailable("STATE_LIMIT");
            return new DomainResult(Optional.of(domain), "VERIFIED_BINARY_FIELD_DOMAIN", work.used());
        } catch (Unavailable stop) { return new DomainResult(Optional.empty(), stop.getMessage(), work.used()); }
    }

    /** Check the proposed linear map against polynomial convolution; no generator is called. */
    public static MapVerification verifySquareMap(Domain domain, List<Integer> columns, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(domain); Objects.requireNonNull(columns);
        var work = new Work(limits, cancellation, 0);
        try {
            var bounded = new ArrayList<Integer>();
            for (Integer column : columns) {
                work.charge(1);
                if (bounded.size() == domain.degree() || bounded.size() == limits.maximumTerms())
                    throw new Unavailable("BINARY_FIELD_COLUMN_LIMIT");
                bounded.add(column);
            }
            checkColumns(domain.modulus(), domain.degree(), bounded, work);
            return new MapVerification(true, "VERIFIED_BINARY_FIELD_SQUARE_MAP", work.used());
        } catch (Unavailable stop) { return new MapVerification(false, stop.getMessage(), work.used()); }
    }

    /** Created only by the independent checker. The immutable object can be shared by callers. */
    public static final class Verified {
        private final Plan plan;
        private final int degree, mask;
        private final Domain domain;
        private Verified(Plan plan, Domain domain) {
            this.plan = plan; this.domain = domain; this.degree = domain.degree(); this.mask = domain.mask();
        }
        public Plan plan() { return plan; }
        public Domain domain() { return domain; }
        public int degree() { return degree; }
        public int mask() { return mask; }

        /** Only the low degree bits are operands. No operand selects a table address or a branch. */
        public int multiply(int left, int right) {
            return domain.multiply(left, right);
        }

        /** The column positions are public; every column is read in the same fixed order. */
        public int square(int value) {
            int result = 0;
            for (int bit = 0; bit < degree; bit++) result ^= plan.squareColumns().get(bit) & -((value >>> bit) & 1);
            return result;
        }

        /** Executes the independently replayed exponent 2^degree-2, including 0 -> 0. */
        public int inverseOrZero(int value) {
            var chain = plan.inverse();
            int[] values = new int[chain.multiplications().size() + 2];
            values[0] = 1; values[1] = value & mask;
            for (int step = 0; step < chain.multiplications().size(); step++) {
                var operation = chain.multiplications().get(step);
                int left = values[operation.left()], right = values[operation.right()];
                values[step + 2] = operation.left() == operation.right() ? square(left) : multiply(left, right);
            }
            return values[chain.resultIndex()];
        }
    }

    /** Derive square columns and reuse the existing fixed-public-exponent window search. */
    public static Result prepare(int modulus, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new Work(limits, cancellation, 0);
        try {
            int degree = degree(modulus, work);
            var columns = new ArrayList<Integer>();
            for (int bit = 0; bit < degree; bit++) {
                work.charge(degree);
                columns.add(reduce(1 << (2 * bit), modulus));
            }
            var searched = new FixedPowerOptimizer().searchWindowed(exponent(degree), 2, remainder(limits, work),
                work::stopped);
            work.chargeCompleted(searched.work());
            if (searched.plan().isEmpty()) return new Result(Optional.empty(), searched.reason(), work.used());
            var plan = new Plan(modulus, columns, searched.plan().orElseThrow());
            return new Result(Optional.of(check(modulus, plan, limits, work)), "VERIFIED_BINARY_FIELD", work.used());
        } catch (Unavailable stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    /** Check without invoking the column generator or chain search. The expected modulus binds the source. */
    public static Result verify(int expectedModulus, Plan plan, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(plan);
        var work = new Work(limits, cancellation, 0);
        try {
            return new Result(Optional.of(check(expectedModulus, plan, limits, work)), "VERIFIED_BINARY_FIELD", work.used());
        } catch (Unavailable stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Verified check(int expected, Plan plan, IterationLimits limits, Work work) {
        Domain domain = checkDomain(expected, work);
        int degree = domain.degree();
        if (expected != plan.modulus() || plan.squareColumns().size() != degree || degree > limits.maximumTerms())
            throw new Unavailable("BINARY_FIELD_SOURCE_OR_LAYOUT");
        checkColumns(expected, degree, plan.squareColumns(), work);
        var checked = new FixedPowerVerifier().verify(exponent(degree), plan.inverse(), true, remainder(limits, work),
            work::stopped);
        work.chargeCompleted(checked.work());
        if (!checked.verified()) throw new Unavailable(checked.reason());
        return new Verified(plan, domain);
    }

    private static Domain checkDomain(int modulus, Work work) {
        int degree = degree(modulus, work);
        // Any reducible degree-d polynomial has a monic factor of degree <= floor(d/2).
        for (int divisor = 2; divisor < (1 << (degree / 2 + 1)); divisor++) {
            work.charge(degree);
            if (reduce(modulus, divisor) == 0) throw new Unavailable("BINARY_FIELD_REDUCIBLE");
        }
        return new Domain(modulus, degree);
    }

    private static void checkColumns(int expected, int degree, List<Integer> columns, Work work) {
        if (columns.size() != degree) throw new Unavailable("BINARY_FIELD_SOURCE_OR_LAYOUT");
        int mask = (1 << degree) - 1;
        for (Integer column : columns) if (column == null || column < 0 || column > mask) throw new Unavailable("BINARY_FIELD_COLUMN_RANGE");
        // Exhaust the bounded value domain using a separately written polynomial convolution oracle.
        // This verifies the actual proposed linear map, not a few random values or a field name.
        for (int value = 0; value <= mask; value++) {
            work.charge(2L * degree * degree + 2L * degree);
            int polynomial = 0, proposed = 0;
            for (int left = 0; left < degree; left++) {
                proposed ^= columns.get(left) & -((value >>> left) & 1);
                for (int right = 0; right < degree; right++)
                    polynomial ^= (((value >>> left) & (value >>> right)) & 1) << (left + right);
            }
            if (proposed != reduce(polynomial, expected)) throw new Unavailable("BINARY_FIELD_SQUARE_DIFFERS");
        }
    }

    private static int degree(int modulus, Work work) {
        work.charge(1);
        if (modulus < 4 || modulus > 511) throw new Unavailable("BINARY_FIELD_DEGREE_LIMIT");
        return 31 - Integer.numberOfLeadingZeros(modulus);
    }
    private static BigInteger exponent(int degree) { return BigInteger.valueOf((1L << degree) - 2); }
    private static IterationLimits remainder(IterationLimits limits, Work work) {
        work.charge(0);
        if (work.used() >= limits.maximumWork()) throw new Unavailable("WORK_LIMIT");
        return limits.withMaximumWork(limits.maximumWork() - work.used());
    }
    private static int reduce(int value, int modulus) {
        int leading = Integer.highestOneBit(modulus);
        for (int bit = Integer.highestOneBit(value); bit >= leading; bit >>>= 1)
            if ((value & bit) != 0) value ^= modulus * (bit / leading);
        return value;
    }
}
