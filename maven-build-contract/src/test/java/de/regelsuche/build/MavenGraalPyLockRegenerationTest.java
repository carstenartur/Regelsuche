package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.directChild;
import static de.regelsuche.build.MavenPomTestSupport.directChildText;
import static de.regelsuche.build.MavenPomTestSupport.parse;
import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.xml.XMLConstants;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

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
    void isolatesOnlyTheUnbuiltJavaCoreDependency() throws Exception {
        Path source = repositoryRoot().resolve(MODULE + "/pom.xml");
        Path candidate = temporary.resolve("pom.xml");
        writeLockProjectPom(source, candidate);

        Element original = parse(source).getDocumentElement();
        Element isolated = parse(candidate).getDocumentElement();
        Element dependencies = directChild(original, "dependencies");
        Element core = findCoreDependency(dependencies);
        dependencies.removeChild(core);
        // Removing the element leaves adjacent whitespace text nodes. The XML
        // round trip coalesces them; normalize both trees without discarding text.
        original.normalize();
        isolated.normalize();
        // All other declarations, including the parent, plugin and package pins,
        // are copied from the real module rather than maintained as a second configuration.
        assertTrue(original.isEqualNode(isolated),
            "only the unbuilt Java core dependency may be removed");
        assertThrows(AssertionError.class, () -> writeLockProjectPom(candidate,
            temporary.resolve("invalid.xml")));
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

        // The plugin resolves compile dependencies before locking Python packages.
        // The isolated authority runs before the project's Java core is installed.
        Files.createDirectories(temporary.resolve(MODULE));
        Files.createDirectories(temporary.resolve(".mvn"));
        for (String file : List.of("pom.xml", ".mvn/maven.config")) {
            Files.copy(root.resolve(file), temporary.resolve(file));
        }
        writeLockProjectPom(root.resolve(MODULE + "/pom.xml"),
            temporary.resolve(MODULE + "/pom.xml"));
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

    private static void writeLockProjectPom(Path source, Path target) throws Exception {
        var document = parse(source);
        Element dependencies = directChild(document.getDocumentElement(), "dependencies");
        dependencies.removeChild(findCoreDependency(dependencies));
        TransformerFactory factory = TransformerFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        factory.newTransformer().transform(new DOMSource(document),
            new StreamResult(target.toFile()));
    }

    private static Element findCoreDependency(Element dependencies) {
        assertNotNull(dependencies, "module dependencies");
        Element core = null;
        for (Node node = dependencies.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element dependency
                    && "dependency".equals(dependency.getLocalName())
                    && "io.github.carstenartur".equals(directChildText(dependency, "groupId"))
                    && "regelsuche-core".equals(directChildText(dependency, "artifactId"))) {
                assertTrue(core == null, "duplicate core dependency");
                core = dependency;
            }
        }
        assertNotNull(core, "expected exactly one unbuilt core dependency");
        return core;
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
