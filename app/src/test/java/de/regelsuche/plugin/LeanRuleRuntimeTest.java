package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.parse.ExpressionParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeanRuleRuntimeTest {
    @Test
    void typedGuardsExecuteThroughTheLoadedRule(@TempDir Path directory) throws Exception {
        Path file = write(directory, "bounded.regelsuche", """
            namespace Bounds
            @[simp]
            rule bounded (x : Real) (lo : 0 <= x) (hi : x < 1) : x + 0 = x
            end Bounds
            """);
        RuleRegistry registry = new RuleRegistry();
        new PluginRuntime.RuleFileLoader().load(file, registry, new MacroRegistry());
        var rule = registry.requireRule("Bounds.bounded");
        ExpressionParser expressions = new ExpressionParser();
        assertTrue(rule.matches(expressions.parseTerm("0 + 0")));
        assertTrue(rule.matches(expressions.parseTerm("(1/3) + 0")));
        assertFalse(rule.matches(expressions.parseTerm("1 + 0")));
        assertFalse(rule.matches(expressions.parseTerm("-1 + 0")));
        assertEquals(3, rule.assumptions(expressions.parseTerm("a + 0")).size());
        assertFalse(rule.isEquivalencePreservingByConstruction());
    }

    @Test
    void invalidLaterRuleLeavesBothRegistriesUntouched(@TempDir Path directory) throws Exception {
        Path file = write(directory, "invalid.regelsuche", """
            rule first:
              pattern: A + 0
              replace: A
            macro earlier:
              input: A * 1
              output: A
            rule invalid (x : Real) (h : mystery(x)) : x + 0 = x
            """);
        RuleRegistry rules = new RuleRegistry();
        MacroRegistry macros = new MacroRegistry();
        var exception = assertThrows(RuleFileParseException.class,
            () -> new PluginRuntime.RuleFileLoader().load(file, rules, macros));
        assertTrue(exception.getMessage().contains("invalid.regelsuche:7"));
        assertTrue(rules.registrations().isEmpty());
        assertTrue(macros.registrations().isEmpty());
    }

    @Test
    void expandedDirectionIdentityCollisionsAreTransactional(@TempDir Path directory) throws Exception {
        Path file = write(directory, "collision.regelsuche", """
            rule swap (x y : Real) : x + y = y + x
              direction: both
            rule swap.forward (x : Real) : x + 0 = x
            """);
        RuleRegistry registry = new RuleRegistry();
        assertThrows(RuleFileParseException.class,
            () -> new PluginRuntime.RuleFileLoader().load(file, registry, new MacroRegistry()));
        assertTrue(registry.registrations().isEmpty());
    }

    @Test
    void invalidMacroDoesNotPartiallyLoadEarlierRules(@TempDir Path directory) throws Exception {
        Path file = write(directory, "macro.regelsuche", """
            rule first (x : Real) : x + 0 = x
            macro broken:
              input: A + (
              output: A
            """);
        RuleRegistry registry = new RuleRegistry();
        assertThrows(RuleFileParseException.class,
            () -> new PluginRuntime.RuleFileLoader().load(file, registry, new MacroRegistry()));
        assertTrue(registry.registrations().isEmpty());
    }

    @Test
    void runtimeDoesNotLoadImportedSiblingTwice(@TempDir Path directory) throws Exception {
        write(directory, "a-common.regelsuche", "rule common (x : Real) : x + 0 = x\n");
        write(directory, "b-main.regelsuche", """
            import "a-common.regelsuche"
            rule second (x : Real) : x * 1 = x
            """);
        try (PluginRuntime runtime = runtime(directory)) {
            assertEquals(2, runtime.ruleRegistry().registrations().size());
            assertFalse(runtime.diagnostics().stream().anyMatch(d -> d.message().contains("ERROR")),
                runtime.diagnostics().toString());
        }
    }

    @Test
    void pluginRuntimeKeepsResidualBoundsAndReportsOnlyActualGuardFailures(@TempDir Path directory) throws Exception {
        write(directory, "bounded.regelsuche",
            "rule bounded (x : Real) (lo : 0 <= x) (hi : x < 1) : x + 0 = x\n");
        try (PluginRuntime runtime = runtime(directory)) {
            var engine = runtime.createTransformationEngine();
            engine.enableDebugMode();
            var symbolic = engine.transform("a + 0").stream().filter(t -> t.rule().equals("bounded")).toList();
            assertFalse(symbolic.isEmpty());
            assertEquals(3, symbolic.getFirst().assumptions().size());
            assertEquals(0, engine.lastDebugReport().conditionFailedRejections());
            assertTrue(engine.transform("1 + 0").stream().noneMatch(t -> t.rule().equals("bounded")));
            assertTrue(engine.lastDebugReport().conditionFailedRejections() > 0);
        }
    }

    private static Path write(Path directory, String name, String content) throws Exception {
        Path path = directory.resolve(name);
        Files.writeString(path, content, StandardCharsets.UTF_8);
        return path;
    }

    private static PluginRuntime runtime(Path directory) {
        return new PluginRuntime(new PluginRuntimeConfig(directory.resolve("plugins"), directory,
            false, Set.of(), Set.of()));
    }
}
