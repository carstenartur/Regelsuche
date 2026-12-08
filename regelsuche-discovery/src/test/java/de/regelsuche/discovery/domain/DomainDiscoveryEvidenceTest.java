package de.regelsuche.discovery.domain;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoveryBudget;
import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoverySeed;
import de.regelsuche.util.AtomicJsonFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.node.ObjectNode;

class DomainDiscoveryEvidenceTest {
    @TempDir Path temporary;

    @Test
    void writesCanonicalEvidenceForExpressionAndSecondDomain() throws Exception {
        Path first = temporary.resolve("first");
        Path second = temporary.resolve("second");
        generate(first);
        generate(second);
        var verifier = new GenericDomainArchiveVerifier();
        verifier.verify(first);
        verifier.verify(second);
        GenericDomainArchiveVerifier.compare(first, second);

        String retained = System.getProperty("regelsuche.genericDomains.compareArchive");
        if (retained != null) {
            Path archive = Path.of(retained);
            verifier.verify(archive);
            GenericDomainArchiveVerifier.compare(first, archive);
            return;
        }
        Path output = Path.of(System.getProperty("regelsuche.genericDomains.outputDirectory",
            "target/reports/domain-discovery"));
        Files.createDirectories(output);
        assertTrue(Files.isDirectory(output, NOFOLLOW_LINKS), output::toString);
        for (String domain : List.of("expression", "sequence")) {
            Path directory = output.resolve(domain);
            Files.createDirectories(directory);
            assertTrue(Files.isDirectory(directory, NOFOLLOW_LINKS), directory::toString);
        }
        for (String name : GenericDomainArchiveVerifier.FILES) {
            Path target = output.resolve(name);
            AtomicJsonFile.writeUtf8(target, Files.readString(second.resolve(name)));
        }
        verifier.verify(output);
        GenericDomainArchiveVerifier.compare(first, output);
    }

    @Test
    void rejectsInflatedProofAndNondeterministicDescriptorAtTheSchemaBoundary() throws Exception {
        generate(temporary);
        var verifier = new GenericDomainArchiveVerifier();
        rejects(verifier, "sequence/report.json", report -> report.put("proofStatus", "CONFIRMED"), "sequence report:");
        rejects(verifier, "sequence/domain.json", descriptor -> descriptor.put("deterministic", false), "sequence descriptor:");
    }

    @Test
    void rejectsSchemaValidChangesToSourceCountsResourcesAndHoldout() throws Exception {
        generate(temporary);
        var verifier = new GenericDomainArchiveVerifier();
        rejects(verifier, "sequence/report.json",
            report -> ((ObjectNode) report.required("seed")).put("domainId", "expression-rewrite"), "sequence seed");
        rejects(verifier, "sequence/report.json",
            report -> ((ObjectNode) report.required("domainEvidence")).put("type", "different-sequence-evidence/v1"),
            "sequence evidence type");
        rejects(verifier, "expression/report.json",
            report -> ((ObjectNode) report.required("summary")).put("exploredStates", 999), "explored states");
        rejects(verifier, "expression/report.json", report -> {
            var resource = (ObjectNode) report.required("resources").get(0);
            resource.put("remaining", resource.required("remaining").asLong() + 1);
        }, "resource balance");
        rejects(verifier, "sequence/report.json", report -> {
            for (var property : report.required("domainEvidence").required("properties")) {
                if (property.required("key").asText().equals("holdoutTerms")) {
                    ((ObjectNode) property).put("value", "[25,37]");
                }
            }
        }, "sequence holdout");
    }

    @Test
    void rejectsAnExtraFileOrDifferentBytesInARetainedArchive() throws Exception {
        Path reference = temporary.resolve("reference");
        Path altered = temporary.resolve("altered");
        generate(reference);
        generate(altered);
        var verifier = new GenericDomainArchiveVerifier();
        Path descriptor = altered.resolve("expression/domain.json");
        Files.writeString(descriptor, Files.readString(descriptor) + "\n");
        verifier.verify(altered);
        assertThrows(AssertionError.class, () -> GenericDomainArchiveVerifier.compare(reference, altered));
        Files.writeString(altered.resolve("expression/unlisted.json"), "{}");
        assertThrows(AssertionError.class, () -> verifier.verify(altered));
    }

    private void rejects(GenericDomainArchiveVerifier verifier, String filename, Consumer<ObjectNode> modify,
                         String reason) throws Exception {
        Path file = temporary.resolve(filename);
        String original = Files.readString(file);
        var json = GenericDomainArchiveVerifier.read(file);
        modify.accept(json);
        Files.writeString(file, json.toString());
        try {
            var rejection = assertThrows(AssertionError.class, () -> verifier.verify(temporary));
            assertTrue(rejection.getMessage().contains(reason), rejection::getMessage);
        } finally {
            Files.writeString(file, original);
        }
    }

    private static void generate(Path root) throws Exception {
        var runner = new DomainDiscoveryRunner();

        var expressionDomain = new ExpressionRewriteDiscoveryDomain("x");
        var expressionRun = runner.run(
            "generic-domain-expression-reference",
            expressionDomain,
            DiscoverySeed.create(
                "expression-reference",
                expressionDomain.domainId(),
                "x + 0",
                "generic-domain-reference/v1"),
            new DiscoveryBudget(2, 20, 100, 80, 5, 20));

        var sequenceDomain = new FiniteDifferenceSequenceDomain();
        var sequenceRun = runner.run(
            "generic-domain-sequence-reference",
            sequenceDomain,
            DiscoverySeed.create(
                "sequence-reference",
                sequenceDomain.domainId(),
                "observed=1,4,9,16;holdout=25,36",
                "generic-domain-reference/v1"),
            new DiscoveryBudget(4, 20, 20, 10, 5, 20));

        write(root.resolve("expression/report.json"),
            expressionRun.evidence().toCanonicalJson());
        write(root.resolve("sequence/report.json"),
            sequenceRun.evidence().toCanonicalJson());
        write(root.resolve("expression/domain.json"),
            expressionDomain.descriptor().toCanonicalJson());
        write(root.resolve("sequence/domain.json"),
            sequenceDomain.descriptor().toCanonicalJson());
    }

    private static void write(Path path, String content) throws Exception {
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
    }
}
