package de.regelsuche.solver.portfolio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class Z3FarkasWeightsTest {
    @Test
    void clearsDenominatorsExactlyAndRetainsIntegerInputs() {
        assertArrayEquals(new int[] {2, 3, 10}, Z3FarkasWeights.integerWeights(List.of("1/5", "3/10", "1")));
        assertArrayEquals(new int[] {-2, 3, 6}, Z3FarkasWeights.integerWeights(List.of("-1/3", "1/2", "1")));
        assertArrayEquals(new int[] {999999, -999999}, Z3FarkasWeights.integerWeights(List.of("999999", "-999999")));
        assertArrayEquals(new int[] {1, -999999}, Z3FarkasWeights.integerWeights(List.of("1/999999", "-1")));
    }

    @Test
    void rejectsMalformedWeightsAndBudgetExpansion() {
        for (String invalid : List.of("0", "0/3", "1/0", "1/-2", "-0/2", "+1", "01", "1/02",
                "1.0", "1/2/3", "9999999", "1/9999999", "x", "(/ 1 2)")) {
            assertThrows(Z3ProofSyntax.Invalid.class,
                () -> Z3FarkasWeights.integerWeights(List.of("1", invalid)), invalid);
        }
        for (List<String> invalid : List.of(List.of("1/999983", "1/999979"),
                List.of("999999", "1/2"), List.of("1"), Collections.nCopies(129, "1"))) {
            assertThrows(Z3ProofSyntax.Invalid.class, () -> Z3FarkasWeights.integerWeights(invalid));
        }
    }

    @Test
    void agreesWithAnIndependentBigIntegerProductOracle() {
        var random = new Random(1843);
        int[] divisors = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 14, 15, 18, 20, 21, 24,
            28, 30, 35, 36, 40, 42, 45, 56, 60, 63, 70, 72, 84, 90, 105, 120, 126,
            140, 168, 180, 210, 252, 280, 315, 360, 420, 504, 630, 840, 1260, 2520};
        for (int sample = 0; sample < 1000; sample++) {
            int count = 2 + random.nextInt(14);
            var tokens = new ArrayList<String>();
            var numerators = new ArrayList<BigInteger>();
            var denominators = new ArrayList<BigInteger>();
            BigInteger product = BigInteger.ONE;
            for (int i = 0; i < count; i++) {
                int numerator = (random.nextBoolean() ? 1 : -1) * (1 + random.nextInt(200));
                int denominator = divisors[random.nextInt(divisors.length)];
                tokens.add(numerator + "/" + denominator);
                numerators.add(BigInteger.valueOf(numerator));
                denominators.add(BigInteger.valueOf(denominator));
                product = product.multiply(denominators.get(i));
            }
            int[] actual = Z3FarkasWeights.integerWeights(tokens);
            BigInteger first = numerators.getFirst().multiply(product.divide(denominators.getFirst()));
            for (int i = 0; i < count; i++) {
                BigInteger oracle = numerators.get(i).multiply(product.divide(denominators.get(i)));
                assertEquals(numerators.get(i).signum(), Integer.signum(actual[i]));
                assertTrue(Math.abs(actual[i]) <= 999999);
                assertEquals(first.multiply(BigInteger.valueOf(actual[i])),
                    oracle.multiply(BigInteger.valueOf(actual[0])));
            }
        }
    }
}
