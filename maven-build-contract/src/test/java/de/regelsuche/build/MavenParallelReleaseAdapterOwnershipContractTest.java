package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.directChild;
import static de.regelsuche.build.MavenPomTestSupport.directChildText;
import static de.regelsuche.build.MavenPomTestSupport.directChildTexts;
import static de.regelsuche.build.MavenPomTestSupport.parse;
import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

class MavenParallelReleaseAdapterOwnershipContractTest {
    private static final String RELEASE = "regelsuche-release";
    private static final String AGGREGATE = "regelsuche-quality-aggregate";
    private static final String RELEASE_PACKAGE = "/java/de/regelsuche/release/";
    private static final String AGGREGATE_PACKAGE =
        AGGREGATE + "/src/test/java/de/regelsuche/quality/aggregate/";
    private static final List<AdapterContract> ADAPTERS = List.of(
        new AdapterContract("finiteSequence", "finite-sequence",
            "src/test", "CandidateIndependentFiniteSequenceAdapterMainTest",
            "CandidateIndependentFiniteSequenceAdapterMain",
            "finiteSequenceSnapshot", "verifyFiniteSequenceReplay",
            "verify-candidate-independent-finite-sequence-adapter.py"),
        new AdapterContract("linearRecurrence", "linear-recurrence",
            "src/maven-test", "CandidateIndependentLinearRecurrenceMavenReplayTest",
            "CandidateIndependentLinearRecurrenceAdapterMain",
            "linearRecurrenceSnapshot", "verifyLinearRecurrenceReplay",
            "verify-candidate-independent-linear-recurrence-adapter.py"),
        new AdapterContract("rationalAssumption", "rational-assumption",
            "src/maven-test", "CandidateIndependentRationalAssumptionMavenReplayTest",
            "CandidateIndependentRationalAssumptionAdapterMain",
            "rationalAssumptionSnapshot", "verifyRationalAssumptionReplay",
            "run-candidate-independent-rational-assumption-verifier.py")
    );

    @Test
    void frozenReleaseAdaptersResolveTheirOwnRuntimeClasspath() throws Exception {
        Path root = repositoryRoot();
        Element parent = parse(root.resolve("pom.xml")).getDocumentElement();
        Element release = parse(root.resolve(RELEASE + "/pom.xml")).getDocumentElement();
        Element aggregate = parse(root.resolve(AGGREGATE + "/pom.xml")).getDocumentElement();

        assertReactorOwnership(parent, aggregate);
        assertReleaseOwnership(release);
        assertAggregateOwnership(aggregate);

        String verifier = Files.readString(root.resolve(AGGREGATE_PACKAGE + "MavenScriptEvidenceIT.java"));
        String admission = Files.readString(root.resolve(AGGREGATE_PACKAGE + "MavenScriptEvidenceAdmissionTest.java"));
        for (AdapterContract adapter : ADAPTERS) {
            Path test = root.resolve(RELEASE + "/" + adapter.testRoot() + RELEASE_PACKAGE
                + adapter.testClass() + ".java");
            assertTrue(Files.isRegularFile(test), adapter.testClass());
            String producer = Files.readString(test);
            assertTrue(producer.contains(adapter.mainClass() + ".main("), adapter.testClass());
            assertTrue(producer.contains(adapter.property()), adapter.testClass());
            assertTrue(producer.contains("assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second))"),
                adapter.testClass() + " must retain both independently executed outputs");
            assertTrue(verifier.contains("\"" + RELEASE + "/target/reports/frozen-" + adapter.slug() + "-replay\""));
            assertTrue(verifier.contains(adapter.snapshot() + "(root, reactorStart)"));
            assertTrue(verifier.contains(adapter.verify() + "(worker, reports, commands,"));
            assertTrue(verifier.contains("\"scripts/" + adapter.script() + "\""));
            assertTrue(admission.contains("MavenScriptEvidenceIT::" + adapter.snapshot()));
            assertTrue(Files.isRegularFile(root.resolve("scripts/" + adapter.script())));
        }
        assertTrue(verifier.contains("\"scripts/verify-candidate-independent-finite-sequence-budget.py\""));
        assertTrue(verifier.contains("\"scripts/verify-candidate-independent-rational-assumption-adapter.py\""));
        assertTrue(verifier.contains(".withNetworkMode(\"none\")"));
    }

    @Test
    void foreignReplayDirectoryIsRejected() throws Exception {
        Element release = parse(repositoryRoot().resolve(RELEASE + "/pom.xml")).getDocumentElement();
        Element properties = directChild(directChild(plugin(release, "maven-surefire-plugin"),
            "configuration"), "systemPropertyVariables");
        directChild(properties, ADAPTERS.getFirst().property()).setTextContent(
            "${maven.multiModuleProjectDirectory}/app/target/reports/foreign");
        assertThrows(AssertionError.class, () -> assertReleaseOwnership(release));
    }

    @Test
    void omittedMavenTestSourceRootIsRejected() throws Exception {
        Element release = parse(repositoryRoot().resolve(RELEASE + "/pom.xml")).getDocumentElement();
        Element roots = compilerTestRoots(release);
        for (Element root : children(roots, "compileSourceRoot")) {
            if (root.getTextContent().trim().endsWith("/src/maven-test/java")) {
                roots.removeChild(root);
            }
        }
        assertThrows(AssertionError.class, () -> assertReleaseOwnership(release));
    }

