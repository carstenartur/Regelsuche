package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Inverts an ordinary formal power series into Euler-product exponents and fits a repeated period. */
final class EulerProductSequences {
    private EulerProductSequences() {}

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> terms, GeneratorBudget budget) {
        if (first != 0 || !terms.getFirst().equals(BigInteger.ONE)) return List.of();
        int size = terms.size();
        budget.buffer(size);
        budget.buffer(size);
        var sums = new BigInteger[size];
        var exponents = new BigInteger[size];
        for (int n = 1; n < size; n++) {
            BigInteger sum = budget.check(terms.get(n).multiply(BigInteger.valueOf(n)));
            for (int i = 1; i < n; i++) {
                var product = budget.check(sums[i].multiply(terms.get(n - i)));
                sum = budget.check(sum.subtract(product));
            }
            sums[n] = sum;
            for (int d = 1; d <= n / 2; d++) {
                budget.spend(1);
                if (n % d == 0) {
                    var weighted = budget.check(exponents[d].multiply(BigInteger.valueOf(d)));
                    sum = budget.check(sum.subtract(weighted));
                }
            }
            var quotient = sum.divideAndRemainder(BigInteger.valueOf(n));
            if (quotient[1].signum() != 0) return List.of();
            exponents[n] = quotient[0];
        }
        return period(exponents, budget);
    }

    private static List<SequenceGenerators.Law> period(BigInteger[] values, GeneratorBudget budget) {
        for (int length = 1; length <= 4 && 2 * length < values.length; length++) {
            boolean repeated = true;
            for (int n = length + 1; n < values.length; n++) {
                budget.spend(1);
                if (!values[n].equals(values[1 + (n - 1) % length])) { repeated = false; break; }
            }
            if (repeated) return List.of(new Product(java.util.Arrays.asList(values).subList(1, 1 + length)));
        }
        return List.of();
    }

    private record Product(List<BigInteger> exponents) implements SequenceGenerators.Law {
        Product { exponents = List.copyOf(exponents); }
        @Override public SequenceGenerators.Family family() { return SequenceGenerators.Family.EULER_PRODUCT; }
        @Override public String description() { return "Euler product, b(1..) periodic " + exponents; }

        @Override public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            long end = start + count;
            budget.buffer(end);
            budget.buffer(end);
            var values = new ArrayList<BigInteger>((int) end);
            var sums = new BigInteger[(int) end];
            values.add(BigInteger.ONE);
            for (int n = 1; n < end; n++) {
                BigInteger sum = BigInteger.ZERO;
                for (int d = 1; d <= n; d++) {
                    budget.spend(1);
                    if (n % d == 0) {
                        var weighted = budget.check(exponents.get((d - 1) % exponents.size()).multiply(BigInteger.valueOf(d)));
                        sum = budget.check(sum.add(weighted));
                    }
                }
                sums[n] = sum;
                BigInteger numerator = BigInteger.ZERO;
                for (int j = 1; j <= n; j++) {
                    var term = budget.check(sums[j].multiply(values.get(n - j)));
                    numerator = budget.check(numerator.add(term));
                }
                // Integer exponents in a finite coefficient truncation give an integral formal product.
                var quotient = numerator.divideAndRemainder(BigInteger.valueOf(n));
                if (quotient[1].signum() != 0) throw new ArithmeticException("nonintegral formal Euler product");
                values.add(quotient[0]);
            }
            return List.copyOf(values.subList((int) start, (int) end));
        }
    }
}
