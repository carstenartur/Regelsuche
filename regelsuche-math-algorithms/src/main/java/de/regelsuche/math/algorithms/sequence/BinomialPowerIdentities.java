package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Discovers factorial gauges and finite-sum telescopers for polynomial continued fractions. */
public final class BinomialPowerIdentities {
    private BinomialPowerIdentities() {}

    public record Bounds(int maximumPower, int maximumFactorialPower) {
        public Bounds {
            if (maximumPower < 3 || maximumPower > 8 || maximumFactorialPower < 0 || maximumFactorialPower > 8) {
                throw new IllegalArgumentException("binomial power must be 3..8 and factorial exponent 0..8");
            }
        }
    }

    /** Rows are differences in N at N=s+3. Columns are differences in k at k=1. */
    public record Witness(int power, int factorialPower, List<List<BigInteger>> differences) {
        public Witness {
            new Bounds(power, factorialPower);
            if (differences.isEmpty() || differences.size() > 2 * power + 17) {
                throw new IllegalArgumentException("invalid certificate height");
            }
            int width = differences.getFirst().size();
            if (width == 0 || width > power + 2) throw new IllegalArgumentException("invalid certificate width");
            differences = differences.stream().map(List::copyOf).toList();
            for (var row : differences) {
                if (row.size() != width || row.stream().anyMatch(c -> c.abs().bitLength() > 4096)) {
                    throw new IllegalArgumentException("invalid certificate coefficients");
                }
            }
        }
    }

    /** Only the source polynomials and bounds are inputs. The target constant is derived by replay. */
    public static Optional<BinomialPowerReplay.Identity> discover(List<BigInteger> denominators,
            List<BigInteger> numerators, Bounds bounds) {
        var a = List.copyOf(denominators);
        var b = List.copyOf(numerators);
        if (PolynomialContinuedFraction.proveConvergence(a, b).isEmpty()) return Optional.empty();
        for (int d = 0; d <= bounds.maximumFactorialPower() && d < b.size(); d++) {
            if (d > 0 && b.get(d - 1).signum() != 0) break;
            for (int s = 3; s <= bounds.maximumPower(); s++) {
                // S(0)=1, S(1)=2 and S(2)=2+2^s eliminate inconsistent gauges cheaply.
                if (!BigInteger.TWO.pow(d).multiply(BigInteger.TWO.add(BigInteger.TWO.pow(s)))
                        .equals(evaluate(a, 1).multiply(BigInteger.TWO).add(evaluate(b, 1)))) continue;
                var candidate = interpolate(a, b.subList(d, b.size()), s, d);
                if (candidate.isPresent()) {
                    var proof = BinomialPowerReplay.verify(a, b, candidate.get());
                    if (proof.isPresent()) return proof;
                }
            }
        }
        return Optional.empty();
    }

    /** Synthesize input polynomials from binomial sums with the supplied exponent, then prove the candidate. */
    public static Optional<Synthesis> synthesize(int power, Bounds bounds) {
        if (power < 3 || power > bounds.maximumPower()) throw new IllegalArgumentException("power outside bounds");
        var terms = new ArrayList<BigInteger>();
        for (int n = 0; n < 3 * (bounds.maximumFactorialPower() + 1) + 8; n++) {
            BigInteger sum = BigInteger.ZERO;
            for (int k = 0; k <= n; k++) sum = sum.add(choose(n, k).pow(power));
            terms.add(sum);
        }
        var sample = new PolynomialRecurrences.Sample(BigInteger.ZERO, 0, terms);
        var limits = new PolynomialRecurrences.Limits(2, bounds.maximumFactorialPower(), 0, 20_000_000, 8192);
        var learned = PolynomialRecurrences.discover(List.of(sample), limits).model();
        if (learned.isEmpty() || learned.get().order() != 2) return Optional.empty();
        var model = learned.get();
        int d = model.indexDegree();
        var sign = model.coefficient(2, d, 0);
        if (!sign.abs().equals(BigInteger.ONE)) return Optional.empty();
        for (int j = 0; j <= d; j++) {
            var expected = sign.multiply(choose(d, j)).shiftLeft(d - j); // coefficient of (x+2)^d
            if (!model.coefficient(2, j, 0).equals(expected)) return Optional.empty();
        }
        var a = shiftedCoefficient(model, 1, sign.negate());
        var b = new ArrayList<>(java.util.Collections.nCopies(d, BigInteger.ZERO));
        b.addAll(shiftedCoefficient(model, 0, sign.negate()));
        return discover(a, b, bounds).filter(proof -> proof.witness().power() == power)
                .map(proof -> new Synthesis(a, b, proof));
    }

