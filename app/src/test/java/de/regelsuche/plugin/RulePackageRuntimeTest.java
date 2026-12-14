package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.parse.ExpressionParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RulePackageRuntimeTest {
    @Test
    void duplicateProfilesRejectTheEntireSecondFile(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("a.regelsuche"), """
            profile selected:
              disable_tags:
                - risky
            """);
        Files.writeString(directory.resolve("b.regelsuche"), """
            rule staged (x : Real) : x + 0 = x
            profile selected:
              enable_tags:
                - risky
            """);
        try (PluginRuntime runtime = runtime(directory)) {
            assertTrue(runtime.diagnostics().stream().anyMatch(diagnostic ->
                diagnostic.message().contains("Duplicate profile id: selected")), runtime.diagnostics().toString());
            assertEquals(1, runtime.profiles().size());
            assertTrue(runtime.ruleRegistry().registrations().isEmpty());
            assertTrue(runtime.loadedRuleFiles().stream().anyMatch(file ->
                file.path().endsWith("b.regelsuche") && !file.loaded()));
        }
    }

    @Test
    void reloadReportsImportedContentChangesEvenWhenTheEquationIsUnchanged(@TempDir Path directory) throws Exception {
        Path dependency = importedRule(directory);
        try (PluginRuntime runtime = runtime(directory)) {
            String before = runtime.loadedRuleFiles().getFirst().contentHash();
            Files.writeString(dependency, rule("x + 0") + "# changed dependency comment\n");

            PluginReloadResult result = runtime.reloadWithResult();

            assertTrue(changedRoot(result), result.ruleFileChanges().toString());
            assertFalse(before.equals(runtime.loadedRuleFiles().getFirst().contentHash()));
        }
    }

    @Test
    void watcherReloadsAnExistingNestedDependency(@TempDir Path directory) throws Exception {
        Path dependency = importedRule(directory);
        LinkedBlockingQueue<PluginReloadResult> changes = new LinkedBlockingQueue<>();
        try (PluginRuntime runtime = runtime(directory);
                PluginDirectoryWatcher watcher = new PluginDirectoryWatcher(runtime, Duration.ofMillis(80), changes::add)) {
            watcher.start();
            Files.writeString(dependency, rule("x * 1"));

            PluginReloadResult result = changes.poll(5, TimeUnit.SECONDS);

            assertNotNull(result, "No reload reported for an imported file in an existing subdirectory");
            assertTrue(changedRoot(result), result.ruleFileChanges().toString());
            assertTrue(runtime.ruleRegistry().requireRule("cleanup").matches(new ExpressionParser().parseTerm("y * 1")));
        }
    }

    @Test
    void watcherRegistersNewSubdirectoriesForLaterEdits(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("root.regelsuche"), "import \"late/deep/leaf.rules\"\n");
        LinkedBlockingQueue<PluginReloadResult> changes = new LinkedBlockingQueue<>();
        try (PluginRuntime runtime = runtime(directory);
                PluginDirectoryWatcher watcher = new PluginDirectoryWatcher(runtime, Duration.ofMillis(80), changes::add)) {
            watcher.start();
            Path dependency = Files.createDirectories(directory.resolve("late/deep")).resolve("leaf.rules");
            Files.writeString(dependency, rule("x + 0"));
            assertNotNull(changes.poll(5, TimeUnit.SECONDS), "New import directory did not trigger a reload");

            Files.writeString(dependency, rule("x * 1"));
            PluginReloadResult result = changes.poll(5, TimeUnit.SECONDS);

            assertNotNull(result, "Later edits inside a newly created subdirectory were not observed");
            assertTrue(changedRoot(result), result.ruleFileChanges().toString());
            assertTrue(runtime.ruleRegistry().requireRule("cleanup").matches(new ExpressionParser().parseTerm("y * 1")));
        }
    }

    private static Path importedRule(Path directory) throws Exception {
        Path dependency = Files.createDirectories(directory.resolve("nested")).resolve("leaf.rules");
        Files.writeString(dependency, rule("x + 0"));
        Files.writeString(directory.resolve("root.regelsuche"), "import \"nested/leaf.rules\"\n");
        return dependency;
    }

    private static String rule(String source) {
        return "rule cleanup (x : Real) : " + source + " = x\n";
    }

    private static boolean changedRoot(PluginReloadResult result) {
        return result.ruleFileChanges().stream().anyMatch(change ->
            change.id().endsWith("root.regelsuche") && change.type() == PluginReloadChange.ChangeType.CHANGED);
    }

    private static PluginRuntime runtime(Path directory) {
        return new PluginRuntime(new PluginRuntimeConfig(directory.resolve("plugins"), directory,
            false, Set.of(), Set.of()));
    }
}
