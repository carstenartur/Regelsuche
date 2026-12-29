package de.regelsuche.discovery.representation;

import static de.regelsuche.discovery.representation.MavenHeldOutReceipt.*;
import static de.regelsuche.discovery.representation.MavenHeldOutReproductionIT.*;
import static de.regelsuche.discovery.representation.TargetFreeHeldOutContainerReproductionVerifier.EXPECTED_FILES;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

class MavenHeldOutReceiptTest {
    private static final String REVISION = "413d4a88cfd8a5a43d0bfb7655999cd9d49b5c64";
    private static final String ID = "sha256:" + "1".repeat(64);
    private static final Path ROOT = Path.of(System.getProperty("regelsuche.repositoryRoot", ".."));

    @Test
    void checksRevisionImagePlatformUserAndRuntimeIsolation() {
        requireRevision(REVISION, REVISION);
        requireRevision(REVISION, null);
        assertThrows(IllegalArgumentException.class, () -> requireRevision("main", null));
        assertThrows(IllegalArgumentException.class, () -> requireRevision(REVISION, "f".repeat(40)));
        String inspection = ID + " linux/amd64 reproducer " + REVISION;
        requireInspection(ID, REVISION, inspection);
        for (String invalid : List.of(inspection.replace(ID, "latest"), inspection.replace("amd64", "arm64"),
                inspection.replace("reproducer", "root"), inspection.replace(REVISION, "a".repeat(40)))) {
            assertThrows(IllegalStateException.class, () -> requireInspection(ID, REVISION, invalid));
        }
        String runtime = ID + " none 10001 java";
        requireOfflineContainer(ID, runtime);
        for (String invalid : List.of(runtime.replace(ID, "latest"), runtime.replace("none", "host"),
                runtime.replace("10001", "0"), runtime.replace("java", "sh"))) {
            assertThrows(IllegalStateException.class, () -> requireOfflineContainer(ID, invalid));
        }
    }

    @Test
    void buildsToAnImageIdFileAndCreatesOnlyAnOfflineRunnerUsingThatId() {
        var context = Path.of("context");
        var iid = Path.of("context image id.txt");
        var build = List.of(buildCommand(context, iid, REVISION));
        assertEquals(iid.toString(), build.get(build.indexOf("--iidfile") + 1));
        assertTrue(build.contains("org.opencontainers.image.revision=" + REVISION));
        assertEquals("independent-reproduction", build.get(build.indexOf("--target") + 1));
        assertEquals(context.toString(), build.getLast());
        var create = List.of(createCommand(ID, REVISION));
        assertEquals(List.of("docker", "create", "--pull", "never", "--network", "none",
            "--platform", "linux/amd64", "--user", "10001", "--entrypoint", "java", ID),
            create.subList(0, create.indexOf(ID) + 1));
        assertEquals(List.of("-cp", "/workspace/regelsuche-release/target/dependency/*",
            TargetFreeHeldOutMatrixRunner.class.getName(), REVISION, "/out"),
            create.subList(create.indexOf("-cp"), create.size()));
    }

    @Test
    void frozenEnvironmentAndSchemaCannotDrift(@TempDir Path temp) throws Exception {
        var files = List.of(DEFINITION, ENVIRONMENT, SCHEMA_FILE);
        for (String path : files) {
            Files.createDirectories(temp.resolve(path).getParent());
            Files.copy(ROOT.resolve(path), temp.resolve(path));
        }
        requireEnvironment(temp);
        for (String path : files) {
            Files.writeString(temp.resolve(path), "changed");
            assertThrows(IllegalArgumentException.class, () -> requireEnvironment(temp));
            Files.write(temp.resolve(path), Files.readAllBytes(ROOT.resolve(path)));
        }
    }

    @Test
    @Timeout(value = 2, unit = TimeUnit.MINUTES)
    void bindsThreeRunsToTheInspectedImageAndRejectsTampering(@TempDir Path report) throws Exception {
        // Verifier fixture only. The product IT executes both JVMs and Docker independently.
        Path source = Files.createDirectory(report.resolve("host-a"));
        Files.writeString(source.resolve(TargetFreeHeldOutMatrixRunner.PLAN_FILE_NAME),
            ReferenceIndependentValidationFixtures.PLAN);
        Files.writeString(source.resolve(TargetFreeHeldOutMatrixRunner.FREEZE_FILE_NAME),
            ReferenceIndependentValidationFixtures.FREEZE);
        Files.writeString(source.resolve(TargetFreeHeldOutMatrixRunner.QUALIFICATION_FILE_NAME),
            ReferenceIndependentValidationFixtures.read("post-freeze-qualification"));
        for (String run : List.of("host-b", "container")) {
            Path target = Files.createDirectory(report.resolve(run));
            for (String file : EXPECTED_FILES) Files.copy(source.resolve(file), target.resolve(file));
        }
        Files.writeString(report.resolve(IMAGE_FILE), ID + "\n");
        assertThrows(IllegalArgumentException.class, () -> requireReceipt(report, "{}"));
        write(ROOT, report, REVISION, ID);
        String canonical = Files.readString(report.resolve(MANIFEST));
        var json = TargetFreeHeldOutMatrixRunner.JSON.readTree(canonical);
        var content = json.required("content");
        assertEquals(VERSION, content.required("schema").asText());
        assertEquals(ID, content.required("container").required("builtImageId").asText());
        assertEquals(144, content.required("matrix").required("configuredRows").asInt());
        assertEquals(3, content.required("artifacts").size());
        assertEquals(3, content.required("runs").size());
        assertFalse(canonical.contains("gradleDistribution"));
        Files.writeString(report.resolve(MANIFEST), canonical + "\n");
        assertThrows(IllegalArgumentException.class, () -> requireReceipt(report, canonical));
        assertThrows(IllegalArgumentException.class, () -> expected(ROOT, report, REVISION, "sha256:" + "e".repeat(64)));
        Files.writeString(report.resolve(IMAGE_FILE), "local:latest");
        assertThrows(IllegalArgumentException.class, () -> imageId(report));
        Files.writeString(report.resolve(IMAGE_FILE), ID);
        Files.writeString(report.resolve("container").resolve(EXPECTED_FILES.getFirst()), "{}");
        assertThrows(IllegalArgumentException.class, () -> expected(ROOT, report, REVISION, ID));
    }
}
