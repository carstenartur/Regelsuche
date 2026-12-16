package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Binds the current Maven producers and retained Java verifier to the required release gates. */
class MavenReleaseReadinessRetirementContractTest {
    private static final Path ROOT = Path.of(System.getProperty("regelsuche.repositoryRoot"));

    @Test
    void requiredMavenConsumerWaitsForProductionWhileRetainedReaderDoesNotGenerate() throws Exception {
        var aggregate = MavenVersionTestSupport.model(ROOT.resolve("regelsuche-quality-aggregate/pom.xml"));
        for (String artifact : List.of("regelsuche-app", "regelsuche-release")) {
            var dependency = MavenVersionTestSupport.unique(MavenVersionTestSupport.coordinates(
                MavenPomTestSupport.directChild(aggregate, "dependencies"), "dependency", "io.github.carstenartur:" + artifact)
                .stream().filter(d -> MavenPomTestSupport.directChild(d, "type") == null).toList(), artifact + " producer");
            assertEquals("test", MavenPomTestSupport.directChildText(dependency, "scope"));
            assertNull(MavenPomTestSupport.directChild(dependency, "version"));
        }
        var verification = MavenVersionTestSupport.unique(MavenVersionTestSupport.elements(aggregate, "execution").stream()
            .filter(e -> "verify-qualified-release-readiness".equals(MavenPomTestSupport.directChildText(e, "id"))).toList(),
            "qualified release lifecycle");
        var config = MavenPomTestSupport.directChild(verification, "configuration");
        assertEquals("de.regelsuche.quality.aggregate.MavenQualifiedReleaseReadinessIT",
            MavenPomTestSupport.directChildText(config, "test"));
        assertEquals("@{argLine} --enable-native-access=ALL-UNNAMED", MavenPomTestSupport.directChildText(config, "argLine"));

        String producer = Files.readString(ROOT.resolve(
            "regelsuche-quality-aggregate/src/test/java/de/regelsuche/quality/aggregate/MavenQualifiedReleaseReadinessIT.java"));
        int generated = producer.indexOf("runner.runQualified(input)");
        int written = producer.indexOf("runner.write(output, run)");
        int verified = producer.indexOf("ReleaseReadinessEvidenceVerifier.verify(output, root.resolve(\"docs/schemas\"))");
        assertTrue(generated >= 0 && generated < written && written < verified,
            "the actual Maven consumer must verify the output of the current production");
        assertTrue(producer.contains("app/target/reports/hidden-rule-pilot/report.json"));
        String retained = Files.readString(ROOT.resolve(
            "regelsuche-release/src/main/java/de/regelsuche/release/ReleaseReadinessEvidenceVerifier.java"));
        assertFalse(retained.contains("new ReleaseReadinessRunner") || retained.contains(".runQualified("),
            "the retained reader must not generate the evidence it is meant to verify");
        String reproduction = Files.readString(ROOT.resolve(
            "regelsuche-quality-aggregate/src/test/java/de/regelsuche/release/MavenPublicReproductionIT.java"));
        assertTrue(reproduction.contains("--enable-native-access=ALL-UNNAMED"));
        assertTrue(reproduction.contains("ReleaseReadinessEvidenceVerifier.verify("));
    }

    @Test
    void retiredHostVerifiersShareTheNativeDescriptorOwnedReader() throws Exception {
        for (String name : List.of("verify-release-readiness-evidence.py", "test-release-readiness-evidence.py",
                "release_readiness_bindings.py", "release_readiness_identities.py")) {
            assertFalse(Files.exists(ROOT.resolve("scripts").resolve(name)), name);
        }
        for (String file : List.of("release_readiness_files.py", "collect-quality-acceptance-evidence.py",
                "quality_acceptance_structure.py", "test-quality-acceptance-evidence.py"))
            assertFalse(Files.exists(ROOT.resolve("scripts").resolve(file)), file);
        assertTrue(Files.readString(ROOT.resolve("regelsuche-release/src/main/java/de/regelsuche/release/QualityAcceptanceCollection.java"))
            .contains("new OwnedReleaseEvidenceFiles(root)"));
    }

    @Test
    void qualifiedSourceCiRetainsReadinessEvidenceAndBindsItsReceiptBeforeReleasePerform() throws Exception {
        String ordinary = Files.readString(ROOT.resolve(".github/workflows/gradle.yml"));
        String release = Files.readString(ROOT.resolve(".github/workflows/release.yml"));
        // The authenticated ordinary CI owns these original full-reactor reports.
        // Packaging the already-qualified tag must not produce a replacement receipt.
        assertTrue(ordinary.contains("app/target/reports/hidden-rule-pilot/**"));
        assertTrue(ordinary.contains("regelsuche-quality-aggregate/target/reports/release-readiness-qualified/**"));

        var workflow = new ObjectMapper(new YAMLFactory()).readTree(release);
        var preparation = workflow.at("/jobs/prepare/steps");
        int qualified = step(preparation, "Qualify complete CI for the exact main source");
        int prepared = step(preparation, "Maven prepare creates release and next SNAPSHOT commits");
        int retained = step(preparation, "Retain complete Maven preparation and CI provenance");
        assertTrue(qualified < prepared && prepared < retained,
            "authenticate exact source CI before preparing and retaining its release provenance");
        String qualification = preparation.get(qualified).path("run").asText();
        assertTrue(qualification.contains("MavenReleaseCiQualificationTest#qualifyConfiguredMain"));
        assertTrue(qualification.contains("-Dregelsuche.releaseCi.sourceRevision=\"$SOURCE_COMMIT\""));
        assertTrue(qualification.contains("test -s build/reports/release-ci-qualification/qualification.json"));
        assertEquals("target/release-preparation/*", preparation.get(retained).at("/with/path").asText());
        assertEquals("error", preparation.get(retained).at("/with/if-no-files-found").asText());

        var publication = workflow.at("/jobs/perform/steps");
        int loaded = step(publication, "Load only a successful preparation from this workflow");
        int verified = step(publication, "Verify merged preparation and exact qualified source");
        int performed = step(publication, "Maven perform builds fresh release distributions from the tag");
        int collected = step(publication, "Collect and inspect release artifacts");
        assertTrue(loaded < verified && verified < performed && performed < collected,
            "verify the immutable preparation and source-CI receipt before performing the release");
        String load = publication.get(loaded).path("run").asText();
        assertTrue(load.contains(".conclusion == \"success\"") && load.contains(".repository.full_name == $repo"));
        assertTrue(load.contains("jq -r '.head_sha'") && load.contains("jq -r '.sourceRevision'"));
        assertTrue(publication.get(verified).path("run").asText()
            .contains("-Dregelsuche.releasePreparation.operation=verify"));
        for (int required : List.of(loaded, verified, performed)) {
            assertFalse(publication.get(required).has("if"), "release provenance cannot be an optional check");
            assertFalse(publication.get(required).has("continue-on-error"));
        }
        String manifest = publication.get(collected).path("run").asText();
        assertEquals("true", publication.get(collected).at("/env/CI_QUALIFIED").asText());
        assertTrue(manifest.contains("test -s ../release-preparation/qualification.json"));
        assertTrue(manifest.contains("printf 'ci_qualification=%s\\n' \"$(cat ../release-preparation/qualification.json)\""));
    }

    private static int step(JsonNode steps, String name) {
        for (int i = 0; i < steps.size(); i++)
            if (name.equals(steps.get(i).path("name").asText())) return i;
        throw new AssertionError("missing release step " + name);
    }

}
