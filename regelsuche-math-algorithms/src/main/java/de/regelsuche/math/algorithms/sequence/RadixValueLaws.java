package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Arithmetic functions of the digits of the absolute, nonnegative index. */
public final class RadixValueLaws {
    private RadixValueLaws() {}

    public enum Kind { DIGIT_POWER_SUM, CARRYLESS_ADD, RECODE, CONCAT_SUCCESSOR }
    public enum Encoding { GENERIC, SHORTEST }

    /** For digit sums, exponent selects the power and the result is bias + scale * sum.
     * For carryless addition parameter is the addend; for recoding it is the output radix. */
    public record Relation(Kind kind, int base, int parameter, BigInteger scale, BigInteger bias) {
        public Relation {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(scale);
            Objects.requireNonNull(bias);
            if (base < 2 || base > 16 || parameter < 0
                    || kind == Kind.DIGIT_POWER_SUM && (parameter < 1 || parameter > 3 || scale.signum() == 0)
                    || kind == Kind.RECODE && (parameter < 2 || parameter > 256)
                    || kind == Kind.CONCAT_SUCCESSOR && parameter != 0
                    || kind != Kind.DIGIT_POWER_SUM && (!BigInteger.ONE.equals(scale) || bias.signum() != 0)) {
                throw new IllegalArgumentException("invalid digit-law parameters");
            }
        }

        /** Native program for this total law on all indices at and above firstIndex. */
        public String lodaProgram(int firstIndex, Encoding encoding) {
            if (firstIndex < 0) throw new IllegalArgumentException("negative first index");
            return RadixValueLoda.export(this, firstIndex, Objects.requireNonNull(encoding));
        }

        /** Before, at and after the next increase in the number of digits, including the successor in a concatenation. */
        public List<Integer> boundaryIndices(long firstUnobserved, int last) {
            if (firstUnobserved < 0) throw new IllegalArgumentException("negative first unobserved index");
            long power = base;
            long shift = kind == Kind.CONCAT_SUCCESSOR ? 1L : 0L;
            while (power - shift + 1 < firstUnobserved && power <= Integer.MAX_VALUE) power *= base;
            var indices = new ArrayList<Integer>(3);
            for (long index = power - shift - 1; index <= power - shift + 1; index++) {
                if (index >= firstUnobserved && index <= last) indices.add((int) index);
            }
            return List.copyOf(indices);
        }

        BigInteger value(long index, GeneratorBudget budget) {
            if (kind == Kind.CONCAT_SUCCESSOR) {
                long power = base;
                while (power <= index + 1) { budget.spend(1); power *= base; }
                return budget.check(budget.check(BigInteger.valueOf(index).multiply(BigInteger.valueOf(power)))
                        .add(BigInteger.valueOf(index + 1)));
            }
            int constant = kind == Kind.CARRYLESS_ADD ? parameter : 0;
            BigInteger value = BigInteger.ZERO;
            BigInteger place = BigInteger.ONE;
            while (index > 0 || constant != 0) {
                budget.spend(1);
                int digit = (int) (index % base);
                index /= base;
                int radix = kind == Kind.RECODE ? parameter : base;
                if (kind == Kind.DIGIT_POWER_SUM) {
                    value = budget.check(value.add(BigInteger.valueOf(digit).pow(parameter)));
                } else {
                    int output = (digit + constant % base) % base;
                    constant /= base;
                    value = budget.check(value.add(budget.check(place.multiply(BigInteger.valueOf(output)))));
                    if (index != 0 || constant != 0) place = budget.check(place.multiply(BigInteger.valueOf(radix)));
                }
            }
            return budget.check(budget.check(value.multiply(scale)).add(bias));
        }
    }

