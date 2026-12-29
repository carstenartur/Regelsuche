package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/** The checkout reactor owns this gate, never the isolated source-archive build. */
class MavenParallelHeldOutVerifierOwnershipContractTest {
    private static final String PROFILE = "web-workbench-image";
    private static final String EXECUTION = "verify-held-out-reproduction-v2";
    private static final String PACKAGE = "regelsuche-discovery/src/test/java/de/regelsuche/discovery/representation/";

    @Test
    void discoveryBindsBothFailsafeGoalsAndRequiresTheRunner() throws Exception {
        requireGate(execution());
        for (String file : List.of("MavenHeldOutReceipt.java", "MavenHeldOutReproductionIT.java",
                "MavenHeldOutReceiptTest.java", "TargetFreeHeldOutContainerReproductionVerifier.java",
                "TargetFreeHeldOutContainerReproductionVerifierTest.java", "HeldOutRunSeparationTest.java")) {
            assertTrue(Files.isRegularFile(repositoryRoot().resolve(PACKAGE + file)), file);
        }
    }

    @Test
    void rejectsASkippedOrUnverifiedRun() throws Exception {
        Element execution = execution();
        Element configuration = directChild(execution, "configuration");
        var skip = configuration.appendChild(execution.getOwnerDocument().createElementNS(
            configuration.getNamespaceURI(), "skipITs"));
        skip.setTextContent("true");
        assertThrows(AssertionError.class, () -> requireGate(execution));
        configuration.removeChild(skip);
        Element goals = directChild(execution, "goals");
        goals.removeChild(directChild(goals, "goal"));
        assertThrows(AssertionError.class, () -> requireGate(execution));
    }

    @Test
    void frozenMavenImagePackagesTheDiscoveryRuntimeAndItsClasspath() throws Exception {
        var release = parse(repositoryRoot().resolve("regelsuche-release/pom.xml")).getDocumentElement();
        var dependency = unique(directChild(release, "dependencies"), "dependency", "artifactId", "regelsuche-discovery");
        assertEquals("io.github.carstenartur", directChildText(dependency, "groupId"));
        assertNull(directChild(dependency, "scope"), "discovery must be on the runtime classpath");
        String definition = Files.readString(repositoryRoot().resolve("reproduction/environments/v5/Dockerfile.reproduction"));
        assertTrue(definition.contains("-pl regelsuche-release -am -DskipTests package"));
        assertTrue(definition.contains("copy-dependencies -DincludeScope=runtime"));
        assertTrue(definition.contains("FROM build AS independent-reproduction"));
    }

    private static Element execution() throws Exception {
        var module = parse(repositoryRoot().resolve("regelsuche-discovery/pom.xml")).getDocumentElement();
        var profile = unique(directChild(module, "profiles"), "profile", "id", PROFILE);
        var plugins = directChild(directChild(profile, "build"), "plugins");
        var plugin = unique(plugins, "plugin", "artifactId", "maven-failsafe-plugin");
        assertEquals("org.apache.maven.plugins", directChildText(plugin, "groupId"));
        assertNull(directChild(plugin, "configuration"));
        return unique(directChild(plugin, "executions"), "execution", "id", EXECUTION);
    }

    private static void requireGate(Element execution) {
        assertNull(directChild(execution, "phase"));
        assertEquals(List.of("integration-test", "verify"), directChildTexts(directChild(execution, "goals"), "goal"));
        var config = directChild(execution, "configuration");
        for (String forbidden : List.of("skip", "skipITs", "skipTests", "testFailureIgnore", "excludes")) {
            assertNull(directChild(config, forbidden), forbidden);
        }
        assertEquals("true", directChildText(config, "failIfNoTests"));
        assertEquals(List.of("**/MavenHeldOutReproductionIT.java"), directChildTexts(directChild(config, "includes"), "include"));
        var properties = directChild(config, "systemPropertyVariables");
        assertEquals("${maven.multiModuleProjectDirectory}", directChildText(properties, "regelsuche.repositoryRoot"));
        assertEquals("${project.build.directory}/reports/held-out-reproduction-v2",
            directChildText(properties, "regelsuche.heldOutReports"));
    }

    private static Element unique(Element parent, String element, String key, String value) {
        var matches = new ArrayList<Element>();
        for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element candidate && element.equals(candidate.getLocalName())
                    && value.equals(directChildText(candidate, key))) matches.add(candidate);
        }
        assertEquals(1, matches.size(), value);
        return matches.getFirst();
    }
}
