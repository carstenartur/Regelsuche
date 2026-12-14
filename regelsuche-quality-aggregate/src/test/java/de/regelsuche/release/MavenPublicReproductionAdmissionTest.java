package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.ServerSocketChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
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
    void specialFilesOnEitherSidePreventExactReproduction(@TempDir Path root) throws Exception {
        Path first = Files.createDirectory(root.resolve("first")), second = Files.createDirectory(root.resolve("second"));
        Files.writeString(first.resolve("report.json"), "{}");
        Files.writeString(second.resolve("report.json"), "{}");
        MavenPublicReproductionIT.assertTreesEqual(first, second);

        Path endpoint = second.resolve("extra.sock");
        try (var socket = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            socket.bind(UnixDomainSocketAddress.of(endpoint));
            assertTrue(Files.readAttributes(endpoint, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isOther());
            AssertionError onRight = assertThrows(AssertionError.class,
                () -> MavenPublicReproductionIT.assertTreesEqual(first, second));
            assertTrue(onRight.getMessage().contains("special reproduction output"));
            AssertionError onLeft = assertThrows(AssertionError.class,
                () -> MavenPublicReproductionIT.assertTreesEqual(second, first));
            assertTrue(onLeft.getMessage().contains("special reproduction output"));
        } finally {
            Files.deleteIfExists(endpoint);
        }
        MavenPublicReproductionIT.assertTreesEqual(first, second);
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
