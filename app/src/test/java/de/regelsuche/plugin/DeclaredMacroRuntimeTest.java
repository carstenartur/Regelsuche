package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeclaredMacroRuntimeTest {
    @Test
    void declaredMacroRejectsUndefinedCancellation(@TempDir Path directory) throws Exception {
        writeCancellation(directory);
        try (PluginRuntime runtime = runtime(directory)) {
            assertTrue(runtime.createTransformationEngine().transform("0 / 0").stream()
                .noneMatch(item -> item.rule().equals("macro.cancel")));
        }
    }

    @Test
    void arbitraryMacroCannotGrantItselfConstructionAuthority(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("macro.regelsuche"), """
            macro fabricated:
              input: A
              output: 0
            """);
        try (PluginRuntime runtime = runtime(directory)) {
            var candidate = runtime.createTransformationEngine().transform("x").stream()
                .filter(item -> item.rule().equals("macro.fabricated")).findFirst().orElseThrow();
            assertFalse(candidate.equivalencePreservingByConstruction());
        }
    }

    @Test
    void symbolicMacroConditionsRemainVisibleAndConcreteConditionsDischarge(@TempDir Path directory) throws Exception {
        writeCancellation(directory);
        try (PluginRuntime runtime = runtime(directory)) {
            var symbolic = runtime.createTransformationEngine().transform("x / x").stream()
                .filter(item -> item.rule().equals("macro.cancel")).findFirst().orElseThrow();
            org.junit.jupiter.api.Assertions.assertEquals(List.of("x != 0"), symbolic.assumptions());
            assertFalse(symbolic.equivalencePreservingByConstruction());
            var concrete = runtime.createTransformationEngine().transform("2 / 2").stream()
                .filter(item -> item.rule().equals("macro.cancel")).findFirst().orElseThrow();
            assertTrue(concrete.assumptions().isEmpty());
        }
    }

    @Test
    void macroValidationAndExecutionShareTheExactLiteralCompiler(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("macro.regelsuche"), """
            macro half:
              input: A * 0.5
              output: A / 2
            """);
        try (PluginRuntime runtime = runtime(directory)) {
            assertTrue(runtime.createTransformationEngine().transform("x * 0.5").stream()
                .anyMatch(item -> item.rule().equals("macro.half") && item.transformedExpression().equals("x / 2")),
                runtime.diagnostics().toString());
        }
    }

    private static void writeCancellation(Path directory) throws Exception {
        Files.writeString(directory.resolve("macro.regelsuche"), """
            macro cancel:
              input: A / A
              output: 1
            """);
    }

    private static PluginRuntime runtime(Path directory) {
        return new PluginRuntime(new PluginRuntimeConfig(directory.resolve("plugins"), directory,
            false, Set.of(), Set.of()));
    }
}
