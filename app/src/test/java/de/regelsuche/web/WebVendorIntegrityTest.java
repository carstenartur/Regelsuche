package de.regelsuche.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.JarURLConnection;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class WebVendorIntegrityTest {
    @Test
    void packagedVendorInventoryAndBytesMatchTheIndependentUpstreamManifest() throws Exception {
        var manifest = Objects.requireNonNull(getClass().getResource("/web/vendor-sha256.txt"));
        if (manifest.openConnection() instanceof JarURLConnection jar) {
            try (var archive = FileSystems.newFileSystem(Path.of(jar.getJarFileURL().toURI()))) {
                verifyInventory(archive.getPath("/web"));
            }
        } else {
            verifyInventory(Path.of(manifest.toURI()).getParent());
        }
    }

    private static void verifyInventory(Path web) throws Exception {
        List<String> actual = new ArrayList<>();
        for (String vendorDirectory : List.of("vendor", "openapi/vendor")) {
            try (var files = Files.walk(web.resolve(vendorDirectory))) {
                for (Path asset : files.filter(Files::isRegularFile).sorted().toList()) {
                    var sha = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(asset));
                    String path = web.relativize(asset).toString().replace('\\', '/');
                    actual.add(HexFormat.of().formatHex(sha) + "  " + path);
                }
            }
        }
        assertEquals(Files.readAllLines(web.resolve("vendor-sha256.txt")).stream().sorted().toList(),
            actual.stream().sorted().toList());
    }
}