    public record Synthesis(List<BigInteger> denominators, List<BigInteger> numerators, BinomialPowerReplay.Identity proof) {
        public Synthesis {
            denominators = List.copyOf(denominators);
            numerators = List.copyOf(numerators);
        }
    }

    private static List<BigInteger> shiftedCoefficient(PolynomialRecurrences.Model model, int lag, BigInteger scale) {
        var coefficients = new ArrayList<BigInteger>();
        for (int j = 0; j <= model.indexDegree(); j++) {
            BigInteger sum = BigInteger.ZERO;
            for (int k = j; k <= model.indexDegree(); k++) {
                var term = choose(k, j).multiply(model.coefficient(lag, k, 0));
                sum = (k - j) % 2 == 0 ? sum.add(term) : sum.subtract(term);
            }
            coefficients.add(scale.multiply(sum));
        }
        return coefficients;
    }

    private static Optional<Witness> interpolate(List<BigInteger> a, List<BigInteger> beta, int s, int d) {
        int degreeN = 2 * s + Math.max(d, Math.max(a.size(), beta.size()) - 1);
        var rows = new ArrayList<List<BigInteger>>();
        for (int n = s + 3; n <= s + 3 + degreeN; n++) {
            BigInteger scale = BigInteger.valueOf((long)n * (n - 1)).pow(s);
            BigInteger next = BigInteger.valueOf(n).pow(d);
            BigInteger middle = evaluate(a, n - 1);
            BigInteger previous = evaluate(beta, n - 1);
            BigInteger sum = BigInteger.ZERO;
            var row = new ArrayList<BigInteger>();
            for (int k = 1; k <= s + 2; k++) {
                sum = sum.add(next.multiply(choose(n, k - 1).pow(s)))
                        .subtract(middle.multiply(choose(n - 1, k - 1).pow(s)))
                        .subtract(previous.multiply(choose(n - 2, k - 1).pow(s)));
                var value = scale.multiply(sum).divideAndRemainder(choose(n, k).multiply(BigInteger.valueOf(k)).pow(s));
                if (value[1].signum() != 0) return Optional.empty();
                row.add(value[0]);
            }
            rows.add(forwardDifferences(row));
        }
        var columns = new ArrayList<List<BigInteger>>();
        for (int i = 0; i < s + 2; i++) {
            int column = i;
            columns.add(forwardDifferences(rows.stream().map(row -> row.get(column)).toList()));
        }
        var result = new ArrayList<List<BigInteger>>();
        for (int i = 0; i <= degreeN; i++) {
            int row = i;
            result.add(columns.stream().map(column -> column.get(row)).toList());
        }
        while (result.size() > 1 && result.getLast().stream().allMatch(x -> x.signum() == 0)) result.removeLast();
        return Optional.of(new Witness(s, d, result));
    }

    private static List<BigInteger> forwardDifferences(List<BigInteger> samples) {
        var working = new ArrayList<>(samples);
        var result = new ArrayList<BigInteger>();
        for (int length = working.size(); length > 0; length--) {
            result.add(working.getFirst());
            for (int i = 1; i < length; i++) working.set(i - 1, working.get(i).subtract(working.get(i - 1)));
        }
        return List.copyOf(result);
    }

    /** Generalized binomial polynomial, including negative integer arguments used in proof replay. */
    static BigInteger choose(int n, int k) {
        BigInteger result = BigInteger.ONE;
        for (int j = 1; j <= k; j++) {
            result = result.multiply(BigInteger.valueOf(n - j + 1)).divide(BigInteger.valueOf(j));
        }
        return result;
    }

    static BigInteger evaluate(List<BigInteger> coefficients, int x) {
        BigInteger value = BigInteger.ZERO;
        for (var c : coefficients.reversed()) value = value.multiply(BigInteger.valueOf(x)).add(c);
        return value;
    }
}
