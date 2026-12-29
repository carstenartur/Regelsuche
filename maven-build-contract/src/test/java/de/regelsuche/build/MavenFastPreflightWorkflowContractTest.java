package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Cheap structural failures must stop costly authorities without serializing them against each other. */
class MavenFastPreflightWorkflowContractTest {
    private static final String MAIN_PUSH = "github.event_name == 'push' && github.ref == 'refs/heads/main'";
    private static final String QUALIFY_CACHE = "(" + MAIN_PUSH + ") || github.event_name == 'pull_request'";
    private static final String SUPPLY_CHAIN_STEP =
        "Check the complete Maven dependency inventory before expensive execution";
    private static final String SUPPLY_CHAIN_STARTED =
        "supply_chain_started=$(date --utc +%Y-%m-%dT%H:%M:%SZ)";
    private static final String SUPPLY_CHAIN_GRAPH =
        "mvn --batch-mode --no-transfer-progress -Pfull dependency:tree@export-current-maven-dependency-graph";
    private static final List<String> AUTHORITIES = List.of(
        "jmh-verification", "sympy-runtime-verification", "maven-product-verification", "optimization-sdk-distribution",
        "maven-git-free-verification", "maven-student-sdk-archive-qualification", "maven-polynomial-qualification",
        "maven-native-polynomial-study", "maven-typed-polynomial-study", "maven-schema-polynomial-study",
        "checked-proofs", "native-scalar-reproduction", "released-software-examples",
        "silverbox-scorer-qualification");

    @Test
    void staticPreflightIsAFailClosedPrerequisiteForEveryRequiredAuthority() throws Exception {
        String text = Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"));
        var jobs = new ObjectMapper(new YAMLFactory()).readTree(text).path("jobs");
        verifyPrerequisites(jobs);
    }

