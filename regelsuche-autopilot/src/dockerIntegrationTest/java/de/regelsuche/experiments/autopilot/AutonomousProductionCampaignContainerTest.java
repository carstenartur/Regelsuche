package de.regelsuche.experiments.autopilot;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.startupcheck.OneShotStartupCheckStrategy;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Checkout-local Docker reproduction for the complete Autopilot campaign. */
@Testcontainers
class AutonomousProductionCampaignContainerTest {
    private static final int MAX_CLEANUP_DIAGNOSTIC_LENGTH = 240;
    private static final Path PROJECT_ROOT = Path.of(System.getProperty(
        "regelsuche.projectRoot",
        Path.of("").toAbsolutePath().toString()
    )).toAbsolutePath().normalize();

    @Test
    void runtimeImageReproducesLocalCampaignByteForByte(
        @TempDir Path temporaryDirectory
    ) throws Exception {
        Path localOutput = temporaryDirectory.resolve("local");
        Path containerOutput = temporaryDirectory.resolve("container");
        Path buildContext = createTrackedBuildContext(temporaryDirectory);
        Files.copy(
            buildContext.resolve("Dockerfile.autopilot"),
            buildContext.resolve("Dockerfile"),
            StandardCopyOption.REPLACE_EXISTING);
        Files.createDirectories(containerOutput);
        makeContainerWritable(containerOutput);

        AutonomousProductionCampaignRunner runner =
            new AutonomousProductionCampaignRunner();
        runner.write(localOutput, runner.runPinned(4));

        ImageFromDockerfile image = new ImageFromDockerfile()
            .withFileFromPath(".", buildContext);

        boolean accessRestored;
        try {
            GenericContainer<?> container = new GenericContainer<>(image)
                .withFileSystemBind(
                    containerOutput.toString(),
                    "/output",
                    BindMode.READ_WRITE)
                .withStartupCheckStrategy(
                    new OneShotStartupCheckStrategy()
                        .withTimeout(Duration.ofMinutes(30)))
                .withLogConsumer(frame -> System.err.print(frame.getUtf8String()));
            try {
                container.start();
            } finally {
                container.stop();
            }

            assertTreesEqual(localOutput, containerOutput);
            CampaignSchemaControls.verify(buildContext, localOutput);

            Path hostComparison = temporaryDirectory.resolve("host-comparison.json");
            Path imageComparison = temporaryDirectory.resolve("image-comparison.json");
            CampaignControllerComparison.write(hostComparison);
            try (var comparison = new GenericContainer<>(image)
                    .withCommand("--compare-controllers", "/tmp/matrix.json")
                    .withStartupCheckStrategy(new OneShotStartupCheckStrategy()
                        .withTimeout(Duration.ofMinutes(30)))
                    .withLogConsumer(frame -> System.err.print(frame.getUtf8String()))) {
                comparison.start();
                comparison.copyFileFromContainer("/tmp/matrix.json", imageComparison.toString());
            }
            assertArrayEquals(Files.readAllBytes(hostComparison), Files.readAllBytes(imageComparison),
                "controller comparison differs between host and production image");
        } finally {
            accessRestored = restoreContainerTreeAccessBestEffort(image, containerOutput);
        }
        // Do not hide a campaign failure with a secondary cleanup failure, but
        // a successful parity test must also leave its output removable by the host.
        assertTrue(accessRestored, "container output permissions were not restored");
        String exportId = System.getProperty("regelsuche.exportVerifiedCampaign");
        if (exportId != null) {
            exportVerifiedCampaign(localOutput, PROJECT_ROOT, UUID.fromString(exportId));
        }
    }

    @Test
    void verifiedExportCopiesBytesAndRejectsStaleDestinations(@TempDir Path temp) throws Exception {
        Path source = Files.createDirectory(temp.resolve("source"));
        Path manifest = Files.writeString(source.resolve("production-campaign-manifest.json"), "{}");
        Files.writeString(source.resolve("solver-result.json"), "{\"id\":1}");
        UUID id = UUID.randomUUID();
        Path destination = exportVerifiedCampaign(source, temp, id);
        assertTreesEqual(source, destination);
        assertFalse(Files.isSameFile(manifest, destination.resolve(manifest.getFileName())));
        assertThrows(FileAlreadyExistsException.class, () -> exportVerifiedCampaign(source, temp, id));
    }

    private static Path exportVerifiedCampaign(Path localOutput, Path root, UUID id) throws Exception {
        Path parent = root.toRealPath();
        for (String part : List.of("regelsuche-autopilot", "build", "tmp", "autopilot-verified-campaign")) {
            parent = parent.resolve(part);
            if (!Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectory(parent);
            }
        }
        Path destination = Files.createDirectory(parent.resolve(id.toString()));
        for (Path relative : regularFiles(localOutput)) {
            Files.copy(localOutput.resolve(relative), destination.resolve(relative),
                LinkOption.NOFOLLOW_LINKS);
        }
        return destination;
    }

