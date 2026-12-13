package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenPublicReproductionAdmissionTest {
    @Test
    void mutableOrMissingImageReferencesCannotBecomeDockerBuildArguments() {
        String identity = "sha256:" + "a".repeat(64);
        assertEquals(identity, MavenPublicReproductionIT.requireImageId(identity));
        for (String invalid : List.of("latest", "example/image:1.2.3", "sha256:abc", "sha256:" + "A".repeat(64), ""))
            assertThrows(IllegalArgumentException.class, () -> MavenPublicReproductionIT.requireImageId(invalid));
        assertThrows(IllegalArgumentException.class, () -> MavenPublicReproductionIT.requireImageId(null));
    }

    @Test
    void changedBytesOrAnExtraEmptyDirectoryPreventExactReproduction(@TempDir Path root) throws Exception {
        Path first = Files.createDirectory(root.resolve("first")), second = Files.createDirectory(root.resolve("second"));
        Files.writeString(first.resolve("report.json"), "{}");
        Files.writeString(second.resolve("report.json"), "{}");
        MavenPublicReproductionIT.assertTreesEqual(first, second);
        Files.createDirectory(second.resolve("extra"));
        assertThrows(AssertionError.class, () -> MavenPublicReproductionIT.assertTreesEqual(first, second));
        Files.delete(second.resolve("extra"));
        Files.writeString(second.resolve("report.json"), "[]");
        assertThrows(AssertionError.class, () -> MavenPublicReproductionIT.assertTreesEqual(first, second));
    }
}
