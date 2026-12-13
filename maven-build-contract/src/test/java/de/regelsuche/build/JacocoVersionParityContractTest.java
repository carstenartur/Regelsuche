package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Measuring and rendering with different analyzers changes filtered counters. */
class JacocoVersionParityContractTest {
    @Test void allMeasurementAndRenderingAnalyzersUseTheSamePinnedVersion() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
        String measured = MavenVersionTestSupport.property(parent, "jacoco.version");
        String rendered = MavenVersionTestSupport.property(parent, "jacoco.report.version");
        assertEquals(measured, rendered, "Maven measurement and report runtime must agree");
        MavenVersionTestSupport.managedPlugin(parent, "org.jacoco:jacoco-maven-plugin", "jacoco.version");
        MavenVersionTestSupport.managedDependency(parent, "org.jacoco:org.jacoco.report", "jacoco.report.version");
        var measurement = MavenVersionTestSupport.plugin(parent, "org.jacoco:jacoco-maven-plugin");
        assertEquals(List.of("prepare-agent", "report"), MavenVersionTestSupport.elements(measurement, "goal")
            .stream().map(n -> n.getTextContent().trim()).toList());
        MavenVersionTestSupport.dependency(MavenVersionTestSupport.model(root.resolve("regelsuche-quality/pom.xml")),
            "org.jacoco:org.jacoco.report");
        var checked = new HashSet<String>();
        for (Path pom : ReleaseMetadata.verifyPoms(root, ReleaseMetadata.version(root))) {
            if (pom.equals(root.resolve("pom.xml"))) continue;
            var module = MavenVersionTestSupport.model(pom);
            var properties = MavenPomTestSupport.directChild(module, "properties");
            if (properties != null) for (String property : List.of("jacoco.version", "jacoco.report.version"))
                assertTrue(MavenPomTestSupport.directChildTexts(properties, property).isEmpty(),
                    pom + " must inherit the one analyzer authority");
            for (var plugin : MavenVersionTestSupport.coordinates(module, "plugin", "org.jacoco:jacoco-maven-plugin")) {
                assertNull(MavenPomTestSupport.directChild(plugin, "version"), pom + " must inherit JaCoCo");
            }
            for (var agent : MavenVersionTestSupport.coordinates(module, "artifactItem", "org.jacoco:org.jacoco.agent")) {
                assertEquals("${jacoco.version}", MavenPomTestSupport.directChildText(agent, "version"),
                    pom + " must stage the measured analyzer version in its container worker");
            }
            checked.add(pom.getParent().getFileName().toString());
        }
        assertTrue(checked.containsAll(java.util.Set.of("app", "regelsuche-core", "regelsuche-search")));
    }

    @Test void duplicateOrMissingMavenVersionPinsAreRejected() throws Exception {
        var parent = MavenVersionTestSupport.model(MavenPomTestSupport.repositoryRoot().resolve("pom.xml"));
        var properties = MavenPomTestSupport.directChild(parent, "properties");
        var pin = MavenPomTestSupport.directChild(properties, "jacoco.version");
        properties.appendChild(pin.cloneNode(true));
        assertThrows(AssertionError.class, () -> MavenVersionTestSupport.property(parent, "jacoco.version"));
        properties.removeChild(pin);
        properties.removeChild(MavenPomTestSupport.directChild(properties, "jacoco.version"));
        assertThrows(AssertionError.class, () -> MavenVersionTestSupport.property(parent, "jacoco.version"));
    }
}
