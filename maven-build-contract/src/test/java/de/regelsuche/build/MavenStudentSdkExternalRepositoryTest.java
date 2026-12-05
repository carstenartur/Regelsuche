package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenStudentSdkExternalRepositoryTest {
    private static final String BOM = "org/junit/junit-bom/6.1.3/junit-bom-6.1.3.pom";

    @Test void copiesOnlyMarkedExternalReleasesAndBindsTheirBytes(@TempDir Path temp) throws Exception {
        Path stage = Files.createDirectory(temp.resolve("stage"));
        Path bom = artifact(stage, BOM, "central");
        String jar = "org/example/demo/1/demo-1.jar";
        Path binary = artifact(stage, jar, "central");
        var excluded = List.of("io/github/carstenartur/regelsuche-core/1/regelsuche-core-1.jar",
            "de/regelsuche/legacy/1/legacy-1.pom", "org/example/regelsuche-fake/1/regelsuche-fake-1.jar",
            "org/example/demo/2-SNAPSHOT/demo-2-SNAPSHOT.jar", jar + ".lastUpdated");
        for (String path : excluded) artifact(stage, path, "central");
        var installed = List.of("org/example/installed/1/installed-1.jar", "org/example/unmarked/1/unmarked-1.pom",
            "org/example/mirror/1/mirror-1.jar");
        artifact(stage, installed.get(0), "");
        artifact(stage, installed.get(1), null);
        artifact(stage, installed.get(2), "mirror");
        Path repo = temp.resolve("external"), ledger = temp.resolve("external.sha256");
        var snapshot = StudentSdkExternalMavenRepository.create(stage, repo, ledger);
        assertEquals(2, snapshot.artifacts());
        assertEquals(-1L, Files.mismatch(bom, repo.resolve(BOM)));
        assertEquals(-1L, Files.mismatch(binary, repo.resolve(jar)));
        for (String path : excluded) assertFalse(Files.exists(repo.resolve(path)));
        for (String path : installed) assertFalse(Files.exists(repo.resolve(path)));
        assertEquals(2, Files.readAllLines(ledger).size());
        assertEquals(StudentSdkArchive.sha256(Files.readAllBytes(ledger)), snapshot.ledgerSha256());
        assertEquals(StudentSdkArchive.sha256(Files.readAllBytes(bom)), Files.readString(repo.resolve(BOM + ".sha256")).strip());
        assertFalse(Files.exists(repo.resolve(BOM).resolveSibling("_remote.repositories")));
    }

    @Test void refusesReusedOrOverlappingSourcesAndCorruptChecksums(@TempDir Path temp) throws Exception {
        Path stage = Files.createDirectory(temp.resolve("stage"));
        Path bom = artifact(stage, BOM, "central");
        Path existing = Files.createDirectory(temp.resolve("existing"));
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.create(stage, existing, temp.resolve("a")));
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.create(stage, stage.resolve("nested"), temp.resolve("b")));
        Files.writeString(bom.resolveSibling(bom.getFileName() + ".sha1"), "0000");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.create(stage, temp.resolve("bad"), temp.resolve("c")));
        assertFalse(Files.exists(temp.resolve("c")));
    }

    @Test void settingsAddRepositoriesWithoutMirroringOrReplacingCentral(@TempDir Path temp) throws Exception {
        Path repo = Files.createDirectory(temp.resolve("external&source"));
        Path settings = Files.writeString(temp.resolve("settings.xml"), StudentSdkExternalMavenRepository.settings(repo));
        var root = MavenPomTestSupport.parse(settings).getDocumentElement();
        var urls = root.getElementsByTagNameNS("*", "url");
        assertEquals(2, urls.getLength());
        for (int i = 0; i < urls.getLength(); i++) assertEquals(repo.toUri().toASCIIString(), urls.item(i).getTextContent());
        assertEquals(0, root.getElementsByTagNameNS("*", "mirrors").getLength());
        assertTrue(Files.readString(settings).contains("<checksumPolicy>fail</checksumPolicy>"));
        assertTrue(Files.readString(settings).contains("<snapshots><enabled>false</enabled></snapshots>"));
    }

    @Test void verifiesActualResolverOriginAndRejectsChangedBytes(@TempDir Path temp) throws Exception {
        Path stage = Files.createDirectory(temp.resolve("stage"));
        Path bom = artifact(stage, BOM, "central");
        Path repo = temp.resolve("external");
        StudentSdkExternalMavenRepository.create(stage, repo, temp.resolve("ledger"));
        Path cache = Files.createDirectory(temp.resolve("cache"));
        Path local = cache.resolve(BOM);
        Files.createDirectories(local.getParent());
        Files.copy(bom, local);
        Path marker = local.resolveSibling("_remote.repositories");
        Files.writeString(marker, local.getFileName() + ">sdk-external-stage=\n");
        assertEquals(java.util.Map.of(BOM, StudentSdkArchive.sha256(Files.readAllBytes(bom))),
            StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
        Files.writeString(local, "changed");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
        Files.writeString(marker, local.getFileName() + ">central=\n");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
        Files.writeString(marker, "../bad>sdk-external-stage=\n");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
    }

    @Test void acceptsOnlyRecognizedCentralUrlTrackingKeys(@TempDir Path temp) throws Exception {
        Path stage = Files.createDirectory(temp.resolve("stage"));
        String canonical = "central-8fac3ebd6edbaca3c794783fa38088af0aa128e7";
        artifact(stage, BOM, canonical);
        String slash = "org/example/slash/1/slash-1.pom";
        artifact(stage, slash, "central-0aeeb43004cebeccad6fdf0fec27084167d5880a");
        String wrong = "org/example/wrong/1/wrong-1.pom";
        artifact(stage, wrong, "central-" + "0".repeat(40));
        String installed = "org/example/installed/1/installed-1.pom";
        Path installedFile = artifact(stage, installed, canonical);
        Files.writeString(installedFile.resolveSibling("_remote.repositories"), installedFile.getFileName() + ">=\n",
            StandardOpenOption.APPEND);
        Path repo = temp.resolve("external");
        assertEquals(2, StudentSdkExternalMavenRepository.create(stage, repo, temp.resolve("ledger")).artifacts());
        assertTrue(Files.isRegularFile(repo.resolve(BOM)));
        assertTrue(Files.isRegularFile(repo.resolve(slash)));
        assertFalse(Files.exists(repo.resolve(wrong)));
        assertFalse(Files.exists(repo.resolve(installed)));
    }

    @Test void bindsQualifiedConsumerOriginToItsActualRepositoryUrl(@TempDir Path temp) throws Exception {
        Path stage = Files.createDirectory(temp.resolve("stage"));
        Path bom = artifact(stage, BOM, "central-8fac3ebd6edbaca3c794783fa38088af0aa128e7");
        Path repo = temp.resolve("external");
        StudentSdkExternalMavenRepository.create(stage, repo, temp.resolve("ledger"));
        Path cache = Files.createDirectory(temp.resolve("cache"));
        Path local = cache.resolve(BOM);
        Files.createDirectories(local.getParent());
        Files.copy(bom, local);
        Path marker = local.resolveSibling("_remote.repositories");
        String urlHash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1")
            .digest(repo.toUri().toASCIIString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        String valid = local.getFileName() + ">sdk-external-stage-" + urlHash + "=\n";
        Files.writeString(marker, valid);
        assertEquals(1, StudentSdkExternalMavenRepository.verifyUsed(cache, repo).size());
        Files.writeString(marker, local.getFileName() + ">sdk-external-stage-" + "0".repeat(40) + "=\n");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
        Files.writeString(marker, valid + local.getFileName() + ">=\n");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
        Files.writeString(marker, valid);
        Files.writeString(local, "changed");
        assertThrows(IOException.class, () -> StudentSdkExternalMavenRepository.verifyUsed(cache, repo));
    }

    private static Path artifact(Path stage, String relative, String origin) throws IOException {
        Path file = stage.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "sample " + relative);
        if (origin != null) {
            Files.writeString(file.resolveSibling("_remote.repositories"), file.getFileName() + ">" + origin + "=\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        return file;
    }
}
