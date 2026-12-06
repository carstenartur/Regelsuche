package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static de.regelsuche.math.algorithms.sequence.SequenceGenerators.Family.*;
import static de.regelsuche.math.algorithms.sequence.SequenceGenerators.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class SequenceGeneratorsTest {
    private static final SequenceGenerators.Limits LIMITS = SequenceGenerators.Limits.standard();

    @Test void infersHiddenStatesAndPredictsIndependentBitPairParity() {
        var data = IntStream.range(0, 72).map(n -> Integer.bitCount(n & (n >>> 1)) % 2)
            .mapToObj(BigInteger::valueOf).toList();
        var a = attempt(DIGIT_AUTOMATON, 0, data.subList(0, 64), LIMITS);
        assertEquals(FOUND, a.status());
        assertTrue(a.models().getFirst().description().contains("base=2"));
        for (var model : a.models()) assertEquals(data.subList(64, 72), model.forecast(8).values());
        assertEquals(NO_MATCH, attempt(DIGIT_AUTOMATON, 0, data.subList(0, 14), LIMITS).status());
        assertEquals(NO_MATCH, attempt(DIGIT_AUTOMATON, 1, data.subList(0, 64), LIMITS).status());
    }

    @Test void reconstructsPeriodicProductWithSignedExponents() {
        int[] pattern = {2, 0, -1};
        var coefficients = product(pattern, 26);
        var a = attempt(EULER_PRODUCT, 0, coefficients.subList(0, 14), LIMITS);
        assertEquals(FOUND, a.status());
        var law = a.models().getFirst();
        assertEquals(coefficients.subList(14, 26), law.forecast(12).values());
        assertEquals(List.of(), law.forecast(0).values());
        assertEquals(LIMIT_REACHED, law.forecast(Integer.MAX_VALUE).status());
        var bad = new ArrayList<>(coefficients.subList(0, 14));
        bad.set(12, bad.get(12).add(BigInteger.ONE));
        assertEquals(NO_MATCH, attempt(EULER_PRODUCT, 0, bad, LIMITS).status());
    }

    @Test void infersDivisorCountChecksEveryGapAndSupportsAnInteriorSample() {
        var data = IntStream.range(1, 1000).filter(n -> IntStream.rangeClosed(1,n).filter(d -> n%d == 0).count() == 4)
            .limit(50).mapToObj(BigInteger::valueOf).toList();
        var a = attempt(DIVISOR_FILTER, 7, data.subList(7, 35), LIMITS);
        assertEquals(FOUND, a.status());
        assertTrue(a.models().stream().anyMatch(m -> m.description().contains("DIVISOR_COUNT=4")));
        for (var model : a.models()) assertEquals(data.subList(35, 50), model.forecast(15).values());
        var missing = new ArrayList<>(data.subList(7, 35));
        missing.remove(12);
        assertEquals(NO_MATCH, attempt(DIVISOR_FILTER, 7, missing, LIMITS).status());
        var badSuffix = new ArrayList<>(data.subList(7, 35));
        badSuffix.set(25, badSuffix.get(25).add(BigInteger.ONE));
        assertEquals(NO_MATCH, attempt(DIVISOR_FILTER, 7, badSuffix, LIMITS).status());
    }

    @Test void independentlyRollsOutResiduePolynomialsAndAffineStepsAcrossPrefixLengths() {
        var values = IntStream.range(0, 44).mapToObj(i -> {
            int k = i / 2;
            return i % 2 == 0 ? BigInteger.valueOf((long) k * k - 7) : BigInteger.TWO.pow(k).subtract(BigInteger.ONE);
        }).toList();
        for (int cut : List.of(17, 24, 29)) {
            var found = attempt(INTERLEAVED, -5, values.subList(0, cut), LIMITS);
            assertEquals(FOUND, found.status());
            for (var model : found.models()) {
                assertEquals(values.subList(cut, 44), model.forecast(44 - cut).values());
                assertTrue(model.lodaProgram().orElseThrow().startsWith("#offset -5"));
            }
        }
        var changed = new ArrayList<>(values.subList(0, 24));
        changed.set(22, changed.get(22).add(BigInteger.ONE));
        assertEquals(NO_MATCH, attempt(INTERLEAVED, -5, changed, LIMITS).status());
        assertEquals(NO_MATCH, attempt(INTERLEAVED, 0, values.subList(0, 9), LIMITS).status());
    }

    @Test void checksBudgetsAndAbstainsWhenTrainingEvidenceIsMissing() {
        assertEquals(NO_MATCH, attempt(EULER_PRODUCT, 0, List.of(BigInteger.ONE), LIMITS).status());
        var huge = List.of(BigInteger.ONE.shiftLeft(128));
        var small = new SequenceGenerators.Limits(1000, 32, 4);
        assertEquals(LIMIT_REACHED, attempt(EULER_PRODUCT, 0, huge, small).status());
        var data = product(new int[]{1}, 30);
        var low = new SequenceGenerators.Limits(64, 256, 4);
        assertEquals(LIMIT_REACHED, attempt(EULER_PRODUCT, 0, data, low).status());
        assertThrows(IllegalArgumentException.class, () -> new SequenceGenerators.Limits(0, 128, 4));
    }

    private static SequenceGenerators.Attempt attempt(SequenceGenerators.Family family, int first,
            List<BigInteger> data, SequenceGenerators.Limits limits) {
        return SequenceGenerators.discover(first, data, limits).attempts().stream()
            .filter(a -> a.family() == family).findFirst().orElseThrow();
    }

    // Independent finite multiplication of factors (1-z^d)^(-c), including cancellation for negative c.
    private static List<BigInteger> product(int[] pattern, int size) {
        var terms = new BigInteger[size];
        Arrays.fill(terms, BigInteger.ZERO);
        terms[0] = BigInteger.ONE;
        for (int d = 1; d < size; d++) {
            int power = pattern[(d-1) % pattern.length];
            for (int k = 0; k < Math.abs(power); k++) {
                if (power > 0) {
                    for (int i = d; i < size; i++) terms[i] = terms[i].add(terms[i-d]);
                } else {
                    for (int i = size-1; i >= d; i--) terms[i] = terms[i].subtract(terms[i-d]);
                }
            }
        }
        return List.of(terms);
    }
}
