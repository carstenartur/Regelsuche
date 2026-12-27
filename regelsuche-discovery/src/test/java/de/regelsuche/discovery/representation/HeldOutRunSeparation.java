package de.regelsuche.discovery.representation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/** Prevents one physical output from being admitted as multiple run inputs. */
final class HeldOutRunSeparation {
    private HeldOutRunSeparation() {
    }

    static void requireDistinct(Path hostA, Path hostB, Path container,
            List<String> expectedFiles) throws IOException {
        List<Path> directories = List.of(hostA, hostB, container).stream()
            .map(path -> path.toAbsolutePath().normalize()).toList();
        for (Path directory : directories) {
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalArgumentException(
                    "held-out run is not a real directory: " + directory);
            }
        }
        for (int i = 0; i < directories.size(); i++) {
            for (int j = i + 1; j < directories.size(); j++) {
                Path left = directories.get(i);
                Path right = directories.get(j);
                if (Files.isSameFile(left, right)) {
                    throw new IllegalArgumentException(
                        "held-out runs share a physical directory: " + left + ", " + right);
                }
                for (String name : expectedFiles) {
                    Path first = left.resolve(name);
                    Path second = right.resolve(name);
                    // The existing semantic verifier rejects missing/non-regular artifacts.
                    if (Files.isRegularFile(first, LinkOption.NOFOLLOW_LINKS)
                            && Files.isRegularFile(second, LinkOption.NOFOLLOW_LINKS)
                            && Files.isSameFile(first, second)) {
                        throw new IllegalArgumentException(
                            "held-out runs share a physical artifact: " + first + ", " + second);
                    }
                }
            }
        }
    }
}
