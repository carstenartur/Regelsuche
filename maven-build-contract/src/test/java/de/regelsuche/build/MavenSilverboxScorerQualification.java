package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Opt-in Maven entry for the archived-vector scorer; never fits or selects a model. */
@Timeout(value = 9, unit = TimeUnit.MINUTES)
class MavenSilverboxScorerQualification {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String STUDY = "docs/research/silverbox/refinement-20261212/official-evaluation";
    private static final String AUTHOR = "f9fb3883086870a27b31917ccde1f78c95d53cb2";
    private static final String ARCHIVE_HASH = "2398dda503ac4c30f46c7a1ba09d8a8864d001cc71bbeb59f207a054cc592d8c";
    private static final String MAT_HASH = "5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4";
    private static final URI DATA_URL = URI.create("https://drive.usercontent.google.com/download"
        + "?id=17iS-6oBUUgrmiAcrZoG9S5sOaljZnDSy&export=download&confirm=t");
    private static final List<String> CASES = List.of("test_archived_native_vectors_pass",
        "test_numerical_discrepancy_fails_after_retaining_all_results");

    @Test
    void realScorerAcceptsArchivedVectorsAndRetainsNumericalRejection() throws Exception {
        Path root = repositoryRoot();
        Path target = root.resolve("maven-build-contract/target/silverbox-scorer");
        Path output = configuredPath("output", target.resolve("run-" + UUID.randomUUID()));
        Files.createDirectories(output.getParent());
        Files.createDirectory(output);
        Path loader = Path.of(requiredProperty("regelsuche.silverbox.checkout")).toAbsolutePath();
        Path cache = configuredPath("cache", target.resolve("cache"));
        Run run = new Run(root, output, Map.of("PYTHONDONTWRITEBYTECODE", "1",
            "SILVERBOX_AUTHOR_REPO", loader.toString(), "SILVERBOX_CACHE", cache.toString(),
            "SILVERBOX_TEST_OUTPUT", output.resolve("regression").toString()));
        String python = System.getProperty("regelsuche.silverbox.python", "python3");
        boolean provision = Boolean.getBoolean("regelsuche.silverbox.provision");
        String loaderHead = command(run, "author-pin", List.of("git", "-C", loader.toString(),
            "rev-parse", "HEAD"), Duration.ofSeconds(15)).strip();
        assertEquals(AUTHOR, loaderHead, "the author checkout must remain pinned");
        if (provision) {
            Path environment = configuredPath("environment", target.resolve("environment-" + UUID.randomUUID()));
            assertFalse(Files.exists(environment), "provisioning must not replace an existing environment");
            command(run, "environment", List.of(python, "-m", "venv", environment.toString()), Duration.ofSeconds(30));
            python = environment.resolve(isWindows() ? "Scripts/python.exe" : "bin/python").toString();
            command(run, "packages", List.of(python, "-m", "pip", "install", "-r",
                root.resolve(STUDY + "/scorer-requirements.txt").toString(), loader.toString()), Duration.ofMinutes(3));
        }
        assertTrue(command(run, "runtime", List.of(python, "--version"), Duration.ofSeconds(15))
            .strip().startsWith("Python 3.12."), "this qualification requires the recorded Python minor version");
        prepareData(cache, provision);
        command(run, "regression", List.of(python, "-m", "unittest", "discover", "-s", STUDY,
            "-p", "test_score_frozen.py", "-v"), Duration.ofMinutes(2));

        Map<String, String> versions = new LinkedHashMap<>();
        for (String line : Files.readAllLines(root.resolve(STUDY + "/scorer-requirements.txt"), StandardCharsets.UTF_8)) {
            if (!line.isBlank() && !line.startsWith("#")) {
                String[] pair = line.split("==", -1);
                assertEquals(2, pair.length, "each qualification dependency must have one exact version");
                versions.put(pair[0], pair[1]);
            }
        }
        Map<String, Object> cases = new LinkedHashMap<>();
        for (int index = 0; index < CASES.size(); index++) {
            Path directory = output.resolve("regression").resolve(CASES.get(index));
            JsonNode result = read(directory.resolve("results.json"));
            JsonNode plan = read(directory.resolve("plan.json"));
            assertEquals(12, result.required("results").size(), "every outcome must be retained");
            assertEquals(index == 0, result.required("all_vectors_verified").booleanValue());
            assertEquals(0, read(directory.resolve("plan.command.json")).required("returncode").intValue());
            assertEquals(index, read(directory.resolve("score.command.json")).required("returncode").intValue());
            assertEquals(AUTHOR, plan.required("author_commit").asText());
            for (var entry : versions.entrySet()) {
                assertEquals(entry.getValue(), plan.required("packages").required(entry.getKey()).asText());
            }
            cases.put(CASES.get(index), Map.of("score_exit_code", index,
                "retained_results", result.required("results").size(), "plan_sha256", digest(directory.resolve("plan.json"))));
        }
        // Fresh per-case artifacts prove both cases ran; a skipped or empty suite cannot satisfy this gate.
        JSON.writerWithDefaultPrettyPrinter().writeValue(output.resolve("qualification.json").toFile(), Map.of(
            "schema", "regelsuche-silverbox-scorer-qualification/v1", "qualified", true,
            "author_commit", AUTHOR, "cases", cases, "dataset_sha256", MAT_HASH,
            "scope", "Archived-vector CLI regression only; no fitting, selection or new benchmark result."));
        System.out.println("Silverbox scorer qualification passed; evidence=" + output);
    }

