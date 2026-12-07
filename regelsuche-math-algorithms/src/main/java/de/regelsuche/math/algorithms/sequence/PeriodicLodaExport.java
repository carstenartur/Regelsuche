package de.regelsuche.math.algorithms.sequence;

import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Straight-line encodings of a complete period certified by the source law. */
final class PeriodicLodaExport {
    private static final int MAX_PERIOD = 8;
    private static final int MAX_BITS = 256;

    private PeriodicLodaExport() {}

    static Optional<String> encode(int first, List<BigInteger> cycle) {
        if (cycle.isEmpty() || cycle.size() > MAX_PERIOD
                || cycle.stream().anyMatch(value -> value.abs().bitLength() > MAX_BITS)) return Optional.empty();
        var period = shortestPeriod(cycle);
        var header = "#offset " + first + "\n";
        if (period.size() == 1) return Optional.of(header + "mov $0," + period.getFirst() + "\n");
        var min = Collections.min(period);
        var max = Collections.max(period);
        var candidates = new ArrayList<String>();
        affine(period, min, max).ifPresent(candidates::add);
        packed(period, min, max).ifPresent(candidates::add);
        if (min.signum() > 0) packed(period, BigInteger.ZERO, max).ifPresent(candidates::add);
        var origin = new StringBuilder(header);
        if (first != 0) emit(origin, "sub", 0, first);
        return candidates.stream().min(Comparator.comparingLong((String code) -> code.lines().count())
                .thenComparingInt(String::length)).map(code -> origin.toString() + code);
    }

    private static List<BigInteger> shortestPeriod(List<BigInteger> cycle) {
        for (int length = 1; length < cycle.size(); length++) {
            if (cycle.size() % length == 0 && cycle.subList(length, cycle.size())
                    .equals(cycle.subList(0, cycle.size() - length))) return cycle.subList(0, length);
        }
        return cycle;
    }

    // Whole-cycle equality and the wraparound congruence prove agreement for all local indices.
    private static Optional<String> affine(List<BigInteger> period, BigInteger min, BigInteger max) {
        var scale = period.stream().map(value -> value.subtract(min)).reduce(BigInteger.ZERO, BigInteger::gcd);
        var modulus = max.subtract(min).divide(scale).add(BigInteger.ONE);
        var phase = period.getFirst().subtract(min).divide(scale);
        var step = period.get(1).subtract(period.getFirst()).divide(scale).mod(modulus);
        if (step.multiply(BigInteger.valueOf(period.size())).mod(modulus).signum() != 0) return Optional.empty();
        for (int i = 0; i < period.size(); i++) {
            var digit = step.multiply(BigInteger.valueOf(i)).add(phase).mod(modulus);
            if (!min.add(scale.multiply(digit)).equals(period.get(i))) return Optional.empty();
        }
        var code = new StringBuilder();
        if (!step.equals(BigInteger.ONE)) emit(code, "mul", 0, step);
        if (phase.signum() != 0) emit(code, "add", 0, phase);
        emit(code, "mod", 0, modulus);
        if (!scale.equals(BigInteger.ONE)) emit(code, "mul", 0, scale);
        if (min.signum() != 0) emit(code, "add", 0, min);
        return Optional.of(code.toString());
    }

    // The ith radix digit is exactly floor(word/radix^i) mod radix. Reduce i before exponentiation.
    private static Optional<String> packed(List<BigInteger> period, BigInteger offset, BigInteger max) {
        var radix = max.subtract(offset).add(BigInteger.ONE);
        if (radix.pow(period.size() - 1).bitLength() > MAX_BITS) return Optional.empty();
        var word = BigInteger.ZERO;
        for (var value : period.reversed()) word = word.multiply(radix).add(value.subtract(offset));
        if (word.bitLength() > MAX_BITS) return Optional.empty();
        var code = new StringBuilder();
        emit(code, "mod", 0, period.size());
        emit(code, "mov", 1, radix);
        emit(code, "pow", 1, "$0");
        emit(code, "mov", 0, word);
        emit(code, "div", 0, "$1");
        emit(code, "mod", 0, radix);
        if (offset.signum() != 0) emit(code, "add", 0, offset);
        return Optional.of(code.toString());
    }
}
