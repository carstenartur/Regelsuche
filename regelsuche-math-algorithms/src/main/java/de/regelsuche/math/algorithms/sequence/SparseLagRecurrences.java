package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bounded implicit quadratic relations on the current term, the absolute index and up to four previous terms. */
public final class SparseLagRecurrences {
    private SparseLagRecurrences() {}

    private static final int MAX_LAG = 4;
    private static final int PRIME = 65_521;
    private static final BigInteger MODULUS = BigInteger.valueOf(PRIME);
    private static final int ONE = -2;
    private static final int INDEX = -1;

    /** Factors are -2 for one, -1 for the absolute index, zero for the unknown, or a positive lag. */
    public record Monomial(int left, int right) {
        public Monomial {
            if (left < ONE || left > right || right > MAX_LAG) throw new IllegalArgumentException("invalid factors");
        }

        int order() { return Math.max(0, right); }
        int degreeInUnknown() { return (left == 0 ? 1 : 0) + (right == 0 ? 1 : 0); }
        boolean nonlinear() { return left >= 0 && (right > 0 || left == 0); }

        BigInteger value(long index, List<BigInteger> terms, int position, GeneratorBudget budget) {
            return budget.check(factor(left, index, terms, position).multiply(factor(right, index, terms, position)));
        }

        private static BigInteger factor(int variable, long index, List<BigInteger> terms, int position) {
            if (variable == INDEX) return BigInteger.valueOf(index);
            return variable == ONE ? BigInteger.ONE : terms.get(position - variable);
        }
    }

    /** Primitive integer coefficients in the same order as the monomials. Their weighted sum is zero. */
    public record Relation(List<Monomial> monomials, List<BigInteger> coefficients) {
        public Relation {
            monomials = List.copyOf(monomials);
            coefficients = List.copyOf(coefficients);
            if (monomials.size() < 2 || monomials.size() > 3 || coefficients.size() != monomials.size())
                throw new IllegalArgumentException("expected two or three coefficients");
        }

        int order() { return monomials.stream().mapToInt(Monomial::order).max().orElseThrow(); }

        Optional<BigInteger> predict(long index, List<BigInteger> preceding, GeneratorBudget budget) {
            var polynomial = new BigInteger[]{BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO};
            for (int j = 0; j < monomials.size(); j++) {
                var term = monomials.get(j);
                int degree = term.degreeInUnknown();
                BigInteger c = coefficients.get(j);
                for (int variable : new int[]{term.left(), term.right()}) {
                    if (variable != 0) c = budget.check(c.multiply(Monomial.factor(variable, index, preceding, preceding.size())));
                }
                polynomial[degree] = budget.check(polynomial[degree].add(c));
            }
            return uniqueRoot(polynomial[2], polynomial[1], polynomial[0], budget);
        }
    }

    static Optional<BigInteger> uniqueRoot(BigInteger a, BigInteger b, BigInteger c, GeneratorBudget budget) {
        if (a.signum() == 0) return quotient(c.negate(), b, budget);
        var square = budget.check(b.multiply(b));
        var product = budget.check(a.multiply(c));
        var discriminant = budget.check(square.subtract(budget.check(product.shiftLeft(2))));
        if (discriminant.signum() < 0) return Optional.empty();
        var root = discriminant.sqrtAndRemainder();
        if (root[1].signum() != 0) return Optional.empty();
        var divisor = budget.check(a.shiftLeft(1));
        var first = quotient(budget.check(b.negate().add(root[0])), divisor, budget);
        if (root[0].signum() == 0) return first;
        var second = quotient(budget.check(b.negate().subtract(root[0])), divisor, budget);
        return first.isPresent() == second.isPresent() ? Optional.empty() : first.or(() -> second);
    }

    private static Optional<BigInteger> quotient(BigInteger numerator, BigInteger denominator, GeneratorBudget budget) {
        if (denominator.signum() == 0) return Optional.empty();
        var parts = numerator.divideAndRemainder(denominator);
        return parts[1].signum() == 0 ? Optional.of(budget.check(parts[0])) : Optional.empty();
    }

    record Candidate(Relation relation, int first, long next, List<BigInteger> seeds) implements SequenceGenerators.Law {
        public SequenceGenerators.Family family() { return SequenceGenerators.Family.SPARSE_IMPLICIT; }
        public String description() { return relation.toString(); }

        public Optional<String> lodaProgram(List<BigInteger> observed) {
            return SparseLagLoda.export(relation, first, observed.subList(0, relation.order()));
        }