    @Test
    void skippedIndependentVerifierIsRejected() throws Exception {
        Element aggregate = parse(repositoryRoot().resolve(AGGREGATE + "/pom.xml")).getDocumentElement();
        directChild(directChild(verifierExecution(aggregate), "configuration"), "skipITs")
            .setTextContent("true");
        assertThrows(AssertionError.class, () -> assertAggregateOwnership(aggregate));
    }

    private static void assertReactorOwnership(Element parent, Element aggregate) {
        List<String> modules = directChildTexts(directChild(profile(parent, "full"), "modules"), "module");
        assertTrue(modules.contains(RELEASE));
        assertTrue(modules.contains(AGGREGATE));
        assertTrue(modules.indexOf(RELEASE) < modules.indexOf(AGGREGATE));
        assertEquals(AGGREGATE, directChildText(aggregate, "artifactId"));
        List<Element> releaseDependencies = children(directChild(aggregate, "dependencies"), "dependency")
            .stream().filter(dependency -> RELEASE.equals(directChildText(dependency, "artifactId")))
            .toList();
        assertTrue(releaseDependencies.stream().anyMatch(dependency ->
            "io.github.carstenartur".equals(directChildText(dependency, "groupId"))
                && "test".equals(directChildText(dependency, "scope"))
                && (directChildText(dependency, "type") == null
                    || "jar".equals(directChildText(dependency, "type")))),
            "aggregate verifier must depend on the release artifact, not run it on a root-owned classpath");
    }

    private static void assertReleaseOwnership(Element release) {
        assertEquals(RELEASE, directChildText(release, "artifactId"));
        assertEquals(List.of("${project.basedir}/src/test/java", "${project.basedir}/src/maven-test/java"),
            directChildTexts(compilerTestRoots(release), "compileSourceRoot"));

        Element surefire = directChild(plugin(release, "maven-surefire-plugin"), "configuration");
        assertNotNull(surefire);
        for (String selection : List.of("test", "includes", "excludes", "groups", "excludedGroups",
                "skip", "skipTests")) {
            assertNull(directChild(surefire, selection), "release must not filter out its native replay tests: " + selection);
        }
        Element properties = directChild(surefire, "systemPropertyVariables");

        Element clean = execution(plugin(release, "maven-clean-plugin"), "clear-frozen-finite-sequence-replay");
        assertEquals("initialize", directChildText(clean, "phase"));
        assertEquals(List.of("clean"), directChildTexts(directChild(clean, "goals"), "goal"));
        Element cleanConfiguration = directChild(clean, "configuration");
        assertEquals("true", directChildText(cleanConfiguration, "excludeDefaultDirectories"));
        List<Element> filesets = children(directChild(cleanConfiguration, "filesets"), "fileset");

        for (AdapterContract adapter : ADAPTERS) {
            String directory = "${project.build.directory}/reports/frozen-" + adapter.slug() + "-replay";
            assertEquals(directory, directChildText(properties, adapter.property()));
            Element fileset = named(filesets, "directory", directory);
            assertEquals("false", directChildText(fileset, "followSymlinks"));
        }
    }

    private static Element compilerTestRoots(Element release) {
        return directChild(directChild(execution(plugin(release, "maven-compiler-plugin"),
            "default-testCompile"), "configuration"), "compileSourceRoots");
    }

    private static void assertAggregateOwnership(Element aggregate) {
        Element verification = verifierExecution(aggregate);
        assertEquals("integration-test", directChildText(verification, "phase"));
        assertEquals(Set.of("integration-test", "verify"),
            Set.copyOf(directChildTexts(directChild(verification, "goals"), "goal")));
        Element configuration = directChild(verification, "configuration");
        assertEquals("de.regelsuche.quality.aggregate.MavenScriptEvidenceIT", directChildText(configuration, "test"));
        for (String skip : List.of("skip", "skipTests", "skipITs")) {
            assertEquals("false", directChildText(configuration, skip), skip);
        }
        for (String failure : List.of("failIfNoTests", "failIfNoSpecifiedTests")) {
            assertEquals("true", directChildText(configuration, failure), failure);
        }
        Element properties = directChild(configuration, "systemPropertyVariables");
        assertEquals("${maven.multiModuleProjectDirectory}", directChildText(properties, "regelsuche.repositoryRoot"));
        assertEquals("${maven.build.timestamp}", directChildText(properties, "regelsuche.reactorStart"));
    }

    private static Element verifierExecution(Element aggregate) {
        return execution(plugin(profile(aggregate, "full"), "maven-failsafe-plugin"),
            "verify-maven-script-evidence");
    }

    private static Element profile(Element project, String id) {
        return named(children(directChild(project, "profiles"), "profile"), "id", id);
    }

    private static Element plugin(Element owner, String artifact) {
        return named(children(directChild(directChild(owner, "build"), "plugins"), "plugin"),
            "artifactId", artifact);
    }

    private static Element execution(Element plugin, String id) {
        return named(children(directChild(plugin, "executions"), "execution"), "id", id);
    }

    private static Element named(List<Element> elements, String key, String value) {
        List<Element> matches = elements.stream()
            .filter(element -> value.equals(directChildText(element, key))).toList();
        assertEquals(1, matches.size(), key + "=" + value);
        return matches.getFirst();
    }

    private static List<Element> children(Element parent, String localName) {
        assertNotNull(parent, "missing parent of " + localName);
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) {
                result.add(element);
            }
        }
        return result;
    }

    private record AdapterContract(String propertyStem, String slug, String testRoot,
        String testClass, String mainClass, String snapshot, String verify, String script) {
        String property() {
            return "regelsuche." + propertyStem + "ReplayDirectory";
        }
    }
}
