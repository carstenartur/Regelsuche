package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PinnedMavenBootstrapTest {
    @TempDir Path temporary;

    @Test
    void servesAnImmutableVerifiedSnapshotAndOnlyTheExactEndpoint() throws Exception {
        byte[] fixture = {1, 2, 3, 4};
        Path archive = Files.write(temporary.resolve("bootstrap.tar.gz"), fixture);
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(fixture));
        try (var bootstrap = PinnedMavenBootstrap.open(archive, digest);
                var client = HttpClient.newHttpClient()) {
            Files.write(archive, new byte[] {9});
            URI uri = URI.create(bootstrap.url());
            assertEquals("127.0.0.1", uri.getHost());
            var get = client.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, get.statusCode());
            assertArrayEquals(fixture, get.body());
            var head = client.send(HttpRequest.newBuilder(uri).method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, head.statusCode());
            assertEquals("4", head.headers().firstValue("Content-Length").orElseThrow());
            assertEquals(0, head.body().length);
            var other = client.send(HttpRequest.newBuilder(URI.create(bootstrap.url() + "/other")).GET().build(),
                HttpResponse.BodyHandlers.discarding());
            assertEquals(404, other.statusCode());
            var post = client.send(HttpRequest.newBuilder(uri).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.discarding());
            assertEquals(405, post.statusCode());
        }
    }

    @Test
    void rejectsMissingDirectoryAndWrongDigest() throws Exception {
        Path missing = temporary.resolve("missing");
        assertThrows(IOException.class, () -> PinnedMavenBootstrap.open(missing, PinnedMavenBootstrap.SHA512).close());
        assertThrows(IOException.class, () -> PinnedMavenBootstrap.open(temporary, PinnedMavenBootstrap.SHA512).close());
        Path archive = Files.write(temporary.resolve("wrong.tar.gz"), new byte[] {1, 2, 3});
        assertThrows(IOException.class, () -> PinnedMavenBootstrap.open(archive, PinnedMavenBootstrap.SHA512).close());
    }

    @Test
    void usesTheExactUnchangedV5MavenPin() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        String descriptor = Files.readString(root.resolve("reproduction/environments/v5/environment.json"));
        String dockerfile = Files.readString(root.resolve("reproduction/environments/v5/Dockerfile.reproduction"));
        assertTrue(descriptor.contains(PinnedMavenBootstrap.SHA512));
        assertTrue(dockerfile.contains(PinnedMavenBootstrap.SHA512));
        assertTrue(descriptor.contains("https://repo.maven.apache.org/maven2/" + PinnedMavenBootstrap.REPOSITORY_PATH));
        assertTrue(dockerfile.contains("ADD ${MAVEN_URL} /tmp/maven.tar.gz"));
    }
}
