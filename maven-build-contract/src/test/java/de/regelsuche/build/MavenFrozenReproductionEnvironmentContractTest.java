package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Maintenance ownership must not rewrite a retained scientific environment. */
class MavenFrozenReproductionEnvironmentContractTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ObjectMapper YAML = new ObjectMapper(YAMLFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());
    private static final String DEPENDABOT = ".github/dependabot.yml";
    private static final String IMAGE_POLICY = "config/quality/container-image-policy.json";
    private static final String V1_IMAGE = "eclipse-temurin:25.0.3_9-jdk-noble@sha256:"
        + "3eb81ed94d8c1a34422f19f8188548bdf02cae69c91d0328afdbb7abed90f617";
    private static final String INDEPENDENT_V2_DOCKERFILE =
        "reproduction/environments/v2/Dockerfile.reproduction";
    private static final String INDEPENDENT_V3_DOCKERFILE =
        "reproduction/environments/v3/Dockerfile.reproduction";
    private static final String INDEPENDENT_V4_DOCKERFILE =
        "reproduction/environments/v4/Dockerfile.reproduction";
    private static final String V4_DESCRIPTOR = "reproduction/environments/v4/environment.json";
    private static final String INDEPENDENT_V5_DOCKERFILE = "reproduction/environments/v5/Dockerfile.reproduction";
    private static final String V5_IMAGE = "eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:"
        + "e1a6ad3d4280bd8c0e501c240b51c85534caf2322a2ae9156fc64ed263f3892f";
    private static final String WRAPPER_PROPERTIES = "gradle/wrapper/gradle-wrapper.properties";
    private static final String WRAPPER_JAR = "gradle/wrapper/gradle-wrapper.jar";
    private static final Set<String> FROZEN_DOCKERFILES = Set.of(
        "Dockerfile.target-free-held-out-reproduction", "reproduction/Dockerfile.reproduction",
        "Dockerfile.safe-runtime-qualification", INDEPENDENT_V2_DOCKERFILE, INDEPENDENT_V3_DOCKERFILE,
        INDEPENDENT_V4_DOCKERFILE, INDEPENDENT_V5_DOCKERFILE);
    // Original five v1 identities retained at 8afeda1a538c6726b0f6b8a6c8014dfcced0fbe2.
    // Additive public runtime definition/schema retained at fc55f6cffe5d69bd2e517d0e36bdb0d5f5de4812.
    // Future environments add a new version; they never replace these identities.
    private static final Map<String, String> V1_SHA256 = Map.of(
        "Dockerfile.target-free-held-out-reproduction",
        "84bf7e58cc7efe0057bc9eea0fd971dc811dbf52da8d54bd57dfdf40586615e3",
        "reproduction/Dockerfile.reproduction",
        "a7c3724ac5f679be9ae9d90f141da5fe60befd74b768a123d737f0ea56c441cf",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v1.schema.json",
        "e7e353cc1e3ea0996ba4d2e88bdbeb2b6ea123ae8da4bffd7ad209a8741878bd",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v1.schema.json",
        "074943b4dfc5882ff88aec976b2f0018231904d8d9f5256611aa18510de976ea",
        "docs/schemas/regelsuche-target-free-held-out-container-reproduction-v1.schema.json",
        "a7ab72ae66ee96b5f4d98ea71bc0e7bb9b7e20b1a615b107f7157ca0338dcc9a",
        "Dockerfile.safe-runtime-qualification",
        "8313e4e8ccf6f9f59cb4db22a7d7f5b7e44a38ff8292c8718c6c0a52c626b1e7",
        "docs/schemas/regelsuche-safe-runtime-product-qualification-v1.schema.json",
        "d00f99bdda32a1cc32c62a5314252b98021b2632a73b57c62bbc25a3466a80e2");

    private static final Map<String, String> V2_SHA256 = Map.of(
        "reproduction/environments/v2/Dockerfile.reproduction",
        "a6724aeb057058ad36302bffbea5c76005a3a255791f0b46ef9a4caf2c172675",
        "reproduction/environments/v2/environment.json",
        "5bef9ba990903fc48eea7aa18955bc7d87d16c1278712459285a9f4138cab348",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v2.schema.json",
        "03c074c716eeac7602cdd7dbdfe6afb195b4d132df784039cd6a12235c992fc6",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v2.schema.json",
        "b267a2fc555551820163b0e028458532ae2108fff177599bfca3d90c7b2c63cd");

    private static final Map<String, String> V3_SHA256 = Map.of(
        INDEPENDENT_V3_DOCKERFILE,
        "24454356b0b414ce9c26a32fe85d2b4c67e94082353f5cf1ac837abbf82915d0",
        "reproduction/environments/v3/environment.json",
        "a6694702c8abe3d4ff1ac2008c4b2f6bc8dc806e0dc5cfb849d02ae954a83fba",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v3.schema.json",
        "f9babe841151bb0047131ff68fb6947ea0760ba62d3503fc2c4667b80eb85161",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v3.schema.json",
        "871e0d4a948b5e96b407ccef6c1a0a7c5217b75b2ec1a63c686ec667efa76048");

    private static final Map<String, String> V4_SHA256 = Map.of(
        INDEPENDENT_V4_DOCKERFILE,
        "067ac4683481a5301d68082c9ba9dcb91600cd8944afea36b11bd564a7eee3d0",
        "reproduction/environments/v4/environment.json",
        "faf3a9fef42a182fff15a8ea6f7b2e5beaa7d2fbb3272a62c68e62997047d55b",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v4.schema.json",
        "000ac60e2c4d851b387d2b6aa2590ad44b5627f251d5f0ca1de781254ece4458",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v4.schema.json",
        "810b9e604096226f573023db33eb90da59f74ebe9740f8d8ebf9812d7bbfe56f");

    private static final Map<String, String> V5_SHA256 = Map.of(
        INDEPENDENT_V5_DOCKERFILE, "3ffdf36df67dde61e157b7f18a6b67b5ada034e774a72b87844cb6ab8d3d8d4b",
        "reproduction/environments/v5/environment.json", "7818927ceebe14ae25177e0c1fc5abcb8e97bcc4522d0823c618f208761b8969",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v5.schema.json", "defa567cb62a1cce92471f30627218d1f3127631d1c8ff7a5a7be8927f79c957",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v5.schema.json", "16f8cc0800db23f437de30bfdd937d88af175f1c88a4cf8e91521f413e57cb8f");

    @Test
    void repositorySeparatesRoutineImagesFromFrozenV1Evidence() throws IOException {
        var result = evaluate(repositoryRoot());
        assertTrue(result.violations().isEmpty(), result.violations().toString());
        assertEquals(Set.of("Dockerfile", "Dockerfile.autopilot",
            "Dockerfile.external-proofs", "Dockerfile.external-polynomial", "Dockerfile.external-python",
            "Dockerfile.maven-verification", "Dockerfile.maven-public-reproduction",
            "Dockerfile.native-scalar", "Dockerfile.proof", "Dockerfile.visual-regression"),
            result.routineDockerfiles());
    }

    @Test
    void historicalGradleWrapperMatchesFrozenV4EnvironmentBeforeArchiveVerification() throws IOException {
        Path root = repositoryRoot();
        Path fixture = root.resolve(FrozenV4WrapperInventory.DIRECTORY);
        var inventory = FrozenV4WrapperInventory.violations(fixture);
        assertTrue(inventory.isEmpty(), inventory.toString());
        var violations = wrapperViolations(root, fixture);
        assertTrue(violations.isEmpty(), violations.toString());
    }

    @Test
    void currentCheckoutAcceptsOnlyAnAbsentOrCompletePinnedWrapper() throws IOException {
        var violations = checkoutWrapperViolations(repositoryRoot());
        assertTrue(violations.isEmpty(), violations.toString());
    }

    private static List<String> checkoutWrapperViolations(Path checkout) throws IOException {
        if (Files.isSymbolicLink(checkout.resolve("gradle"))
                || Files.isSymbolicLink(checkout.resolve("gradle/wrapper"))) {
            return List.of("unsafe wrapper directory");
        }
        var members = FrozenV4WrapperInventory.SHA256.keySet();
        if (members.stream().allMatch(name -> Files.notExists(checkout.resolve(name), LinkOption.NOFOLLOW_LINKS))) {
            return List.of();
        }
        for (String name : members) {
            Path file = checkout.resolve(name);
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                return List.of("missing or unsafe wrapper member: " + name);
            }
            // Only the checkout can have Git's Windows line endings. The frozen
            // archive inventory always checks the original Git blob bytes.
            byte[] bytes = Files.readAllBytes(file);
            if (name.equals("gradlew.bat") || name.equals(WRAPPER_PROPERTIES)) {
                bytes = new String(bytes, java.nio.charset.StandardCharsets.UTF_8)
                    .replace("\r\n", "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            }
            if (!FrozenV4WrapperInventory.SHA256.get(name).equals(sha256(bytes))) {
                return List.of("wrapper bytes differ: " + name);
            }
        }
        return wrapperViolations(repositoryRoot(), checkout);
    }

    @ParameterizedTest
    @ValueSource(strings = {"gradlew", "gradlew.bat", WRAPPER_PROPERTIES, WRAPPER_JAR})
    void optionalCheckoutWrapperIsAllOrNothing(String name, @TempDir Path checkout) throws IOException {
        assertEquals(List.of(), checkoutWrapperViolations(checkout));
        copyFrozenWrapperFixture(checkout);
        Path batch = checkout.resolve("gradlew.bat");
        Files.writeString(batch, Files.readString(batch).replace("\n", "\r\n"));
        assertEquals(List.of(), checkoutWrapperViolations(checkout));
        Path member = checkout.resolve(name);
        Files.write(member, new byte[] {1, 2, 3});
        assertEquals(List.of("wrapper bytes differ: " + name), checkoutWrapperViolations(checkout));
        Files.delete(member);
        assertEquals(List.of("missing or unsafe wrapper member: " + name), checkoutWrapperViolations(checkout));
    }

    @ParameterizedTest
    @ValueSource(strings = {"gradlew", "gradlew.bat", WRAPPER_PROPERTIES, WRAPPER_JAR})
    void frozenWrapperFixtureRejectsByteChangesAndMissingMembers(String relative, @TempDir Path temporary)
            throws IOException {
        Path fixture = copyFrozenWrapperFixture(temporary);
        Path file = fixture.resolve(relative);
        Files.write(file, new byte[] {1, 2, 3});
        assertEquals(List.of("v4 wrapper fixture bytes differ: " + relative),
            FrozenV4WrapperInventory.violations(fixture));
        Files.delete(file);
        assertEquals(List.of("v4 wrapper fixture bytes differ: " + relative),
            FrozenV4WrapperInventory.violations(fixture));
    }

    @Test
    void frozenWrapperFixtureRejectsCheckoutConversionAndUnexpectedMembers(@TempDir Path temporary)
            throws IOException {
        Path fixture = copyFrozenWrapperFixture(temporary);
        Path batch = fixture.resolve("gradlew.bat");
        Files.writeString(batch, Files.readString(batch).replace("\n", "\r\n"));
        assertEquals(List.of("v4 wrapper fixture bytes differ: gradlew.bat"),
            FrozenV4WrapperInventory.violations(fixture));
        Files.copy(repositoryRoot().resolve(FrozenV4WrapperInventory.DIRECTORY).resolve("gradlew.bat"),
            batch, StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(fixture.resolve("extra"), "not frozen");
        assertEquals(List.of("unexpected v4 wrapper fixture member: extra"),
            FrozenV4WrapperInventory.violations(fixture));
    }

    private static Path copyFrozenWrapperFixture(Path destination) throws IOException {
        Path source = repositoryRoot().resolve(FrozenV4WrapperInventory.DIRECTORY);
        for (String relative : FrozenV4WrapperInventory.SHA256.keySet()) {
            Path target = destination.resolve(relative);
            Files.createDirectories(target.getParent());
            Files.copy(source.resolve(relative), target);
        }
        assertEquals(List.of(), FrozenV4WrapperInventory.violations(destination));
        return destination;
    }

    @ParameterizedTest
    @ValueSource(strings = {"distributionUrl", "distributionSha256Sum"})
    void changedGradleWrapperPinFailsPreflight(String key, @TempDir Path temporary)
            throws IOException {
        wrapperFixture(temporary);
        Path path = temporary.resolve(WRAPPER_PROPERTIES);
        List<String> lines = Files.readAllLines(path);
        assertTrue(lines.stream().anyMatch(line -> line.startsWith(key + "=")));
        Files.write(path, lines.stream().map(line -> line.startsWith(key + "=")
            ? key + "=unexpected" : line).toList());
        assertEquals(List.of("v4 Gradle wrapper pin differs: " + key), wrapperViolations(temporary));
    }

    @Test
    void changedGradleWrapperJarFailsPreflight(@TempDir Path temporary) throws IOException {
        wrapperFixture(temporary);
        Files.write(temporary.resolve(WRAPPER_JAR), new byte[] {1, 2, 3});
        assertEquals(List.of("v4 Gradle wrapper JAR differs"), wrapperViolations(temporary));
    }

    @Test
    void duplicateGradleWrapperPinFailsPreflight(@TempDir Path temporary) throws IOException {
        wrapperFixture(temporary);
        Path path = temporary.resolve(WRAPPER_PROPERTIES);
        String original = Files.readString(path);
        String repeated = original.lines().filter(line -> line.startsWith("distributionUrl="))
            .findFirst().orElseThrow();
        Files.writeString(path, original + "\n" + repeated + "\n");
        assertEquals(List.of("duplicate Gradle wrapper property: distributionUrl"),
            wrapperViolations(temporary));
    }

    private static void wrapperFixture(Path destination) throws IOException {
        Path root = repositoryRoot();
        for (String relative : List.of(V4_DESCRIPTOR, WRAPPER_PROPERTIES, WRAPPER_JAR)) {
            Path target = destination.resolve(relative);
            Files.createDirectories(target.getParent());
            Path source = relative.equals(V4_DESCRIPTOR) ? root : root.resolve(FrozenV4WrapperInventory.DIRECTORY);
            Files.copy(source.resolve(relative), target);
        }
        assertEquals(List.of(), wrapperViolations(destination));
    }

    private static List<String> wrapperViolations(Path root) throws IOException {
        return wrapperViolations(root, root);
    }

    private static List<String> wrapperViolations(Path root, Path wrapperRoot) throws IOException {
        List<String> violations = new ArrayList<>();
        JsonNode descriptor = JSON.readTree(root.resolve(V4_DESCRIPTOR).toFile());
        Path properties = wrapperRoot.resolve(WRAPPER_PROPERTIES);
        if (!Files.isRegularFile(properties, LinkOption.NOFOLLOW_LINKS)) {
            violations.add("Gradle wrapper properties missing or unsafe");
        } else {
            // Match the independent artifact builder's strict raw-property parser.
            // Properties.load would unescape the URL and silently accept duplicate keys.
            Map<String, String> values = new HashMap<>();
            for (String raw : Files.readAllLines(properties)) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] pair = line.split("=", 2);
                if (pair.length != 2) {
                    violations.add("invalid Gradle wrapper property");
                } else if (values.putIfAbsent(pair[0], pair[1]) != null) {
                    violations.add("duplicate Gradle wrapper property: " + pair[0]);
                }
            }
            String url = descriptor.required("gradleDistributionUrl").asText();
            int colon = url.indexOf(':');
            String escapedUrl = url.substring(0, colon) + "\\:" + url.substring(colon + 1);
            Map<String, String> expected = Map.of("distributionUrl", escapedUrl,
                "distributionSha256Sum", descriptor.required("gradleDistributionSha256").asText());
            for (String key : List.of("distributionUrl", "distributionSha256Sum")) {
                if (!expected.get(key).equals(values.get(key))) {
                    violations.add("v4 Gradle wrapper pin differs: " + key);
                }
            }
        }
        Path jar = wrapperRoot.resolve(WRAPPER_JAR);
        if (!Files.isRegularFile(jar, LinkOption.NOFOLLOW_LINKS)
                || !descriptor.required("gradleWrapperJarSha256").asText()
                    .equals("sha256:" + sha256(Files.readAllBytes(jar)))) {
            violations.add("v4 Gradle wrapper JAR differs");
        }
        return List.copyOf(violations);
    }

    @Test
    void allFrozenMavenStudiesMustPassAlongsideExistingPolynomialGates() throws IOException {
        var jobs = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
        var verification = jobs.required("verification");
        var reject = verification.required("steps").get(0);
        assertEquals("exit 1", reject.required("run").asText());
        for (String id : List.of("typed-external-polynomial-comparison",
                "maven-polynomial-qualification", "maven-native-polynomial-study", "maven-typed-polynomial-study",
                "maven-schema-polynomial-study")) {
            assertTrue(verification.required("needs").valueStream().anyMatch(need -> id.equals(need.asText())), id);
            assertTrue(reject.required("if").asText().contains("needs." + id + ".result != 'success'"), id);
        }
        verifyMavenStudyJob(jobs.required("maven-native-polynomial-study"), "native-polynomial-comparison", "native-polynomial-comparison");
        verifyMavenStudyJob(jobs.required("maven-typed-polynomial-study"), "typed-polynomial-comparison", "typed-external-polynomial-comparison");
        verifyMavenStudyJob(jobs.required("maven-schema-polynomial-study"), "schema-polynomial-comparison", "learned-schema-efficiency-v2");
    }

    @Test
    void publicLifecycleWorkerTracksBuildInputsAndKeepsUnrelatedChangesOut() throws IOException {
        Path root = repositoryRoot();
        String path = ".mvn/public-lifecycle-inputs.txt";
        List<Path> inputs = Files.readAllLines(root.resolve(path)).stream().map(Path::of).toList();
        assertTrue(inputs.stream().allMatch(input -> !input.isAbsolute() && input.equals(input.normalize())
            && !input.startsWith("..") && Files.exists(root.resolve(input))));
        for (String required : List.of(path, ".github/workflows/gradle.yml", ".mvn/maven.config", "pom.xml",
                "regelsuche-learning/pom.xml", "regelsuche-release/pom.xml", "Dockerfile.external-polynomial",
                "regelsuche-sympy-jmh/requirements.txt", "scripts/external_polynomial_comparison/run_recurrence_knowledge.py",
                "scripts/sympy_rule_reference/reference.py", "regelsuche-core/src/main/resources/test-fixture",
                "regelsuche-release/src/maven-test/java/de/regelsuche/release/PolynomialComparisonContainerIT.java")) {
            assertTrue(inputs.stream().anyMatch(Path.of(required)::startsWith), required);
        }
        for (String unrelated : List.of("README.md", "docs/research/notes.md", "app/src/main/java/Example.java",
                "ruleset-unrelated/pom.xml", "scripts/external_polynomial_comparison_notes/example.py")) {
            assertFalse(inputs.stream().anyMatch(Path.of(unrelated)::startsWith), unrelated);
        }

        var steps = YAML.readTree(root.resolve(".github/workflows/gradle.yml").toFile()).required("jobs")
            .required("sympy-runtime-verification").required("steps");
        var run = steps.valueStream().map(step -> step.path("run").asText())
            .filter(command -> command.contains("-Ppublic-lifecycle-comparisons")).findFirst().orElseThrow();
        assertTrue(run.contains("mapfile -t study_inputs < " + path));
        assertTrue(run.contains("git --literal-pathspecs diff --name-only \"$BASE_SHA\" HEAD -- \"${study_inputs[@]}\""));
        var runtime = steps.valueStream().filter(step -> "sympy-runtime-verification".equals(step.path("with").path("name").asText()))
            .findFirst().orElseThrow().required("with");
        // upload-artifact strips the common path prefix. The coverage receiver reads site/jacoco/jacoco.xml.
        assertEquals(List.of("regelsuche-math-sympy/target/reports/sympy-runtime/**",
            "regelsuche-math-sympy/target/site/jacoco/**", "regelsuche-math-sympy/target/failsafe-reports/**"),
            runtime.required("path").asText().lines().toList());
        var studies = steps.valueStream().filter(step -> "public-lifecycle-comparisons".equals(step.path("with").path("name").asText()))
            .findFirst().orElseThrow();
        assertTrue(studies.required("if").asText().contains("steps.public_studies.outputs.selected == 'true'"));
        assertTrue(studies.required("with").required("path").asText().lines()
            .allMatch(pattern -> pattern.startsWith("regelsuche-release/target/")));
        for (String study : List.of("historical-sympy-comparison", "knowledge-lifecycle-improvement"))
            assertTrue(studies.required("with").required("path").asText().contains(study + "/run-*/evidence.tgz"));
        assertEquals("error", studies.required("with").required("if-no-files-found").asText());
    }

    private static void verifyMavenStudyJob(com.fasterxml.jackson.databind.JsonNode study, String profile, String report) {
        assertEquals("github.event_name != 'create'", study.required("if").asText());
        var steps = study.required("steps");
        // The scoped dependency cache brackets the authoritative Maven invocation.
        var producer = steps.required(4);
        assertFalse(producer.has("if") || producer.has("continue-on-error"));
        var run = producer.required("run").asText().strip();
        assertEquals("mvn --batch-mode --no-transfer-progress -P" + profile + " -pl regelsuche-release -am "
            + "-Dregelsuche.skipPolynomialClasspath=false verify", run);
        var retention = steps.required(7);
        assertTrue(retention.required("uses").asText().startsWith("actions/upload-artifact@"));
        assertEquals("${{ always() && !cancelled() }}", retention.required("if").asText());
        assertFalse(retention.has("continue-on-error"));
        var artifact = retention.required("with");
        assertEquals("error", artifact.required("if-no-files-found").asText());
        assertEquals(Set.of("regelsuche-release/target/reports/" + report + "/**",
            "regelsuche-release/target/failsafe-reports/**", "regelsuche-learning/target/surefire-reports/**",
            "regelsuche-search/target/surefire-reports/**"), Set.copyOf(artifact.required("path").asText().lines().toList()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Dockerfile.target-free-held-out-reproduction", "reproduction/Dockerfile.reproduction",
        "Dockerfile.safe-runtime-qualification", INDEPENDENT_V2_DOCKERFILE, INDEPENDENT_V3_DOCKERFILE,
        INDEPENDENT_V4_DOCKERFILE, INDEPENDENT_V5_DOCKERFILE})
    void removingAnyFrozenExclusionFailsClosed(String removed, @TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        ObjectNode config = config(temporary);
        ArrayNode excludes = docker(config).putArray("exclude-paths");
        FROZEN_DOCKERFILES.stream().filter(path -> !path.equals(removed)).sorted().forEach(excludes::add);
        YAML.writeValue(temporary.resolve(DEPENDABOT).toFile(), config);

        assertViolation(temporary, "frozen Docker exclusions");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Dockerfile.target-free-held-out-reproduction", "reproduction/Dockerfile.reproduction",
        "Dockerfile.safe-runtime-qualification"})
    void partialImageAndPolicyUpdateCannotRedefineV1(String changed, @TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        replaceImageAndPolicy(temporary, changed, V1_IMAGE, "example/new-environment:25.0.5");

        assertViolation(temporary, "v1 bytes changed: " + changed);
        assertViolation(temporary, "v1 image policy changed: " + changed);
    }

    @Test
    void updatingAllFrozenImagesTogetherStillCannotRedefineV1(@TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        for (String path : FROZEN_DOCKERFILES) {
            replaceImageAndPolicy(temporary, path, path.equals(INDEPENDENT_V5_DOCKERFILE) ? V5_IMAGE : V1_IMAGE,
                "example/new-environment:25.0.5");
        }

        assertViolation(temporary, "v1 bytes changed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"independent-reproduction-artifact", "independent-reproduction-receipt",
        "target-free-held-out-container-reproduction", "safe-runtime-product-qualification"})
    void evenSemanticallyIdenticalV1SchemaEditsInvalidateTheFrozenBytes(
            String schema, @TempDir Path temporary) throws IOException {
        fixture(temporary);
        String relative = "docs/schemas/regelsuche-" + schema + "-v1.schema.json";
        Path path = temporary.resolve(relative);
        byte[] original = Files.readAllBytes(path);
        Files.writeString(path, Files.readString(path) + "\n");
        assertEquals(JSON.readTree(original), JSON.readTree(path.toFile()));

        assertViolation(temporary, "v1 bytes changed: " + relative);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        INDEPENDENT_V2_DOCKERFILE, "reproduction/environments/v2/environment.json",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v2.schema.json",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v2.schema.json"})
    void v2EnvironmentBytesAreFrozen(String relative, @TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        Path path = temporary.resolve(relative);
        Files.writeString(path, Files.readString(path) + "\n");

        assertViolation(temporary, "v2 bytes changed: " + relative);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        INDEPENDENT_V3_DOCKERFILE, "reproduction/environments/v3/environment.json",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v3.schema.json",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v3.schema.json"})
    void v3EnvironmentBytesAreFrozen(String relative, @TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        Path path = temporary.resolve(relative);
        Files.writeString(path, Files.readString(path) + "\n");

        assertViolation(temporary, "v3 bytes changed: " + relative);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        INDEPENDENT_V4_DOCKERFILE, "reproduction/environments/v4/environment.json",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v4.schema.json",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v4.schema.json"})
    void v4EnvironmentBytesAreFrozen(String relative, @TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        Path path = temporary.resolve(relative);
        Files.writeString(path, Files.readString(path) + "\n");

        assertViolation(temporary, "v4 bytes changed: " + relative);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        INDEPENDENT_V5_DOCKERFILE, "reproduction/environments/v5/environment.json",
        "docs/schemas/regelsuche-independent-reproduction-artifact-v5.schema.json",
        "docs/schemas/regelsuche-independent-reproduction-receipt-v5.schema.json"})
    void v5MavenEnvironmentBytesAreFrozen(String relative, @TempDir Path temporary) throws IOException {
        fixture(temporary);
        Path path = temporary.resolve(relative);
        Files.writeString(path, Files.readString(path) + "\n");
        assertViolation(temporary, "v5 bytes changed: " + relative);
    }

    @ParameterizedTest
    @ValueSource(strings = {"v2", "v3", "v4", "v5"})
    void imageAndPolicyUpdateCannotRedefineVersionedEnvironment(
            String version, @TempDir Path temporary) throws IOException {
        fixture(temporary);
        String relative = "reproduction/environments/" + version + "/Dockerfile.reproduction";
        replaceImageAndPolicy(temporary, relative, version.equals("v5") ? V5_IMAGE : V1_IMAGE, "example/new-environment:25.0.5");

        assertViolation(temporary, version + " bytes changed: " + relative);
        assertViolation(temporary, version + " image policy changed: " + relative);
    }

    @ParameterizedTest
    @ValueSource(strings = {"25.0.4_7", "25.0.5_8"})
    void ordinaryImageAndPolicyUpdatesRemainAllowed(String currentVersion, @TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        String currentImage = "eclipse-temurin:" + currentVersion + "-jdk-noble";
        Files.writeString(temporary.resolve("Dockerfile"), "FROM " + currentImage + "\n");
        ObjectNode policy = (ObjectNode) JSON.readTree(temporary.resolve(IMAGE_POLICY).toFile());
        ((ObjectNode) policy.get("files")).putArray("Dockerfile").add(currentImage);
        JSON.writeValue(temporary.resolve(IMAGE_POLICY).toFile(), policy);
        String beforeUpdate = Files.readString(temporary.resolve("Dockerfile"));
        replaceImageAndPolicy(temporary, "Dockerfile", currentImage,
            "eclipse-temurin:25.0.6_9-jdk-noble");
        assertFalse(Files.readString(temporary.resolve("Dockerfile"))
            .equals(beforeUpdate));

        var result = evaluate(temporary);
        assertTrue(result.violations().isEmpty(), result.violations().toString());
        assertTrue(result.routineDockerfiles().contains("Dockerfile"));
    }

    @Test
    void aSecondDockerJobCannotBypassTheFrozenExclusions(@TempDir Path temporary) throws IOException {
        fixture(temporary);
        ObjectNode config = config(temporary);
        ObjectNode additional = ((ArrayNode) config.get("updates")).addObject();
        additional.put("package-ecosystem", "docker");
        additional.put("directory", "/reproduction");
        additional.putObject("schedule").put("interval", "weekly");
        YAML.writeValue(temporary.resolve(DEPENDABOT).toFile(), config);

        assertViolation(temporary, "one root Docker job");
    }

    @Test
    void blanketTemurinIgnoreCannotDisableOrdinaryImageMaintenance(@TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        ObjectNode config = config(temporary);
        docker(config).putArray("ignore").addObject().put("dependency-name", "eclipse-temurin");
        YAML.writeValue(temporary.resolve(DEPENDABOT).toFile(), config);

        assertViolation(temporary, "routine Temurin updates disabled");
    }

    private static Evaluation evaluate(Path root) throws IOException {
        List<String> violations = new ArrayList<>();
        ObjectNode config = config(root);
        List<JsonNode> dockerJobs = new ArrayList<>();
        config.path("updates").forEach(update -> {
            if ("docker".equals(update.path("package-ecosystem").asText())) dockerJobs.add(update);
        });
        Set<String> exclusions = new TreeSet<>();
        if (dockerJobs.size() != 1 || !"/".equals(dockerJobs.getFirst().path("directory").asText())
                || dockerJobs.getFirst().has("directories")) {
            violations.add("routine ownership requires one root Docker job; review new scopes explicitly");
        } else {
            JsonNode job = dockerJobs.getFirst();
            job.path("exclude-paths").forEach(path -> exclusions.add(path.asText()));
            // Deliberately use literal paths: broader globs could silently suppress ordinary images.
            if (!exclusions.equals(FROZEN_DOCKERFILES)) {
                violations.add("frozen Docker exclusions must cover exactly " + FROZEN_DOCKERFILES);
            }
            if (job.has("allow") || job.has("target-branch")
                    || job.path("open-pull-requests-limit").asInt(5) <= 0) {
                violations.add("routine Docker maintenance restricted or redirected");
            }
            for (JsonNode ignore : job.path("ignore")) {
                String dependency = ignore.path("dependency-name").asText();
                String regex = String.join(".*", Arrays.stream(dependency.split("\\*", -1))
                    .map(Pattern::quote).toList());
                if ("eclipse-temurin".matches(regex)
                        && (!ignore.path("update-types").equals(
                            JSON.createArrayNode().add("version-update:semver-major"))
                            || ignore.has("versions"))) {
                    violations.add("routine Temurin updates disabled by ignore rule");
                }
            }
        }
        JsonNode policy = JSON.readTree(root.resolve(IMAGE_POLICY).toFile()).path("files");
        Set<String> routine = new TreeSet<>();
        policy.fieldNames().forEachRemaining(path -> {
            // The Docker fetcher reads matching files directly in its configured directory.
            if (Path.of(path).getParent() == null && !exclusions.contains(path)) routine.add(path);
        });
        for (String path : FROZEN_DOCKERFILES) {
            String expectedImage = INDEPENDENT_V5_DOCKERFILE.equals(path) ? V5_IMAGE : V1_IMAGE;
            if (!policy.path(path).equals(JSON.createArrayNode().add(expectedImage))) {
                String version = INDEPENDENT_V5_DOCKERFILE.equals(path) ? "v5"
                    : INDEPENDENT_V4_DOCKERFILE.equals(path) ? "v4"
                    : INDEPENDENT_V3_DOCKERFILE.equals(path) ? "v3"
                    : INDEPENDENT_V2_DOCKERFILE.equals(path) ? "v2" : "v1";
                violations.add(version + " image policy changed: " + path);
            }
        }
        checkFrozenBytes(root, V1_SHA256, "v1", violations);
        checkFrozenBytes(root, V2_SHA256, "v2", violations);
        checkFrozenBytes(root, V3_SHA256, "v3", violations);
        checkFrozenBytes(root, V4_SHA256, "v4", violations);
        checkFrozenBytes(root, V5_SHA256, "v5", violations);
        return new Evaluation(Set.copyOf(routine), List.copyOf(violations));
    }

    private static void checkFrozenBytes(
            Path root, Map<String, String> expected, String version, List<String> violations)
            throws IOException {
        for (var entry : expected.entrySet()) {
            Path path = root.resolve(entry.getKey());
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    || !entry.getValue().equals(sha256(Files.readAllBytes(path)))) {
                violations.add(version + " bytes changed: " + entry.getKey());
            }
        }
    }

    private static void fixture(Path destination) throws IOException {
        Path root = repositoryRoot();
        Set<String> paths = new TreeSet<>(V1_SHA256.keySet());
        paths.addAll(V2_SHA256.keySet());
        paths.addAll(V3_SHA256.keySet());
        paths.addAll(V4_SHA256.keySet());
        paths.addAll(V5_SHA256.keySet());
        paths.addAll(List.of(DEPENDABOT, IMAGE_POLICY, "Dockerfile"));
        for (String relative : paths) {
            Path target = destination.resolve(relative);
            Files.createDirectories(target.getParent());
            Files.copy(root.resolve(relative), target, StandardCopyOption.REPLACE_EXISTING);
        }
        // A passing ownership control, independent of whether the checkout has been fixed yet.
        ObjectNode config = config(destination);
        ArrayNode exclusions = docker(config).putArray("exclude-paths");
        FROZEN_DOCKERFILES.stream().sorted().forEach(exclusions::add);
        YAML.writeValue(destination.resolve(DEPENDABOT).toFile(), config);
        assertTrue(evaluate(destination).violations().isEmpty());
    }

    private static void replaceImageAndPolicy(Path root, String path, String oldImage, String newImage)
            throws IOException {
        Path dockerfile = root.resolve(path);
        Files.writeString(dockerfile, Files.readString(dockerfile).replace(oldImage, newImage));
        ObjectNode policy = (ObjectNode) JSON.readTree(root.resolve(IMAGE_POLICY).toFile());
        ArrayNode images = (ArrayNode) policy.path("files").path(path);
        for (int index = 0; index < images.size(); index++) {
            images.set(index, JSON.getNodeFactory().textNode(images.get(index).asText().replace(oldImage, newImage)));
        }
        JSON.writeValue(root.resolve(IMAGE_POLICY).toFile(), policy);
    }

    private static ObjectNode config(Path root) throws IOException {
        return (ObjectNode) YAML.readTree(root.resolve(DEPENDABOT).toFile());
    }

    private static ObjectNode docker(ObjectNode config) {
        for (JsonNode update : config.path("updates")) {
            if ("docker".equals(update.path("package-ecosystem").asText())) return (ObjectNode) update;
        }
        throw new IllegalArgumentException("Docker maintenance job missing");
    }

    private static void assertViolation(Path root, String detail) throws IOException {
        var violations = evaluate(root).violations();
        assertTrue(violations.stream().anyMatch(message -> message.contains(detail)), violations.toString());
    }

    private static String sha256(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Path repositoryRoot() {
        return Path.of(System.getProperty("regelsuche.repositoryRoot")).toAbsolutePath().normalize();
    }

    private record Evaluation(Set<String> routineDockerfiles, List<String> violations) { }
}
