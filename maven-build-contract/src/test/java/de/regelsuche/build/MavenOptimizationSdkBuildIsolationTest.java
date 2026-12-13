package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Exercises the same native Git/Maven tools required by SDK qualification. */
@Tag("sdk-distribution-reproducibility")
@Tag("sdk-distribution-first")
@EnabledIfSystemProperty(named = "regelsuche.sdk.distribution", matches = "true")
class MavenOptimizationSdkBuildIsolationTest {
    @Test
    void nestedCleanCannotDeleteTheCallingReactorsEvidence(@TempDir Path temporary) throws Exception {
        Path source = Files.createDirectory(temporary.resolve("outer-reactor"));
        Path evidence = Files.createDirectory(temporary.resolve("logs"));
        var properties = MavenPomTestSupport.directChild(MavenPomTestSupport.parse(
            MavenPomTestSupport.repositoryRoot().resolve("pom.xml")).getDocumentElement(), "properties");
        String cleanVersion = MavenPomTestSupport.directChildText(properties, "maven.clean.plugin.version");
        Files.writeString(source.resolve("pom.xml"), """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion><groupId>fixture</groupId>
              <artifactId>parent</artifactId><version>1</version><packaging>pom</packaging>
              <modules><module>core</module></modules>
              <build><plugins><plugin><artifactId>maven-clean-plugin</artifactId>
                <version>%s</version></plugin></plugins></build>
            </project>
            """.formatted(cleanVersion));
        Files.createDirectory(source.resolve("core"));
        Files.writeString(source.resolve("core/pom.xml"), """
            <project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
              <parent><groupId>fixture</groupId><artifactId>parent</artifactId><version>1</version></parent>
              <artifactId>core</artifactId><packaging>pom</packaging>
            </project>
            """);
        Files.writeString(source.resolve(".gitignore"), "**/target/\n");
        try (var git = Git.init().setDirectory(source.toFile()).call()) {
            git.add().addFilepattern(".").call();
            var revision = git.commit().setAuthor("Isolation fixture", "fixture@example.invalid")
                .setCommitter("Isolation fixture", "fixture@example.invalid").setSign(false)
                .setMessage("committed source").call();
            var retained = List.of("target/ai-knowledge/index.json",
                "target/reports/quality/supply-chain/dependency-tree.json",
                "core/target/jacoco.exec", "core/target/surefire-reports/TEST-example.xml");
            for (String relative : retained) write(source.resolve(relative), "original " + relative);
            Path checkout = MavenOptimizationSdkDistributionTest.cleanCheckout(source, revision.name(),
                revision.getTree().name(), temporary.resolve("sdk-build"), evidence, "first");
            for (String relative : retained) {
                assertFalse(Files.exists(checkout.resolve(relative)), "ignored reactor output entered the fresh checkout");
                write(checkout.resolve(relative), "nested build output");
            }
            String maven = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("windows") ? "mvn.cmd" : "mvn";
            MavenOptimizationSdkDistributionTest.run(checkout, evidence.resolve("nested-clean.log"), maven,
                "--batch-mode", "--no-transfer-progress", "--offline",
                "-Dmaven.repo.local=" + System.getProperty("regelsuche.mavenLocalRepository"), "clean");
            for (String relative : retained) {
                assertFalse(Files.exists(checkout.resolve(relative)), "nested clean did not remove its own output");
                assertEquals("original " + relative, Files.readString(source.resolve(relative)),
                    "nested clean changed the calling reactor's evidence");
            }
        }
    }

    private static void write(Path file, String text) throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