    @Test
    void researchPublicationKeepsTheRequiredCheckAndProtectsGeneratedReports() throws Exception {
        var jobs = new ObjectMapper(new YAMLFactory()).readTree(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
        var scope = jobs.required("research-scope");
        assertFalse(scope.has("continue-on-error"));
        var steps = scope.required("steps").valueStream().toList();
        var diff = steps.stream().filter(s -> "scope".equals(s.path("id").asText()))
            .findFirst().orElseThrow().required("run").asText();
        assertTrue(diff.contains("git diff --no-renames --name-only -z"));
        assertTrue(diff.contains("\"$path\" != docs/forschungsnotizen/*"));
        assertTrue(diff.contains("refs/heads/gh-pages"));
        assertTrue(steps.getLast().required("run").asText().contains(
            "MavenResearchNotesContractTest,MavenWebsiteAiDisclosureContractTest,MavenAiDisclosureContractTest"));
        var check = jobs.required("required-check");
        assertTrue(check.required("if").asText().contains("always()"));
        assertEquals(List.of("research-scope", "verification"),
            check.required("needs").valueStream().map(JsonNode::asText).toList());
        var reject = check.required("steps").get(0);
        assertEquals("exit 1", reject.required("run").asText());
        assertTrue(reject.required("if").asText().contains("needs.research-scope.result != 'success'"));
        assertTrue(reject.required("if").asText().contains(
            "needs.research-scope.outputs.notes != 'true' && needs.verification.result != 'success'"));
        var publish = jobs.required("publish-research");
        var condition = publish.required("if").asText();
        assertTrue(condition.contains(MAIN_PUSH));
        assertTrue(condition.contains("needs.required-check.result == 'success'"));
        assertTrue(condition.contains("needs.research-scope.outputs.notes == 'true'"));
        var script = publish.required("steps").valueStream().toList().getLast().required("run").asText();
        assertTrue(script.contains("git add -f -- forschungsnotizen"));
        assertTrue(script.contains("git ls-remote --exit-code origin refs/heads/main"));
        assertTrue(script.contains("git push origin HEAD:refs/heads/gh-pages"));
    }

    @Test
    void releaseQualificationUsesTheSameCompleteAuthorityInventory() throws Exception {
        ReleaseCiQualification.workflow(Files.readAllBytes(MavenPomTestSupport.repositoryRoot()
            .resolve(ReleaseCiQualification.WORKFLOW)));
    }

    private static void verifyPrerequisites(JsonNode jobs) {
        assertFalse(jobs.has("gradle-verification"), "Gradle is no longer a product authority");
        assertFalse(jobs.toString().contains("./gradlew") || jobs.toString().contains("gradle/actions/"),
            "required CI must execute the Maven-owned lifecycle");
        var preflight = jobs.path("preflight-contracts");
        assertFalse(preflight.isMissingNode(), "a failing cheap contract must be noticed before expensive execution");
        assertEquals("research-scope", preflight.path("needs").asText());
        assertTrue(preflight.path("if").asText().startsWith("needs.research-scope.outputs.notes != 'true' && ("));
        assertFalse(preflight.path("continue-on-error").asBoolean());
        assertTrue(preflight.path("timeout-minutes").asInt() > 0 && preflight.path("timeout-minutes").asInt() <= 10);
        String commands = preflight.path("steps").toString();
        assertTrue(commands.contains("-pl maven-build-contract,regelsuche-core"));
        String contractRun = preflight.path("steps").valueStream()
            .filter(step -> step.path("name").asText().equals(
                "Check build contracts and live strategy references before expensive execution"))
            .findFirst().orElseThrow().path("run").asText();
        List<String> invocations = contractRun.lines().map(String::strip)
            .filter(line -> !line.isEmpty() && !line.startsWith("#")).toList();
        assertEquals(1, invocations.size(), "preflight must execute one direct Maven command");
        String invocation = invocations.getFirst();
        assertTrue(invocation.startsWith("mvn ") && invocation.endsWith(" test"));
        var selection = Pattern.compile("(?:^|\\s)(['\"]?)-Dtest=([^\\s'\"]+)\\1(?=\\s|$)")
            .matcher(invocation);
        assertTrue(selection.find(), "preflight must select the cheap contract tests");
        List<String> tests = List.of(selection.group(2).split(","));
        assertFalse(selection.find(), "a later selector must not override the required tests");
        assertTrue(tests.stream().noneMatch(test -> test.startsWith("!")),
            "preflight must not exclude required tests");
        assertTrue(tests.containsAll(List.of("Maven*ContractTest", "StrategyCodeReferencesTest",
            "MavenCuratedReleaseNotesTest", "MavenReleasePluginLifecycleTest", "MavenIndependentReproductionBootstrapTest")),
            "release-notes, release-plugin and independent bootstrap checks must run before expensive builds");
        var releaseIntegration = Pattern.compile(
            "(?:^|\\s)(['\"]?)-Dregelsuche\\.releasePlugin\\.integration=([^\\s'\"]+)\\1(?=\\s|$)")
            .matcher(invocation);
        assertTrue(releaseIntegration.find(), "preflight must explicitly activate the real release-plugin lifecycle");
        assertEquals("true", releaseIntegration.group(2), "the real release-plugin lifecycle must be enabled");
        assertFalse(releaseIntegration.find(), "a later property must not override release-plugin activation");
        var bootstrapIntegration = Pattern.compile(
            "(?:^|\\s)(['\"]?)-Dregelsuche\\.reproduction\\.bootstrap=([^\\s'\"]+)\\1(?=\\s|$)")
            .matcher(invocation);
        assertTrue(bootstrapIntegration.find(), "preflight must explicitly activate the actual Maven bootstrap");
        assertEquals("true", bootstrapIntegration.group(2), "the actual Maven bootstrap must be enabled");
        assertFalse(bootstrapIntegration.find(), "a later property must not override bootstrap activation");
        assertFalse(commands.contains("-DskipTests"));
        assertFalse(commands.contains("continue-on-error"));
        verifySupplyChainPreflight(preflight);
        for (String name : AUTHORITIES) {
            assertEquals("preflight-contracts", jobs.path(name).path("needs").asText(), name);
            assertFalse(jobs.path(name).path("if").asText().contains("always()"), name);
        }
        var archives = jobs.required("typed-external-polynomial-comparison");
        assertEquals(List.of("preflight-contracts", "maven-typed-polynomial-study", "maven-native-polynomial-study"),
            archives.required("needs").valueStream().map(n -> n.asText()).toList());
        assertFalse(archives.required("if").asText().contains("always()"));
        var aggregate = jobs.path("verification");
        var required = new java.util.HashSet<>(AUTHORITIES);
        required.add("preflight-contracts");
        required.add("pr-reactors");
        required.add("typed-external-polynomial-comparison");
        assertEquals(required, aggregate.path("needs").valueStream().map(JsonNode::asText)
            .collect(java.util.stream.Collectors.toSet()), "the aggregate must depend on every Maven authority");
        assertTrue(aggregate.path("if").asText().contains("always()"));
        assertTrue(aggregate.path("steps").toString().contains("needs.preflight-contracts.result != 'success'"));
        assertTrue(aggregate.path("steps").toString().contains("needs.released-software-examples.result != 'success'"),
            "a failed released consumer must reject the aggregate");
    }

    @Test
    void rejectsReleasedConsumerFailureOmittedFromTheAggregate() throws Exception {
        var jobs = (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(Files.readString(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"))).path("jobs");
        verifyPrerequisites(jobs);
        for (JsonNode step : jobs.at("/verification/steps")) {
            if (step.path("if").asText().contains("needs.released-software-examples.result")) {
                ((ObjectNode) step).put("if", step.path("if").asText().replace(
                    " || needs.released-software-examples.result != 'success'", ""));
            }
        }
        assertThrows(AssertionError.class, () -> verifyPrerequisites(jobs));
    }

    @Test
    void rejectsLegacyGradleAuthorityAndMissingMavenPreflightDependencies() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        var jobs = (ObjectNode) new ObjectMapper(new YAMLFactory())
            .readTree(Files.readString(root.resolve(".github/workflows/gradle.yml"))).path("jobs");
        var oldAuthority = jobs.deepCopy();
        oldAuthority.set("gradle-verification", jobs.path("maven-product-verification").deepCopy());
        assertThrows(AssertionError.class, () -> verifyPrerequisites(oldAuthority));
        var missingPrerequisite = jobs.deepCopy();
        ((ObjectNode) missingPrerequisite.path("maven-product-verification")).remove("needs");
        assertThrows(AssertionError.class, () -> verifyPrerequisites(missingPrerequisite));
        var detachedProduct = jobs.deepCopy();
        var needs = (com.fasterxml.jackson.databind.node.ArrayNode) detachedProduct.path("verification").path("needs");
        for (int i = 0; i < needs.size(); i++) {
            if (needs.get(i).asText().equals("maven-product-verification")) { needs.remove(i); break; }
        }
        assertThrows(AssertionError.class, () -> verifyPrerequisites(detachedProduct));
    }

    @Test
    void rejectsReleaseNotesChecksOmittedFromThePreflightSelection() throws Exception {
        var jobs = (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(Files.readString(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"))).path("jobs");
        String run = jobs.at("/preflight-contracts/steps").valueStream()
            .map(step -> step.path("run").asText()).filter(command -> command.contains("-Dtest="))
            .findFirst().orElseThrow();
        String omitted = run.replace(",MavenCuratedReleaseNotesTest", "");
        for (String invalid : List.of(
                omitted + "\n# MavenCuratedReleaseNotesTest must be selected, not merely mentioned.\n",
                "# '-Dtest=Maven*ContractTest,StrategyCodeReferencesTest,MavenCuratedReleaseNotesTest'\n" + omitted,
                run.replace("MavenCuratedReleaseNotesTest", "MavenCuratedReleaseNotesTest,!MavenCuratedReleaseNotesTest"),
                run.replace(" test", " '-Dtest=StrategyCodeReferencesTest' test"))) {
            ObjectNode changed = jobs.deepCopy();
            for (JsonNode step : changed.at("/preflight-contracts/steps")) {
                if (step.path("run").asText().contains("-Dtest=")) {
                    ((ObjectNode) step).put("run", invalid);
                }
            }
            assertThrows(AssertionError.class, () -> verifyPrerequisites(changed), invalid);
        }
    }

    @Test
    void rejectsReleasePluginLifecycleOmittedFromThePreflightSelection() throws Exception {
        var jobs = (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(Files.readString(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"))).path("jobs");
        verifyPrerequisites(jobs);
        var step = (ObjectNode) jobs.at("/preflight-contracts/steps").valueStream()
            .filter(candidate -> candidate.path("name").asText().equals(
                "Check build contracts and live strategy references before expensive execution"))
            .findFirst().orElseThrow();
        String run = step.path("run").asText();
        String omitted = run.replace("MavenReleasePluginLifecycleTest,", "")
            .replace(",MavenReleasePluginLifecycleTest", "");
        assertNotEquals(run, omitted, "the negative control must remove the actual selected class");
        step.put("run", omitted + "\n# MavenReleasePluginLifecycleTest remains required.\n");
        assertThrows(AssertionError.class, () -> verifyPrerequisites(jobs));
    }

    @Test
    void rejectsMissingDisabledOrShadowedReleasePluginActivation() throws Exception {
        var jobs = (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(Files.readString(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"))).path("jobs");
        verifyPrerequisites(jobs);
        String property = "-Dregelsuche.releasePlugin.integration=true";
        for (String replacement : List.of("", "-Dregelsuche.releasePlugin.integration=false",
                property + " -Dregelsuche.releasePlugin.integration=false")) {
            var changed = jobs.deepCopy();
            var step = (ObjectNode) changed.at("/preflight-contracts/steps").valueStream()
                .filter(candidate -> candidate.path("name").asText().equals(
                    "Check build contracts and live strategy references before expensive execution"))
                .findFirst().orElseThrow();
            String run = step.path("run").asText();
            assertTrue(run.contains(property), "the negative control must change the actual activation property");
            step.put("run", run.replace(property, replacement));
            assertThrows(AssertionError.class, () -> verifyPrerequisites(changed), replacement);
        }
    }

    @Test
    void rejectsOmittedDisabledOrShadowedBootstrapQualification() throws Exception {
        var jobs = (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(Files.readString(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"))).path("jobs");
        verifyPrerequisites(jobs);
        String property = "-Dregelsuche.reproduction.bootstrap=true";
        String run = jobs.at("/preflight-contracts/steps").valueStream()
            .filter(step -> step.path("name").asText().equals(
                "Check build contracts and live strategy references before expensive execution"))
            .findFirst().orElseThrow().path("run").asText();
        for (String invalid : List.of(run.replace(",MavenIndependentReproductionBootstrapTest", ""),
                run.replace(property, ""), run.replace(property, "-Dregelsuche.reproduction.bootstrap=false"),
                run.replace(property, property + " -Dregelsuche.reproduction.bootstrap=false"))) {
            var changed = jobs.deepCopy();
            var step = (ObjectNode) changed.at("/preflight-contracts/steps").valueStream()
                .filter(candidate -> candidate.path("name").asText().equals(
                    "Check build contracts and live strategy references before expensive execution"))
                .findFirst().orElseThrow();
            step.put("run", invalid);
            assertThrows(AssertionError.class, () -> verifyPrerequisites(changed), invalid);
        }
    }

    @Test
    void fullSupplyChainPreflightRunsBeforeTheManagedReaderSeed() throws Exception {
        verifySupplyChainPreflight(preflight());
    }

    @Test
    void rejectsMissingOrReducedSupplyChainGraphs() throws Exception {
        var baseline = preflight();
        verifySupplyChainPreflight(baseline);
        String script = supplyChainStep(baseline).path("run").asText();
        for (String graph : List.of("", SUPPLY_CHAIN_GRAPH.replace("-Pfull ", ""),
                SUPPLY_CHAIN_GRAPH.replace("-Pfull ", "-Pfull -pl maven-build-contract "),
                SUPPLY_CHAIN_GRAPH + " -Dscope=runtime",
                SUPPLY_CHAIN_GRAPH + " -Dincludes=io.github.carstenartur:*",
                SUPPLY_CHAIN_GRAPH + " -Dexcludes=org.apache.sshd:*",
                SUPPLY_CHAIN_GRAPH.replace("dependency:tree@export-current-maven-dependency-graph", "dependency:tree"))) {
            var changed = baseline.deepCopy();
            supplyChainStep(changed).put("run", script.replace(SUPPLY_CHAIN_GRAPH, graph));
            assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(changed), graph);
        }
        var missing = baseline.deepCopy();
        var steps = (com.fasterxml.jackson.databind.node.ArrayNode) missing.path("steps");
        steps.remove(steps.valueStream().toList().indexOf(supplyChainStep(missing)));
        assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(missing));
    }

    @Test
    void rejectsLateSupplyChainTimestampsAndConditionalExecution() throws Exception {
        var baseline = preflight();
        verifySupplyChainPreflight(baseline);
        String script = supplyChainStep(baseline).path("run").asText();
        var lateTimestamp = baseline.deepCopy();
        supplyChainStep(lateTimestamp).put("run", script.replace(SUPPLY_CHAIN_STARTED + "\n", "")
            .replace(SUPPLY_CHAIN_GRAPH, SUPPLY_CHAIN_GRAPH + "\n" + SUPPLY_CHAIN_STARTED));
        assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(lateTimestamp));
        for (String field : List.of("if", "continue-on-error")) {
            var conditional = baseline.deepCopy();
            supplyChainStep(conditional).put(field, "${{ github.event_name == 'push' }}");
            assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(conditional), field);
        }
        var ignoredFailure = baseline.deepCopy();
        supplyChainStep(ignoredFailure).put("run", script.replace(SUPPLY_CHAIN_GRAPH, SUPPLY_CHAIN_GRAPH + " || true"));
        assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(ignoredFailure));
    }

    @Test
    void rejectsSupplyChainAdaptersThatCanPassWithoutTheRequiredTests() throws Exception {
        var baseline = preflight();
        verifySupplyChainPreflight(baseline);
        String script = supplyChainStep(baseline).path("run").asText();
        for (String invalid : List.of(
                script.replace("-Dtest=MavenSupplyChainPreflight", "-Dtest=OtherTest"),
                script.replace("-DfailIfNoTests=true", "-DfailIfNoTests=false"),
                script.replace("-Dsurefire.failIfNoSpecifiedTests=true", ""),
                script.replace("-DfailIfNoTests=true", "-DskipTests -DfailIfNoTests=true"),
                script.replace("$supply_chain_started", "$(date --utc +%Y-%m-%dT%H:%M:%SZ)"))) {
            var changed = baseline.deepCopy();
            supplyChainStep(changed).put("run", invalid);
            assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(changed), invalid);
        }
    }

    @Test
    void rejectsSupplyChainVerificationAfterTheManagedReaderSeed() throws Exception {
        var changed = preflight();
        verifySupplyChainPreflight(changed);
        var steps = (com.fasterxml.jackson.databind.node.ArrayNode) changed.path("steps");
        var supplyChain = supplyChainStep(changed);
        steps.remove(steps.valueStream().toList().indexOf(supplyChain));
        steps.add(supplyChain);
        assertThrows(AssertionError.class, () -> verifySupplyChainPreflight(changed));
    }

    private static void verifySupplyChainPreflight(JsonNode job) {
        var step = supplyChainStep(job);
        assertFalse(step.has("if"), "the current full dependency inventory is mandatory for every preflight");
        assertFalse(step.has("continue-on-error"), "a failed supply-chain scan must stop expensive jobs");
        assertEquals("bash", step.path("shell").asText());
        var commands = step.path("run").asText().replace("\\\r\n", " ").replace("\\\n", " ")
            .lines().map(String::strip).filter(line -> !line.isEmpty() && !line.startsWith("#"))
            .map(line -> line.replaceAll("\\s+", " ")).toList();
        assertEquals(4, commands.size(), "capture freshness, generate every module graph, then run the scanner");
        assertEquals("set -euo pipefail", commands.get(0));
        assertEquals(SUPPLY_CHAIN_STARTED, commands.get(1), "capture the timestamp before graph generation");
        assertEquals(SUPPLY_CHAIN_GRAPH, commands.get(2),
            "the full dependency goal must not select modules, filter scopes/artifacts, or run a product build");
        assertEquals("mvn --batch-mode --no-transfer-progress -pl regelsuche-quality "
            + "-Dtest=MavenSupplyChainPreflight "
            + "\"-Dregelsuche.preflight.graphStartedAt=$supply_chain_started\" "
            + "-DfailIfNoTests=true -Dsurefire.failIfNoSpecifiedTests=true test", commands.get(3),
            "the explicit quality adapter must require executed tests and the original graph timestamp");
        var steps = job.path("steps").valueStream().toList();
        assertTrue(steps.indexOf(step) < steps.indexOf(submissionStep(job, "maven-reader-seed")),
            "fresh vulnerability failures must stop the managed-reader work too");
    }

    private static ObjectNode supplyChainStep(JsonNode job) {
        var matches = job.path("steps").valueStream()
            .filter(step -> step.path("name").asText().equals(SUPPLY_CHAIN_STEP)).toList();
        assertEquals(1, matches.size(), "exactly one mandatory full dependency preflight is required");
        return (ObjectNode) matches.getFirst();
    }

    @Test
    void managedSubmissionCacheUsesValidatedMainPushAndTheCleanCheckoutKey() throws Exception {
        verifySubmissionCache(preflight());
    }

    @Test
    void rejectsUntrustedOrUnvalidatedCachePublication() throws Exception {
        for (String condition : List.of("${{ always() }}",
                "${{ github.event_name == 'pull_request' }}",
                "${{ " + MAIN_PUSH + " }}")) {
            var job = preflight();
            submissionStep(job, "actions/cache/save@").put("if", condition);
            assertThrows(AssertionError.class, () -> verifySubmissionCache(job), condition);
        }
        var job = preflight();
        submissionStep(job, "maven-submission-validate").put("run", "mvn validate || true");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(job));
    }

    @Test
    void rejectsIncompatibleCachePathsAndHashingAfterGeneratedPoms() throws Exception {
        var changedPath = preflight();
        ((ObjectNode) submissionStep(changedPath, "actions/cache/save@").path("with"))
                .put("path", "build/maven-repository");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(changedPath));
        var lateHash = preflight();
        ((ObjectNode) submissionStep(lateHash, "actions/cache/save@").path("with"))
                .put("key", "Linux-jdk21-temurin-maven-${{ hashFiles('**/pom.xml') }}");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(lateHash));
        var lateLookup = preflight();
        var steps = (com.fasterxml.jackson.databind.node.ArrayNode) lateLookup.path("steps");
        steps.add(steps.remove(1));
        assertThrows(AssertionError.class, () -> verifySubmissionCache(lateLookup));
    }

    @Test
    void rejectsMissingOfflineGraphOrPublicationWithoutQualifiedStage() throws Exception {
        var noOffline = preflight();
        var validate = submissionStep(noOffline, "maven-submission-validate");
        validate.put("run", validate.path("run").asText().replace("--offline ", ""));
        assertThrows(AssertionError.class, () -> verifySubmissionCache(noOffline));
        var noStage = preflight();
        submissionStep(noStage, "actions/cache/save@").put("if",
                "${{ " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(noStage));
    }

    @Test
    void submissionSettingsPreserveTheDefaultHttpBlockerWithoutChangingCentralIdentity() throws Exception {
        var settings = MavenPomTestSupport.parse(MavenPomTestSupport.repositoryRoot()
                .resolve(".mvn/managed-submission-settings.xml")).getDocumentElement();
        assertEquals("settings", settings.getLocalName());
        var mirrors = settings.getElementsByTagNameNS("*", "mirror");
        assertEquals(1, mirrors.getLength());
        var mirror = (org.w3c.dom.Element) mirrors.item(0);
        assertEquals("maven-default-http-blocker", MavenPomTestSupport.directChildText(mirror, "id"));
        assertEquals("external:http:*", MavenPomTestSupport.directChildText(mirror, "mirrorOf"));
        assertEquals("true", MavenPomTestSupport.directChildText(mirror, "blocked"));
        assertNull(MavenPomTestSupport.directChild(settings, "profiles"));
        assertNull(MavenPomTestSupport.directChild(settings, "servers"));
        assertNull(MavenPomTestSupport.directChild(settings, "localRepository"));
    }

    private static void verifySubmissionCache(JsonNode job) {
        var steps = job.path("steps");
        var lookup = submissionStep(job, "maven-submission-cache");
        var validate = submissionStep(job, "maven-submission-validate");
        var stage = submissionStep(job, "maven-submission-stage");
        var save = submissionStep(job, "maven-submission-save");
        var restore = submissionStep(job, "maven-submission-restore");
        assertEquals(lookup, steps.get(1), "capture the key directly after the clean checkout");
        assertEquals("${{ " + QUALIFY_CACHE + " }}", lookup.path("if").asText());
        assertTrue(lookup.path("uses").asText().startsWith("actions/cache/restore@"));
        assertTrue(lookup.path("with").path("lookup-only").asBoolean(), "keep the regular Maven restore");
        assertEquals("~/.m2/repository", lookup.path("with").path("path").asText());
        assertEquals("${{ runner.os }}-jdk21-temurin-maven-${{ hashFiles('**/pom.xml') }}",
                lookup.path("with").path("key").asText());
        assertEquals("${{ (" + QUALIFY_CACHE + ") && steps.maven-submission-cache.outputs.cache-hit != 'true' }}",
                validate.path("if").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "work=$(mktemp -d \"$RUNNER_TEMP/managed-maven-submission.XXXXXXXX\")",
            "seed=\"$HOME/.m2/managed-reader-seed-3.9.15-v1\"",
            "java maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java \"$seed/repository\" \"$work/repository\"",
            "reader_maven=$(command -v mvn)",
            "\"$reader_maven\" -v > \"$work/installed-maven-version.log\"",
            "cat \"$work/installed-maven-version.log\"",
            "if ! java maven-build-contract/src/test/java/de/regelsuche/build/ManagedSubmissionCacheEvidence.java version \"$work/installed-maven-version.log\"; then",
            "  archive=\"$work/apache-maven-3.9.15-bin.tar.gz\"",
            "  if [[ -f \"$seed/apache-maven-3.9.15-bin.tar.gz\" ]]; then",
            "    cp \"$seed/apache-maven-3.9.15-bin.tar.gz\" \"$archive\"",
            "  else",
            "    curl --fail --silent --show-error --location --proto =https --proto-redir =https --retry 3 --retry-max-time 90 --max-time 60 --output \"$archive\" https://archive.apache.org/dist/maven/maven-3/3.9.15/binaries/apache-maven-3.9.15-bin.tar.gz",
            "  fi",
            "  printf '%s  %s\\n' '33d81e0ec785f0207e3e5e3ffb61863e1dca5784c15ac3fb5ff105f69cffbea484eb8d473ea60467a63f7b0570eef8622f2fed8eee96acbe668aa313391cddb3' \"$archive\" | sha512sum --check --strict",
            "  tar -xzf \"$archive\" -C \"$work\"",
            "  reader_maven=\"$work/apache-maven-3.9.15/bin/mvn\"",
            "fi",
            "\"$reader_maven\" -v | tee \"$work/reader-version.log\"",
            "java maven-build-contract/src/test/java/de/regelsuche/build/ManagedSubmissionCacheEvidence.java version \"$work/reader-version.log\"",
            "maven_args=(--batch-mode --no-transfer-progress --strict-checksums --global-settings .mvn/managed-submission-settings.xml --settings .mvn/managed-submission-settings.xml \"-Dmaven.repo.local=$work/repository\")",
            "graph_args=(com.github.ferstl:depgraph-maven-plugin:4.0.3:graph -DgraphFormat=json -DoutputFileName=maven-dependency-submission-action-depgraph.json)",
            "\"$reader_maven\" \"${maven_args[@]}\" validate 2>&1 | tee \"$work/online-validate.log\"",
            "\"$reader_maven\" \"${maven_args[@]}\" \"${graph_args[@]}\" 2>&1 | tee \"$work/online-graph.log\"",
            "\"$reader_maven\" \"${maven_args[@]}\" --offline validate 2>&1 | tee \"$work/offline-validate.log\"",
            "\"$reader_maven\" \"${maven_args[@]}\" --offline \"${graph_args[@]}\" 2>&1 | tee \"$work/offline-graph.log\"",
            "java maven-build-contract/src/test/java/de/regelsuche/build/ManagedSubmissionCacheEvidence.java verify \"$work\"",
            "printf 'root=%s\\n' \"$work\" >> \"$GITHUB_OUTPUT\""), validate.path("run").asText().stripTrailing().lines().toList());
        assertFalse(validate.path("continue-on-error").asBoolean());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}",
                stage.path("if").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "mv \"$HOME/.m2/repository\" \"$SUBMISSION_STAGE_ROOT/regular-repository\"",
            "mv \"$SUBMISSION_STAGE_ROOT/repository\" \"$HOME/.m2/repository\""), stage.path("run").asText().stripTrailing().lines().toList());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-stage.outcome == 'success' }}",
                save.path("if").asText());
        assertEquals("${{ always() && !cancelled() && " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}",
                restore.path("if").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "if [[ -d \"$SUBMISSION_STAGE_ROOT/regular-repository\" ]]; then",
            "  if [[ -e \"$HOME/.m2/repository\" ]]; then",
            "    mv \"$HOME/.m2/repository\" \"$SUBMISSION_STAGE_ROOT/qualified-repository\"",
            "  fi",
            "  mv \"$SUBMISSION_STAGE_ROOT/regular-repository\" \"$HOME/.m2/repository\"",
            "fi"), restore.path("run").asText().stripTrailing().lines().toList());
        assertEquals("${{ steps.maven-submission-validate.outputs.root }}", stage.path("env").path("SUBMISSION_STAGE_ROOT").asText());
        assertEquals(stage.path("env"), restore.path("env"));
        assertEquals(lookup.path("uses").asText().replace("/restore@", "/save@"), save.path("uses").asText());
        assertEquals(lookup.path("with").path("path"), save.path("with").path("path"));
        assertEquals("${{ steps.maven-submission-cache.outputs.cache-primary-key }}",
                save.path("with").path("key").asText());
        var ordered = steps.valueStream().toList();
        int contracts = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).path("run").asText().contains("Maven*ContractTest,StrategyCodeReferencesTest")) contracts = i;
        }
        assertTrue(contracts >= 0 && contracts < ordered.indexOf(validate));
        assertTrue(ordered.indexOf(validate) < ordered.indexOf(stage));
        assertTrue(ordered.indexOf(stage) < ordered.indexOf(save));
        assertTrue(ordered.indexOf(save) < ordered.indexOf(restore));
        verifyReaderSeed(job, validate, stage, restore);
    }


    private static void verifyReaderSeed(JsonNode job, JsonNode validate, JsonNode stage, JsonNode restore) {
        var seed = submissionStep(job, "maven-reader-seed");
        var prepare = submissionStep(job, "maven-reader-seed-prepare");
        var save = submissionStep(job, "maven-reader-seed-save");
        var primarySave = submissionStep(job, "maven-submission-save");
        assertEquals(validate.path("if"), seed.path("if"));
        assertTrue(seed.path("uses").asText().startsWith("actions/cache/restore@"));
        assertFalse(seed.path("with").path("lookup-only").asBoolean());
        assertFalse(seed.path("with").has("restore-keys"), "never restore the ordinary Maven cache as a reader seed");
        assertEquals("~/.m2/managed-reader-seed-3.9.15-v1", seed.path("with").path("path").asText());
        assertEquals("${{ runner.os }}-jdk21-temurin-managed-reader-seed-maven-3.9.15-v1",
                seed.path("with").path("key").asText());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success'"
                + " && steps.maven-reader-seed.outputs.cache-hit != 'true' }}", prepare.path("if").asText());
        assertEquals("${{ steps.maven-submission-validate.outputs.root }}",
                prepare.path("env").path("SUBMISSION_STAGE_ROOT").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "seed=\"$HOME/.m2/managed-reader-seed-3.9.15-v1\"",
            "mkdir \"$seed\"",
            "java maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java \"$SUBMISSION_STAGE_ROOT/repository\" \"$seed/repository\"",
            "if [[ -f \"$SUBMISSION_STAGE_ROOT/apache-maven-3.9.15-bin.tar.gz\" ]]; then",
            "  cp \"$SUBMISSION_STAGE_ROOT/apache-maven-3.9.15-bin.tar.gz\" \"$seed/\"",
            "fi"), prepare.path("run").asText().stripTrailing().lines().toList());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-reader-seed-prepare.outcome == 'success'"
                + " && steps.maven-submission-save.outcome == 'success'"
                + " && steps.maven-submission-restore.outcome == 'success' }}", save.path("if").asText());
        assertEquals(seed.path("uses").asText().replace("/restore@", "/save@"), save.path("uses").asText());
        assertEquals(seed.path("with"), save.path("with"));
        assertNotEquals(primarySave.path("with").path("path"), save.path("with").path("path"));
        var steps = job.path("steps").valueStream().toList();
        assertTrue(steps.indexOf(seed) < steps.indexOf(validate));
        assertTrue(steps.indexOf(validate) < steps.indexOf(prepare));
        assertTrue(steps.indexOf(prepare) < steps.indexOf(stage));
        assertTrue(steps.indexOf(restore) < steps.indexOf(save));
    }

    @Test
    void rejectsMixedResolverProvenanceAndUntrustedReaderSeedPublication() throws Exception {
        var mixed = preflight();
        var validate = submissionStep(mixed, "maven-submission-validate");
        validate.put("run", validate.path("run").asText().replace("$seed/repository", "$HOME/.m2/repository"));
        assertThrows(AssertionError.class, () -> verifySubmissionCache(mixed));
        var noOriginGuard = preflight();
        var check = submissionStep(noOriginGuard, "maven-submission-validate");
        check.put("run", check.path("run").asText().replace("java maven-build-contract/src/test/java/de/regelsuche/build/ManagedSubmissionCacheEvidence.java verify \"$work\"", "true"));
        assertThrows(AssertionError.class, () -> verifySubmissionCache(noOriginGuard));
        var untrusted = preflight();
        submissionStep(untrusted, "maven-reader-seed-save").put("if", "${{ always() }}");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(untrusted));
    }

    @Test
    void exactReaderEvidenceRejectsWrongVersionAndEveryUnavailableOrigin(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        var version = directory.resolve("reader-version.log");
        String correctVersion = "Apache Maven 3.9.15 (example)\nJava version: 25\n";
        Files.writeString(version, correctVersion);
        var logs = List.of("online-validate.log", "online-graph.log",
                "offline-validate.log", "offline-graph.log");
        for (String name : logs) {
            Files.writeString(directory.resolve(name), "[INFO] BUILD SUCCESS\n");
        }
        ManagedSubmissionCacheEvidence.verify(directory);
        for (String invalid : List.of("Apache Maven 3.9.16", "Apache Maven 3.9.150",
                "Apache Maven 3.9.15-SNAPSHOT", correctVersion + "Apache Maven 3.9.16", "")) {
            Files.writeString(version, invalid);
            assertThrows(IllegalArgumentException.class, () -> ManagedSubmissionCacheEvidence.verify(directory));
        }
        Files.writeString(version, "\u001b[1mApache Maven 3.9.15\u001b[0m\n");
        ManagedSubmissionCacheEvidence.verify(directory);
        for (String name : logs) {
            var log = directory.resolve(name);
            Files.writeString(log, "[INFO] unavailable in current build context\n");
            assertThrows(IllegalArgumentException.class, () -> ManagedSubmissionCacheEvidence.verify(directory), name);
            Files.writeString(log, "");
            assertThrows(IllegalArgumentException.class, () -> ManagedSubmissionCacheEvidence.verify(directory), name);
            Files.delete(log);
            assertThrows(java.io.IOException.class, () -> ManagedSubmissionCacheEvidence.verify(directory), name);
            Files.writeString(log, "[INFO] BUILD SUCCESS\n");
        }
        ManagedSubmissionCacheEvidence.verify(directory);
    }

    private static ObjectNode submissionStep(JsonNode job, String identity) {
        return (ObjectNode) job.path("steps").valueStream()
                .filter(step -> step.path("id").asText().equals(identity)
                        || step.path("uses").asText().startsWith(identity))
                .findFirst().orElseThrow(() -> new AssertionError("missing submission step: " + identity));
    }

    private static ObjectNode preflight() throws Exception {
        String text = Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"));
        return (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(text).path("jobs").path("preflight-contracts");
    }
}
