package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bounded vanishing-relation proposals from prime-field columns, accepted only after exact replay. */
public final class PolynomialSequenceRelations {
    private static final int MAX_ORDER = 6;
    private static final int MAX_DEGREE = 3;
    private static final int MAX_TERMS = 8;
    private static final BigInteger MAX_COEFFICIENT = BigInteger.valueOf(256);
    private static final int[] PRIMES = {1_000_000_007, 1_000_000_009};

    private PolynomialSequenceRelations() {}

    /** Sorted factors: -1 is the absolute index, 0 the target, and 1..6 previous terms. */
    public record Monomial(List<Integer> factors) {
        public Monomial {
            factors = List.copyOf(factors);
            if (factors.size() > MAX_DEGREE) throw new IllegalArgumentException("degree exceeds three");
            int previous = -1;
            for (int factor : factors) {
                if (factor < previous || factor > MAX_ORDER) throw new IllegalArgumentException("invalid factor");
                previous = factor;
            }
        }

        int order() { return factors.stream().mapToInt(Integer::intValue).max().orElse(0); }
        int targetDegree() { return (int) factors.stream().filter(n -> n == 0).count(); }

        long value(long index, int[] values, int position, int prime, GeneratorBudget budget) {
            long result = 1;
            for (int factor : factors) {
                budget.spend(1);
                result = result * (factor < 0 ? Math.floorMod(index, prime) : values[position - factor]) % prime;
            }
            return result;
        }

        boolean divides(Monomial other) {
            int i = 0;
            for (int factor : other.factors) if (i < factors.size() && factors.get(i) == factor) i++;
            return i == factors.size();
        }
    }

    /** A primitive integer relation. Coefficients multiply the corresponding monomials and sum to zero. */
    public record Relation(List<Monomial> monomials, List<BigInteger> coefficients) {
        public Relation {
            monomials = List.copyOf(monomials);
            coefficients = List.copyOf(coefficients);
            if (monomials.size() < 2 || monomials.size() > MAX_TERMS || coefficients.size() != monomials.size()
                    || coefficients.stream().anyMatch(c -> c.signum() == 0 || c.abs().compareTo(MAX_COEFFICIENT) > 0)
                    || monomials.stream().anyMatch(m -> m.targetDegree() > 2)) {
                throw new IllegalArgumentException("invalid bounded relation");
            }
        }

        public int order() { return Math.max(0, monomials.stream().mapToInt(Monomial::order).max().orElseThrow()); }

        Optional<BigInteger> predict(long index, List<BigInteger> preceding, GeneratorBudget budget) {
            try {
                return predictBounded(index, preceding, budget);
            } catch (RecurrenceWork.LimitReached limit) {
                throw new GeneratorBudget.LimitReached();
            }
        }

        private Optional<BigInteger> predictBounded(long index, List<BigInteger> preceding, GeneratorBudget budget) {
            var work = new RecurrenceWork(budget, budget.maximumBits());
            var polynomial = new BigInteger[]{BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO};
            for (int j = 0; j < monomials.size(); j++) {
                var term = monomials.get(j);
                var coefficient = coefficients.get(j);
                for (int factor : term.factors()) {
                    if (factor != 0) coefficient = work.multiply(coefficient,
                            factor < 0 ? BigInteger.valueOf(index) : preceding.get(preceding.size() - factor));
                }
                int degree = term.targetDegree();
                polynomial[degree] = work.add(polynomial[degree], coefficient);
            }
            return SparseLagRecurrences.uniqueRoot(polynomial[2], polynomial[1], polynomial[0], budget);
        }
    }

    record Candidate(Relation relation, long next, List<BigInteger> seeds) implements SequenceGenerators.Law {
        public SequenceGenerators.Family family() { return SequenceGenerators.Family.POLYNOMIAL_RELATION; }
        public String description() { return relation.toString(); }

