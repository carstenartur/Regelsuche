package de.regelsuche.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RuleImportPreflightCliTest {
    @TempDir
    Path directory;

    @ParameterizedTest(name = "directory preflight: {0}")
    @MethodSource("conflictingEntrypoints")
    void conflictingEntrypointsRejectTheEntireCopyBeforeChangingAnyDestination(
            String description, String first, String second, String identity) throws Exception {
        Path source = Files.createDirectories(directory.resolve("source"));
        write(source.resolve("00-good.rules"), rule("valid_first"));
        Path firstFile = write(source.resolve("10-first.rules"), first);
        Path secondFile = write(source.resolve("20-second.rules"), second);
        Path target = Files.createDirectories(directory.resolve("target"));
        Path existing = write(target.resolve("00-good.rules"), "preserve existing destination\n");

        Result result = run("rules", "import", source.toString(), "--into", target.toString());

        assertEquals(2, result.exit(), result.output());
        assertTrue(result.output().contains(identity), result.output());
        assertTrue(result.output().contains(firstFile.toString()), result.output());
        assertTrue(result.output().contains(secondFile.toString()), result.output());
        assertEquals("preserve existing destination\n", Files.readString(existing, StandardCharsets.UTF_8));
        try (var files = Files.list(target)) {
            assertEquals(List.of(existing), files.sorted().toList());
        }
    }

    private static Stream<Arguments> conflictingEntrypoints() {
        String both = rule("two_way") + "  direction: both\n";
        return Stream.of(
            Arguments.of("rules", rule("collision"), rule("collision"), "collision"),
            Arguments.of("profiles", profile("collision"), profile("collision"), "collision"),
            Arguments.of("macros", macro("collision"), macro("collision"), "collision"),
            Arguments.of("rule/profile", rule("collision"), profile("collision"), "collision"),
            Arguments.of("rule/macro executable identity", rule("macro.collision"), macro("collision"), "macro.collision"),
            Arguments.of("generated forward rule", both, rule("two_way.forward"), "two_way.forward"),
            Arguments.of("generated backward/profile", both, profile("two_way.backward"), "two_way.backward"));
    }

    @Test
    void aSharedCanonicalSourceEntryIsValidatedAndCopiedOnlyOnce() throws Exception {
        Path source = Files.createDirectories(directory.resolve("source"));
        Path common = write(source.resolve("common.rules"), rule("shared"));
        Path first = write(source.resolve("first.rules"), "import \"common.rules\"\n" + rule("first"));
        Path second = write(source.resolve("second.rules"), "import \"common.rules\"\n" + rule("second"));
        Path target = directory.resolve("target");

        Result result = run("rules", "import", source.toString(), "--into", target.toString());

        assertEquals(0, result.exit(), result.output());
        assertEquals(3, result.output().lines().filter(line -> line.startsWith("Imported ")).count());
        for (Path original : List.of(common, first, second)) {
            assertEquals(-1L, Files.mismatch(original, target.resolve(original.getFileName())));
        }
    }

    private static String rule(String id) {
        return "rule " + id + ":\n  pattern: X + 0\n  replace: X\n";
    }

    private static String profile(String id) {
        return "profile " + id + ":\n  whitelist:\n    - valid_first\n";
    }

    private static String macro(String id) {
        return "macro " + id + ":\n  input: X + 0\n  output: X\n";
    }

    private static Path write(Path file, String source) throws Exception {
        Files.writeString(file, source, StandardCharsets.UTF_8);
        return file;
    }

    private static Result run(String... arguments) {
        var output = new ByteArrayOutputStream();
        var router = new CliRouter(new PrintStream(output, true, StandardCharsets.UTF_8),
            new InMemoryExpressionGraphStore(), new InMemoryRuleInventoryRepository(),
            new DefaultTransformationExportService(), true);
        return new Result(router.run(arguments), output.toString(StandardCharsets.UTF_8));
    }

    private record Result(int exit, String output) { }
}
