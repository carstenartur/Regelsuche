package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Learns exact level sets of three divisor statistics from consecutive members of an increasing set. */
final class DivisorSequenceFilters {
    private DivisorSequenceFilters() {}

    private enum Statistic { DIVISOR_COUNT, DISTINCT_PRIME_FACTORS, PRIME_FACTORS_WITH_MULTIPLICITY }

    static List<SequenceGenerators.Law> learn(List<BigInteger> values, GeneratorBudget budget) {
        if (values.getFirst().signum() <= 0) return List.of();
        for (int i = 1; i < values.size(); i++) {
            budget.spend(1);
            if (values.get(i - 1).compareTo(values.get(i)) >= 0) return List.of();
        }
        var first = factor(values.getFirst(), budget);
        var candidates = new ArrayList<Filter>();
        for (var stat : Statistic.values()) {
            int k = first.value(stat);
            if (k >= 1 && k <= 8) candidates.add(new Filter(stat, k));
        }
        int next = 1;
        BigInteger x = values.getFirst();
        while (!candidates.isEmpty() && next < values.size()) {
            x = budget.check(x.add(BigInteger.ONE));
            var factored = factor(x, budget);
            boolean listed = x.equals(values.get(next));
            candidates.removeIf(c -> c.accepts(factored) != listed);
            if (listed) next++;
        }
        return List.copyOf(candidates);
    }

    /** Entries above eight are indistinguishable for the bounded comparison class. */
    private record Factors(int divisors, int distinct, int total) {
        int value(Statistic stat) {
            return switch (stat) {
                case DIVISOR_COUNT -> divisors;
                case DISTINCT_PRIME_FACTORS -> distinct;
                case PRIME_FACTORS_WITH_MULTIPLICITY -> total;
            };
        }
    }

    private static Factors factor(BigInteger x, GeneratorBudget budget) {
        int divisors = 1;
        int distinct = 0;
        int total = 0;
        var remainder = x;
        var d = BigInteger.TWO;
        while (true) {
            budget.spend(1);
            if (d.compareTo(remainder.divide(d)) > 0) break;
            int exponent = 0;
            while (true) {
                budget.spend(1);
                var division = remainder.divideAndRemainder(d);
                if (division[1].signum() != 0) break;
                exponent++;
                remainder = division[0];
            }
            if (exponent > 0) {
                distinct++;
                total += exponent;
                divisors = Math.min(9, divisors * (1 + exponent));
            }
            d = d.equals(BigInteger.TWO) ? BigInteger.valueOf(3) : d.add(BigInteger.TWO);
        }
        if (!remainder.equals(BigInteger.ONE)) {
            divisors = Math.min(9, 2 * divisors);
            distinct++;
            total++;
        }
        return new Factors(divisors, distinct, total);
    }

    private record Filter(Statistic stat, int level) implements SequenceGenerators.Law {
        boolean accepts(Factors f) { return f.value(stat) == level; }
        @Override public SequenceGenerators.Family family() { return SequenceGenerators.Family.DIVISOR_FILTER; }
        @Override public String description() { return "increasing positive integers with " + stat + "=" + level; }
        @Override public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            budget.buffer(count);
            var values = new ArrayList<BigInteger>(count);
            var x = previous;
            while (values.size() < count) {
                x = budget.check(x.add(BigInteger.ONE));
                if (accepts(factor(x, budget))) values.add(x);
            }
            return values;
        }
    }
}
