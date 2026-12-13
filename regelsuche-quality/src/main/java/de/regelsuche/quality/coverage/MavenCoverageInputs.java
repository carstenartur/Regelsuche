package de.regelsuche.quality.coverage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;

/** Retains the exact Maven classes, sources and execution data used by JaCoCo. */
public final class MavenCoverageInputs {
    private MavenCoverageInputs() { }

    public static void retain(Path root) throws IOException {
        var policy = CoverageRegression.COVERAGE_JSON.readTree(
            root.resolve("config/quality/coverage-policy.json").toFile());
        for (var entry : policy.required("modules").properties()) {
            String module = entry.getKey();
            if (!JacocoAggregateReport.validModuleName(module)) throw new IOException("Invalid coverage module: " + module);
            Path project = root.resolve(module);
            Path inputs = project.resolve("target/site/jacoco/inputs");
            if (Files.exists(inputs, LinkOption.NOFOLLOW_LINKS)) {
                try (var paths = Files.walk(inputs)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
            copyTree(project.resolve("target/classes"), inputs.resolve("classes"), ".class");
            copyTree(project.resolve("src/main/java"), inputs.resolve("sources"), ".java");
            Path execution = project.resolve("target/jacoco.exec");
            if (!Files.isRegularFile(execution, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Missing Maven execution data: " + execution);
            }
            Path retained = inputs.resolve("execution-data/jacoco.exec");
            Files.createDirectories(retained.getParent());
            Files.copy(execution, retained, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void copyTree(Path source, Path target, String suffix) throws IOException {
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing Maven coverage input: " + source);
        Files.createDirectories(target);
        try (var files = Files.walk(source)) {
            var selected = files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    && path.getFileName().toString().endsWith(suffix)).toList();
            if (selected.isEmpty()) throw new IOException("Empty Maven coverage input: " + source);
            for (Path file : selected) {
                Path copy = target.resolve(source.relativize(file));
                Files.createDirectories(copy.getParent());
                Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
