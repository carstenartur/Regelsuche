package de.regelsuche.docs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GalleryConsistencyTest {
    private static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();
    private static final Path REPO_ROOT = locateRepoRoot();
    private static final Pattern GENERATED_LINK = Pattern.compile("generated/discovery/([^)]*(?:evidence\\.json|search-space\\.svg))");
    private static final Pattern README_EVIDENCE_LINK = Pattern.compile(
        "\\[([^\\]]+)]\\((docs/generated/discovery/([^/)]+)/evidence\\.json)\\)");
    private final DiscoveryEvidenceSchemaV1 schema = new DiscoveryEvidenceSchemaV1();

    @Test
    void regeneratingDiscoveryEvidencePreservesCuratedGallery(@TempDir Path repoRoot) throws IOException {
        Path gallery = Files.createDirectories(repoRoot.resolve("docs")).resolve("demo-gallery.md");
        String curated = """
            # Redaktionelle Galerie

            ![Aufnahme aus der Workbench](assets/screenshots/result.png)
            """;
        Files.writeString(gallery, curated, StandardCharsets.UTF_8);

        new DocsDiscoveryGalleryGenerator().generate(repoRoot);

        assertEquals(curated, Files.readString(gallery, StandardCharsets.UTF_8));
        assertTrue(Files.isRegularFile(repoRoot.resolve("docs/generated/discovery/index.json")));
        assertTrue(Files.isRegularFile(repoRoot.resolve("docs/generated/discovery/gallery.md")));
    }

    @Test
    void galleryReferencesOnlySuccessfulGeneratedEvidence() throws IOException {
        Path gallery = REPO_ROOT.resolve("docs/demo-gallery.md");
        Path generatedRoot = REPO_ROOT.resolve("docs/generated/discovery");
        String markdown = Files.readString(gallery, StandardCharsets.UTF_8);
        Set<Path> evidenceFiles = new HashSet<>();
        Set<Path> svgFiles = new HashSet<>();
        String generatedGallery = Files.readString(generatedRoot.resolve("gallery.md"), StandardCharsets.UTF_8);

        Matcher matcher = GENERATED_LINK.matcher(markdown);
        while (matcher.find()) {
            Path target = generatedRoot.resolve(matcher.group(1)).normalize();
            assertTrue(target.startsWith(generatedRoot), "Generated link must stay below docs/generated/discovery: " + target);
            assertTrue(Files.exists(target), "Generated gallery link must exist: " + target);
            if (target.getFileName().toString().equals("evidence.json")) {
                evidenceFiles.add(target);
            } else if (target.getFileName().toString().equals("search-space.svg")) {
                svgFiles.add(target);
            }
        }

        assertFalse(evidenceFiles.isEmpty(), "Gallery must link generated evidence.json files");
        assertEquals(evidenceFiles.size(), svgFiles.size(), "Each public evidence file must have a public SVG");
        for (Path evidenceFile : evidenceFiles) {
            JsonNode evidence = JSON.readTree(evidenceFile.toFile());
            assertTrue(evidence.path("success").asBoolean(), evidenceFile.toString());
            assertEquals(DocsDiscoveryGalleryGenerator.GENERATED_BY, evidence.path("generatedBy").asText());
            assertEquals(DiscoveryEvidenceSchemaV1.SCHEMA_ID, evidence.path("schemaId").asText());
            assertTrue(evidence.path("profiles").toString().contains("public"), evidenceFile.toString());
            schema.assertValidDocument(evidence, evidenceFile.getParent());
            Path svg = evidenceFile.getParent().resolve("search-space.svg");
            assertTrue(svgFiles.contains(svg), "Gallery must link SVG next to " + evidenceFile);
            assertTrue(generatedGallery.contains("[`" + evidence.path("canonicalEvidenceId").asText() + "`]("
                    + generatedRoot.relativize(evidenceFile).toString().replace('\\', '/') + ")"), evidenceFile.toString());
            assertTrue(generatedGallery.contains("[SVG](" + generatedRoot.relativize(svg).toString().replace('\\', '/')
                    + ")"), svg.toString());
            String svgContent = Files.readString(svg, StandardCharsets.UTF_8);
            assertTrue(svgContent.contains("data-scenario-id=\"" + evidence.path("scenarioId").asText() + "\""), svg.toString());
            assertTrue(svgContent.contains("data-generated-by=\"SearchSpaceGallerySvgWriter\""), svg.toString());
            assertTrue(svgContent.contains("data-evidence=\"evidence.json\""), svg.toString());
            assertTrue(svgContent.contains("class=\"edge bridge"), svg.toString());
            if (!evidence.path("reusedMacros").isEmpty()) {
                assertTrue(svgContent.contains("class=\"edge macro"), svg.toString());
            }
            assertTrue(evidence.path("nodeCount").asInt() > 4, "No tiny <=4 node graph may be the main evidence: " + evidenceFile);
            assertTrue(evidence.path("edgeCount").asInt() > 0, "Evidence must have at least one edge: " + evidenceFile);
            assertFalse(evidence.path("bridgeRulesUsed").isEmpty(), "Evidence must have non-empty bridgeRulesUsed: " + evidenceFile);
            assertFalse(evidence.path("learnedMacros").isEmpty(), "Evidence must have non-empty learnedMacros: " + evidenceFile);
            assertFalse(evidence.path("reusedMacros").isEmpty(), "Evidence must have non-empty reusedMacros: " + evidenceFile);
            String scenarioId = evidence.path("scenarioId").asText();
            if (scenarioId.equals("complete-square-factorization") || scenarioId.equals("sophie-germain")) {
                assertTrue(evidence.path("nodeCount").asInt() > 8,
                        "Public scenario must expose meaningful real search-space size (>8 nodes): " + evidenceFile);
            }
        }
    }

    @Test
    void readmeLinksResolveAndClaimsMatchGeneratedEvidence() throws IOException {
        String readme = Files.readString(REPO_ROOT.resolve("README.md"), StandardCharsets.UTF_8);
        assertReadmeEvidence(readme);
        assertTrue(Files.exists(REPO_ROOT.resolve("docs/demo-gallery.md")), "README gallery target must exist");
        assertFalse(readme.contains("search-space-sophie-germain-compact.svg"), "README must not use old manual/curated main graphics");
    }

    @Test
    void readmeCannotDropDuplicateOrBreakPublicEvidenceReferences() throws IOException {
        String readme = Files.readString(REPO_ROOT.resolve("README.md"), StandardCharsets.UTF_8);
        assertReadmeEvidence(readme);
        String target = "docs/generated/discovery/sophie-germain/evidence.json";
        assertTrue(readme.contains(target), "negative controls must replace an actual reference");
        for (String invalid : List.of("docs/demo-gallery.md",
                "docs/generated/discovery/complete-square/evidence.json",
                "docs/generated/discovery/missing/evidence.json")) {
            assertThrows(AssertionError.class, () -> assertReadmeEvidence(readme.replace(target, invalid)), invalid);
        }
        String identity = JSON.readTree(REPO_ROOT.resolve(target).toFile()).path("canonicalEvidenceId").asText();
        Pattern link = Pattern.compile("\\[[^\\]]+]\\(" + Pattern.quote(target) + "\\)");
        for (String delimiter : List.of("", "`", "``")) {
            String valid = "[" + delimiter + identity + delimiter + "](" + target + ")";
            assertReadmeEvidence(link.matcher(readme).replaceAll(Matcher.quoteReplacement(valid)));
            String invalid = "[" + delimiter + DiscoveryEvidenceSchemaV1.SCHEMA_ID
                + "#sha256:WRONG" + delimiter + "](" + target + ")";
            assertThrows(AssertionError.class, () -> assertReadmeEvidence(
                link.matcher(readme).replaceAll(Matcher.quoteReplacement(invalid))), invalid);
        }
    }

    private void assertReadmeEvidence(String readme) throws IOException {
        Matcher matcher = README_EVIDENCE_LINK.matcher(readme);
        Set<String> scenarios = new HashSet<>();
        int links = 0;
        while (matcher.find()) {
            links++;
            assertTrue(scenarios.add(matcher.group(3)), "README must not duplicate an evidence scenario");
            Path evidencePath = REPO_ROOT.resolve(matcher.group(2)).normalize();
            assertTrue(evidencePath.startsWith(REPO_ROOT.resolve("docs/generated/discovery")));
            assertTrue(Files.exists(evidencePath), "README evidence link must exist: " + matcher.group(2));
            JsonNode evidence = JSON.readTree(evidencePath.toFile());
            String canonicalId = evidence.path("canonicalEvidenceId").asText();
            assertTrue(canonicalId.startsWith(DiscoveryEvidenceSchemaV1.SCHEMA_ID + "#sha256:"), canonicalId);
            schema.assertValidDocument(evidence, evidencePath.getParent());
            String label = matcher.group(1).strip().replaceAll("^`+|`+$", "").strip();
            if (label.startsWith(DiscoveryEvidenceSchemaV1.SCHEMA_ID + "#sha256:")) {
                assertEquals(canonicalId, label, "a displayed canonical identity must match its record");
            }
            assertTrue(evidence.path("success").asBoolean(), matcher.group(1));
            assertFalse(evidence.path("bridgeRulesUsed").isEmpty(), matcher.group(1));
            assertFalse(evidence.path("learnedMacros").isEmpty(), matcher.group(1));
            assertFalse(evidence.path("reusedMacros").isEmpty(), matcher.group(1));
        }
        assertEquals(2, links, "README must link both generated public evidence scenarios");
        assertEquals(Set.of("complete-square", "sophie-germain"), scenarios);
    }

    @Test
    void generatedIndexMatchesPublicArtifacts() throws IOException {
        Path indexPath = REPO_ROOT.resolve("docs/generated/discovery/index.json");
        JsonNode index = JSON.readTree(indexPath.toFile());
        assertEquals(DocsDiscoveryGalleryGenerator.GENERATED_BY, index.path("generatedBy").asText());
        assertEquals(2, index.path("scenarios").size());
        for (JsonNode scenario : index.path("scenarios")) {
            assertTrue(scenario.path("success").asBoolean(), scenario.toString());
            assertTrue(Files.exists(indexPath.getParent().resolve(scenario.path("evidence").asText())), scenario.toString());
            assertTrue(Files.exists(indexPath.getParent().resolve(scenario.path("svg").asText())), scenario.toString());
        }
    }

    @Test
    void generatedDiscoveryReadmeExists() throws IOException {
        Path readmePath = REPO_ROOT.resolve("docs/generated/discovery/README.md");
        assertTrue(Files.exists(readmePath), "docs/generated/discovery/README.md must exist");
        String content = Files.readString(readmePath, StandardCharsets.UTF_8);
        assertTrue(content.contains("do not edit manually") || content.contains("generated"), "README must warn against manual edits");
        assertTrue(content.contains("generateDiscoveryGallery"), "README must reference the regeneration command");
    }

    @Test
    void oldWeakDiscoveryGraphicsAreNotPublicMainEvidence() throws IOException {
        String readme = Files.readString(REPO_ROOT.resolve("README.md"), StandardCharsets.UTF_8);
        String gallery = Files.readString(REPO_ROOT.resolve("docs/demo-gallery.md"), StandardCharsets.UTF_8);
        String publicDocs = readme + "\n" + gallery;
        assertFalse(publicDocs.contains("convergent-sophie-germain.svg"), "Old explanatory graph must not be public main evidence");
        assertFalse(publicDocs.contains("parametric-sophie-germain-discovery.png"), "Old screenshot must not be public main evidence");
        assertFalse(publicDocs.contains("source replay ids: none"), "Public docs must not expose empty replay ids");
        assertFalse(publicDocs.contains("source replay:"), "Public docs must not expose legacy replay ids");
    }

    private static Path locateRepoRoot() {
        Path candidate = Paths.get(".").toAbsolutePath().normalize();
        for (int i = 0; i < 6; i++) {
            if (Files.exists(candidate.resolve("README.md")) && Files.exists(candidate.resolve("pom.xml"))) {
                return candidate;
            }
            candidate = candidate.getParent();
            if (candidate == null) {
                break;
            }
        }
        throw new IllegalStateException("Could not locate repository root");
    }
}
