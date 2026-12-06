package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SparseLagCompetitionTest {
    private static final PolynomialRecurrences.Limits RECURRENCES = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
    private static final SequenceGenerators.Limits GENERATORS = SequenceGenerators.Limits.standard().withStepDifferenceProducts();

    @Test void recoversBilinearIntegerLawFromUnlabelledValues() {
        var terms = somos(35, BigInteger.ONE);
        var fit = fit(terms.subList(0, 25));
        assertEquals(SequenceDiscovery.Decision.SPARSE_IMPLICIT_RECURRENCE, fit.forecast(10).decision());
        assertEquals(terms.subList(25, 35), fit.forecast(10).values());
        var relation = fit.generators().attempts().getLast().models().getFirst().sparseImplicitRecurrence().orElseThrow();
        assertEquals(3, relation.monomials().size());
        assertFalse(SequenceDiscovery.discover(-11, terms.subList(0, 25), RECURRENCES, GENERATORS).generators().attempts()
                .stream().anyMatch(a -> a.family() == SequenceGenerators.Family.SPARSE_IMPLICIT));
    }

    @Test void replayRejectsCorruptionAndSurvivesAnUnluckyModularFilter() {
        var scaled = somos(26, BigInteger.valueOf(65_521));
        assertEquals(scaled.get(25), fit(scaled.subList(0, 25)).forecast(1).values().getFirst());
        var damaged = new ArrayList<>(somos(25, BigInteger.ONE));
        damaged.set(23, damaged.get(23).add(BigInteger.ONE));
        assertTrue(fit(damaged).generators().attempts().getLast().models().isEmpty());
        assertTrue(fit(damaged.subList(0, 24)).generators().attempts().getLast().models().isEmpty());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "LODA_BIN", matches = ".+")
    void nativeDanaScottExportMatchesIndependentLinearRecurrence(@TempDir Path directory) throws Exception {
        var reference = danaScott(128);
        var code = danaScottExport(reference);
        var path = Files.writeString(directory.resolve("dana.asm"), code);
        var process = new ProcessBuilder(System.getenv("LODA_BIN"), "eval", path.toString(), "-b", "-t", Integer.toString(reference.size()),
                "-l", "error").redirectErrorStream(true).start();
        var rows = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        assertEquals(0, process.waitFor(), rows::toString);
        assertEquals(reference.size(), rows.size());
        for (int i = 0; i < reference.size(); i++) assertEquals(i + " " + reference.get(i), rows.get(i));
    }

    // A separate ninth-order linear law recorded in OEIS A048736 supplies the reference values.
    private static List<BigInteger> danaScott(int count) {
        var terms = new ArrayList<>(List.of(1,1,1,1,2,3,5,13,22).stream().map(BigInteger::valueOf).toList());
        for (int i = terms.size(); i < count; i++)
            terms.add(terms.get(i-3).subtract(terms.get(i-6)).multiply(BigInteger.TEN).add(terms.get(i-9)));
        return terms;
    }

    private static String danaScottExport(List<BigInteger> reference) {
        var fit = SequenceDiscovery.discover(0, reference.subList(0, 25), RECURRENCES, GENERATORS.withSparseImplicitRecurrences());
        return fit.lodaProgramForForecast(10).orElseThrow();
    }

    /** Write the learned program for a separate native comparison with the pinned catalogue program. */
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("output.asm");
        Files.writeString(Path.of(args[0]), danaScottExport(danaScott(35)));
    }

    private static SequenceDiscovery.Result fit(List<BigInteger> prefix) {
        return SequenceDiscovery.discover(-11, prefix, RECURRENCES, GENERATORS.withSparseImplicitRecurrences());
    }

    private static List<BigInteger> somos(int count, BigInteger scale) {
        var terms = new ArrayList<>(List.of(scale, scale, scale, scale));
        for (int i = 4; i < count; i++) {
            terms.add(terms.get(i-1).multiply(terms.get(i-3)).add(terms.get(i-2).pow(2)).divide(terms.get(i-4)));
        }
        return terms;
    }
}