        public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            var window = new ArrayList<>(seeds);
            var result = new ArrayList<BigInteger>(count);
            for (long index = next; index < start + count; index++) {
                var value = relation.predict(index, window, budget);
                if (value.isEmpty()) return List.of();
                window.removeFirst();
                window.add(value.orElseThrow());
                if (index >= start) result.add(value.orElseThrow());
            }
            return result;
        }
    }

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> training,
                                             SequenceGenerators.Limits limits, GeneratorBudget budget) {
        if (training.size() < 20 || training.stream().distinct().limit(6).count() < 6) return List.of();
        var result = new ArrayList<SequenceGenerators.Law>();
        for (int prime : PRIMES) {
            budget.buffer(training.size());
            var residues = new int[training.size()];
            var modulus = BigInteger.valueOf(prime);
            for (int i = 0; i < training.size(); i++) {
                budget.spend(1L + (training.get(i).bitLength() >>> 6));
                residues[i] = training.get(i).mod(modulus).intValue();
            }
            for (int order = 1; order <= MAX_ORDER; order++) {
                learnOrder(first, training, residues, order, false, prime, budget, result);
                learnOrder(first, training, residues, order, true, prime, budget, result);
            }
        }
        return result;
    }

    private static void learnOrder(int first, List<BigInteger> training, int[] residues, int order, boolean index,
                                   int prime, GeneratorBudget budget, List<SequenceGenerators.Law> result) {
        var monomials = monomials(order, index);
        int rows = training.size() - order;
        budget.buffer((long) rows * (2 * rows + 1));
        var pivots = new long[rows][];
        var basis = new ArrayList<Monomial>();
        var leading = new ArrayList<Monomial>();
        for (int column = 0; column < monomials.size(); column++) {
            var term = monomials.get(column);
            budget.spend(leading.size() + 1L);
            if (leading.stream().anyMatch(m -> m.divides(term))) continue;
            var vector = new long[2 * rows + 1];
            for (int row = 0; row < rows; row++)
                vector[row] = term.value((long) first + order + row, residues, order + row, prime, budget);
            vector[rows + basis.size()] = 1;
            int pivot = reduce(vector, pivots, rows, prime, budget);
            if (pivot >= 0) {
                pivots[pivot] = vector;
                basis.add(term);
            } else {
                leading.add(term);
                var support = new ArrayList<>(basis);
                support.add(term);
                consider(support, vector, rows, prime, first, training, budget, result);
            }
        }
    }

    private static int reduce(long[] vector, long[][] pivots, int rows, int prime, GeneratorBudget budget) {
        for (int row = 0; row < rows; row++) {
            budget.spend(1);
            if (vector[row] == 0) continue;
            if (pivots[row] == null) {
                long inverse = inverse(vector[row], prime, budget);
                budget.spend(vector.length - row);
                for (int i = row; i < vector.length; i++) vector[i] = vector[i] * inverse % prime;
                return row;
            }
            var pivot = pivots[row];
            long scale = vector[row];
            vector[row] = 0;
            budget.spend(vector.length - row - 1L);
            for (int i = row + 1; i < vector.length; i++)
                vector[i] = (vector[i] + prime - scale * pivot[i] % prime) % prime;
        }
        return -1;
    }

    private static long inverse(long value, int prime, GeneratorBudget budget) {
        long result = 1;
        for (int exponent = prime - 2; exponent > 0; exponent >>>= 1) {
            budget.spend(2);
            if ((exponent & 1) != 0) result = result * value % prime;
            value = value * value % prime;
        }
        return result;
    }

    private static void consider(List<Monomial> monomials, long[] vector, int rows, int prime, int first,
                                 List<BigInteger> training, GeneratorBudget budget, List<SequenceGenerators.Law> result) {
        var terms = new ArrayList<Monomial>();
        var fractions = new ArrayList<long[]>();
        long denominator = 1;
        for (int i = 0; i < monomials.size(); i++) {
            budget.spend(1);
            long coefficient = vector[rows + i];
            if (coefficient == 0) continue;
            if (monomials.get(i).targetDegree() > 2 || terms.size() == MAX_TERMS) return;
            var fraction = reconstruct(coefficient, prime, budget);
            if (fraction == null) return;
            terms.add(monomials.get(i));
            fractions.add(fraction);
            budget.spend(3);
            denominator = denominator / BigInteger.valueOf(denominator).gcd(BigInteger.valueOf(fraction[1])).longValueExact() * fraction[1];
            if (denominator > 256) return;
        }
        if (terms.size() < 2 || terms.stream().noneMatch(m -> m.targetDegree() > 0)) return;
        var coefficients = new ArrayList<BigInteger>();
        for (var fraction : fractions) {
            long coefficient = fraction[0] * (denominator / fraction[1]);
            if (Math.abs(coefficient) > 256) return;
            coefficients.add(budget.check(BigInteger.valueOf(coefficient)));
        }
        var relation = new Relation(terms, coefficients);
        int order = relation.order();
        if (order == 0) return;
        for (int i = order; i < training.size(); i++) {
            var predicted = relation.predict((long) first + i, training.subList(i - order, i), budget);
            if (predicted.isEmpty() || !predicted.orElseThrow().equals(training.get(i))) return;
        }
        var candidate = new Candidate(relation, (long) first + training.size(),
                List.copyOf(training.subList(training.size() - order, training.size())));
        if (!result.contains(candidate)) result.add(candidate);
    }

    /** Unique rational reconstruction in the box |numerator|, denominator <= 256; p > 2*256^2. */
    private static long[] reconstruct(long value, int prime, GeneratorBudget budget) {
        long previous = prime;
        long remainder = value;
        long oldDenominator = 0;
        long denominator = 1;
        while (remainder > 256) {
            budget.spend(1);
            long quotient = previous / remainder;
            long next = previous - quotient * remainder;
            previous = remainder;
            remainder = next;
            long nextDenominator = oldDenominator - quotient * denominator;
            oldDenominator = denominator;
            denominator = nextDenominator;
        }
        if (remainder == 0 || denominator == 0 || Math.abs(denominator) > 256) return null;
        if (denominator < 0) { remainder = -remainder; denominator = -denominator; }
        return new long[]{remainder, denominator};
    }

    private static List<Monomial> monomials(int order, boolean index) {
        var variables = new ArrayList<Integer>();
        if (index) variables.add(-1);
        for (int lag = order; lag > 0; lag--) variables.add(lag);
        variables.add(0);
        var result = new ArrayList<Monomial>();
        for (int degree = 0; degree <= MAX_DEGREE; degree++)
            appendMonomials(variables, 0, degree, new ArrayList<>(), result);
        return result;
    }

    private static void appendMonomials(List<Integer> variables, int from, int remaining,
                                        List<Integer> factors, List<Monomial> result) {
        if (remaining == 0) {
            result.add(new Monomial(factors.stream().sorted().toList()));
            return;
        }
        for (int i = from; i < variables.size(); i++) {
            factors.add(variables.get(i));
            appendMonomials(variables, i, remaining - 1, factors, result);
            factors.removeLast();
        }
    }
}
