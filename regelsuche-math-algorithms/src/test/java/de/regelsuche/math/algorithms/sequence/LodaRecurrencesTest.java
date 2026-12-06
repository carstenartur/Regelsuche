package de.regelsuche.math.algorithms.sequence;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LodaRecurrencesTest {
    @TempDir Path temporary;

    @Test void requiresExactlyTheOrderAndPreservesParameterAndOffset() {
        var model = operator(1, 1, 1, -2, -1, -3, 0, 1, 0, 0, 0);
        var code = LodaRecurrences.export(model, -3, BigInteger.TWO, List.of(BigInteger.ONE));
        assertTrue(code.startsWith("#offset -3\nsub $0,-3\n"));
        assertTrue(code.contains("add $3,4\n")); // a(n+1) = (3n + 4) a(n)
        assertThrows(IllegalArgumentException.class, () -> LodaRecurrences.export(model, 0, BigInteger.ZERO, List.of()));
    }

    @Test void nativeInterpreterChecksSignedOffsetsRolledWindowsAndUnsafeDivision() throws Exception {
        var fibonacci = operator(2, 0, 0, 1, 1, -1);
        var code = LodaRecurrences.export(fibonacci, -2, BigInteger.ZERO, List.of(BigInteger.valueOf(-3), BigInteger.TWO));
        var evaluated = nativeEval(code, 8);
        assertEquals(0, evaluated.status());
        assertEquals("-3,2,-1,1,0,1,1,2", evaluated.output());
        var halves = operator(1, 0, 0, -1, 2);
        assertNotEquals(0, nativeEval(LodaRecurrences.export(halves, 0, BigInteger.ZERO, List.of(BigInteger.ONE)), 2).status());
        var singular = operator(1, 1, 0, 1, 0, 0, 1);
        assertNotEquals(0, nativeEval(LodaRecurrences.export(singular, 0, BigInteger.ZERO, List.of(BigInteger.ONE)), 2).status());
    }

    @Test void nativeInterpreterKeepsTheLastDefinedTermBeforeAnUnsafeStep() throws Exception {
        var halves = operator(1, 0, 0, -1, 2);
        var finite = LodaRecurrences.export(halves, -3, BigInteger.ZERO, List.of(BigInteger.valueOf(-4)));
        assertEquals(new Run(0, "-4,-2,-1"), nativeEval(finite, 3));
        assertNotEquals(0, nativeEval(finite, 4).status());

        // At index -1 the leading coefficient n + 1 vanishes. -2 is an admissible update.
        var singular = operator(1, 1, 0, -1, 0, 1, 1);
        var shifted = LodaRecurrences.export(singular, -2, BigInteger.ZERO, List.of(BigInteger.valueOf(3)));
        assertEquals(new Run(0, "3,-3"), nativeEval(shifted, 2));
        assertNotEquals(0, nativeEval(shifted, 3).status());

        // The very first update is already singular, but both seed indices remain defined.
        var zeroFirst = operator(2, 1, 0, -1, 0, 0, 0, 0, 1);
        var seeds = LodaRecurrences.export(zeroFirst, 0, BigInteger.ZERO, List.of(BigInteger.TWO, BigInteger.TEN));
        assertEquals(new Run(0, "2,10"), nativeEval(seeds, 2));
        assertNotEquals(0, nativeEval(seeds, 3).status());
    }

    @Test void nativeInterpreterChecksAllResiduesBeforeAndAfterTraining() throws Exception {
        var terms = IntStream.range(0, 48).mapToObj(i -> i % 3 == 0 ? BigInteger.valueOf(i / 3 - 5)
                : i % 3 == 1 ? BigInteger.valueOf((long)(i / 3) * (i / 3)) : BigInteger.TWO.pow(i / 3)).toList();
        var results = SequenceGenerators.discover(-7, terms.subList(0, 30), SequenceGenerators.Limits.standard());
        var model = results.attempts().stream().filter(a -> a.family() == SequenceGenerators.Family.INTERLEAVED)
                .flatMap(a -> a.models().stream()).filter(m -> m.description().startsWith("period=3")).findFirst().orElseThrow();
        var run = nativeEval(model.lodaProgram().orElseThrow(), 48);
        assertEquals(0, run.status());
        assertEquals(terms, Arrays.stream(run.output().split(",")).map(BigInteger::new).toList());
    }

    @Test void certifiesTheSpecializedParameterAndShiftedIndex() throws Exception {
        var linear = operator(1, 1, 1, -2, 1, -1, 0, 1, -1, 1, 0);
        var code = LodaRecurrences.export(linear, -3, BigInteger.valueOf(-3), List.of(BigInteger.ONE));
        assertEquals("#offset -3\nsub $0,-3\nmul $0,1\nadd $0,1\n", code);
        assertEquals("1,2,3,4,5", nativeEval(code, 5).output());
    }

    @Test void nativeInterpreterChecksBothPolynomialEncodingsAtEverySupportedDegree() throws Exception {
        int[] offsets = {-17, 5, -3, 11, -29, 7, -6};
        for (int degree = 0; degree <= 6; degree++) {
            int order = degree + 1;
            var differences = new int[order + 1];
            for (int j = 0; j <= order; j++) {
                int sign = (order - j) % 2 == 0 ? 1 : -1;
                differences[j] = sign * binomial(order, j).intValueExact();
            }
            var model = operator(order, 0, 0, differences); // (E-1)^(d+1) annihilates every degree-d polynomial.
            int d = degree;
            var expected = IntStream.range(0, 1000).mapToObj(t -> independentPolynomial(d, t)).toList();
            for (var encoding : LodaRecurrences.PolynomialEncoding.values()) {
                var code = LodaRecurrences.export(model, offsets[d], BigInteger.ZERO, expected.subList(0, order), encoding);
                var run = nativeEval(code, expected.size());
                assertEquals(0, run.status(), code);
                assertEquals(expected, Arrays.stream(run.output().split(",")).map(BigInteger::new).toList());
                assertFalse(code.contains("lpb"));
            }
        }
    }

    private static BigInteger independentPolynomial(int degree, int t) {
        if (degree == 0) return BigInteger.valueOf(-17);
        if (degree == 1) return BigInteger.valueOf(7L - 3L * t);
        // Negative scales, both signs of the correction, and fractional monomial coefficients.
        int scale = degree % 2 == 0 ? -3 : 5;
        return binomial(2 * t + degree - 1, degree).multiply(BigInteger.valueOf(scale))
                .add(BigInteger.valueOf((degree - 4L) * t - 11));
    }

    private static BigInteger binomial(int n, int k) {
        var numerator = BigInteger.ONE;
        var denominator = BigInteger.ONE;
        for (int j = 0; j < k; j++) {
            numerator = numerator.multiply(BigInteger.valueOf(n - j));
            denominator = denominator.multiply(BigInteger.valueOf(j + 1));
        }
        return numerator.divide(denominator);
    }

    @Test void rejectsAForwardSingularityEvenBeyondTheInterpolationPoints() {
        var singular = operator(1, 1, 0, 101, -1, -101, 1);
        assertTrue(LodaRecurrences.export(singular, 0, BigInteger.ZERO, List.of(BigInteger.ONE)).contains("lpb $0"));
    }

    @Test void rejectsAFalsePolynomialAndChecksEveryInitialCondition() {
        // This multiplicative recurrence agrees with the constant one through index six only.
        var changesAtSeven = operator(1, 6, 0, -1, 120, -274, 225, -85, 15, -1, 1, 0, 0, 0, 0, 0, 0);
        assertTrue(LodaRecurrences.export(changesAtSeven, 0, BigInteger.ZERO, List.of(BigInteger.ONE)).contains("lpb $0"));
        var repeatsLast = operator(8, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1, 1);
        var initial = IntStream.range(0, 8).mapToObj(n -> BigInteger.valueOf(n == 7 ? 100 : n)).toList();
        assertTrue(LodaRecurrences.export(repeatsLast, 0, BigInteger.ZERO, initial).contains("lpb $0"));
    }

    @Test void implicitLagExportRejectsQuadraticsAndChecksBothUnsafeDivisions() throws Exception {
        var x = new SparseLagRecurrences.Monomial(-2, 0);
        var previous = new SparseLagRecurrences.Monomial(-2, 1);
        var index = new SparseLagRecurrences.Monomial(-2, -1);
        var one = new SparseLagRecurrences.Monomial(-2, -2);
        var xPrevious = new SparseLagRecurrences.Monomial(0, 1);
        var xSquared = new SparseLagRecurrences.Monomial(0, 0);
        var nonlinear = new SparseLagRecurrences.Relation(List.of(xSquared, previous), List.of(BigInteger.ONE, BigInteger.ONE.negate()));
        assertTrue(SparseLagLoda.export(nonlinear, 0, List.of(BigInteger.ONE)).isEmpty());
        var singular = new SparseLagRecurrences.Relation(List.of(xPrevious, one), List.of(BigInteger.ONE, BigInteger.ONE.negate()));
        assertNotEquals(0, nativeEval(SparseLagLoda.export(singular, 0, List.of(BigInteger.ZERO)).orElseThrow(), 2).status());
        // x*(previous + 1) = 6 gives 1, 3, then the non-integral value 6/4.
        var fractional = new SparseLagRecurrences.Relation(List.of(xPrevious, x, one),
                List.of(BigInteger.ONE, BigInteger.ONE, BigInteger.valueOf(-6)));
        var code = SparseLagLoda.export(fractional, 0, List.of(BigInteger.ONE)).orElseThrow();
        assertEquals("1,3", nativeEval(code, 2).output());
        assertNotEquals(0, nativeEval(code, 3).status());
        var indexed = new SparseLagRecurrences.Relation(List.of(x, index, previous),
                List.of(BigInteger.ONE.negate(), BigInteger.ONE, BigInteger.ONE));
        assertEquals("-3,-4,-4,-3,-1,2", nativeEval(SparseLagLoda.export(indexed, -2,
                List.of(BigInteger.valueOf(-3))).orElseThrow(), 6).output());
    }

    private record Run(int status, String output) {}
    private Run nativeEval(String code, int length) throws Exception {
        String binary = System.getenv("LODA_BIN");
        assumeTrue(binary != null, "set LODA_BIN for the independent loda-cpp interpreter");
        Path source = temporary.resolve("program.asm");
        Files.writeString(source, code);
        var process = new ProcessBuilder(binary, "eval", source.toString(), "-t", Integer.toString(length),
                "-l", "error").redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
        return new Run(process.waitFor(), output);
    }

    private static PolynomialRecurrences.Model operator(int order, int indexDegree, int parameterDegree, int... coefficients) {
        var limits = new PolynomialRecurrences.Limits(order, indexDegree, parameterDegree, 10000, 4096);
        var c = Arrays.stream(coefficients).mapToObj(BigInteger::valueOf).toArray(BigInteger[]::new);
        return new PolynomialRecurrences.Model(order, indexDegree, parameterDegree, c, limits);
    }
}