        public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            var window = new ArrayList<>(seeds);
            var result = new ArrayList<BigInteger>(count);
            for (long i = next; i < start + count; i++) {
                var value = relation.predict(i, window, budget);
                if (value.isEmpty()) return List.of();
                window.removeFirst();
                window.add(value.get());
                if (i >= start) result.add(value.get());
            }
            return result;
        }
    }

    private record Column(Monomial term, BigInteger[] values, int[] residues) {}

    /** Matches BigInteger.mod(PRIME) on the full signed long range, including Long.MIN_VALUE. */
    static int residue(BigInteger value) {
        if (value.bitLength() < Long.SIZE) return (int) Math.floorMod(value.longValue(), (long) PRIME);
        return value.mod(MODULUS).intValue();
    }

    private static List<Column> columns(int first, List<BigInteger> training, GeneratorBudget budget) {
        var columns = new ArrayList<Column>();
        for (int left = ONE; left <= MAX_LAG; left++) {
            for (int right = left; right <= MAX_LAG; right++) {
                var term = new Monomial(left, right);
                budget.buffer(2L * training.size());
                var values = new BigInteger[training.size()];
                var residues = new int[training.size()];
                for (int i = term.order(); i < training.size(); i++) {
                    values[i] = term.value((long) first + i, training, i, budget);
                    residues[i] = residue(values[i]);
                }
                columns.add(new Column(term, values, residues));
            }
        }
        return columns;
    }

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> training, SequenceGenerators.Limits limits,
                                             GeneratorBudget budget) {
        if (training.size() < 20 || training.stream().distinct().limit(6).count() < 6) return List.of();
        var columns = columns(first, training, budget);
        var result = new ArrayList<SequenceGenerators.Law>();
        var exact = new RecurrenceWork(budget, limits.maximumBits());
        try {
            for (int i = 0; i < columns.size(); i++) {
                for (int j = i + 1; j < columns.size(); j++) {
                    var a = columns.get(i);
                    var b = columns.get(j);
                    var pivot = Pivot.of(a.residues, b.residues, budget);
                    if (pivot == null) {
                        consider(List.of(a, b), first, training, budget, exact, result);
                        if (!independent(a, b, budget)) continue;
                    }
                    for (int k = j + 1; k < columns.size(); k++) {
                        var c = columns.get(k);
                        if (pivot == null || pivot.contains(c.residues, budget))
                            consider(List.of(a, b, c), first, training, budget, exact, result);
                    }
                }
            }
        } catch (RecurrenceWork.LimitReached limit) {
            throw new GeneratorBudget.LimitReached();
        }
        return result;
    }

    // If the prime erased a pivot, retain all supports that could still have three nonzero coefficients.
    private static boolean independent(Column a, Column b, GeneratorBudget budget) {
        int start = Math.max(a.term.order(), b.term.order());
        while (start < a.values.length && a.values[start].signum() == 0 && b.values[start].signum() == 0) start++;
        for (int i = start + 1; i < a.values.length; i++) {
            var left = budget.check(a.values[start].multiply(b.values[i]));
            var right = budget.check(b.values[start].multiply(a.values[i]));
            if (!left.equals(right)) return true;
        }
        return false;
    }

    /** A rank-two minor over a prime field rejects a full-rank support before expensive integer elimination. */
    private record Pivot(int[] a, int[] b, int i, int j, long determinant) {
        static Pivot of(int[] a, int[] b, GeneratorBudget budget) {
            int i = MAX_LAG;
            while (i < a.length && a[i] == 0 && b[i] == 0) { budget.spend(1); i++; }
            for (int j = i + 1; j < a.length; j++) {
                budget.spend(1);
                long d = minor(a[i], b[i], a[j], b[j]);
                if (d != 0) return new Pivot(a, b, i, j, d);
            }
            return null;
        }

        boolean contains(int[] c, GeneratorBudget budget) {
            long x = minor(c[i], b[i], c[j], b[j]);
            long y = minor(a[i], c[i], a[j], c[j]);
            for (int k = MAX_LAG; k < c.length; k++) {
                budget.spend(1);
                if ((determinant * c[k] - x * a[k] - y * b[k]) % PRIME != 0) return false;
            }
            return true;
        }

        private static long minor(int a, int b, int c, int d) { return ((long) a * d - (long) b * c) % PRIME; }
    }

    private static void consider(List<Column> columns, int first, List<BigInteger> training, GeneratorBudget budget,
                                 RecurrenceWork exact, List<SequenceGenerators.Law> result) {
        var terms = columns.stream().map(Column::term).toList();
        int order = terms.stream().mapToInt(Monomial::order).max().orElseThrow();
        if (order == 0 || terms.stream().noneMatch(t -> t.degreeInUnknown() > 0)
                || terms.stream().noneMatch(Monomial::nonlinear)) return;
        var kernel = new IntegerRowKernel(terms.size(), exact);
        for (int i = order; i < training.size(); i++) {
            var row = new BigInteger[terms.size()];
            for (int j = 0; j < row.length; j++) row[j] = columns.get(j).values[i];
            kernel.append(row);
            if (kernel.fullRank()) return;
        }
        var coefficients = kernel.uniqueDirection();
        if (coefficients == null) return;
        for (BigInteger c : coefficients) if (c.signum() == 0 || c.abs().compareTo(BigInteger.valueOf(256)) > 0) return;
        var relation = new Relation(terms, List.of(coefficients));
        for (int i = order; i < training.size(); i++) {
            var next = relation.predict((long) first + i, training.subList(i-order, i), budget);
            if (next.isEmpty() || !next.get().equals(training.get(i))) return;
        }
        result.add(new Candidate(relation, first, (long) first + training.size(), List.copyOf(training.subList(training.size()-order, training.size()))));
    }
}
