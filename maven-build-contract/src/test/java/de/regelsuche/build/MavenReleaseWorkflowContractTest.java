package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Platform authorization and ordering complement the real local Apache-plugin lifecycle test. */
class MavenReleaseWorkflowContractTest {
    @Test void prepareProducesBothCommitsBeforeAnyPublicationAndUsesTheCompleteReactor() throws Exception {
        var workflow = workflow();
        var steps = workflow.at("/jobs/prepare/steps");
        int qualification = index(steps, "Qualify complete CI for the exact main source");
        int bootstrap = index(steps, "Bootstrap the versioned release extension");
        int prepare = index(steps, "Maven prepare creates release and next SNAPSHOT commits");
        int artifact = index(steps, "Retain complete Maven preparation and CI provenance");
        int pr = index(steps, "Open protected release preparation PR");
        int ci = index(steps, "Start required CI for the exact prepared branch");
        assertTrue(qualification < bootstrap && bootstrap < prepare && prepare < artifact && artifact < pr && pr < ci);
        String command = steps.get(prepare).path("run").asText();
        assertTrue(command.contains("-Pfull release:prepare") && command.contains("-DpushChanges=false"));
        assertTrue(command.contains("-DdevelopmentVersion=\"$NEXT_VERSION\"") && !command.contains("release:update-versions"));
        assertTrue(steps.get(qualification).path("run").asText().contains("MavenReleaseCiQualificationTest#qualifyConfiguredMain"));
        assertTrue(steps.get(qualification).path("run").asText().contains("-Dregelsuche.releaseCi.sourceRevision=\"$SOURCE_COMMIT\""));
        for (var step : steps) {
            String run = step.path("run").asText();
            assertFalse(run.contains("gh release create") || run.contains("clean deploy") || run.contains("git push origin \"refs/tags/"));
            assertFalse(step.has("continue-on-error"));
        }
        assertEquals("inputs.dry_run != true", steps.get(pr).path("if").asText());
        assertTrue(steps.get(pr).path("run").asText().contains("Merge this PR with a merge commit"));
        assertEquals("write", workflow.at("/jobs/prepare/permissions/actions").asText());
        assertEquals("read", workflow.at("/permissions/actions").asText());
        assertFalse(workflow.at("/jobs/perform/permissions/actions").asText().equals("write"));
        assertEquals("inputs.dry_run != true", steps.get(ci).path("if").asText());
        assertTrue(steps.get(ci).path("run").asText().contains("= \"$DEVELOPMENT_COMMIT\""));
        assertTrue(steps.get(ci).path("run").asText().contains("gh workflow run gradle.yml --repo \"$GITHUB_REPOSITORY\" --ref \"release/prepare-v${VERSION}\""));
    }

    @Test void performRequiresMergedAncestryBeforeTagsAndDeploysOnlyThroughApachePerform() throws Exception {
        var workflow = workflow();
        var steps = workflow.at("/jobs/perform/steps");
        int proof = index(steps, "Verify merged preparation and exact qualified source");
        int bootstrap = index(steps, "Bootstrap extension at the current development version");
        int tag = index(steps, "Publish the already merged prepared tag");
        int perform = index(steps, "Maven perform builds fresh release distributions from the tag");
        int central = index(steps, "Maven perform publishes only the Java SDK closure to Central");
        int publish = index(steps, "Create GitHub Release");
        assertTrue(proof < bootstrap && bootstrap < tag && tag < perform && perform < central && central < publish);
        assertTrue(steps.get(proof).path("run").asText().contains("-Dregelsuche.releasePreparation.operation=verify"));
        for (int execution : List.of(perform, central)) {
            String run = steps.get(execution).path("run").asText();
            assertTrue(run.contains("release:perform") && run.contains("-DlocalCheckout=true"));
            assertTrue(run.contains("-Dproject.build.outputTimestamp=${SOURCE_EPOCH}"));
        }
        assertTrue(steps.get(central).path("run").asText().contains("-pl :regelsuche-discovery-sdk,:regelsuche-optimization-sdk,"));
        assertTrue(steps.get(central).path("run").asText().contains("-Dgoals='clean deploy'"));
        assertEquals("target/release-checkout", steps.get(publish).path("working-directory").asText());
        assertTrue(steps.get(publish).path("run").asText().contains("--notes-file \"docs/releases/${VERSION}.md\""));
        String text = Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/release.yml"));
        assertFalse(text.contains("./gradlew") || text.contains("ReleaseFollowUp") || text.contains("releaseMetadata.operation="));
        assertFalse(text.contains("git tag -a") || text.contains("--generate-notes"));
        assertTrue(text.contains("product_version_sha256=$(sha256sum product-version.properties"));
        assertTrue(text.contains("openapi_sha256=$(sha256sum app/src/main/resources/web/openapi/openapi.json"));
        assertTrue(text.contains("printf 'ci_qualification=%s\\n'"));
    }

