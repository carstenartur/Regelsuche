package de.regelsuche.quality.knowledge;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.annotation.JacksonAnnotation;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

class AiKnowledgeArtifactsCliTest {
    @TempDir Path temporary;

    @TestFactory
    Stream<DynamicTest> realCliNeedsNoHostInterpreter() throws Exception {
        var fixture = KnowledgeFixture.read();
        Set<String> selected = Set.of("complete-original-eight-control-fixture",
            "missing-method-facts-is-a-warning", "missing-index.json", "duplicate-json-field",
            "evidence-null-bypassed-legacy-check", "complexity-null-bypassed-legacy-check",
            "missing-context-type", "malformed-coverage-contract",
            "number-token-top-positive-inf", "number-token-nested-positive-infinity",
            "number-token-nested-legacy-negative-infinity");
        var tests = new ArrayList<DynamicTest>();
        for (var scenario : fixture.path("cases")) {
            String name = scenario.path("name").asText();
            if (!selected.contains(name)) continue;
            tests.add(DynamicTest.dynamicTest(name, () -> {
                Path directory = temporary.resolve(name);
                var input = KnowledgeFixture.prepare(fixture, scenario, directory);
                var result = execute(directory, List.of("--root", input.root().toString(),
                    "--coverage-contract", input.contract().toString()));
                assertEquals(scenario.path("expectedJavaExit").asInt(), result.exit(), result.log());
                assertTrue(result.log().contains(result.exit() == 0
                    ? "AI knowledge artifacts passed required-file, evidence and "
                        + "schema-v3 and semantic capability-coverage checks." : "ERROR: "), result.log());
                input.assertUnchanged();
            }));
        }
        assertEquals(selected.size(), tests.size());
        return tests.stream();
    }

    @Test
    void helpAndInvalidArgumentsHaveSeparateExitCodes() throws Exception {
        assertEquals(0, execute(temporary.resolve("help"), List.of("--help")).exit());
        assertEquals(2, execute(temporary.resolve("unknown"), List.of("--unknown")).exit());
        assertEquals(2, execute(temporary.resolve("missing-value"), List.of("--root")).exit());
    }

    private static Outcome execute(Path directory, List<String> arguments) throws Exception {
        Files.createDirectories(directory);
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        var command = new ArrayList<String>(List.of(
            Path.of(System.getProperty("java.home"), "bin", executable).toString(),
            "-cp", runtimeClasspath(), AiKnowledgeArtifactsMain.class.getName()));
        command.addAll(arguments);
        Path log = directory.resolve("java-cli.log");
        var builder = new ProcessBuilder(command).directory(directory.toFile())
            .redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("PATH", Files.createDirectory(directory.resolve("no-host-tools")).toString());
        Process process = builder.start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "Java CLI did not terminate: " + directory);
            return new Outcome(process.exitValue(), Files.readString(log, UTF_8));
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static String runtimeClasspath() throws Exception {
        var entries = new ArrayList<String>();
        for (Class<?> type : List.of(AiKnowledgeArtifactsMain.class, ObjectMapper.class,
                JsonFactory.class, JacksonAnnotation.class)) {
            entries.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        }
        return String.join(File.pathSeparator, entries);
    }

    private record Outcome(int exit, String log) {}
}
