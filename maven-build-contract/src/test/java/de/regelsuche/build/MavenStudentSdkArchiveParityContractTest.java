package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Compare every delivered member without installing or consuming the fixture SDK. */
class MavenStudentSdkArchiveParityContractTest {
    @Test
    void nativeAndPythonPackagersDeliverIdenticalMemberBytesAndMetadata(@TempDir Path temp) throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        String python = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("windows")
            ? "python" : "python3";
        for (String version : List.of("0.5.4", "0.5.4-SNAPSHOT")) {
            Path work = Files.createDirectory(temp.resolve(version));
            Path repository = MavenStudentSdkArchiveTest.fixture(root, work, version);
            Path nativeArchive = work.resolve("native.zip");
            Path pythonArchive = work.resolve("python.zip");
            StudentSdkArchive.create(root, repository, version, nativeArchive);
            Path log = work.resolve("python-package.log");
            var process = new ProcessBuilder(python, "-B", "scripts/package-student-sdk.py",
                "--root", root.toString(), "--repository", repository.toString(), "--version", version,
                "--output", pythonArchive.toString()).directory(root.toFile()).redirectErrorStream(true)
                .redirectOutput(log.toFile()).start();
            try {
                assertTrue(process.waitFor(30, TimeUnit.SECONDS), "Python fixture packaging timed out");
                assertEquals(0, process.exitValue(), "Python fixture packaging failed: " + Files.readString(log));
            } finally {
                if (process.isAlive()) process.destroyForcibly();
            }
            try (var expected = ZipFile.builder().setPath(pythonArchive).get();
                    var actual = ZipFile.builder().setPath(nativeArchive).get()) {
                var wanted = expected.getEntriesInPhysicalOrder();
                var found = actual.getEntriesInPhysicalOrder();
                assertNotNull(actual.getEntry("regelsuche-sdk-" + version + "/README.md"));
                while (wanted.hasMoreElements()) {
                    var left = wanted.nextElement();
                    assertTrue(found.hasMoreElements(), "missing native archive member " + left.getName());
                    var right = found.nextElement();
                    assertEquals(left.getName(), right.getName(), "archive inventory and order");
                    assertEquals(left.getTimeLocal(), right.getTimeLocal(), left.getName());
                    assertEquals(left.getPlatform(), right.getPlatform(), left.getName());
                    assertEquals(left.getUnixMode(), right.getUnixMode(), left.getName());
                    assertEquals(left.getMethod(), right.getMethod(), left.getName());
                    assertArrayEquals(expected.getInputStream(left).readAllBytes(), actual.getInputStream(right).readAllBytes(),
                        left.getName() + " differs between the Python and native packagers");
                }
                assertFalse(found.hasMoreElements(), "native archive has extra members");
            }
        }
    }
}
