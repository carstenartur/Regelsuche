package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Catch README parity drift during fast preflight, without installing or consuming the SDK. */
class MavenStudentSdkArchiveParityContractTest {
    @Test
    void nativeAndPythonPackagersDeliverIdenticalReadmeBytes(@TempDir Path temp) throws Exception {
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
            String readme = "regelsuche-sdk-" + version + "/README.md";
            byte[] expected = OptimizationSdkArchive.readZip(pythonArchive).get(readme);
            byte[] actual = OptimizationSdkArchive.readZip(nativeArchive).get(readme);
            assertNotNull(expected, "Python archive must deliver its README");
            assertNotNull(actual, "Native archive must deliver its README");
            assertArrayEquals(expected, actual, readme + " differs between the Python and native packagers");
        }
    }
}