    record Candidate(Relation relation, int firstIndex) implements SequenceGenerators.Law {
        @Override public SequenceGenerators.Family family() { return SequenceGenerators.Family.RADIX_VALUE; }
        @Override public String description() { return relation.toString(); }
        @Override public Optional<String> lodaProgram(List<BigInteger> observed) {
            return Optional.of(relation.lodaProgram(firstIndex, Encoding.SHORTEST));
        }
        @Override public List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget) {
            budget.buffer(count);
            var result = new ArrayList<BigInteger>(count);
            for (int i = 0; i < count; i++) result.add(relation.value(start + i, budget));
            return List.copyOf(result);
        }
    }

    static List<SequenceGenerators.Law> learn(int first, List<BigInteger> training, GeneratorBudget budget) {
        if (first < 0 || training.size() < 20 || training.stream().distinct().limit(4).count() < 4) return List.of();
        var candidates = new ArrayList<SequenceGenerators.Law>();
        for (int base = 2; base <= 16; base++) {
            // Seeing a digit-length transition prevents inferring a radix solely from one-digit observations.
            long power = base;
            while (power <= first) power *= base;
            if (power + 1 >= (long) first + training.size()) continue;
            for (int exponent = 1; exponent <= 3; exponent++) {
                fitPower(first, training, base, exponent, budget, candidates);
            }
            fitDigitArithmetic(first, training, base, budget, candidates);
            accept(plain(Kind.CONCAT_SUCCESSOR, base, 0), first, training, budget, candidates);
        }
        return List.copyOf(candidates);
    }

    private static void fitPower(int first, List<BigInteger> training, int base, int exponent,
                                 GeneratorBudget budget, List<SequenceGenerators.Law> candidates) {
        var unit = plain(Kind.DIGIT_POWER_SUM, base, exponent);
        BigInteger x = unit.value(first, budget);
        for (int i = 1; i < training.size(); i++) {
            BigInteger dx = budget.check(unit.value((long) first + i, budget).subtract(x));
            if (dx.signum() == 0) continue;
            var division = budget.check(training.get(i).subtract(training.getFirst())).divideAndRemainder(dx);
            if (division[1].signum() == 0 && division[0].signum() != 0) {
                var bias = budget.check(training.getFirst().subtract(budget.check(division[0].multiply(x))));
                accept(new Relation(Kind.DIGIT_POWER_SUM, base, exponent, division[0], bias), first, training, budget, candidates);
            }
            break;
        }
    }

    private static void fitDigitArithmetic(int first, List<BigInteger> training, int base, GeneratorBudget budget,
                                            List<SequenceGenerators.Law> candidates) {
        BigInteger initial = training.getFirst();
        if (initial.signum() >= 0 && initial.bitLength() <= 31) {
            long constant = carrylessDifference(initial.intValueExact(), first, base, budget);
            if (constant > 0 && constant <= Integer.MAX_VALUE) {
                accept(plain(Kind.CARRYLESS_ADD, base, (int) constant), first, training, budget, candidates);
            }
        }
        if (first <= base) {
            var outputBase = training.get(base - first);
            if (outputBase.compareTo(BigInteger.valueOf(2)) >= 0 && outputBase.compareTo(BigInteger.valueOf(256)) <= 0
                    && outputBase.intValue() != base) {
                accept(plain(Kind.RECODE, base, outputBase.intValue()), first, training, budget, candidates);
            }
        }
    }

    private static Relation plain(Kind kind, int base, int parameter) {
        return new Relation(kind, base, parameter, BigInteger.ONE, BigInteger.ZERO);
    }

    private static long carrylessDifference(int output, int input, int base, GeneratorBudget budget) {
        long result = 0;
        long place = 1;
        while (input != 0 || output != 0) {
            budget.spend(1);
            result += Math.floorMod(output % base - input % base, base) * place;
            input /= base;
            output /= base;
            place *= base;
        }
        return result;
    }

    private static void accept(Relation law, int first, List<BigInteger> training, GeneratorBudget budget,
                               List<SequenceGenerators.Law> accepted) {
        for (int i = 0; i < training.size(); i++) {
            if (!law.value((long) first + i, budget).equals(training.get(i))) return;
        }
        accepted.add(new Candidate(law, first));
    }
}
