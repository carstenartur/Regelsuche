package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Opt-in research run with the reactor's SDK and the active Python environment. */
@EnabledIfSystemProperty(named = "srbench.compare", matches = "true")
class SrbenchComparisonTest {
    @Test
    void compare(@TempDir Path modules) throws Exception {
        var root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        var adapter = root.resolve("research/srbench");
        Files.copy(root.resolve("scripts/erbench/equations.py"), modules.resolve("regelsuche_srbench_equations.py"));
        var suite = System.getenv().getOrDefault("SRBENCH_SUITE", "full");
        boolean repeat = switch (suite) {
            case "vineyard", "pmlb90", "cv45", "cv-vineyard", "cv-pmlb90",
                 "stable-vineyard", "stable45", "stable-fresh", "stable-pairs90", "stable-panel",
                 "stable-confirm", "stable-unseen", "surface-vineyard", "surface-panel",
                 "surface-unseen", "surface-blind", "surface-pysr90" -> true;
            case "smoke", "full" -> false;
            default -> throw new IllegalArgumentException("Unknown SRBENCH_SUITE " + suite);
        };
        var defaultOutput = "target/srbench-" + (repeat ? suite : "comparison");
        var output = root.resolve(System.getProperty("srbench.output", defaultOutput));
        var python = System.getProperty("srbench.python", "python");
        var builder = new ProcessBuilder().directory(root.toFile()).redirectErrorStream(true);
        var env = builder.environment();
        env.put("REGELSUCHE_CLASSPATH", System.getProperty("surefire.test.class.path"));
        env.put("PYTHONPATH", modules + File.pathSeparator + adapter.resolve("experiment"));
        env.put("PATH", Path.of(System.getProperty("java.home"), "bin") + File.pathSeparator + env.get("PATH"));
        if (!Boolean.getBoolean("srbench.auditOnly")) {
            var project = env.get("PYTHON_JULIAPKG_PROJECT");
            boolean usesPySr = suite.equals("full") || suite.endsWith("pmlb90")
                    || suite.equals("stable45") || suite.equals("stable-fresh") || suite.equals("stable-pairs90")
                    || suite.endsWith("-unseen") || suite.equals("surface-pysr90");
            if (project != null && usesPySr) {
                assertEquals(-1L, Files.mismatch(adapter.resolve("julia/Manifest.toml"),
                        root.resolve(project).resolve("Manifest.toml")), "Unexpected Julia manifest");
            }
            var script = adapter.resolve(repeat ? "repeats.py" : "compare.py");
            run(builder.command(python, "-u", script.toString(), "--suite", suite, "--output", output.toString()));
        }
        run(builder.command(python, "-u", adapter.resolve("audit.py").toString(), output.toString()));
    }

    private static void run(ProcessBuilder builder) throws Exception {
        var comparison = builder.start();
        try (var log = comparison.inputReader(StandardCharsets.UTF_8)) {
            log.lines().forEach(System.out::println);
            assertEquals(0, comparison.waitFor(), "SRBench comparison or audit failed");
        } finally {
            comparison.destroyForcibly();
        }
    }
}
