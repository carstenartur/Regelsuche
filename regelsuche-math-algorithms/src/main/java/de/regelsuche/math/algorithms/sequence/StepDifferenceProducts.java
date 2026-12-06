package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Exact search for products of commuting lag differences with bounded degree. */
final class StepDifferenceProducts {
    private static final int MAX_FACTORS = 4;
    private static final int MAX_STEP = 12;
    private static final int MAX_TOTAL = 16;
    private static final int MIN_CHECKS = 6;

    private StepDifferenceProducts() {}

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> training, GeneratorBudget budget) {
        int middle = training.size() / 2;
        if (!active(training.subList(0, middle)) || !active(training.subList(middle, training.size()))) return List.of();
        var models = new ArrayList<SequenceGenerators.Law>();
        var search = new Search(first, training, budget, models);
        search.extend(training, new ArrayList<>(), 1);
        return models;
    }

    private static boolean active(List<BigInteger> half) {
        return half.stream().filter(value -> value.signum() != 0).limit(2).count() == 2;
    }

    private record Search(int first, List<BigInteger> training, GeneratorBudget budget, List<SequenceGenerators.Law> models) {
        void extend(List<BigInteger> row, ArrayList<Integer> factors, int smallest) {
            int degree = training.size() - row.size();
            int twoCycles = Math.min(MAX_STEP, training.size() / 2);
            int limit = Math.min(twoCycles, Math.min(MAX_TOTAL - degree, row.size() - MIN_CHECKS));
            for (int step = smallest; step <= limit; step++) {
                var reduced = difference(row, step, budget);
                factors.add(step);
                if (reduced.stream().allMatch(BigInteger.ZERO::equals)) {
                    // Any further factor would yield the same extension already fixed by this recurrence.
                    int order = degree + step;
                    models.add(new Product((long) first + training.size(), List.copyOf(factors),
                            weights(factors), List.copyOf(training.subList(training.size() - order, training.size()))));
                } else if (factors.size() < MAX_FACTORS) {
                    extend(reduced, factors, step);
                }
                factors.removeLast();
            }
        }
    }

    private static List<BigInteger> difference(List<BigInteger> row, int step, GeneratorBudget budget) {
        budget.buffer(row.size() - step);
        var result = new ArrayList<BigInteger>(row.size() - step);
        for (int i = step; i < row.size(); i++) result.add(budget.check(row.get(i).subtract(row.get(i - step))));
        return result;
    }

    // The constant term of the product is 1. Negate its lag coefficients to advance the sequence.
    private static List<BigInteger> weights(List<Integer> factors) {
        int order = factors.stream().mapToInt(Integer::intValue).sum();
        int[] coefficients = new int[order + 1];
        coefficients[0] = 1;
        for (int step : factors) {
            for (int i = order; i >= step; i--) coefficients[i] -= coefficients[i - step];
        }
        var result = new ArrayList<BigInteger>(order);
        for (int i = 1; i <= order; i++) result.add(BigInteger.valueOf(-coefficients[i]));
        return List.copyOf(result);
    }

    record Product(long next, List<Integer> steps, List<BigInteger> weights, List<BigInteger> seeds)
            implements SequenceGenerators.Law {
        public SequenceGenerators.Family family() { return SequenceGenerators.Family.STEP_DIFFERENCE_PRODUCT; }
        public String description() { return "lag differences " + steps; }

        public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            var window = new ArrayList<>(seeds);
            var terms = new ArrayList<BigInteger>(count);
            for (long i = next; i < start + count; i++) {
                BigInteger value = BigInteger.ZERO;
                for (int lag = 0; lag < weights.size(); lag++) {
                    var product = budget.check(weights.get(lag).multiply(window.get(window.size() - lag - 1)));
                    value = budget.check(value.add(product));
                }
                window.removeFirst();
                window.add(value);
                if (i >= start) terms.add(value);
            }
            return terms;
        }
    }
}
