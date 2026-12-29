package de.regelsuche.discovery.representation;

import static de.regelsuche.discovery.representation.RepresentationDiscoveryRunContractSupport.requireSha256;
import static de.regelsuche.discovery.representation.TargetFreeHeldOutContainerReproductionVerifier.*;
import static de.regelsuche.discovery.representation.TargetFreeHeldOutMatrixRunner.canonical;
import static de.regelsuche.discovery.representation.TargetFreeRepresentationEvaluationPlan.sha256;

import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import de.regelsuche.util.AtomicJsonFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** Maven receipt v2. The matrix and its three canonical codecs are deliberately unchanged. */
final class MavenHeldOutReceipt {
    static final String VERSION = "regelsuche.target-free-held-out-container-reproduction/v2";
    static final String SCHEMA_FILE = "docs/schemas/regelsuche-target-free-held-out-container-reproduction-v2.schema.json";
    static final String DEFINITION = "reproduction/environments/v5/Dockerfile.reproduction";
    static final String ENVIRONMENT = "reproduction/environments/v5/environment.json";
    static final String IMAGE_FILE = "container-image-id.txt";
    static final String MANIFEST = "reproduction-manifest.json";
    private static final String ENVIRONMENT_HASH =
        "sha256:7818927ceebe14ae25177e0c1fc5abcb8e97bcc4522d0823c618f208761b8969";
    private static final String SCHEMA_HASH =
        "sha256:8daa45c6851ce28a53dc918b91ffcd68244e7636f0d838bf7f862973565aa268";
    private static final JsonMapper JSON = new JsonMapper();

    private MavenHeldOutReceipt() {}

    private static byte[] read(Path file) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Expected a regular evidence file " + file);
        }
        return Files.readAllBytes(file);
    }

    private static byte[] pinned(Path file, String expected) throws IOException {
        byte[] bytes = read(file);
        if (!expected.equals(sha256(bytes))) {
            throw new IllegalArgumentException("Frozen reproduction input changed " + file);
        }
        return bytes;
    }

    static void requireEnvironment(Path root) throws IOException {
        var descriptor = JSON.readTree(pinned(root.resolve(ENVIRONMENT), ENVIRONMENT_HASH));
        pinned(root.resolve(DEFINITION), descriptor.required("containerDefinitionSha256").asString());
        pinned(root.resolve(SCHEMA_FILE), SCHEMA_HASH);
    }

    static String imageId(Path directory) throws IOException {
        byte[] bytes = read(directory.resolve(IMAGE_FILE));
        return requireSha256(new String(bytes, java.nio.charset.StandardCharsets.UTF_8).strip(), "built image ID");
    }

    private static Map<String, String> container(Path root, String id) throws IOException {
        var env = JSON.readTree(pinned(root.resolve(ENVIRONMENT), ENVIRONMENT_HASH));
        String digest = env.required("containerDefinitionSha256").asString();
        pinned(root.resolve(DEFINITION), digest);
        String image = env.required("javaImage").asString();
        return Map.ofEntries(
            Map.entry("definitionPath", DEFINITION),
            Map.entry("definitionSha256", digest),
            Map.entry("baseImage", image),
            Map.entry("baseImageDigest", image.substring(image.indexOf('@') + 1)),
            Map.entry("builtImageId", id),
            Map.entry("platform", PLATFORM),
            Map.entry("runtimeUser", env.required("runtimeUser").asString()),
            Map.entry("buildNetworkPolicy", env.required("buildNetworkPolicy").asString()),
            Map.entry("evaluatedRunNetworkPolicy", env.required("evaluatedRunNetworkPolicy").asString()),
            Map.entry("environmentResource", ENVIRONMENT),
            Map.entry("environmentSha256", ENVIRONMENT_HASH),
            Map.entry("mavenDistribution", env.required("mavenDistribution").asString()),
            Map.entry("mavenDistributionSha512", env.required("mavenDistributionSha512").asString()),
            Map.entry("runner", TargetFreeHeldOutMatrixRunner.class.getName()));
    }

    /** Reconstruct the expected receipt from the original evidence, never from fields in an old receipt. */
    static String expected(Path root, Path report, String revision, String inspectedImage) throws IOException {
        String id = imageId(report);
        if (!id.equals(inspectedImage)) throw new IllegalArgumentException("Image ID changed after inspection");
        var identity = container(root, id);
        var schema = JSON.readTree(pinned(root.resolve(SCHEMA_FILE), SCHEMA_HASH));
        var verified = verifyMatrix(revision, report.resolve("host-a"), report.resolve("host-b"),
            report.resolve("container"));
        var hash = verified.artifactSetHash();
        var content = Map.ofEntries(
            Map.entry("schema", VERSION),
            Map.entry("evidenceStatus", EVIDENCE_STATUS),
            Map.entry("repository", "carstenartur/Regelsuche"),
            Map.entry("repositoryRevision", revision),
            Map.entry("matrix", verified.matrix()),
            Map.entry("container", identity),
            Map.entry("schemaResource", SCHEMA_FILE),
            Map.entry("schemaSha256", SCHEMA_HASH),
            Map.entry("artifactSetHash", hash),
            Map.entry("runs", List.of(new RunIdentity("HOST_A", "CHECKOUT_JVM", hash),
                new RunIdentity("HOST_B", "CHECKOUT_JVM", hash),
                new RunIdentity("PINNED_CONTAINER", "DIGEST_PINNED_LINUX_CONTAINER", hash))),
            Map.entry("artifacts", verified.artifacts()),
            Map.entry("comparison", new Comparison("BYTE_IDENTICAL", "BYTE_IDENTICAL", EXPECTED_FILES)),
            Map.entry("claimBoundary", CLAIM_BOUNDARY));
        String canonical = canonical(Map.of("content", content, "contentHash", KnownStructureCatalog.sha256(canonical(content))));
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
            builder -> builder.schemaLoader(loader -> loader.fetchRemoteResources(false)));
        var contract = registry.getSchema(SchemaLocation.of("https://regelsuche.invalid/held-out-v2/"), schema);
        var errors = contract.validate(JSON.readTree(canonical));
        if (!errors.isEmpty()) throw new IllegalArgumentException("Invalid held-out receipt " + errors.getFirst());
        return canonical;
    }

    static void write(Path root, Path report, String revision, String inspectedImage) throws IOException {
        String value = expected(root, report, revision, inspectedImage);
        Path output = report.resolve(MANIFEST);
        AtomicJsonFile.writeUtf8(output, value);
        requireReceipt(report, value);
    }

    static void requireReceipt(Path report, String expected) throws IOException {
        if (!java.util.Arrays.equals(read(report.resolve(MANIFEST)), expected.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Held-out receipt is not the verified canonical document");
        }
    }
}
