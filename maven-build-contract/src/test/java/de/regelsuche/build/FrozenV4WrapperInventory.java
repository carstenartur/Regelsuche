package de.regelsuche.build;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Retained Git blob bytes from the v4 predecessor, independent of the current wrapper. */
final class FrozenV4WrapperInventory {
    static final String DIRECTORY = "reproduction/environments/v4/wrapper-fixture";
    static final Map<String, String> SHA256 = Map.of(
        "gradlew", "a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
        "gradlew.bat", "31ec098bd961c460b62875950c3eff5c8213bcb0bbde38d769b88512877fd21f",
        "gradle/wrapper/gradle-wrapper.properties", "74059987e84128a3f2c311b658ecf5de8953bb3551ab9511eed24f654e0b2017",
        "gradle/wrapper/gradle-wrapper.jar", "621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8");
    private static final Set<String> DIRECTORIES = Set.of("gradle", "gradle/wrapper");

    private FrozenV4WrapperInventory() { }

    static List<String> violations(Path root) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            return List.of("v4 wrapper fixture missing or unsafe");
        }
        List<String> violations = new ArrayList<>();
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted().toList()) {
                if (path.equals(root)) continue;
                String relative = root.relativize(path).toString().replace(File.separatorChar, '/');
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && DIRECTORIES.contains(relative)) continue;
                if (!SHA256.containsKey(relative)) violations.add("unexpected v4 wrapper fixture member: " + relative);
            }
        }
        for (String relative : SHA256.keySet().stream().sorted().toList()) {
            Path file = root.resolve(relative);
            // Do not follow substituted directories or links within the fixture.
            boolean unsafe = false;
            for (Path path = file; !path.equals(root); path = path.getParent()) {
                unsafe |= Files.isSymbolicLink(path);
            }
            if (unsafe || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                    || !SHA256.get(relative).equals(sha256(Files.readAllBytes(file)))) {
                violations.add("v4 wrapper fixture bytes differ: " + relative);
            }
        }
        return List.copyOf(violations);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
