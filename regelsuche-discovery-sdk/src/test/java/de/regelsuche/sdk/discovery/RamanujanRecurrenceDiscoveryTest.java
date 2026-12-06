package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RamanujanRecurrenceDiscoveryTest {
    private static final int TRAIN = 40;
    private static final BigInteger ZERO = BigInteger.ZERO;
    private static final BigInteger ONE = BigInteger.ONE;

    @Test void infersTheSourceRecurrenceAndChecksItsPolynomialIdentity() {
        var samples = List.of(new PolynomialRecurrences.Sample(ZERO, 0, continuants(TRAIN, true)),
                new PolynomialRecurrences.Sample(ZERO, 0, continuants(TRAIN, false)));
        var result = RegelsucheDiscovery.discoverPolynomialRecurrence(samples, limits(6));
        var fixed = RegelsucheDiscovery.discoverPolynomialRecurrence(samples, limits(0));
        assertEquals(PolynomialRecurrences.Status.NO_MATCH, fixed.status());
        var model = result.model().orElseThrow(() -> new AssertionError(result));
        assertEquals(2, model.order());
        assertEquals(6, model.indexDegree());
        // The leading coefficient is a constant. Agreement at seven distinct indices proves
        // equality of each recovered coefficient polynomial with the source (degrees <= 6).
        var scale = model.coefficient(2, 0, 0);
        assertEquals(ONE, scale.abs());
        for (int n = 0; n <= 6; n++) {
            assertEquals(scale, evaluate(model, 2, n));
            assertEquals(scale.negate().multiply(RamanujanConvergenceTest.partialA(n + 2)), evaluate(model, 1, n));
            assertEquals(scale.negate().multiply(RamanujanConvergenceTest.partialB(n + 2)), evaluate(model, 0, n));
        }
        checkForecast(model, samples.get(0).terms(), true);
        checkForecast(model, samples.get(1).terms(), false);
        System.out.printf("Ramanujan 2.1: degree=%d order=%d work=%d constantWork=%d forecasts=16/16%n",
                model.indexDegree(), model.order(), result.work(), fixed.work());
    }

    private static PolynomialRecurrences.Limits limits(int degree) {
        return new PolynomialRecurrences.Limits(2, degree, 0, 100_000_000L, 131072);
    }

    private static BigInteger evaluate(PolynomialRecurrences.Model model, int lag, int n) {
        BigInteger value = ZERO;
        for (int i = model.indexDegree(); i >= 0; i--) {
            value = value.multiply(BigInteger.valueOf(n)).add(model.coefficient(lag, i, 0));
        }
        return value;
    }

    private static void checkForecast(PolynomialRecurrences.Model model, List<BigInteger> train, boolean numerator) {
        var observed = new ArrayList<>(train);
        while (observed.size() < TRAIN + 8) {
            int n = observed.size() - model.order();
            observed.add(model.next(n, ZERO, observed.subList(n, observed.size())).orElseThrow());
        }
        assertEquals(continuants(TRAIN + 8, numerator), observed);
    }

    private static List<BigInteger> continuants(int count, boolean numerator) {
        var terms = new ArrayList<BigInteger>();
        BigInteger previous = numerator ? ONE : ZERO;
        terms.add(numerator ? RamanujanConvergenceTest.partialA(0) : ONE);
        for (int i = 1; i < count; i++) {
            BigInteger current = terms.getLast();
            terms.add(RamanujanConvergenceTest.partialA(i).multiply(current)
                    .add(RamanujanConvergenceTest.partialB(i).multiply(previous)));
            previous = current;
        }
        return List.copyOf(terms);
    }
}
