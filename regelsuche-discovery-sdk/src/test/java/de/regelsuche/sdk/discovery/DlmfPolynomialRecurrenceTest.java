package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Model;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Sample;
import de.regelsuche.sdk.discovery.reference.DlmfRecurrenceReference;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DlmfPolynomialRecurrenceTest {
    private static final List<Integer> TRAIN = List.of(-3, -1, 0, 2, 4);
    private static final List<Integer> TRANSFER = List.of(-4, 1, 3);
    private static final int TRAIN_TERMS = 12;
    private static final int LAST_INDEX = 22;
    private static final PolynomialRecurrences.Limits LIMITS =
            new PolynomialRecurrences.Limits(2, 2, 1, 100_000_000L, 32_768);

    @ParameterizedTest
    @EnumSource(DlmfRecurrenceReference.class)
    void recoversPublishedOperatorAndPredictsNewParameters(DlmfRecurrenceReference family) {
        List<Sample> samples = TRAIN.stream()
                .map(x -> new Sample(BigInteger.valueOf(x), 0, values(family, x, 0, TRAIN_TERMS)))
                .toList();
        var result = RegelsucheDiscovery.discoverPolynomialRecurrence(samples, LIMITS);
        assertEquals(PolynomialRecurrences.Status.FOUND, result.status(), family::name);
        var model = result.model().orElseThrow();

        // The catalogue is queried only after the SDK has selected its operator.
        assertEquals(List.of(family), Arrays.stream(DlmfRecurrenceReference.values())
                .filter(reference -> reference.matches(model)).toList());
        for (var sample : samples) {
            int x = sample.parameter().intValueExact();
            assertEquals(values(family, x, TRAIN_TERMS, LAST_INDEX + 1),
                    forecast(model, x, sample.terms()), () -> "index holdout at x=" + x);
        }
        for (int x : TRANSFER) {
            var predicted = forecast(model, x, values(family, x, 0, 2));
            var expected = values(family, x, 2, LAST_INDEX + 1);
            assertEquals(expected, predicted, () -> "parameter holdout at x=" + x);
            if (x == 3) {
                var corrupted = new ArrayList<>(expected);
                corrupted.set(13 - 2, corrupted.get(13 - 2).add(ONE));
                assertEquals(List.of(13), IntStream.rangeClosed(2, LAST_INDEX)
                        .filter(n -> !predicted.get(n - 2).equals(corrupted.get(n - 2))).boxed().toList());
            }
        }
        System.out.printf("DLMF %s order=%d degreeN=%d degreeX=%d work=%d "
                        + "index=55/55 parameter=63/63 exactOperator=1 wrongOperatorsRejected=2 corruption=1%n",
                family, model.order(), model.indexDegree(), model.parameterDegree(), result.work());
    }

    /** Uses reference values only for the initial window. Every subsequent window uses its own predictions. */
    private static List<BigInteger> forecast(Model model, int x, List<BigInteger> prefix) {
        var numbers = new ArrayList<>(prefix);
        for (int next = prefix.size(); next <= LAST_INDEX; next++) {
            int first = next - model.order();
            numbers.add(model.next(first, BigInteger.valueOf(x), List.copyOf(numbers.subList(first, next)))
                    .orElseThrow(() -> new AssertionError("no integer forecast at n=" + first + ", x=" + x)));
        }
        return numbers.subList(prefix.size(), numbers.size());
    }

    private static List<BigInteger> values(DlmfRecurrenceReference family, int x, int from, int to) {
        return IntStream.range(from, to).mapToObj(n -> sourceValue(family, BigInteger.valueOf(x), n)).toList();
    }

    /** Exact independent constructions from DLMF 18.5.1, 18.5.5 (Table 18.5.1) and 18.5.13. */
    private static BigInteger sourceValue(DlmfRecurrenceReference family, BigInteger x, int n) {
        BigInteger sum = ZERO;
        for (int k = 0; 2 * k <= n; k++) {
            int power = n - 2 * k;
            BigInteger summand = switch (family) {
                case CHEBYSHEV_T -> binomial(n, 2 * k).multiply(x.pow(power))
                        .multiply(x.pow(2).subtract(ONE).pow(k));
                case LEGENDRE_SCALED -> binomial(n, k).multiply(binomial(2 * n - 2 * k, n))
                        .multiply(x.pow(power)).multiply(BigInteger.valueOf(-1).pow(k));
                case HERMITE_H -> factorial(n).divide(factorial(k).multiply(factorial(power)))
                        .multiply(x.shiftLeft(1).pow(power)).multiply(BigInteger.valueOf(-1).pow(k));
            };
            sum = sum.add(summand);
        }
        return sum;
    }

    private static BigInteger binomial(int n, int k) {
        return factorial(n).divide(factorial(k).multiply(factorial(n - k)));
    }

    private static BigInteger factorial(int n) {
        BigInteger value = ONE;
        for (int j = 2; j <= n; j++) value = value.multiply(BigInteger.valueOf(j));
        return value;
    }
}
