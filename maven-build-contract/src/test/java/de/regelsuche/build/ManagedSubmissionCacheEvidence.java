package de.regelsuche.build;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/** Fail-closed evidence checks for the exact managed Maven reader cache. */
public final class ManagedSubmissionCacheEvidence {
    private static final Pattern VERSION = Pattern.compile("^Apache Maven 3\\.9\\.15(?:\\s|$)");
    private static final Pattern ANSI_SGR = Pattern.compile("\u001b\\[[0-9;]*m");
    private static final List<String> LOGS = List.of("online-validate.log", "online-graph.log",
            "offline-validate.log", "offline-graph.log");
    private static final String ORIGIN_WARNING = "unavailable in current build context";

    private ManagedSubmissionCacheEvidence() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected version <log> or verify <directory>");
        }
        Path path = Path.of(args[1]);
        switch (args[0]) {
            case "version" -> requireVersion(path);
            case "verify" -> verify(path);
            default -> throw new IllegalArgumentException("Unknown managed reader evidence mode");
        }
    }

    static void requireVersion(Path log) throws IOException {
        try (var lines = Files.lines(log)) {
            var versions = lines.map(line -> ANSI_SGR.matcher(line).replaceAll(""))
                    .filter(line -> line.startsWith("Apache Maven ")).toList();
            if (versions.size() != 1 || !VERSION.matcher(versions.getFirst()).find()) {
                throw new IllegalArgumentException("Managed reader requires exactly Maven 3.9.15");
            }
        }
    }

    static void verify(Path directory) throws IOException {
        requireVersion(directory.resolve("reader-version.log"));
        for (String name : LOGS) {
            requireCleanLog(directory.resolve(name));
        }
    }

    private static void requireCleanLog(Path log) throws IOException {
        if (Files.size(log) == 0) {
            throw new IllegalArgumentException("Missing Maven output: " + log.getFileName());
        }
        try (var lines = Files.lines(log)) {
            if (lines.anyMatch(line -> line.contains(ORIGIN_WARNING))) {
                throw new IllegalArgumentException("Managed reader has unavailable repository origins: "
                        + log.getFileName());
            }
        }
    }
}
