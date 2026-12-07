package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.sequence.LodaRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

class CertifiedLodaCatalogueTest {
    @TempDir Path directory;

    @Test void sdkCompilesTheCubicRecurrenceToStraightLineIntegerCode() {
        var fit = discover(cubic().subList(0, 25));
        var code = fit.lodaProgram().orElseThrow();
        var horner = fit.lodaProgram(LodaRecurrences.PolynomialEncoding.HORNER).orElseThrow();
        assertFalse(code.contains("lpb"));
        assertTrue(code.contains("bin $0,3"));
        assertEquals(8, horner.lines().filter(line -> !line.startsWith("#")).count());
        assertEquals(7, code.lines().filter(line -> !line.startsWith("#")).count());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "LODA_BIN", matches = ".+")
    void nativeCatalogueReplayCoversBothOriginalsAndBothSdkExports() throws Exception {
        var cubic = cubic();
        var period = List.of(1, 5, 3, 6, 2, 4);
        var periodic = IntStream.range(0, 1000).mapToObj(i -> BigInteger.valueOf(period.get(i % period.size()))).toList();
        var result = discover(periodic.subList(0, 25));
        var model = result.generators().attempts().stream()
                .filter(attempt -> attempt.family() == SequenceGenerators.Family.INTERLEAVED)
                .flatMap(attempt -> attempt.models().stream())
                .filter(m -> m.forecast(10).values().equals(result.forecast(10).values()))
                .flatMap(m -> m.lodaProgram().stream()).findFirst().orElseThrow();
        var repo = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();
        var originals = repo.resolve("docs/research/tm-oeis");
        var originalCubic = originals.resolve("A400618.asm");
        var compiledCubic = Files.writeString(directory.resolve("cubic.asm"),
                discover(cubic.subList(0, 25)).lodaProgram().orElseThrow());
        assertNative(originalCubic, cubic);
        assertNative(originals.resolve("A401353.asm"), periodic);
        assertNative(compiledCubic, cubic);
        assertEquals(7_000, nativeSteps(compiledCubic, cubic.size()));
        var hornerCubic = Files.writeString(directory.resolve("horner.asm"),
                discover(cubic.subList(0, 25)).lodaProgram(LodaRecurrences.PolynomialEncoding.HORNER).orElseThrow());
        assertNative(hornerCubic, cubic);
        assertEquals(8_000, nativeSteps(hornerCubic, cubic.size()));
        assertEquals(11_998_024, nativeSteps(originalCubic, cubic.size()));
        var compiledPeriodic = Files.writeString(directory.resolve("periodic.asm"), model);
        assertNative(compiledPeriodic, periodic);
        assertEquals(6, model.lines().filter(line -> !line.startsWith("#")).count());
        assertEquals(6_000, nativeSteps(compiledPeriodic, periodic.size()));
        assertEquals(37_000, nativeSteps(originals.resolve("A401353.asm"), periodic.size()));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "LODA_BIN", matches = ".+")
    void nativeInterpreterChecksSignedAndShiftedCyclesAcrossAllLocalResidues() throws Exception {
        var cycles = List.of(List.of(-9, 3, -1, -5), List.of(-8, 11, -3, -8, 2, 7),
                List.of(-4, 0, 9, 3, 6, 0, 1, -1), List.of(-77),
                List.of(1, 50000, 2123, 8900, 80123, 13218, 4120, 10323));
        for (int first : List.of(-13, 11)) {
            for (var cycle : cycles) {
                var terms = IntStream.range(0, 1000).mapToObj(i -> BigInteger.valueOf(cycle.get(i % cycle.size()))).toList();
                var models = SequenceGenerators.discover(first, terms.subList(0, 40), SequenceGenerators.Limits.standard())
                        .attempts().stream().filter(a -> a.family() == SequenceGenerators.Family.INTERLEAVED)
                        .flatMap(a -> a.models().stream()).toList();
                assertFalse(models.isEmpty());
                for (var model : models) {
                    var code = model.lodaProgram().orElseThrow();
                    assertFalse(code.contains("lpb"), code);
                    var file = Files.writeString(directory.resolve("shifted.asm"), code);
                    var expected = IntStream.range(0, terms.size()).mapToObj(i -> (first + i) + " " + terms.get(i)).toList();
                    assertEquals(expected, nativeTable(file, terms.size()));
                }
            }
        }
    }

    private static SequenceDiscovery.Result discover(List<BigInteger> observed) {
        return RegelsucheDiscovery.discoverSequenceLaws(0, observed,
                new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 4096), SequenceGenerators.Limits.standard());
    }

    private static List<BigInteger> cubic() {
        return IntStream.range(0, 1000)
                .mapToObj(i -> BigInteger.valueOf((16L * i * i * i + 24L * i * i + 20L * i + 3) / 3)).toList();
    }

    private static void assertNative(Path file, List<BigInteger> expected) throws Exception {
        assertTrue(Files.isRegularFile(file), file.toString());
        assertEquals(IntStream.range(0, expected.size()).mapToObj(i -> i + " " + expected.get(i)).toList(),
                nativeTable(file, expected.size()));
    }

    private static long nativeSteps(Path file, int count) throws Exception {
        var steps = nativeTable(file, count, "-s");
        assertEquals(count, steps.size());
        return steps.stream().mapToLong(row -> Long.parseLong(row.split("\\s+")[1])).sum();
    }

    private static List<String> nativeTable(Path file, int count, String... options) throws Exception {
        var command = new ArrayList<>(List.of(System.getenv("LODA_BIN"), "eval", file.toString(),
                "-t", Integer.toString(count), "-b", "-l", "error"));
        command.addAll(List.of(options));
        var process = new ProcessBuilder(command).redirectErrorStream(true).start();
        var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor(), output);
        return output.lines().map(String::trim).toList();
    }
}
