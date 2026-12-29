package de.regelsuche.quality.aggregate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Compares two complete, separately generated domain-qualification trees. */
final class MavenDomainQualificationReplay {
    private MavenDomainQualificationReplay() { }

    static void generate(Class<?> entryPoint, Path output, Path log, Duration timeout)
            throws IOException, InterruptedException {
        Files.createDirectory(output);
        Files.createFile(log);
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-cp", classpath, entryPoint.getName(), output.toAbsolutePath().toString())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new IOException("Domain qualification process timed out: " + log);
            }
            if (process.exitValue() != 0) {
                throw new IOException("Domain qualification process failed (" + process.exitValue() + "): " + log);
            }
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    static int requireIdentical(Path first, Path second) throws IOException {
        List<Path> paths = inventory(first);
        if (Files.isSameFile(first, second) || !paths.equals(inventory(second))) {
            throw new IOException("Domain qualification replay roots or inventories differ");
        }
        int files = 0;
        for (Path relative : paths) {
            if (compareMember(first.resolve(relative), second.resolve(relative))) files++;
        }
        if (files == 0) throw new IOException("Empty domain qualification replay");
        requireIndependentFiles(first, second, paths);
        return files;
    }

    private static void requireIndependentFiles(Path first, Path second, List<Path> paths)
            throws IOException {
        List<Path> members = paths.stream()
            .filter(relative -> Files.isRegularFile(first.resolve(relative), LinkOption.NOFOLLOW_LINKS))
            .toList();
        // Both inventories contain the same regular-file paths. Compare across all names,
        // not just matching names: a hard link can also alias a differently named report.
        for (Path left : members) {
            for (Path right : members) {
                if (Files.isSameFile(first.resolve(left), second.resolve(right))) {
                    throw new IOException("Domain qualification replay shares a file: " + left + " / " + right);
                }
            }
        }
    }

    private static List<Path> inventory(Path root) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Missing or unsafe domain qualification root: " + root);
        }
        try (var paths = Files.walk(root)) {
            return paths.map(root::relativize).sorted().toList();
        }
    }

    private static boolean compareMember(Path first, Path second) throws IOException {
        if (Files.isDirectory(first, LinkOption.NOFOLLOW_LINKS)
                && Files.isDirectory(second, LinkOption.NOFOLLOW_LINKS)) return false;
        if (!Files.isRegularFile(first, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(second, LinkOption.NOFOLLOW_LINKS)
                || Files.mismatch(first, second) != -1) {
            throw new IOException("Domain qualification replay member differs or is unsafe: " + first);
        }
        return true;
    }
}
