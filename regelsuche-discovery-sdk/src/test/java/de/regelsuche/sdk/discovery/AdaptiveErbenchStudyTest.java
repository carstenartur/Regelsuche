package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Pure Java Maven entrypoint; external preparation and reference scoring are separate. */
class AdaptiveErbenchStudyTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void configuredPublicStudyArmsFreezeInvocationWorkWithNoScoringDirectory() throws Exception {
        Path root = Files.createTempDirectory("erbench-configured-control-");
        Path train = root.resolve("0123456789abcdef01234567.bin");
        try (var out = new DataOutputStream(Files.newOutputStream(train))) {
            out.writeInt(64); out.writeInt(2);
            for (int i = 0; i < 64; i++) {
                double a = .5 + i / 63.0, b = .5 + ((17 * i) % 64) / 63.0;
                out.writeDouble(a); out.writeDouble(b); out.writeDouble(.3 + a + 2 * b);
            }
        }
        for (String arm : List.of("translated", "forward", "bidirectional")) {
            var result = AdaptiveErbenchStudy.fit(arm, root.resolve(arm), train);
            assertEquals("ok", result.get("status"));
            var trace = JSON.readTree(Files.readString(root.resolve(arm + "/trace/0123456789abcdef01234567.json")));
            assertTrue(trace.path("configuration").asText().startsWith("equation-providers/v1;provider="));
            assertTrue(trace.path("stages").isArray());
            if (!arm.equals("translated")) {
                assertEquals(20_000_000, trace.path("optional_work").path("assigned").path("maxGenerationEvaluations").asLong());
                assertTrue(trace.path("configuration").asText().contains(";backwardDepth=" + (arm.equals("forward") ? 0 : 3) + ";"));
                assertTrue(trace.path("generations").isArray());
            }
            assertFalse(Files.exists(root.resolve("scoring")));
            assertTrue(Files.size(root.resolve(arm + "/portfolio/0123456789abcdef01234567.tsv.gz")) > 0);
        }
        for (String folder : List.of("panel/train", "panel/scoring")) {
            Files.createDirectories(root.resolve(folder));
            Files.copy(train, root.resolve(folder + "/0123456789abcdef01234567.bin"));
        }
        AdaptiveErbenchStudy.fit("joint", root.resolve("joint"), train);
        Files.write(root.resolve("bidirectional/portfolio/0123456789abcdef01234567.tsv.gz"), new byte[] {0});
        assertEquals("ok", AdaptiveErbenchStudy.nativePredictions(root, "0123456789abcdef01234567", "joint").get("status"));
        assertThrows(java.io.IOException.class,
                () -> AdaptiveErbenchStudy.nativePredictions(root, "0123456789abcdef01234567", "bidirectional"));
    }

    @Test
    void nativeArchiveRetainsOverflowAndBinaryConstants() {
        var formula = ScientificFormula.input(0).exp().log().add(ScientificFormula.literal(Math.nextUp(0.1)));
        var codec = new CompiledAstReplayCodec();
        var restored = ScientificFormula.fromPortableTree(codec.decodeExpression(
                codec.encodeExpression(formula.portableTree().orElseThrow())), 1);
        assertEquals(Double.doubleToRawLongBits(formula.applyAsDouble(new double[]{0})),
                Double.doubleToRawLongBits(restored.applyAsDouble(new double[]{0})));
        assertTrue(Double.isInfinite(restored.applyAsDouble(new double[]{1000})),
                "symbolic log(exp(x)) simplification must not erase the executing Java overflow");
    }

    @Test
    void nativeExtremeResponseScaleDoesNotTurnWrongPredictionsIntoZeroError() {
        double max = Double.MAX_VALUE;
        var scale = AdaptiveErbenchStudy.responseScale(new double[] {-max, max, max});
        var external = new AdaptiveErbenchStudy.Data(new double[][] {{0}}, new double[] {max});
        var zero = AdaptiveErbenchStudy.predictNative(x -> 0, external, scale);
        var wrongSign = AdaptiveErbenchStudy.predictNative(x -> -max, external, scale);
        var exact = AdaptiveErbenchStudy.predictNative(x -> max, external, scale);
        var invalid = AdaptiveErbenchStudy.predictNative(x -> Double.NaN, external, scale);
        assertEquals(0.5, zero.rmse());
        assertEquals(1.0, wrongSign.rmse());
        assertEquals(0.0, exact.rmse());
        assertEquals(Double.POSITIVE_INFINITY, invalid.rmse());
        assertFalse(zero.strict());
        assertFalse(wrongSign.strict());
        assertTrue(exact.strict());
        assertFalse(invalid.strict());
        assertEquals(0, zero.nonfinite());
        assertEquals(0, wrongSign.nonfinite());
        assertEquals(0, exact.nonfinite());
        assertEquals(1, invalid.nonfinite());
    }

    @Test
    void nativeExtremeScalePreservesMultiRowRmsAndFiniteScaleArithmetic() {
        double max = Double.MAX_VALUE;
        var scale = AdaptiveErbenchStudy.responseScale(new double[] {-max, max, max});
        var external = new AdaptiveErbenchStudy.Data(new double[][] {{0}, {1}, {2}, {3}},
                new double[] {max, -max, max, -max});
        var mixed = AdaptiveErbenchStudy.predictNative(x -> switch ((int) x[0]) {
            case 0 -> 0;
            case 1, 2 -> max;
            default -> -max;
        }, external, scale);
        assertEquals(Math.sqrt(1.25 / 4), mixed.rmse());
        assertFalse(mixed.strict());
        assertEquals(0, mixed.nonfinite());
        var finite = AdaptiveErbenchStudy.responseScale(new double[] {-max, 0, max});
        assertFalse(finite.halfMagnitude());
        assertEquals(2.0, finite.absoluteResidual(-max, max));
        var ordinary = AdaptiveErbenchStudy.responseScale(new double[] {-4, 0, 4});
        assertEquals(0.75, ordinary.absoluteResidual(1, -2));
        var floor = AdaptiveErbenchStudy.responseScale(new double[] {2, 2, 2});
        assertEquals(Math.abs((Math.nextUp(2.0) - 2.0) / 1e-12),
                floor.absoluteResidual(Math.nextUp(2.0), 2.0));
    }

    @Test
    void nativeResponseScaleRejectsNonfiniteTrainingRatherThanClaimingZeroError() {
        assertThrows(IllegalArgumentException.class,
                () -> AdaptiveErbenchStudy.responseScale(new double[] {0, Double.POSITIVE_INFINITY}));
        assertThrows(IllegalArgumentException.class,
                () -> AdaptiveErbenchStudy.responseScale(new double[] {0, Double.NaN}));
    }

    @Test
    @EnabledIfSystemProperty(named = "adaptive.erbench.study", matches = "true")
    void runAnonymousTrainingOnly() throws Exception {
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        String export = System.getProperty("adaptive.erbench.classpath");
        if (export != null) Files.writeString(Path.of(export), classpath + "\n", StandardOpenOption.CREATE_NEW);
        String train = System.getProperty("adaptive.erbench.train");
        if (train == null) return;
        Path work = Path.of(System.getProperty("adaptive.erbench.output"));
        String arm = System.getProperty("adaptive.erbench.arm", "shared");
        Files.createDirectories(work.resolve(arm));
        Path warm = work.resolve("maven-warmup.bin");
        try (var out = new DataOutputStream(Files.newOutputStream(warm, StandardOpenOption.CREATE_NEW))) {
            out.writeInt(64); out.writeInt(2);
            for (int i = 0; i < 64; i++) {
                double a = i / 63.0, b = ((17 * i) % 64) / 63.0;
                out.writeDouble(a); out.writeDouble(b); out.writeDouble(a + b);
            }
        }
        List<Path> paths;
        try (var files = Files.list(Path.of(train))) {
            paths = files.filter(p -> p.getFileName().toString().matches("[0-9a-f]{24}\\.bin")).sorted().toList();
        }
        assertTrue(!paths.isEmpty(), "anonymous training matrices required");
        Child child = null;
        int generation = 0;
        try (var rows = Files.newBufferedWriter(work.resolve(arm + ".tsv"), StandardOpenOption.CREATE_NEW)) {
            rows.write("id\ttrain_sha256\tsolver\tstatus\tstartup_seconds\tfit_seconds\texpression\tselected_rank\tranked\tcomplexity\tparameters\tnonportable_candidates\ttermination\tfallback\texit_code\tdiagnostic\n");
            for (var input : paths) {
                double startup = 0;
                if (child == null) {
                    long start = System.nanoTime();
                    child = new Child(classpath, arm, work.resolve(arm), work.resolve("maven-worker-" + (++generation) + ".stderr"));
                    assertEquals("ok", child.request(warm, 120).path("status").asText());
                    Files.delete(work.resolve(arm + "/portfolio/maven-warmup.tsv.gz"));
                    Files.delete(work.resolve(arm + "/trace/maven-warmup.json"));
                    startup = (System.nanoTime() - start) / 1e9;
                }
                String id = input.getFileName().toString().replace(".bin", "");
                String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(input)));
                long start = System.nanoTime();
                JsonNode result;
                try { result = child.request(input, 45); }
                catch (TimeoutException failure) {
                    child.close(); child = null;
                    result = JSON.createObjectNode().put("status", "timeout").put("diagnostic", "45-second process ceiling");
                } catch (java.io.IOException | RuntimeException failure) {
                    result = JSON.createObjectNode().put("status", "error")
                            .put("diagnostic", failure.getClass().getSimpleName() + ": " + failure.getMessage());
                }
                double seconds = (System.nanoTime() - start) / 1e9;
                if (!result.path("status").asText().equals("ok")) {
                    if (child != null) { child.close(); child = null; }
                    for (String suffix : List.of("portfolio/" + id + ".tsv.gz", "trace/" + id + ".json")) {
                        Path partial = work.resolve(arm + "/" + suffix);
                        if (Files.exists(partial)) {
                            Path retained = work.resolve("failed/" + arm + "/" + suffix);
                            Files.createDirectories(retained.getParent());
                            Files.move(partial, retained);
                        }
                    }
                    Path trace = work.resolve(arm + "/trace/" + id + ".json");
                    Files.createDirectories(trace.getParent());
                    Files.writeString(trace, JSON.writeValueAsString(JSON.createObjectNode()
                            .put("id", id).put("solver", arm).put("train_sha256", digest)
                            .put("status", result.path("status").asText())
                            .put("diagnostic", result.path("diagnostic").asText())) + "\n", StandardOpenOption.CREATE_NEW);
                }
                rows.write(String.join("\t", id, digest, arm, result.path("status").asText(),
                        Double.toString(startup), Double.toString(seconds), result.path("expression").asText(),
                        result.path("selected_rank").asText(), result.path("ranked").asText(), result.path("complexity").asText(),
                        result.path("parameters").asText(), result.path("nonportable_candidates").asText(),
                        result.path("termination").asText(), result.path("fallback").asText(), "",
                        result.path("diagnostic").asText().replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')) + "\n");
                rows.flush();
            }
        } finally {
            if (child != null) child.close();
            Files.delete(warm);
        }
    }

    private static final class Child {
        private final Process process;
        private final LinkedBlockingQueue<String> responses = new LinkedBlockingQueue<>();

        Child(String classpath, String arm, Path evidence, Path log) throws Exception {
            process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin/java").toString(),
                    "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp", classpath,
                    AdaptiveErbenchStudy.class.getName(), "fit", arm, evidence.toAbsolutePath().toString())
                    .redirectError(log.toFile()).start();
            Thread.ofPlatform().daemon().start(() -> {
                try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    for (String line; (line = reader.readLine()) != null;) {
                        if (line.startsWith("ERBENCH\t")) responses.add(line.substring(8));
                    }
                } catch (java.io.IOException ignored) { /* Process exit is reported below. */ }
                responses.add("WORKER_EXIT");
            });
            if (!"READY".equals(responses.poll(180, TimeUnit.SECONDS))) {
                close(); throw new IllegalStateException("worker initialization failed");
            }
        }

        JsonNode request(Path input, int seconds) throws Exception {
            process.getOutputStream().write((input.toAbsolutePath() + "\n").getBytes(StandardCharsets.UTF_8));
            process.getOutputStream().flush();
            String value = responses.poll(seconds, TimeUnit.SECONDS);
            if (value == null) throw new TimeoutException();
            if (value.equals("WORKER_EXIT")) return JSON.createObjectNode().put("status", "error").put("diagnostic", "worker exited");
            return JSON.readTree(value);
        }

        void close() throws InterruptedException {
            process.destroyForcibly();
            process.waitFor();
        }
    }
}
