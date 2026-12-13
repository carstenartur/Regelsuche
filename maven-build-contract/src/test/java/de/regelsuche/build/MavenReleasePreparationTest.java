package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

class MavenReleasePreparationTest {
    @Test void refusesPublicationUntilBothPreparedCommitsAreOnMain(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("repository");
        MavenReleaseMetadataTransitionTest.fixture(root);
        Files.writeString(root.resolve(".gitignore"), "target/\nrelease.properties\n");
        try (var git = Git.init().setDirectory(root.toFile()).setInitialBranch("preparation").call()) {
            var source = commit(git, "qualified source");
            Path output = Files.createDirectories(root.resolve("target/preparation"));
            Path qualification = output.resolve("qualification.json");
            Files.writeString(qualification, "{\"mode\":\"authenticated-main-ci\",\"sourceRevision\":\"" + source.name()
                + "\",\"sourceTree\":\"" + source.getTree().name() + "\",\"runId\":42}");
            MavenReleaseMetadataTransitionTest.mavenThenMetadata(root, "9.8.7", LocalDate.parse("2026-12-13"));
            var release = commit(git, "release");
            git.tag().setName("v9.8.7").setAnnotated(false).call();
            MavenReleaseMetadataTransitionTest.mavenThenMetadata(root, "9.9.0-SNAPSHOT", null);
            var development = commit(git, "development");
            Path descriptor = output.resolve("release.properties");
            Files.writeString(descriptor, "completedPhase=end-release\nscm.tag=v9.8.7\npushChanges=false\n"
                + "project.rel.io.github.carstenartur\\:regelsuche-parent=9.8.7\n"
                + "project.dev.io.github.carstenartur\\:regelsuche-parent=9.9.0-SNAPSHOT\n");
            var manifest = ReleasePreparation.record(root, source.name(), "9.8.7", "9.9.0-SNAPSHOT", qualification, descriptor);
            Files.writeString(output.resolve("preparation.json"), manifest.toString());
            var main = git.getRepository().updateRef("refs/remotes/origin/main");
            main.setNewObjectId(source); main.update();
            assertThrows(IllegalArgumentException.class, () -> ReleasePreparation.verifyForPerform(root, output, "9.8.7"));
            main.setNewObjectId(development); main.update();
            assertDoesNotThrow(() -> ReleasePreparation.verifyForPerform(root, output, "9.8.7"));
            assertThrows(IllegalArgumentException.class, () -> ReleasePreparation.verifyForPerform(root, output, "9.8.8"));
            Files.writeString(qualification, "{}");
            assertThrows(IllegalArgumentException.class, () -> ReleasePreparation.verifyForPerform(root, output, "9.8.7"));
            assertEquals(release, git.getRepository().resolve("v9.8.7^{commit}"));
        }
    }

    @Test void rejectsFunctionalSourceChangesHiddenInPreparation(@TempDir Path root) throws Exception {
        MavenReleaseMetadataTransitionTest.fixture(root);
        Files.writeString(root.resolve(".gitignore"), "target/\n");
        try (var git = Git.init().setDirectory(root.toFile()).call()) {
            var source = commit(git, "source");
            MavenReleaseMetadataTransitionTest.mavenThenMetadata(root, "9.8.7", LocalDate.parse("2026-12-13"));
            Files.writeString(root.resolve("unexpected.java"), "class Unexpected {}\n");
            var release = commit(git, "tampered release");
            MavenReleaseMetadataTransitionTest.mavenThenMetadata(root, "9.9.0-SNAPSHOT", null);
            var development = commit(git, "next");
            assertThrows(IllegalArgumentException.class, () -> ReleasePreparation.verifyChain(root,
                git.getRepository(), source, release, development, "9.8.7", "9.9.0-SNAPSHOT"));
        }
    }

    @Test @EnabledIfSystemProperty(named = "regelsuche.releasePreparation.operation", matches = "resolve|record|verify")
    void configuredPreparation() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        String operation = System.getProperty("regelsuche.releasePreparation.operation");
        String version = System.getProperty("regelsuche.releasePreparation.version", "");
        Path output = root.resolve("target/release-preparation");
        if (operation.equals("resolve")) {
            String current = ReleaseMetadata.version(root);
            assertTrue(current.endsWith("-SNAPSHOT"), "prepare requires a development POM");
            version = current.substring(0, current.length() - "-SNAPSHOT".length());
            String next = System.getProperty("regelsuche.releasePreparation.next", "").trim();
            var numbers = java.util.Arrays.stream(version.split("\\.")).map(Integer::parseInt).toList();
            if (next.isEmpty()) next = switch (System.getProperty("regelsuche.releasePreparation.increment", "patch")) {
                case "patch" -> numbers.get(0) + "." + numbers.get(1) + "." + (numbers.get(2) + 1) + "-SNAPSHOT";
                case "minor" -> numbers.get(0) + "." + (numbers.get(1) + 1) + ".0-SNAPSHOT";
                case "major" -> (numbers.get(0) + 1) + ".0.0-SNAPSHOT";
                default -> throw new IllegalArgumentException("unknown next version increment");
            };
            assertTrue(next.matches("[0-9]+\\.[0-9]+\\.[0-9]+-SNAPSHOT"), "invalid next version");
            var newer = java.util.Arrays.stream(next.replace("-SNAPSHOT", "").split("\\.")).map(Integer::parseInt).toList();
            assertTrue(java.util.Comparator.<java.util.List<Integer>, Integer>comparing(v -> v.get(0))
                .thenComparing(v -> v.get(1)).thenComparing(v -> v.get(2)).compare(newer, numbers) > 0, "next version must be newer");
            ReleaseMetadata.verify(root, current);
            step("version", version); step("next", next); step("tag", "v" + version);
        } else if (operation.equals("record")) {
            Files.createDirectories(output);
            Files.copy(root.resolve("release.properties"), output.resolve("release.properties"));
            Files.copy(root.resolve("build/reports/release-ci-qualification/qualification.json"), output.resolve("qualification.json"));
            var manifest = ReleasePreparation.record(root, System.getProperty("regelsuche.releasePreparation.source"), version,
                System.getProperty("regelsuche.releasePreparation.next"), output.resolve("qualification.json"), output.resolve("release.properties"));
            Files.writeString(output.resolve("preparation.json"), manifest.toPrettyString() + "\n");
            step("release_commit", manifest.path("releaseRevision").asText());
            step("development_commit", manifest.path("developmentRevision").asText());
        } else {
            ReleasePreparation.verifyForPerform(root, output, version);
            var manifest = ReleaseCiQualification.JSON.readTree(output.resolve("preparation.json").toFile());
            step("source_commit", manifest.path("sourceRevision").asText());
            step("release_commit", manifest.path("releaseRevision").asText());
            step("development_commit", manifest.path("developmentRevision").asText());
            step("next", manifest.path("nextVersion").asText());
        }
    }

    private static void step(String key, String value) throws Exception {
        assertFalse(value.contains("\n") || value.contains("\r"));
        Files.writeString(Path.of(System.getenv("GITHUB_OUTPUT")), key + "=" + value + "\n", StandardOpenOption.APPEND);
    }
    private static org.eclipse.jgit.revwalk.RevCommit commit(Git git, String message) throws Exception {
        git.add().addFilepattern(".").call();
        return git.commit().setAuthor("Release fixture", "fixture@example.invalid")
            .setCommitter("Release fixture", "fixture@example.invalid").setSign(false).setMessage(message).call();
    }
}
