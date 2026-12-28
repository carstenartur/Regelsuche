package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Offline release checks against reviewed Zenodo records. No network or credentials needed. */
class MavenCitationTest {
    private static final String CONCEPT = "10.5281/zenodo.20951899";
    private static final String ARCHIVE = "10.5281/zenodo.25141550";
    private static final String RELEASE = "0.5.5";
    private static final String RRID = "RRID:SCR_029478";
    private static final String RRID_URL = "https://scicrunch.org/resolver/SCR_029478";
    private static final Map<String, String> SOURCES = Map.of(
            "10.5281/zenodo.25253704", "publication-report",
            "10.5281/zenodo.25217407", "software",
            "10.5281/zenodo.25124152", "software",
            "10.5281/zenodo.25135591", "software");

    private static JsonNode parse(ObjectMapper mapper, Path path) throws Exception {
        return mapper.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION.mappedFeature())
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(path.toFile());
    }

    @Test
    void softwareIdentity() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        JsonNode cff = parse(new ObjectMapper(new YAMLFactory()), root.resolve("CITATION.cff"));
        JsonNode archive = parse(new ObjectMapper(), root.resolve(".zenodo.json"));
        assertEquals("software", archive.path("upload_type").asText());
        assertEquals("software", cff.path("type").asText());
        assertEquals("Regelsuche", cff.path("title").asText());
        assertEquals(cff.get("title"), archive.get("title"));
        assertEquals("https://github.com/carstenartur/Regelsuche", cff.path("repository-code").asText());
        assertEquals(cff.path("license").asText(), archive.path("license").asText());
        assertEquals("https://orcid.org/" + archive.at("/creators/0/orcid").asText(),
                cff.at("/authors/0/orcid").asText());
        assertEquals("doi", cff.at("/identifiers/0/type").asText());
        assertEquals(CONCEPT, cff.at("/identifiers/0/value").asText());
        assertEquals("other", cff.at("/identifiers/1/type").asText());
        assertEquals(RRID, cff.at("/identifiers/1/value").asText());
        assertFalse(cff.has("doi"), "Do not assign a historical DOI to the current source");
        assertFalse(archive.has("doi"), "Zenodo assigns a new DOI for each release");
        String version = MavenPomTestSupport.directChildText(
                MavenPomTestSupport.parse(root.resolve("pom.xml")).getDocumentElement(), "version");
        assertTrue(version.matches("[0-9]+[.][0-9]+[.][0-9]+(-SNAPSHOT)?"), version);
        assertEquals(version, cff.path("version").asText());
        assertEquals(version, archive.path("version").asText());
    }

    @Test
    void referenceTargetsAndBadges() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        JsonNode cff = parse(new ObjectMapper(new YAMLFactory()), root.resolve("CITATION.cff"));
        JsonNode archive = parse(new ObjectMapper(), root.resolve(".zenodo.json"));
        verifyLinks(root, cff, archive);
    }

    @Test
    void rejectsWrongVersionDoiAndRelation() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        JsonNode cff = parse(new ObjectMapper(new YAMLFactory()), root.resolve("CITATION.cff"));
        JsonNode archive = parse(new ObjectMapper(), root.resolve(".zenodo.json"));
        verifyLinks(root, cff, archive);
        JsonNode links = archive.path("related_identifiers");
        ObjectNode ref = (ObjectNode) java.util.stream.StreamSupport.stream(links.spliterator(), false)
                .filter(link -> "doi".equals(link.path("scheme").asText())
                        && "references".equals(link.path("relation").asText()))
                .findFirst().orElseThrow();
        String original = ref.get("identifier").asText();
        ref.put("identifier", CONCEPT);
        assertThrows(AssertionError.class, () -> verifyLinks(root, cff, archive));
        ref.put("identifier", original);
        ref.put("relation", "isPartOf");
        assertThrows(AssertionError.class, () -> verifyLinks(root, cff, archive));
    }

    @Test
    void currentCitationMetadataRetainsAiProvenance() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        JsonNode cff = parse(new ObjectMapper(new YAMLFactory()), root.resolve("CITATION.cff"));
        JsonNode archive = parse(new ObjectMapper(), root.resolve(".zenodo.json"));
        JsonNode code = parse(new ObjectMapper(), root.resolve("codemeta.json"));
        for (String text : new String[] { cff.path("abstract").asText(),
                archive.path("notes").asText(), archive.path("description").asText(),
                code.path("description").asText() }) {
            verifyAiProvenance(text, "https://github.com/carstenartur/Regelsuche/blob/main/docs/ai-use.md");
        }
        verifyAiProvenance(Files.readString(root.resolve("CITATION.md")), "(docs/ai-use.md)");
        String description = archive.path("description").asText();
        assertTrue(description.contains("development contributions via GitHub Copilot"));
        assertTrue(description.contains("https://github.com/carstenartur/Regelsuche/pull/1"));
        assertTrue(description.contains("mathematical derivations, verification programs and manuscript preparation"));
    }

    @Test
    void currentCodeMetaDistinguishesRuntimeAndBuildRequirements() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        JsonNode code = parse(new ObjectMapper(), root.resolve("codemeta.json"));
        assertEquals("Java 25", code.path("runtimePlatform").asText());
        Set<String> requirements = new HashSet<>();
        JsonNode declared = code.path("softwareRequirements");
        assertTrue(declared.isArray());
        for (JsonNode requirement : declared) {
            assertTrue(requirement.isTextual());
            assertTrue(requirements.add(requirement.asText()), "Duplicate requirement");
        }
        assertEquals(Set.of("Java 25",
                "Apache Maven 3.9.9 or newer in the 3.x line for source builds",
                "Docker daemon for full verification and containerized workloads"), requirements);
    }

    @Test
    void rejectsMissingAiProvenanceOrPolicy() {
        String policy = "https://github.com/carstenartur/Regelsuche/blob/main/docs/ai-use.md";
        String disclosure = "Generative AI tools contributed substantially to this project. Artifact-specific provenance is undocumented where no supporting record exists. Automated verification is not independent human review.";
        verifyAiProvenance(disclosure + " See " + policy, policy);
        assertThrows(AssertionError.class, () -> verifyAiProvenance(disclosure, policy));
        assertThrows(AssertionError.class, () -> verifyAiProvenance(policy, policy));
        assertThrows(AssertionError.class, () -> verifyAiProvenance(
            disclosure.replace("not independent human review", "independent human review") + policy, policy));
    }

    private static void verifyAiProvenance(String text, String policy) {
        assertTrue(text.contains("Generative AI tools contributed substantially to this project"));
        assertTrue(text.contains("Artifact-specific provenance is undocumented where no supporting record exists"));
        assertTrue(text.contains("Automated verification is not independent human review"));
        assertTrue(text.contains(policy), "Missing AI-use policy link");
    }

    private static void verifyLinks(Path root, JsonNode cff, JsonNode archive) throws Exception {
        Set<String> targets = new HashSet<>();
        for (JsonNode ref : archive.path("related_identifiers")) {
            String id = ref.path("identifier").asText();
            assertTrue(targets.add(id), "Duplicate " + id);
            if ("references".equals(ref.path("relation").asText())) {
                if (RRID_URL.equals(id)) {
                    assertEquals("url", ref.path("scheme").asText(), id);
                    assertFalse(ref.has("resource_type"), id);
                } else {
                    assertTrue(SOURCES.containsKey(id), "Unverified reference " + id);
                    assertEquals(SOURCES.get(id), ref.path("resource_type").asText(), id);
                    assertEquals("doi", ref.path("scheme").asText(), id);
                }
            } else {
                assertFalse(SOURCES.containsKey(id) || RRID_URL.equals(id), "Wrong relation for " + id);
            }
        }
        assertTrue(targets.containsAll(SOURCES.keySet()), targets.toString());
        assertTrue(targets.contains(RRID_URL), "Missing RRID resolver");
        Set<String> citations = new HashSet<>();
        for (JsonNode ref : cff.path("references")) {
            String id = ref.path("doi").asText(ref.path("url").asText());
            assertEquals(id.startsWith("https://") ? "url" : "doi", ref.has("doi") ? "doi" : "url", id);
            assertEquals("publication-report".equals(SOURCES.get(id)) ? "report" : "software",
                    ref.path("type").asText(), id);
            assertTrue(citations.add(id), "Duplicate citation " + id);
        }
        assertEquals(SOURCES.keySet(), citations);
        assertTrue(targets.contains(cff.path("repository-code").asText()), "Missing repository link");
        String readme = Files.readString(root.resolve("README.md"));
        String citation = Files.readString(root.resolve("CITATION.md"));
        assertTrue(readme.contains("https://zenodo.org/badge/DOI/" + CONCEPT
                + ".svg)](https://doi.org/" + CONCEPT + ")"));
        assertTrue(citation.contains("https://doi.org/" + CONCEPT));
        for (String text : new String[] { readme, citation }) {
            assertTrue(text.contains(RRID));
            assertTrue(text.contains(RRID_URL));
            assertTrue(text.contains(" " + RELEASE + "](https://doi.org/" + ARCHIVE + ")"));
            for (String id : SOURCES.keySet()) {
                assertTrue(text.contains(id), "Missing citation " + id);
            }
        }
    }

}
