package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Real Apache prepare/perform against a private local repository; never a product build or remote publication. */
class MavenReleasePluginLifecycleTest {
    @Test @EnabledIfSystemProperty(named = "regelsuche.releasePlugin.integration", matches = "true")
    void versionedExtensionBootstrapsBothSidesAndPerformsOnlyTheReleaseTag(@TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.ON_SUCCESS) Path temp) throws Exception {
        Path root = temp.resolve("source");
        Path remote = temp.resolve("remote.git");
        fixture(root, remote);
        try (var git = Git.init().setDirectory(root.toFile()).setInitialBranch("main").call()) {
            var config = git.getRepository().getConfig();
            config.setString("user", null, "name", "Release fixture");
            config.setString("user", null, "email", "fixture@example.invalid");
            config.setString("remote", "origin", "url", remote.toUri().toString());
            config.setString("branch", "main", "remote", "origin");
            config.setString("branch", "main", "merge", "refs/heads/main");
            config.save();
            git.add().addFilepattern(".").call();
            var source = git.commit().setMessage("qualified fixture").call();
            try (var bare = Git.cloneRepository().setURI(root.toUri().toString()).setBare(true).setDirectory(remote.toFile()).call()) {
                assertTrue(bare.getRepository().isBare());
            }
            run(root, temp, "bootstrap-before", "-pl", "maven-build-contract", "-am", "-Dmaven.test.skip=true", "install");
            run(root, temp, "prepare", "-Pfull", "release:prepare", "-DreleaseVersion=91.0.0", "-DdevelopmentVersion=91.0.1-SNAPSHOT",
                "-Dtag=v91.0.0", "-DpushChanges=false", "-Dresume=false", "-DpreparationGoals=validate", "-DcompletionGoals=validate");
            assertPluginRealmVerified(temp, "prepare");
            assertEquals("91.0.1-SNAPSHOT", ReleaseMetadata.version(root));
            assertEquals(3, ReleaseMetadata.verify(root, "91.0.1-SNAPSHOT").size(), "profile-only module must participate");
            var development = git.getRepository().resolve("HEAD");
            var release = git.getRepository().resolve("v91.0.0^{commit}");
            assertNotEquals(source, release);
            assertNotEquals(development, release);
            try (var walk = new org.eclipse.jgit.revwalk.RevWalk(git.getRepository())) {
                ReleasePreparation.verifyChain(root, git.getRepository(), source, walk.parseCommit(release),
                    walk.parseCommit(development), "91.0.0", "91.0.1-SNAPSHOT");
            }
            try (var bare = Git.open(remote.toFile())) {
                assertEquals(source, bare.getRepository().resolve("refs/heads/main"), "prepare must not push Main");
                assertNull(bare.getRepository().resolve("refs/tags/v91.0.0"), "prepare must not publish the tag");
            }
            assertTrue(git.status().call().isClean());
            assertTrue(Files.readString(root.resolve("release.properties")).contains("completedPhase=end-release"));
            Path receipt = root.resolve("target/qualification.json");
            Files.createDirectories(receipt.getParent());
            Files.writeString(receipt, "{\"mode\":\"authenticated-main-ci\",\"sourceRevision\":\"" + source.name()
                + "\",\"sourceTree\":\"" + source.getTree().name() + "\",\"runId\":42}");
            ReleasePreparation.record(root, source.name(), "91.0.0", "91.0.1-SNAPSHOT", receipt, root.resolve("release.properties"));
            // The plugin dependency now has the NEXT version. This bootstrap is essential.
            run(root, temp, "bootstrap-after", "-pl", "maven-build-contract", "-am", "-Dmaven.test.skip=true", "install");
            run(root, temp, "perform", "release:perform", "-DlocalCheckout=true", "-DworkingDirectory=" + root.resolve("target/performed"),
                "-Dgoals=validate", "-DreleaseProfiles=full");
            assertPluginRealmVerified(temp, "perform");
            Path performed = root.resolve("target/performed");
            assertEquals("91.0.0", ReleaseMetadata.version(performed));
            ReleaseMetadata.verify(performed, "91.0.0");
            try (var checkout = Git.open(performed.toFile())) { assertEquals(release, checkout.getRepository().resolve("HEAD")); }
            assertFalse(Files.exists(performed.resolve("release.properties")), "Maven's transient descriptor must not enter the tag");
            assertEquals(development, git.getRepository().resolve("HEAD"), "perform must not move the development checkout");
        }
    }

    private static void run(Path root, Path output, String name, String... arguments) throws Exception {
        String maven = System.getProperty("regelsuche.releasePlugin.mavenExecutable", "mvn");
        var command = new ArrayList<>(List.of(maven, "--batch-mode", "--no-transfer-progress", "--errors"));
        String settings = System.getProperty("regelsuche.releasePlugin.settings");
        if (settings != null) command.addAll(List.of("-s", settings));
        command.addAll(List.of(arguments));
        Path log = output.resolve(name + ".log");
        var builder = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
        builder.environment().put("MAVEN_OPTS", "-Xms32m -Xmx192m");
        builder.environment().put("JAVA_TOOL_OPTIONS", "-Xms32m -Xmx192m");
        builder.environment().remove("GITHUB_SHA");
        var process = builder.start();
        boolean complete = process.waitFor(180, TimeUnit.SECONDS);
        if (!complete) process.destroyForcibly();
        assertTrue(complete, () -> name + " timed out: " + log);
        assertEquals(0, process.exitValue(), () -> name + " failed:\n" + read(log));
    }

    private static String read(Path path) {
        try { return Files.readString(path); } catch (Exception failure) { return failure.toString(); }
    }

    private static void assertPluginRealmVerified(Path output, String phase) {
        assertTrue(read(output.resolve(phase + ".log")).contains("Release fixture plugin realm verified:"),
            () -> phase + " must load the corrected dependencies in the actual release-plugin realm");
    }

    private static void fixture(Path root, Path remote) throws Exception {
        MavenReleaseMetadataTransitionTest.fixture(root);
        Path source = MavenPomTestSupport.repositoryRoot();
        String parent = Files.readString(source.resolve("pom.xml"));
        var properties = MavenPomTestSupport.directChild(
            MavenPomTestSupport.parse(source.resolve("pom.xml")).getDocumentElement(), "properties");
        String pluginVersion = MavenPomTestSupport.directChildText(properties, "maven.release.plugin.version");
        String plexusVersion = MavenPomTestSupport.directChildText(properties, "maven.release.plexus.utils.version");
        for (String version : List.of(pluginVersion, plexusVersion))
            assertTrue(version.matches("[0-9][0-9A-Za-z.-]*"), "fixture versions must be concrete parent properties");
        int pluginStart = parent.lastIndexOf("      <plugin>", parent.indexOf("<artifactId>maven-release-plugin</artifactId>"));
        int pluginEnd = parent.indexOf("      </plugin>", pluginStart) + "      </plugin>".length();
        String releasePlugin = parent.substring(pluginStart, pluginEnd);
        Files.writeString(root.resolve("pom.xml"), """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion><groupId>io.github.carstenartur</groupId>
              <artifactId>regelsuche-parent</artifactId><version>91.0.0-SNAPSHOT</version><packaging>pom</packaging>
              <scm><connection>scm:git:%s</connection><developerConnection>scm:git:%s</developerConnection><url>%s</url></scm>
              <properties><maven.compiler.release>25</maven.compiler.release>
                <maven.release.plugin.version>%s</maven.release.plugin.version>
                <maven.release.plexus.utils.version>%s</maven.release.plexus.utils.version>
              </properties>
              <dependencyManagement><dependencies>%s%s</dependencies></dependencyManagement>
              <modules><module>maven-build-contract</module></modules>
              <profiles><profile><id>full</id><modules><module>profile</module></modules></profile></profiles>
              <build><pluginManagement><plugins>
                <plugin><artifactId>maven-clean-plugin</artifactId><version>3.5.0</version></plugin>
                <plugin><artifactId>maven-resources-plugin</artifactId><version>3.5.0</version></plugin>
                <plugin><artifactId>maven-compiler-plugin</artifactId><version>3.15.0</version></plugin>
                <plugin><artifactId>maven-jar-plugin</artifactId><version>3.5.1</version></plugin>
                <plugin><artifactId>maven-install-plugin</artifactId><version>3.1.4</version></plugin>
                <plugin><artifactId>maven-surefire-plugin</artifactId><version>3.5.4</version></plugin>
              </plugins></pluginManagement><plugins>%s</plugins></build>
            </project>
            """.formatted(remote.toUri(), remote.toUri(), remote.toUri(), pluginVersion, plexusVersion,
                managedDependency(parent, "maven-release-manager"), managedDependency(parent, "plexus-utils"), releasePlugin));
        String start = """
            <project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
              <parent><groupId>io.github.carstenartur</groupId><artifactId>regelsuche-parent</artifactId>
                <version>91.0.0-SNAPSHOT</version><relativePath>../pom.xml</relativePath></parent>
            """;
        Files.writeString(root.resolve("profile/pom.xml"), start + "<artifactId>profile-only</artifactId><packaging>pom</packaging></project>");
        Files.createDirectories(root.resolve("maven-build-contract"));
        Files.writeString(root.resolve("maven-build-contract/pom.xml"), start + """
              <artifactId>maven-build-contract</artifactId><dependencies>
                <dependency><groupId>org.apache.maven.release</groupId><artifactId>maven-release-manager</artifactId><scope>provided</scope></dependency>
                <dependency><groupId>org.apache.maven</groupId><artifactId>maven-core</artifactId><version>3.9.9</version><scope>provided</scope></dependency>
                <dependency><groupId>org.codehaus.plexus</groupId><artifactId>plexus-utils</artifactId><scope>provided</scope></dependency>
                <dependency><groupId>javax.inject</groupId><artifactId>javax.inject</artifactId><version>1</version><scope>provided</scope></dependency>
                <dependency><groupId>com.fasterxml.jackson.core</groupId><artifactId>jackson-databind</artifactId><version>2.23.0</version></dependency>
              </dependencies></project>
            """);
        Path extension = source.resolve("maven-build-contract/src/main");
        try (var paths = Files.walk(extension)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                Path copy = root.resolve("maven-build-contract/src/main").resolve(extension.relativize(path));
                Files.createDirectories(copy.getParent()); Files.copy(path, copy);
            }
        }
        instrumentPluginRealm(root, pluginVersion, plexusVersion);
        for (String relative : ReleaseCommitFiles.METADATA)
            Files.writeString(root.resolve(relative), Files.readString(root.resolve(relative)).replace("9.8.7-SNAPSHOT", "91.0.0-SNAPSHOT"));
        Files.writeString(root.resolve(".gitignore"), "**/target/\n/release.properties\n**/pom.xml.releaseBackup\n**/pom.xml.tag\n**/pom.xml.next\n**/release-pom.xml\n");
        Files.delete(root.resolve("profile/nested/pom.xml"));
    }

    private static String managedDependency(String parent, String artifactId) {
        int managementStart = parent.indexOf("<dependencyManagement>");
        String management = parent.substring(managementStart, parent.indexOf("</dependencyManagement>", managementStart));
        int coordinate = management.indexOf("<artifactId>" + artifactId + "</artifactId>");
        assertTrue(coordinate >= 0, () -> "missing managed fixture dependency " + artifactId);
        return management.substring(management.lastIndexOf("<dependency>", coordinate),
            management.indexOf("</dependency>", coordinate) + "</dependency>".length());
    }

    /** Instrument only the disposable fixture, leaving the production release phases unchanged. */
    private static void instrumentPluginRealm(Path root, String pluginVersion, String plexusVersion)
            throws Exception {
        Path packageDirectory = root.resolve("maven-build-contract/src/main/java/de/regelsuche/build");
        Path strategy = packageDirectory.resolve("ReleaseStrategy.java");
        String declaration = "public final class ReleaseStrategy implements Strategy {";
        String strategySource = Files.readString(strategy);
        assertTrue(strategySource.contains(declaration));
        Files.writeString(strategy, strategySource.replace(declaration, declaration
            + "\n    public ReleaseStrategy() { ReleaseRealmProbe.verify(); }\n"));
        Files.writeString(packageDirectory.resolve("ReleaseRealmProbe.java"), """
            package de.regelsuche.build;

            import java.nio.file.Path;
            import org.codehaus.plexus.classworlds.realm.ClassRealm;

            public final class ReleaseRealmProbe {
                public static void verify() {
                    try {
                        ClassLoader loader = ReleaseRealmProbe.class.getClassLoader();
                        if (!(loader instanceof ClassRealm realm)
                                || !realm.getId().equals("plugin>org.apache.maven.plugins:maven-release-plugin:%s"))
                            throw new IllegalStateException("Probe did not run in the release-plugin realm: " + loader);
                        requireJar("org.codehaus.plexus.util.Expand", "plexus-utils-%s.jar");
                        String nativeGit = jar("org.apache.maven.scm.provider.git.gitexe.GitExeScmProvider");
                        if (!nativeGit.startsWith("maven-scm-provider-gitexe-") || !nativeGit.endsWith(".jar"))
                            throw new IllegalStateException("Unexpected native Git provider: " + nativeGit);
                        requireAbsent("org.apache.maven.scm.provider.git.jgit.JGitScmProvider",
                            "org.eclipse.jgit.api.Git", "org.eclipse.jgit.transport.sshd.SshdSessionFactory",
                            "org.apache.sshd.common.SshConstants", "org.apache.sshd.client.SshClient",
                            "org.apache.sshd.sftp.client.SftpClient");
                        System.out.println("Release fixture plugin realm verified: plexus=%s, nativeGit=" + nativeGit + ", JGit/SSHD absent");
                    } catch (Exception | LinkageError failure) {
                        throw new IllegalStateException("Release-plugin dependency verification failed", failure);
                    }
                }

                private static void requireJar(String className, String expected) throws Exception {
                    String actual = jar(className);
                    if (!actual.equals(expected))
                        throw new IllegalStateException(className + " loaded from " + actual + ", expected " + expected);
                }

                private static void requireAbsent(String... classNames) throws Exception {
                    for (String className : classNames) {
                        try {
                            Class.forName(className, false, ReleaseRealmProbe.class.getClassLoader());
                        } catch (ClassNotFoundException expected) {
                            continue;
                        }
                        throw new IllegalStateException("Unused JGit/SSHD dependency is still loadable: " + className);
                    }
                }

                private static String jar(String className) throws Exception {
                    Class<?> type = Class.forName(className, false, ReleaseRealmProbe.class.getClassLoader());
                    return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).getFileName().toString();
                }
            }
            """.formatted(pluginVersion, plexusVersion, plexusVersion));
    }
}
