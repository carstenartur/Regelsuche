package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Keeps lock regeneration and byte-exact acceptance in the checkout, not CI shell code. */
class MavenGraalPyLockRegenerationTest {
    private static final String MODULE = "regelsuche-math-sympy";
    private static final String LOCK = MODULE + "/graalpy.lock";

    @TempDir
    Path temporary;

    @Test
    void requiresAnActuallyGeneratedByteIdenticalLock() throws IOException {
        Path candidate = temporary.resolve("graalpy.lock");
        byte[] expected = {1, 2, 3};
        assertThrows(AssertionError.class, () -> verifyGenerated(candidate, expected));
        Files.write(candidate, new byte[] {1, 2, 4});
        assertThrows(AssertionError.class, () -> verifyGenerated(candidate, expected));
        Files.write(candidate, expected);
        verifyGenerated(candidate, expected);
    }

    @Test
    void comparesWithExactBaseCommitAndFailsOnMissingBase() throws Exception {
        try (Git git = Git.init().setDirectory(temporary.toFile()).call()) {
            Path lock = temporary.resolve(LOCK);
            Files.createDirectories(lock.getParent());
            Files.write(lock, new byte[] {1, 2, 3});
            git.add().addFilepattern(LOCK).call();
            String base = git.commit().setMessage("Fixture lock")
                .setAuthor("Fixture", "fixture@example.invalid")
                .setCommitter("Fixture", "fixture@example.invalid").call().name();
            assertFalse(changedSinceBase(temporary, base, new byte[] {1, 2, 3}));
            assertTrue(changedSinceBase(temporary, base, new byte[] {1, 2, 4}));
            assertThrows(IOException.class, () -> changedSinceBase(
                temporary, "1111111111111111111111111111111111111111", new byte[] {1}));
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "regelsuche.graalpy.verifyLock", matches = "true")
    void regeneratesChangedLockFromFreshMavenProject() throws Exception {
        Path root = repositoryRoot();
        byte[] expected = Files.readAllBytes(root.resolve(LOCK));
        String base = System.getProperty("regelsuche.graalpy.baseSha", "");
        if (!base.isBlank() && !changedSinceBase(root, base, expected)) {
            return;
        }

        // Copy the actual build descriptors without the lock or any previous virtual environment.
        Files.createDirectories(temporary.resolve(MODULE));
        Files.createDirectories(temporary.resolve(".mvn"));
        for (String file : List.of("pom.xml", MODULE + "/pom.xml", ".mvn/maven.config")) {
            Files.copy(root.resolve(file), temporary.resolve(file));
        }
        Path candidate = temporary.resolve(LOCK);
        assertFalse(Files.exists(candidate), "regeneration must start without a lock");

        boolean windows = System.getProperty("os.name").startsWith("Windows");
        List<String> command = new ArrayList<>();
        if (windows) {
            command.addAll(List.of("cmd.exe", "/c"));
        }
        command.addAll(List.of(windows ? "mvn.cmd" : "mvn", "--batch-mode",
            "--no-transfer-progress", "-f", MODULE + "/pom.xml",
            "org.graalvm.python:graalpy-maven-plugin:lock-packages"));
        String localRepository = System.getProperty("maven.repo.local", "");
        if (!localRepository.isBlank()) {
            command.add("-Dmaven.repo.local=" + localRepository);
        }
        Path log = temporary.resolve("lock-generation.log");
        Process process = new ProcessBuilder(command).directory(temporary.toFile())
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(480, TimeUnit.SECONDS),
                () -> "GraalPy lock regeneration timed out: " + log);
            assertEquals(0, process.exitValue(), () -> readLog(log));
            verifyGenerated(candidate, expected);
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
        assertArrayEquals(expected, Files.readAllBytes(root.resolve(LOCK)),
            "the checkout lock must not be modified");
    }

    private static boolean changedSinceBase(Path root, String base, byte[] current)
            throws IOException {
        try (Repository repository = new FileRepositoryBuilder().findGitDir(root.toFile()).build();
                RevWalk revisions = new RevWalk(repository)) {
            var tree = revisions.parseCommit(ObjectId.fromString(base)).getTree();
            try (TreeWalk entry = TreeWalk.forPath(repository, LOCK, tree)) {
                return entry == null
                    || !Arrays.equals(current, repository.open(entry.getObjectId(0)).getBytes());
            }
        }
    }

    private static void verifyGenerated(Path candidate, byte[] expected) throws IOException {
        assertTrue(Files.isRegularFile(candidate), "Maven did not generate a lock");
        assertArrayEquals(expected, Files.readAllBytes(candidate),
            "regenerated GraalPy lock differs from the checked-in candidate");
    }

    private static String readLog(Path log) {
        try {
            return Files.readString(log);
        } catch (IOException exception) {
            return "Cannot read regeneration log: " + exception.getMessage();
        }
    }
}