    @Test void packagingSelectsTheCompleteAssetClosureWithoutReplayingForcedQualificationSuites() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        var roots = List.of("regelsuche-app", "regelsuche-discovery-sdk", "regelsuche-optimization-sdk",
            "regelsuche-plugin-api", "regelsuche-extension-api", "regelsuche-extension-runtime", "regelsuche-bom");
        var steps = workflow().at("/jobs/perform/steps");
        String run = steps.get(index(steps, "Maven perform builds fresh release distributions from the tag")).path("run").asText();
        assertTrue(run.contains("-pl " + roots.stream().map(a -> ":" + a).collect(java.util.stream.Collectors.joining(",")) + " -am "));
        assertTrue(run.contains("-DreleaseProfiles=full,sdk-release") && run.contains("-Dgoals='clean install'"));
        var models = new java.util.HashMap<String, org.w3c.dom.Element>();
        for (var pom : ReleaseMetadata.verifyPoms(root, ReleaseMetadata.version(root))) {
            var model = MavenPomTestSupport.parse(pom).getDocumentElement();
            models.put(MavenPomTestSupport.directChildText(model, "artifactId"), model);
        }
        var selected = new java.util.HashSet<String>();
        var pending = new java.util.ArrayDeque<>(roots);
        pending.add("regelsuche-parent");
        while (!pending.isEmpty()) {
            String artifact = pending.remove();
            if (!selected.add(artifact)) continue;
            var model = models.get(artifact);
            assertNotNull(model, artifact);
            var containers = new ArrayList<org.w3c.dom.Element>();
            containers.add(model);
            var profiles = MavenPomTestSupport.directChild(model, "profiles");
            if (profiles != null) for (var n = profiles.getFirstChild(); n != null; n = n.getNextSibling()) {
                if (n instanceof org.w3c.dom.Element profile && java.util.Set.of("full", "sdk-release")
                        .contains(MavenPomTestSupport.directChildText(profile, "id"))) containers.add(profile);
            }
            for (var container : containers) {
                var dependencies = MavenPomTestSupport.directChild(container, "dependencies");
                if (dependencies != null) for (var n = dependencies.getFirstChild(); n != null; n = n.getNextSibling()) {
                    if (n instanceof org.w3c.dom.Element dependency && "io.github.carstenartur".equals(MavenPomTestSupport.directChildText(dependency, "groupId")))
                        pending.add(MavenPomTestSupport.directChildText(dependency, "artifactId"));
                }
                var build = MavenPomTestSupport.directChild(container, "build");
                var plugins = MavenPomTestSupport.directChild(build, "plugins");
                if (plugins != null) for (var n = plugins.getFirstChild(); n != null; n = n.getNextSibling()) {
                    if (!(n instanceof org.w3c.dom.Element plugin)) continue;
                    String id = MavenPomTestSupport.directChildText(plugin, "artifactId");
                    if (!java.util.Set.of("maven-surefire-plugin", "maven-failsafe-plugin").contains(id)) continue;
                    var skip = plugin.getElementsByTagNameNS("*", "skipTests");
                    for (int i = 0; i < skip.getLength(); i++) assertNotEquals("false", skip.item(i).getTextContent().trim(),
                        artifact + " forces qualification tests in the packaging reactor; keep that authority in the qualified full CI");
                }
            }
        }
        var policy = new ObjectMapper().readTree(root.resolve("config/sdk/public-api.json").toFile());
        for (var module : policy.path("modules")) assertTrue(selected.contains(module.asText()), module.asText());
        assertTrue(selected.contains("regelsuche-bom") && selected.contains("regelsuche-app"));
        assertFalse(selected.contains("regelsuche-quality-aggregate") || selected.contains("maven-build-contract"));
    }

    @Test void extensionKeepsStandardApacheLifecycleAndAddsOnlyPublicationMetadata() {
        var standard = new org.apache.maven.shared.release.strategies.DefaultStrategy();
        var strategy = new ReleaseStrategy();
        var prepare = new ArrayList<>(strategy.getPreparePhases());
        prepare.removeIf(p -> p.startsWith("regelsuche-sync-"));
        prepare.replaceAll(p -> p.startsWith("regelsuche-scm-commit-") ? p.substring("regelsuche-".length()) : p);
        assertEquals(standard.getPreparePhases(), prepare);
        assertEquals(standard.getPerformPhases(), strategy.getPerformPhases());
        assertEquals(-1, strategy.getPreparePhases().indexOf(null));
        assertEquals(strategy.getPreparePhases().size(), strategy.getPreparePhases().stream().distinct().count());
        assertFalse(ReleaseCommitFiles.METADATA.contains("release.properties"));
        assertFalse(ReleaseCommitFiles.METADATA.stream().anyMatch(p -> p.endsWith("pom.xml")));
    }

    private static JsonNode workflow() throws Exception {
        return new ObjectMapper(new YAMLFactory()).readTree(Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/release.yml")));
    }
    private static int index(JsonNode steps, String name) {
        for (int i = 0; i < steps.size(); i++) if (name.equals(steps.get(i).path("name").asText())) return i;
        throw new AssertionError("Missing release step: " + name);
    }
}
