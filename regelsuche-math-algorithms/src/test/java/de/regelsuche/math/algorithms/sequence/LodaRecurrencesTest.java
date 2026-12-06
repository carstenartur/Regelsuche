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
        assertEquals("#offset -3\nsub $0,-3\nmov $1,1\nmul $1,$0\nadd $1,1\nmov $0,$1\n", code);
        assertEquals("1,2,3,4,5", nativeEval(code, 5).output());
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
