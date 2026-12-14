package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.PatternRewriteRule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MacroIdentityRuntimeTest {
    private static final String RULE = "rule macro.cleanup (x : Real) : x + 0 = x\n";
    private static final String MACRO = "macro cleanup:\n  input: A + 0\n  output: A\n";

    @Test
    void macroAndRuleExecutableIdsCannotCollideInEitherDeclarationOrder(@TempDir Path directory) throws Exception {
        for (String source : List.of(RULE + MACRO, MACRO + RULE)) {
            Path file = directory.resolve("collision.regelsuche");
            Files.writeString(file, source);
            RuleRegistry rules = new RuleRegistry();
            MacroRegistry macros = new MacroRegistry();

            var failure = assertThrows(RuleFileParseException.class,
                () -> new PluginRuntime.RuleFileLoader().load(file, rules, macros));

            assertTrue(failure.getMessage().contains("macro.cleanup"));
            assertTrue(rules.registrations().isEmpty());
            assertTrue(macros.registrations().isEmpty());
        }
    }

    @Test
    void incomingExecutionIdsCannotCollideWithEitherExistingRegistry(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("collision.regelsuche");
        RuleRegistry existingRules = new RuleRegistry();
        existingRules.register(new PatternRewriteRule("macro.cleanup", PatternExpr.var("A"), PatternExpr.num(0)));
        MacroRegistry noMacros = new MacroRegistry();
        Files.writeString(file, MACRO);
        assertThrows(RuleFileParseException.class,
            () -> new PluginRuntime.RuleFileLoader().load(file, existingRules, noMacros));
        assertEquals(1, existingRules.registrations().size());
        assertTrue(noMacros.registrations().isEmpty());

        RuleRegistry noRules = new RuleRegistry();
        MacroRegistry existingMacros = new MacroRegistry();
        existingMacros.register(new RuleMacro("cleanup", "A + 0", "A", "", List.of()));
        Files.writeString(file, RULE);
        assertThrows(RuleFileParseException.class,
            () -> new PluginRuntime.RuleFileLoader().load(file, noRules, existingMacros));
        assertTrue(noRules.registrations().isEmpty());
        assertEquals(1, existingMacros.registrations().size());
    }
}
