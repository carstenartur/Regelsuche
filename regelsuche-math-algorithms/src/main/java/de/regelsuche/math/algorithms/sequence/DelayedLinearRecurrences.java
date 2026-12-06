package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Constant-coefficient integer laws that may begin after a finite transient. */
public final class DelayedLinearRecurrences {
    private static final int PRIME = 1_000_000_007;
    private static final BigInteger MODULUS = BigInteger.valueOf(PRIME);

    private DelayedLinearRecurrences() {}

    /**
     * For indices n at or beyond firstPredictedIndex, a(n) is the sum of
     * coefficients[j] * a(n-j-1). Empty coefficients denote the zero sequence from that index on.
     * This finite-data hypothesis is conditional on the law continuing beyond the observations.
     */
    public record Relation(long firstPredictedIndex, List<BigInteger> coefficients) {
        public Relation { coefficients = List.copyOf(coefficients); }
    }

    static List<SequenceGenerators.Law> learn(int firstIndex, List<BigInteger> training,
            SequenceGenerators.Limits limits, GeneratorBudget budget) {
        var connection = fit(training, limits.maximumLinearComplexity(), budget);
        if (connection == null || 2 * (connection.length - 1) > training.size()) return List.of();
        var coefficients = new ArrayList<BigInteger>();
        int order = connection.length - 1;
        while (order > 0 && connection[order] == 0) order--;
        for (int lag = 1; lag <= order; lag++) {
            long residue = connection[lag];
            long value = residue > PRIME / 2 ? PRIME - residue : -residue;
            if (Math.abs(value) > limits.maximumLinearCoefficient()) return List.of();
            coefficients.add(budget.check(BigInteger.valueOf(value)));
        }
        // An unlucky modular image can propose a spurious law. Replay every training window
        // over the integers and reject it if it fails past the modular complexity.
        int onset = order;
        for (int n = order; n < training.size(); n++) {
            if (!next(coefficients, training, n, budget).equals(training.get(n))) {
                if (n >= connection.length - 1) return List.of();
                onset = n + 1;
            }
        }
        var relation = new Relation((long) firstIndex + onset, coefficients);
        var tail = List.copyOf(training.subList(training.size() - order, training.size()));
        return List.of(new Candidate(relation, (long) firstIndex + training.size(), tail));
    }

    /** Berlekamp–Massey in a prime field. Linear complexity is nondecreasing. */
    private static long[] fit(List<BigInteger> sample, int maximumOrder, GeneratorBudget budget) {
        budget.buffer(sample.size());
        int[] residues = new int[sample.size()];
        for (int n = 0; n < sample.size(); n++) {
            budget.spend(1L + (sample.get(n).bitLength() >>> 6));
            residues[n] = sample.get(n).mod(MODULUS).intValue();
        }
        budget.buffer(2L * (maximumOrder + 1));
        long[] connection = new long[maximumOrder + 1];
        long[] previous = new long[maximumOrder + 1];
        connection[0] = previous[0] = 1;
        int order = 0;
        int shift = 1;
        long inverseDiscrepancy = 1;
        for (int n = 0; n < residues.length; n++, shift++) {
            budget.spend(order + 1L);
            long delta = residues[n];
            for (int lag = 1; lag <= order; lag++) {
                delta = (delta + connection[lag] * residues[n - lag]) % PRIME;
            }
            if (delta == 0) continue;
            boolean grow = 2 * order <= n;
            int newOrder = grow ? n + 1 - order : order;
            if (newOrder > maximumOrder) return null;
            budget.spend(newOrder + 1L);
            var saved = grow ? connection.clone() : null;
            long scale = delta * inverseDiscrepancy % PRIME;
            for (int j = shift; j <= newOrder; j++) {
                long change = scale * previous[j - shift] % PRIME;
                connection[j] = (connection[j] + PRIME - change) % PRIME;
            }
            if (grow) {
                // Inversion by Fermat's theorem costs at most 60 fixed-width modular products.
                budget.spend(maximumOrder + 61L);
                previous = saved;
                inverseDiscrepancy = inverse(delta);
                order = newOrder;
                shift = 0;
            }
        }
        return Arrays.copyOf(connection, order + 1);
    }

    private static long inverse(long value) {
        long result = 1;
        for (int exponent = PRIME - 2; exponent > 0; exponent >>>= 1) {
            if ((exponent & 1) != 0) result = result * value % PRIME;
            value = value * value % PRIME;
        }
        return result;
    }

    private static BigInteger next(List<BigInteger> weights, List<BigInteger> history, int end,
            GeneratorBudget budget) {
        budget.spend(1);
        BigInteger sum = BigInteger.ZERO;
        for (int j = 0; j < weights.size(); j++) {
            BigInteger input = history.get(end - 1 - j);
            budget.spend(1L + (input.bitLength() >>> 6));
            BigInteger product = budget.check(input.multiply(weights.get(j)));
            sum = budget.check(sum.add(product));
        }
        return sum;
    }

    record Candidate(Relation relation, long trainingEnd, List<BigInteger> tail) implements SequenceGenerators.Law {
        @Override public SequenceGenerators.Family family() { return SequenceGenerators.Family.DELAYED_LINEAR; }

        @Override public String description() {
            return "integer recurrence from index " + relation.firstPredictedIndex() + ", newest lag first "
                    + relation.coefficients();
        }

        @Override public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            long skip = start - trainingEnd;
            long steps = skip + count;
            budget.buffer(steps);
            // Only the rolling window and requested output are retained, independent of the transient.
            var window = new ArrayList<>(tail);
            var output = new ArrayList<BigInteger>(count);
            for (long i = 0; i < steps; i++) {
                BigInteger value = next(relation.coefficients(), window, window.size(), budget);
                if (!window.isEmpty()) {
                    window.removeFirst();
                    window.add(value);
                }
                if (i >= skip) output.add(value);
            }
            return output;
        }
    }
}