    private static void makeContainerWritable(Path directory) throws Exception {
        PosixFileAttributeView posix = Files.getFileAttributeView(
            directory, PosixFileAttributeView.class);
        if (posix != null) {
            posix.setPermissions(PosixFilePermissions.fromString("rwxrwxrwx"));
            return;
        }

        File file = directory.toFile();
        assertTrue(file.setReadable(true, false),
            () -> "could not make bind mount readable: " + directory);
        assertTrue(file.setWritable(true, false),
            () -> "could not make bind mount writable: " + directory);
        assertTrue(file.setExecutable(true, false),
            () -> "could not make bind mount searchable: " + directory);
    }

    private static boolean restoreContainerTreeAccessBestEffort(
        ImageFromDockerfile image,
        Path directory
    ) {
        GenericContainer<?> cleanup = new GenericContainer<>(image)
            .withFileSystemBind(directory.toString(), "/output", BindMode.READ_WRITE)
            .withCreateContainerCmdModifier(command -> {
                command.withEntrypoint("/bin/sh", "-c");
                // The bind mount itself belongs to the host, not runtime UID 10001.
                // Only its generated children need their access restored.
                command.withCmd("find /output -mindepth 1 -maxdepth 1 -exec chmod -R a+rwX {} +");
            })
            .withStartupCheckStrategy(
                new OneShotStartupCheckStrategy().withTimeout(Duration.ofMinutes(2)))
            .withLogConsumer(frame -> System.err.print(frame.getUtf8String()));
        boolean restored = false;
        try {
            cleanup.start();
            restored = true;
        } catch (RuntimeException failure) {
            logCleanupFailure("start permission-restoration container", failure);
        } finally {
            try {
                cleanup.stop();
            } catch (RuntimeException failure) {
                logCleanupFailure("stop permission-restoration container", failure);
                restored = false;
            }
        }
        return restored;
    }

    private static void logCleanupFailure(
        String operation,
        RuntimeException failure
    ) {
        System.err.println(cleanupFailureSummary(operation, failure));
    }

    static String cleanupFailureSummary(
        String operation,
        RuntimeException failure
    ) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable rootCause = failure;
        seen.add(rootCause);
        while (rootCause.getCause() != null
                && seen.add(rootCause.getCause())) {
            rootCause = rootCause.getCause();
        }

        String detail = rootCause.getMessage();
        if (detail == null || detail.isBlank()) {
            detail = failure.getMessage();
        }
        if (detail == null || detail.isBlank()) {
            detail = "no diagnostic message";
        }
        detail = detail.replace('\r', ' ').replace('\n', ' ').trim();
        if (detail.length() > MAX_CLEANUP_DIAGNOSTIC_LENGTH) {
            detail = detail.substring(0, MAX_CLEANUP_DIAGNOSTIC_LENGTH - 3)
                + "...";
        }

        return "Autopilot Testcontainers cleanup could not " + operation
            + " [" + rootCause.getClass().getSimpleName() + "]: " + detail;
    }

    private static Path createTrackedBuildContext(Path temporaryDirectory)
            throws Exception {
        Process process = new ProcessBuilder(
            "git", "-C", PROJECT_ROOT.toString(), "ls-files", "-z")
            .redirectErrorStream(true)
            .start();
        byte[] output = process.getInputStream().readAllBytes();
        int exitCode = process.waitFor();
        assertEquals(
            0,
            exitCode,
            () -> "git ls-files failed: "
                + new String(output, StandardCharsets.UTF_8));

        Path context = temporaryDirectory.resolve("docker-context");
        Files.createDirectories(context);
        for (String trackedPath : new String(output, StandardCharsets.UTF_8)
                .split("\u0000")) {
            if (trackedPath.isEmpty()) {
                continue;
            }
            Path relative = Path.of(trackedPath).normalize();
            assertTrue(!relative.isAbsolute() && !relative.startsWith(".."), trackedPath);
            Path source = PROJECT_ROOT.resolve(relative).normalize();
            Path target = context.resolve(relative).normalize();
            assertTrue(source.startsWith(PROJECT_ROOT), source.toString());
            assertTrue(target.startsWith(context), target.toString());
            Files.createDirectories(target.getParent());
            Files.copy(
                source,
                target,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.COPY_ATTRIBUTES);
        }
        return context;
    }

    private static void assertTreesEqual(Path expectedRoot, Path actualRoot)
            throws Exception {
        List<Path> expected = regularFiles(expectedRoot);
        List<Path> actual = regularFiles(actualRoot);
        assertEquals(expected, actual, "campaign file tree differs");
        for (Path relative : expected) {
            assertArrayEquals(
                Files.readAllBytes(expectedRoot.resolve(relative)),
                Files.readAllBytes(actualRoot.resolve(relative)),
                relative.toString());
        }
    }

    private static List<Path> regularFiles(Path root) throws Exception {
        try (var paths = Files.walk(root)) {
            return paths
                .filter(Files::isRegularFile)
                .map(root::relativize)
                .sorted(Comparator.comparing(Path::toString))
                .toList();
        }
    }
}
