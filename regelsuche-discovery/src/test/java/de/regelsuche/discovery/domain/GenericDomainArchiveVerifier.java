package de.regelsuche.discovery.domain;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.junit.jupiter.api.Assertions.*;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Checks the two published reference campaigns against the checkout's schemas and their evidence contracts. */
final class GenericDomainArchiveVerifier {
    static final List<String> FILES = List.of("expression/domain.json", "expression/report.json",
        "sequence/domain.json", "sequence/report.json");
    private static final Set<String> RESOURCES = Set.of("EXPLORED_STATES", "GENERATED_SUCCESSORS",
        "CANDIDATE_EVALUATIONS", "COUNTEREXAMPLE_ATTEMPTS", "CERTIFICATE_ATTEMPTS");
    private static final String DIALECT = "https://json-schema.org/draft/2020-12/schema";
    private static final JsonMapper JSON = new JsonMapper();
    private final Schema descriptorSchema;
    private final Schema evidenceSchema;

    GenericDomainArchiveVerifier() throws IOException {
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12, builder -> builder
            .schemaLoader(loader -> loader.fetchRemoteResources(false))
            .schemaRegistryConfig(SchemaRegistryConfig.builder().typeLoose(false).formatAssertionsEnabled(false).build()));
        descriptorSchema = loadSchema(registry, "regelsuche-discovery-domain-descriptor-v1.schema.json");
        evidenceSchema = loadSchema(registry, "regelsuche-domain-discovery-evidence-v1.schema.json");
    }

    void verify(Path directory) throws IOException {
        assertTrue(Files.isDirectory(directory, NOFOLLOW_LINKS), directory::toString);
        assertEquals(Set.of("expression", "sequence"), children(directory), "domain archive inventory");
        for (String domain : List.of("expression", "sequence")) {
            verifyDomain(directory.resolve(domain), domain);
        }
    }

    private void verifyDomain(Path root, String domain) throws IOException {
        assertTrue(Files.isDirectory(root, NOFOLLOW_LINKS), root::toString);
        assertEquals(Set.of("domain.json", "report.json"), children(root), root::toString);
        JsonNode descriptor = read(root.resolve("domain.json"));
        JsonNode report = read(root.resolve("report.json"));
        assertValid(descriptorSchema, descriptor, domain + " descriptor");
        assertValid(evidenceSchema, report, domain + " report");
        assertEquals(descriptor, report.required("domain"), domain + " embedded descriptor");
        assertEquals(descriptor.required("domainId"), report.required("seed").required("domainId"), domain + " seed");
        assertEquals("CONFIRMED", report.required("outcome").asText());
        assertFalse(report.required("selectedCandidateHash").isNull());
        assertFalse(report.required("certificate").isNull());
        for (String field : List.of("proofStatus", "externalNoveltyStatus", "promotionStatus", "publicEvidenceStatus")) {
            assertEquals("NOT_EVALUATED", report.required(field).asText(), field);
        }
        verifyRetainedRows(report);
        verifyDomainValues(domain, descriptor, report);
    }

    private static void verifyRetainedRows(JsonNode report) {
        JsonNode summary = report.required("summary");
        assertEquals(BigInteger.valueOf(report.required("states").size()), summary.required("exploredStates").bigIntegerValue(), "explored states");
        assertEquals(BigInteger.valueOf(report.required("transitions").size()), summary.required("generatedTransitions").bigIntegerValue(), "transitions");
        assertEquals(BigInteger.valueOf(report.required("candidateAttempts").size()), summary.required("candidateAttempts").bigIntegerValue(), "candidate attempts");
        var states = new HashSet<String>();
        for (JsonNode state : report.required("states")) {
            assertTrue(states.add(state.required("stateHash").asText()), "duplicate state hash");
        }
        var resources = new HashSet<String>();
        for (JsonNode line : report.required("resources")) {
            String resource = line.required("resource").asText();
            assertTrue(resources.add(resource), "duplicate resource: " + resource);
            assertEquals(line.required("configured").bigIntegerValue(),
                line.required("executed").bigIntegerValue().add(line.required("skipped").bigIntegerValue())
                    .add(line.required("remaining").bigIntegerValue()), "resource balance: " + resource);
        }
        assertEquals(RESOURCES, resources);
    }

    private static void verifyDomainValues(String domain, JsonNode descriptor, JsonNode report) {
        var properties = new HashMap<String, String>();
        for (JsonNode property : report.required("domainEvidence").required("properties")) {
            assertNull(properties.put(property.required("key").asText(), property.required("value").asText()),
                "duplicate domain property");
        }
        String certificate = report.required("certificate").required("kind").asText();
        if (domain.equals("expression")) {
            assertEquals("expression-rewrite", descriptor.required("domainId").asText());
            assertEquals("CANONICAL_EQUIVALENCE_TRACE", certificate);
            assertEquals("NOT_EVALUATED", properties.get("formalProofStatus"));
            String count = properties.get("ruleCount");
            assertNotNull(count, "missing expression ruleCount");
            assertTrue(assertDoesNotThrow(() -> new BigInteger(count), "invalid expression ruleCount").signum() > 0,
                "no expression rules");
        } else {
            assertEquals("integer-sequence-finite-difference", descriptor.required("domainId").asText());
            assertEquals("FINITE_DIFFERENCE_WITNESS", certificate);
            assertEquals("finite-difference-sequence-evidence/v1", report.required("domainEvidence").required("type").asText(),
                "sequence evidence type");
            assertEquals("2", properties.get("differenceOrder"));
            assertEquals("[25,36]", properties.get("holdoutTerms"), "sequence holdout");
        }
    }

    static void compare(Path reference, Path archive) throws IOException {
        for (String file : FILES) {
            assertEquals(-1L, Files.mismatch(reference.resolve(file), archive.resolve(file)), file);
        }
    }

    static ObjectNode read(Path path) throws IOException {
        assertTrue(Files.isRegularFile(path, NOFOLLOW_LINKS), path::toString);
        return assertInstanceOf(ObjectNode.class, JSON.readTree(Files.readString(path)), path::toString);
    }

    private static Set<String> children(Path directory) throws IOException {
        try (var entries = Files.list(directory)) {
            return entries.map(path -> path.getFileName().toString()).collect(Collectors.toSet());
        }
    }

    private static Schema loadSchema(SchemaRegistry registry, String filename) throws IOException {
        Path path = Path.of("..", "docs", "schemas", filename);
        var schema = read(path);
        assertEquals(DIALECT, schema.required("$schema").asText(), filename);
        assertValid(registry.getSchema(SchemaLocation.of(DIALECT)), schema, filename);
        return registry.getSchema(SchemaLocation.of("https://regelsuche.invalid/domain-schemas/"), schema);
    }

    private static void assertValid(Schema schema, JsonNode value, String label) {
        var errors = schema.validate(value);
        assertTrue(errors.isEmpty(), () -> label + ": " + errors);
    }
}
