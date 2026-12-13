package de.regelsuche.quality.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

/** Content-addressed public release cache. No package-registry account or host script is required. */
public final class ReleasedAiKnowledgeJar {
    private ReleasedAiKnowledgeJar() {}

    public static Path obtain(JsonNode release, Path mavenRepository, boolean offline) throws Exception {
        String version = text(release, "version"), expected = text(release, "sha256");
        require(version.matches("[0-9]+\\.[0-9]+\\.[0-9]+") && expected.matches("[a-f0-9]{64}"),
            "invalid extractor release pin");
        Path directory = mavenRepository.resolve("regelsuche-tools/ai-knowledge-extractor/" + version + "/" + expected);
        Files.createDirectories(directory);
        Path artifact = directory.resolve("core-" + version + ".jar");
        try (FileChannel channel = FileChannel.open(directory.resolve("download.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.lock()) {
            require(lock.isValid(), "extractor cache lock is unavailable");
            if (!Files.exists(artifact, LinkOption.NOFOLLOW_LINKS)) {
                require(!offline, "pinned AI extractor is absent from the Maven cache; an online Maven run is required");
                download(release, artifact);
            }
            verify(release, artifact);
            return artifact;
        }
    }

    public static void verify(JsonNode release, Path artifact) throws IOException {
        require(Files.isRegularFile(artifact, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(artifact),
            "released AI extractor must be a regular file");
        require(release.path("bytes").canConvertToLong() && release.path("bytes").longValue() > 0
            && Files.size(artifact) == release.path("bytes").longValue()
            && sha256(artifact).equals(text(release, "sha256")), "released AI extractor hash or byte length differs");
    }

    private static void download(JsonNode release, Path target) throws Exception {
        String version = text(release, "version");
        URI url = URI.create(text(release, "url"));
        require(url.toString().equals("https://github.com/carstenartur/ai-knowledge-extractor/releases/download/v"
            + version + "/core-" + version + ".jar"), "unsupported AI extractor release source");
        long length = release.path("bytes").asLong();
        require(length > 0 && length <= 16 * 1024 * 1024, "invalid released extractor byte limit");
        var builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30))
            .followRedirects(HttpClient.Redirect.NORMAL);
        String proxy = System.getenv("HTTPS_PROXY");
        if (System.getProperty("https.proxyHost") == null && proxy != null && !proxy.isBlank()) {
            URI route = URI.create(proxy);
            if ("http".equals(route.getScheme()) && route.getHost() != null && route.getUserInfo() == null)
                builder.proxy(ProxySelector.of(new InetSocketAddress(route.getHost(), route.getPort() > 0 ? route.getPort() : 80)));
        }
        Path temporary = Files.createTempFile(target.getParent(), "release-", ".part");
        try (HttpClient client = builder.build()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(120)).GET().build();
            var pending = client.sendAsync(request, info -> HttpResponse.BodySubscribers.limiting(
                HttpResponse.BodySubscribers.ofFile(temporary, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING), length));
            try {
                var response = pending.get(120, TimeUnit.SECONDS);
                require(response.statusCode() == 200, "public AI extractor release download failed: HTTP " + response.statusCode());
            } finally {
                if (!pending.isDone()) pending.cancel(true);
            }
            verify(release, temporary);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static String sha256(Path path) throws IOException {
        try {
            var hash = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(path)) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = input.read(buffer)) != -1) hash.update(buffer, 0, count);
            }
            return HexFormat.of().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static String text(JsonNode node, String field) {
        require(node.path(field).isTextual() && !node.path(field).asText().isBlank(), "missing release field: " + field);
        return node.path(field).asText();
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
