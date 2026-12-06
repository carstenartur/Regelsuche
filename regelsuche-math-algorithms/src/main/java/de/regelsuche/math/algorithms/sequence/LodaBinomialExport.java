package de.regelsuche.math.algorithms.sequence;

import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;
import static java.math.BigInteger.ONE;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

/** Bounded search for u * binom(h*t+s,d) + v*t + w after the polynomial has been certified. */
final class LodaBinomialExport {
    private LodaBinomialExport() {}

    static String shorter(int first, List<BigInteger> newton, List<BigInteger> samples, String horner) {
        int degree = newton.size() - 1;
        if (degree < 2 || degree > 6 || samples.stream().anyMatch(v -> v.abs().bitLength() > 256)) return horner;
        String shortest = horner;
        for (int stride = 1; stride <= 4; stride++) {
            // The dth forward difference of binom(h*t+s,d) is h^d.
            var ratio = newton.getLast().divideAndRemainder(BigInteger.valueOf(stride).pow(degree));
            if (ratio[1].signum() != 0) continue;
            for (int shift = 0; shift <= degree; shift++) {
                var candidate = fit(degree, stride, shift, ratio[0], samples);
                if (candidate.isPresent()) {
                    var code = candidate.get().program(first);
                    if (code.lines().count() < shortest.lines().count()) shortest = code;
                }
            }
        }
        return shortest;
    }

    private static Optional<Form> fit(int degree, int stride, int shift, BigInteger scale, List<BigInteger> samples) {
        var constant = samples.getFirst().subtract(scale.multiply(choose(shift, degree)));
        var slope = samples.get(1).subtract(constant).subtract(scale.multiply(choose(stride + shift, degree)));
        // Both sides have degree <= d. Indices 0 and 1 agree by construction.
        for (int t = 2; t <= degree; t++) {
            var value = scale.multiply(choose(stride * t + shift, degree)).add(slope.multiply(BigInteger.valueOf(t)));
            if (!value.add(constant).equals(samples.get(t))) return Optional.empty();
        }
        return Optional.of(new Form(degree, stride, shift, scale, slope, constant));
    }

    // Inputs here obey 0 <= n <= 30 and 2 <= k <= 6.
    private static BigInteger choose(int n, int k) {
        if (n < k) return BigInteger.ZERO;
        long result = 1;
        for (int j = 1; j <= k; j++) result = result * (n - j + 1) / j;
        return BigInteger.valueOf(result);
    }

    private record Form(int degree, int stride, int shift, BigInteger scale, BigInteger slope, BigInteger constant) {
        String program(int first) {
            var code = new StringBuilder("#offset ").append(first).append('\n');
            if (first != 0) emit(code, "sub", 0, first);
            if (slope.signum() != 0) emit(code, "mov", 1, "$0");
            multiply(code, 0, BigInteger.valueOf(stride));
            if (shift != 0) emit(code, "add", 0, shift);
            emit(code, "bin", 0, degree);
            var ratio = slope.divideAndRemainder(scale);
            if (ratio[1].signum() == 0) {
                addSlope(code, ratio[0]);
                multiply(code, 0, scale);
            } else {
                multiply(code, 0, scale);
                addSlope(code, slope);
            }
            if (constant.signum() != 0) emit(code, "add", 0, constant);
            return code.toString();
        }

        private void addSlope(StringBuilder code, BigInteger coefficient) {
            if (coefficient.signum() == 0) return;
            multiply(code, 1, coefficient.abs());
            emit(code, coefficient.signum() > 0 ? "add" : "sub", 0, "$1");
        }

        private void multiply(StringBuilder code, int register, BigInteger coefficient) {
            if (!coefficient.equals(ONE)) emit(code, "mul", register, coefficient);
        }
    }
}
