package de.regelsuche.release;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/** Exact relative-path and byte comparison of finished evidence trees. */
final class ReleaseEvidenceTreeComparison {
    private ReleaseEvidenceTreeComparison() {
    }

    @FunctionalInterface
    interface MemberReader {
        byte[] read(Path relative) throws IOException;
    }

    static void requireIdentical(Path first, MemberReader firstReader,
                                 Path second, MemberReader secondReader) throws IOException {
        Map<Path, Boolean> expected = inventory(first);
        Map<Path, Boolean> actual = inventory(second);
        if (!expected.equals(actual)) {
            for (var entry : expected.entrySet()) {
                if (!entry.getValue().equals(actual.get(entry.getKey()))) {
                    throw new IOException("Evidence tree entry missing or different type: " + entry.getKey());
                }
            }
            for (Path relative : actual.keySet()) {
                if (!expected.containsKey(relative)) {
                    throw new IOException("Unexpected evidence tree entry: " + relative);
                }
            }
        }
        for (var entry : expected.entrySet()) {
            if (!entry.getValue() && !Arrays.equals(firstReader.read(entry.getKey()), secondReader.read(entry.getKey()))) {
                throw new IOException("Evidence tree bytes differ: " + entry.getKey());
            }
        }
    }

    private static Map<Path, Boolean> inventory(Path root) throws IOException {
        Map<Path, Boolean> entries = new TreeMap<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                if (!directory.equals(root)) {
                    entries.put(root.relativize(directory), true);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                if (file.equals(root) || !attributes.isRegularFile()) {
                    throw new IOException("Evidence root must be a directory and members regular files or directories: " + file);
                }
                entries.put(root.relativize(file), false);
                return FileVisitResult.CONTINUE;
            }
        });
        return entries;
    }
}
