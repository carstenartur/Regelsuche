package de.regelsuche.math.algorithms.signals;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class BinarySignalSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 100_000, 30_000);

    @Test void agreesWithIndependentExhaustiveReference() {
        for (int n = 1; n <= 8; n++) {
            var source = new BinarySignalSearch.Request(n, OptionalInt.empty(), 0, n - 1, 2);
            var result = BinarySignalSearch.search(source, 1_000, LIMITS, () -> false);
            assertEquals(BinarySignalSearch.Status.COMPLETE_OPTIMUM, result.status(), result.reason());
            assertEquals(1L << n, result.candidatesChecked());
            var certificate = result.certificate().orElseThrow();
            assertEquals(BigInteger.valueOf(reference(n, null, 0, n - 1)), certificate.energy());
            assertTrue(BinarySignalVerifier.verify(source, certificate, LIMITS, () -> false).valid());
        }
    }

    @Test void constraintsAndPartialSearchKeepTheirQuantifiers() {
        var source = new BinarySignalSearch.Request(6, OptionalInt.of(0), 2, 4, 1);
        var result = BinarySignalSearch.search(source, 100, LIMITS, () -> false);
        assertEquals(BinarySignalSearch.Status.COMPLETE_OPTIMUM, result.status());
        assertEquals(BigInteger.valueOf(reference(6, 0, 2, 4)), result.certificate().orElseThrow().energy());
        var partial = BinarySignalSearch.search(source, 20, LIMITS, () -> false);
        assertEquals(BinarySignalSearch.Status.BEST_SO_FAR, partial.status());
        assertFalse(partial.certificate().orElseThrow().complete());
        assertEquals("CANDIDATE_LIMIT", partial.reason());
        var impossible = new BinarySignalSearch.Request(3, OptionalInt.of(0), 0, 2, 0);
        assertEquals(BinarySignalSearch.Status.NO_FEASIBLE_SEQUENCE,
            BinarySignalSearch.search(impossible, 8, LIMITS, () -> false).status());
    }

    @Test void continuousBoundAndPolynomialIdentityAgreeWithDirectComplexEvaluation() {
        var source = new BinarySignalSearch.Request(7, OptionalInt.empty(), 0, 6, 3);
        var certificate = BinarySignalSearch.search(source, 128, LIMITS, () -> false).certificate().orElseThrow();
        for (int i = 0; i < 311; i++) {
            double angle = 2 * Math.PI * i / 311;
            double re = 0, im = 0;
            for (int j = 0; j < certificate.sequence().size(); j++) {
                re += certificate.sequence().get(j) * Math.cos(j * angle);
                im += certificate.sequence().get(j) * Math.sin(j * angle);
            }
            double expected = re * re + im * im;
            double actual = 0;
            for (var term : certificate.spectrum().terms().entrySet()) {
                actual += term.getValue().numerator().doubleValue() / term.getValue().denominator().doubleValue()
                    * Math.pow(Math.cos(angle), term.getKey().x());
            }
            assertEquals(expected, actual, 1e-8);
            assertTrue(expected + 1e-8 >= certificate.lowerPower().numerator().doubleValue()
                / certificate.lowerPower().denominator().doubleValue());
            assertTrue(expected <= certificate.upperPower().numerator().doubleValue()
                / certificate.upperPower().denominator().doubleValue() + 1e-8);
        }
        // The length-seven Barker construction is a comparison, never a production lookup.
        assertEquals(energy(List.of(1, 1, 1, -1, -1, 1, -1)), certificate.energy().longValueExact());
    }

    private static long reference(int n, Integer sum, int minimumChanges, int maximumChanges) {
        long best = Long.MAX_VALUE;
        for (int mask = 0; mask < 1 << n; mask++) {
            var sequence = new ArrayList<Integer>();
            int total = 0, changes = 0;
            for (int i = 0; i < n; i++) {
                int value = ((mask >>> i) & 1) == 0 ? -1 : 1;
                total += value;
                if (i > 0 && value != sequence.getLast()) changes++;
                sequence.add(value);
            }
            if ((sum == null || sum == total) && changes >= minimumChanges && changes <= maximumChanges)
                best = Math.min(best, energy(sequence));
        }
        return best;
    }

    private static long energy(List<Integer> sequence) {
        long result = 0;
        for (int lag = 1; lag < sequence.size(); lag++) {
            long correlation = 0;
            for (int i = lag; i < sequence.size(); i++) correlation += sequence.get(i) * sequence.get(i - lag);
            result += correlation * correlation;
        }
        return result;
    }
}
