package de.regelsuche.build;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Fail-closed handoff between the three bounded Maven qualification forks. */
final class SdkReproducibilityRun {
    private static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);

    record ProcessIdentity(long pid, String started) {
        static ProcessIdentity of(ProcessHandle process) throws IOException {
            return new ProcessIdentity(process.pid(), process.info().startInstant()
                .orElseThrow(() -> new IOException("Process start time is unavailable")).toString());
        }
    }
    record Binding(String revision, String tree, String epoch, String sourceFilesSha256,
                   String project, String repository, String javaHome, ProcessIdentity maven) {}
    record State(Binding binding, String nonce) {}
    record Started(State run, String phase, ProcessIdentity fork) {}
    record Completed(State run, String phase, String startedSha256, long sdkTests,
                     Map<String, String> distribution, Map<String, String> testReports) {}

    private final Path directory;
    private final State state;
    private final ProcessIdentity fork;

    private SdkReproducibilityRun(Path directory, State state, ProcessIdentity fork) {
        this.directory = directory;
        this.state = state;
        this.fork = fork;
    }

    static ProcessIdentity mavenSession() throws IOException {
        var parent = ProcessHandle.current().parent();
        while (parent.isPresent()) {
            ProcessHandle process = parent.orElseThrow();
            // Inspect only to identify Maven; never retain or log JVM arguments.
            if (Arrays.asList(process.info().arguments().orElse(new String[0]))
                    .contains("org.codehaus.plexus.classworlds.launcher.Launcher")) {
                return ProcessIdentity.of(process);
            }
            parent = process.parent();
        }
        throw new IOException("Qualification requires a live Maven 3 launcher ancestor");
    }

    static Path directory(Path reports, ProcessIdentity session) {
        return reports.resolve("sdk-distribution-" + session.pid() + "-"
            + Instant.parse(session.started()).toEpochMilli());
    }

    static SdkReproducibilityRun create(Path directory, Binding binding, ProcessIdentity fork) throws IOException {
        State state = new State(binding, UUID.randomUUID().toString());
        writeNew(directory.resolve("run.json"), state);
        return new SdkReproducibilityRun(directory, state, fork);
    }

    static SdkReproducibilityRun open(Path directory, Binding binding, ProcessIdentity fork) throws IOException {
        State state = read(directory.resolve("run.json"), State.class);
        require(binding.equals(state.binding()), "Qualification source or Maven session changed");
        require(UUID.fromString(state.nonce()).toString().equals(state.nonce()), "Invalid run nonce");
        return new SdkReproducibilityRun(directory, state, fork);
    }

    void begin(String phase) throws IOException {
        require(phase.equals("first") || phase.equals("second") || phase.equals("complete"), "Unknown phase");
        if (!phase.equals("first")) {
            verify("first");
            require(!fork.equals(started("first").fork()), "Phases must use separate forks");
        }
        if (phase.equals("complete")) {
            verify("second");
            require(!fork.equals(started("second").fork()), "Phases must use separate forks");
        }
        writeNew(directory.resolve(phase + "-started.json"), new Started(state, phase, fork));
    }

    void finish(String phase, long sdkTests) throws IOException {
        require(phase.equals("first") || phase.equals("second"), "Not a build phase");
        require(fork.equals(started(phase).fork()), "Build completion came from a different fork");
        require(sdkTests > 0, "No SDK tests executed");
        writeNew(directory.resolve(phase + "-completed.json"), new Completed(state, phase,
            hash(directory.resolve(phase + "-started.json")), sdkTests,
            snapshot(directory.resolve(phase)), snapshot(directory.resolve(phase + "-test-reports"))));
    }

    Completed verify(String phase) throws IOException {
        Started start = started(phase);
        Completed result = read(directory.resolve(phase + "-completed.json"), Completed.class);
        require(state.equals(result.run()) && phase.equals(result.phase()) && result.sdkTests() > 0,
            "Build receipt belongs to a different or incomplete phase");
        require(result.startedSha256().equals(hash(directory.resolve(phase + "-started.json"))),
            "Build start receipt changed");
        require(!start.fork().equals(state.binding().maven()), "Build must run in a Surefire fork");
        require(snapshot(directory.resolve(phase)).equals(result.distribution()), "Distribution inventory changed");
        require(snapshot(directory.resolve(phase + "-test-reports")).equals(result.testReports()), "Test reports changed");
        return result;
    }

    void complete(Object receipt) throws IOException {
        require(fork.equals(started("complete").fork()), "Comparison came from a different fork");
        verify("first");
        verify("second");
        writeNew(directory.resolve("reproducibility.json"), receipt);
    }

    String nonce() { return state.nonce(); }
    Binding binding() { return state.binding(); }

    private Started started(String phase) throws IOException {
        Started start = read(directory.resolve(phase + "-started.json"), Started.class);
        require(state.equals(start.run()) && phase.equals(start.phase()), "Phase start belongs to another run");
        return start;
    }

    static Map<String, String> snapshot(Path root) throws IOException {
        require(Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS), "Missing inventory directory: " + root);
        var result = new TreeMap<String, String>();
        try (var files = Files.walk(root)) {
            for (Path file : files.toList()) {
                require(!Files.isSymbolicLink(file), "Symlink in qualification evidence: " + file);
                if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    result.put(root.relativize(file).toString().replace('\\', '/'), hash(file));
                }
            }
        }
        require(!result.isEmpty(), "Empty qualification inventory: " + root);
        return result;
    }

    static String hash(Path file) throws IOException {
        require(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS), "Missing regular evidence file: " + file);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(file)) {
                byte[] buffer = new byte[65536];
                for (int count; (count = input.read(buffer)) != -1;) digest.update(buffer, 0, count);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static void writeNew(Path file, Object value) throws IOException {
        Files.write(file, JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(value), StandardOpenOption.CREATE_NEW);
    }

    private static <T> T read(Path file, Class<T> type) throws IOException {
        require(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS), "Missing phase receipt: " + file);
        return JSON.readValue(Files.readAllBytes(file), type);
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }
}
