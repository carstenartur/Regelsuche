package de.regelsuche.build;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

/** A separate file repository of Central-origin release dependencies; never a consumer local cache. */
final class StudentSdkExternalMavenRepository {
    private static final Path CURRENT_GROUP = Path.of("io", "github", "carstenartur");
    private static final Path LEGACY_GROUP = Path.of("de", "regelsuche");
    private static final String CENTRAL_URL = "https://repo.maven.apache.org/maven2";
    private static final String STAGE_ID = "sdk-external-stage";

    private StudentSdkExternalMavenRepository() { }

    static Snapshot create(Path stage, Path repository, Path ledger) throws IOException {
        Path source = stage.toAbsolutePath().normalize();
        Path target = repository.toAbsolutePath().normalize();
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)
                || source.startsWith(target) || target.startsWith(source)) {
            throw new IOException("External dependency source requires disjoint real repositories");
        }
        Files.createDirectory(target);
        var entries = new ArrayList<String>();
        try (var paths = Files.walk(source)) {
            for (Path file : paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .sorted().toList()) {
                Path relative = source.relativize(file);
                if (externalRelease(relative) && centralOrigin(file)) {
                    entries.add(copyArtifact(file, target.resolve(relative), relative));
                }
            }
        }
        if (entries.isEmpty()) throw new IOException("No Central-origin external release artifacts in stage");
        Files.writeString(ledger, String.join("\n", entries) + "\n", java.nio.file.StandardOpenOption.CREATE_NEW);
        return new Snapshot(entries.size(), digest(ledger, "SHA-256"));
    }

    private static boolean externalRelease(Path relative) {
        int count = relative.getNameCount();
        if (count < 4 || relative.startsWith(CURRENT_GROUP) || relative.startsWith(LEGACY_GROUP)) return false;
        String artifact = relative.getName(count - 3).toString();
        String version = relative.getName(count - 2).toString();
        String file = relative.getFileName().toString();
        return !artifact.startsWith("regelsuche-") && !version.endsWith("-SNAPSHOT")
            && file.startsWith(artifact + "-" + version) && (file.endsWith(".pom") || file.endsWith(".jar"));
    }

    private static boolean centralOrigin(Path file) throws IOException {
        Path origin = file.resolveSibling("_remote.repositories");
        if (!Files.isRegularFile(origin, LinkOption.NOFOLLOW_LINKS)) return false;
        Properties markers = markers(origin);
        String prefix = file.getFileName() + ">";
        return !markers.containsKey(prefix)
            && (emptyMarker(markers, prefix + "central")
                || emptyMarker(markers, prefix + qualifiedKey("central", CENTRAL_URL))
                || emptyMarker(markers, prefix + qualifiedKey("central", CENTRAL_URL + "/")));
    }

    private static Properties markers(Path origin) throws IOException {
        var markers = new Properties();
        try (var stream = Files.newInputStream(origin)) {
            markers.load(stream);
        }
        return markers;
    }

    private static boolean emptyMarker(Properties markers, String key) {
        return "".equals(markers.getProperty(key));
    }

    // Resolver 2.x records the repository ID and SHA-1 of its exact URL.
    // The digest identifies the URL, not the integrity of the artifact.
    private static String qualifiedKey(String id, String url) {
        try {
            var digest = MessageDigest.getInstance("SHA-1");
            return id + "-" + HexFormat.of().formatHex(digest.digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String copyArtifact(Path source, Path target, Path relative) throws IOException {
        Files.createDirectories(target.getParent());
        Files.copy(source, target, LinkOption.NOFOLLOW_LINKS);
        String sha256 = digest(target, "SHA-256");
        String sha1 = digest(target, "SHA-1");
        checkRetainedChecksum(source, ".sha256", sha256);
        checkRetainedChecksum(source, ".sha1", sha1);
        Files.writeString(target.resolveSibling(target.getFileName() + ".sha256"), sha256 + "\n");
        Files.writeString(target.resolveSibling(target.getFileName() + ".sha1"), sha1 + "\n");
        return sha256 + "  " + relative.toString().replace(java.io.File.separatorChar, '/');
    }

    private static void checkRetainedChecksum(Path artifact, String suffix, String digest) throws IOException {
        Path checksum = artifact.resolveSibling(artifact.getFileName() + suffix);
        if (Files.notExists(checksum, LinkOption.NOFOLLOW_LINKS)) return;
        if (!Files.isRegularFile(checksum, LinkOption.NOFOLLOW_LINKS)
                || !Files.readString(checksum).strip().split("\\s+", 2)[0].equalsIgnoreCase(digest)) {
            throw new IOException("External dependency checksum mismatch: " + artifact);
        }
    }

    private static String digest(Path file, String algorithm) throws IOException {
        try {
            var digest = MessageDigest.getInstance(algorithm);
            try (var stream = new DigestInputStream(Files.newInputStream(file), digest)) {
                stream.transferTo(java.io.OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static Map<String, String> verifyUsed(Path cache, Path repository) throws IOException {
        var used = new TreeMap<String, String>();
        var stageKeys = Set.of(STAGE_ID, qualifiedKey(STAGE_ID, repository.toUri().toASCIIString()));
        try (var paths = Files.walk(cache)) {
            for (Path marker : paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    && path.getFileName().toString().equals("_remote.repositories")).toList()) {
                Properties origins = markers(marker);
                for (String key : origins.stringPropertyNames()) {
                    int separator = key.lastIndexOf('>');
                    if (separator < 0) continue;
                    String origin = key.substring(separator + 1);
                    if (origin.equals(STAGE_ID) || origin.startsWith(STAGE_ID + "-")) {
                        String name = key.substring(0, separator);
                        if (!stageKeys.contains(origin) || !emptyMarker(origins, key)
                                || origins.containsKey(name + ">")) {
                            throw new IOException("Invalid external dependency origin: " + name);
                        }
                        verifyUsedArtifact(cache, repository, marker, name, used);
                    }
                }
            }
        }
        if (used.isEmpty()) throw new IOException("Maven did not resolve any artifact from the external stage source");
        return used;
    }

    private static void verifyUsedArtifact(Path cache, Path repository, Path marker, String name,
            Map<String, String> used) throws IOException {
        if (name.isBlank() || name.contains("/") || name.contains("\\") || name.equals(".") || name.equals("..")) {
            throw new IOException("Invalid external dependency origin marker");
        }
        Path local = marker.resolveSibling(name);
        Path relative = cache.relativize(local);
        Path remote = repository.resolve(relative);
        if (!externalRelease(relative) || !Files.isRegularFile(local, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(remote, LinkOption.NOFOLLOW_LINKS) || Files.mismatch(local, remote) != -1) {
            throw new IOException("External dependency source bytes differ: " + relative);
        }
        used.put(relative.toString().replace(java.io.File.separatorChar, '/'), digest(local, "SHA-256"));
    }

    static String settings(Path repository) {
        String url = repository.toUri().toASCIIString().replace("&", "&amp;");
        String policy = "<id>sdk-external-stage</id><url>" + url + "</url>"
            + "<releases><enabled>true</enabled><checksumPolicy>fail</checksumPolicy></releases>"
            + "<snapshots><enabled>false</enabled></snapshots>";
        return "<settings xmlns=\"http://maven.apache.org/SETTINGS/1.2.0\"><profiles><profile>"
            + "<id>sdk-external-stage</id><repositories><repository>" + policy + "</repository></repositories>"
            + "<pluginRepositories><pluginRepository>" + policy + "</pluginRepository></pluginRepositories>"
            + "</profile></profiles><activeProfiles><activeProfile>sdk-external-stage</activeProfile>"
            + "</activeProfiles></settings>\n";
    }

    record Snapshot(int artifacts, String ledgerSha256) { }
}