    private static void prepareData(Path cache, boolean provision) throws Exception {
        Path directory = cache.resolve("Silverbox");
        Path archive = directory.resolve("SilverboxFiles.zip");
        if (!Files.isRegularFile(archive)) {
            assertTrue(provision, "supply the verified data cache or explicitly enable provisioning");
            Files.createDirectories(directory);
            Path partial = directory.resolve("SilverboxFiles.zip.part");
            try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30))
                    .followRedirects(HttpClient.Redirect.NORMAL).build()) {
                HttpRequest request = HttpRequest.newBuilder(DATA_URL).timeout(Duration.ofMinutes(2)).GET().build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial));
                assertEquals(200, response.statusCode(), "original dataset download failed");
            }
            assertEquals(ARCHIVE_HASH, digest(partial), "the original download must match the published bytes");
            Files.move(partial, archive);
        }
        assertEquals(ARCHIVE_HASH, digest(archive), "do not silently replace changed cached data");
        Path mat = directory.resolve("SilverboxFiles/SNLS80mV.mat");
        if (!Files.isRegularFile(mat)) {
            Files.createDirectories(mat.getParent());
            try (ZipFile zip = new ZipFile(archive.toFile(), StandardCharsets.UTF_8)) {
                var entry = zip.getEntry("SilverboxFiles/SNLS80mV.mat");
                if (entry == null) throw new IOException("original archive lacks SNLS80mV.mat");
                try (var source = zip.getInputStream(entry)) {
                    Files.copy(source, mat);
                }
            }
        }
        assertEquals(MAT_HASH, digest(mat), "the measured data must match the published bytes");
    }

    private static String command(Run run, String label, List<String> command, Duration timeout) throws Exception {
        Path log = run.output().resolve(label + ".log");
        ProcessBuilder builder = new ProcessBuilder(command).directory(run.root().toFile())
            .redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().remove("PYTHONHOME");
        builder.environment().remove("PYTHONPATH");
        builder.environment().putAll(run.environment());
        Process process = builder.start();
        boolean completed;
        try {
            completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
        if (!completed) {
            throw new IOException("Silverbox qualification timed out: " + label + "; log=" + log);
        }
        JSON.writerWithDefaultPrettyPrinter().writeValue(run.output().resolve(label + ".command.json").toFile(),
            Map.of("command", command, "exit_code", process.exitValue()));
        assertEquals(0, process.exitValue(), () -> "Silverbox qualification failed: " + label + "; log=" + log);
        return Files.readString(log, StandardCharsets.UTF_8);
    }

    private static JsonNode read(Path path) throws IOException {
        return JSON.readTree(Files.readString(path, StandardCharsets.UTF_8));
    }

    private static Path configuredPath(String key, Path fallback) {
        return Path.of(System.getProperty("regelsuche.silverbox." + key, fallback.toString())).toAbsolutePath();
    }

    private static String requiredProperty(String key) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Set " + key + " to the pinned author checkout");
        return value;
    }

    private static String digest(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").startsWith("Windows");
    }

    private record Run(Path root, Path output, Map<String, String> environment) { }
}
