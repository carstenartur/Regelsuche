package de.regelsuche.quality.knowledge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Requires new upstream lifecycle outputs before applying the existing repository contract. */
public final class FreshAiKnowledgeArtifacts {
    private static final List<String> LIFECYCLE_REPORTS = List.of("complexity.html",
        "metrics-snapshot.json", "trend.json", "trend.html", "optimization.json", "optimization.html",
        "benchmark.json", "benchmark.html", "check.json", "native-maven-extraction.json");

    private FreshAiKnowledgeArtifacts() {}

    public static AiKnowledgeArtifacts.Result verify(Path artifactRoot, Path contract, Instant reactorStart) {
        var errors = new ArrayList<String>();
        if (reactorStart == null || reactorStart.isAfter(Instant.now()))
            return new AiKnowledgeArtifacts.Result(List.of("invalid Maven reactor start"), List.of());
        Path root = artifactRoot.toAbsolutePath().normalize();
        var required = new ArrayList<>(AiKnowledgeArtifacts.REQUIRED_FILES);
        required.addAll(LIFECYCLE_REPORTS);
        for (String relative : required) {
            Path file = root.resolve(relative);
            try {
                requireFresh(file, reactorStart);
            } catch (IOException | IllegalArgumentException failure) {
                errors.add(failure.getMessage());
            }
        }
        if (!errors.isEmpty()) return new AiKnowledgeArtifacts.Result(errors, List.of());
        // A newly touched check.json cannot stand in for stale context packs.
        try (var files = Files.walk(root.resolve("context-packs"))) {
            for (Path file : files.filter(path -> !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)).toList())
                requireFresh(file, reactorStart);
        } catch (IOException | IllegalArgumentException failure) {
            errors.add(failure.getMessage());
        }
        var structural = AiKnowledgeArtifacts.verify(root, contract);
        errors.addAll(structural.errors());
        var check = AiKnowledgeArtifacts.read(root.resolve("check.json"), errors);
        if (check != null && (!check.path("passed").isBoolean() || !check.path("passed").booleanValue()))
            errors.add("the original AI extractor did not pass its current policy");
        var receipt = AiKnowledgeArtifacts.read(root.resolve("native-maven-extraction.json"), errors);
        if (receipt != null) verifyReceipt(root, receipt, errors);
        return new AiKnowledgeArtifacts.Result(errors, structural.warnings());
    }

    private static void verifyReceipt(Path root, com.fasterxml.jackson.databind.JsonNode receipt,
                                      List<String> errors) {
        if (!"regelsuche.native-ai-extraction/v1".equals(receipt.path("schema").asText()))
            errors.add("missing native AI extraction receipt schema");
        for (String artifact : List.of("index", "complexity", "check")) {
            try {
                if (!ReleasedAiKnowledgeJar.sha256(root.resolve(artifact + ".json"))
                        .equals(receipt.path(artifact + "Sha256").asText()))
                    errors.add("native AI extraction receipt hash differs: " + artifact);
            } catch (IOException failure) {
                errors.add(failure.getMessage());
            }
        }
    }

    private static void requireFresh(Path file, Instant reactorStart) throws IOException {
        Path current = file.getRoot();
        for (Path part : file) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) throw new IllegalArgumentException("linked AI knowledge input: " + current);
        }
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) == 0)
            throw new IllegalArgumentException("missing or empty native AI knowledge output: " + file);
        if (Files.getLastModifiedTime(file).toInstant().isBefore(reactorStart))
            throw new IllegalArgumentException("AI knowledge output predates the current Maven reactor: " + file);
    }
}
