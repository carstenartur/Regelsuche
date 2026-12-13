package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/** The parent POM is the current dependency catalog; legacy build files are not version authorities. */
class MavenVersionCatalogParityContractTest {
    private static final Map<String, String> BINDINGS = Map.of(
        "org.junit:junit-bom", "junit.version",
        "org.testcontainers:testcontainers-bom", "testcontainers.version",
        "org.postgresql:postgresql", "postgresql.version",
        "org.hibernate.orm:hibernate-core", "hibernate.orm.version",
        "org.hibernate.search:hibernate-search-mapper-orm", "hibernate.search.version",
        "org.hibernate.search:hibernate-search-backend-lucene", "hibernate.search.version",
        "org.hibernate.validator:hibernate-validator", "hibernate.validator.version",
        "org.eclipse:yasson", "yasson.version",
        "org.glassfish:jakarta.el", "jakarta.el.version");

    @Test void parentCatalogPinsEveryPersistenceAndTestRuntime() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
        assertBindings(parent);
        for (String coordinate : List.of("org.junit:junit-bom", "org.testcontainers:testcontainers-bom")) {
            var bom = MavenVersionTestSupport.managedDependency(parent, coordinate, BINDINGS.get(coordinate));
            assertEquals("pom", MavenPomTestSupport.directChildText(bom, "type"));
            assertEquals("import", MavenPomTestSupport.directChildText(bom, "scope"));
        }
    }

    @Test void consumersCannotIntroduceIndependentVersionPins() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        for (var pom : ReleaseMetadata.verifyPoms(root, ReleaseMetadata.version(root))) {
            if (pom.equals(root.resolve("pom.xml"))) continue;
            var model = MavenVersionTestSupport.model(pom);
            for (String coordinate : BINDINGS.keySet())
                for (var dependency : MavenVersionTestSupport.coordinates(model, "dependency", coordinate))
                    assertNull(MavenPomTestSupport.directChild(dependency, "version"),
                        pom + " must inherit " + coordinate + " from the parent catalog");
            var properties = MavenPomTestSupport.directChild(model, "properties");
            if (properties != null) for (String property : BINDINGS.values())
                assertTrue(MavenPomTestSupport.directChildTexts(properties, property).isEmpty(),
                    pom + " must not shadow " + property);
        }
    }

    @Test void independentManagedVersionDriftIsRejected() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        for (var binding : BINDINGS.entrySet()) {
            var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
            var dependency = MavenVersionTestSupport.managedDependency(parent, binding.getKey(), binding.getValue());
            MavenPomTestSupport.directChild(dependency, "version").setTextContent("unmanaged-version");
            AssertionError failure = assertThrows(AssertionError.class, () -> assertBindings(parent));
            assertTrue(failure.getMessage().contains(binding.getKey()), failure.getMessage());
        }
    }

    @Test void missingDuplicateAndNonLiteralParentPinsFailClosed() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        for (String invalid : List.of("", " ", "${other.version}", "[1,2)", "LATEST", "RELEASE")) {
            var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
            var properties = MavenPomTestSupport.directChild(parent, "properties");
            MavenPomTestSupport.directChild(properties, "junit.version").setTextContent(invalid);
            assertThrows(AssertionError.class, () -> assertBindings(parent), invalid);
        }
        var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
        var properties = MavenPomTestSupport.directChild(parent, "properties");
        var pin = MavenPomTestSupport.directChild(properties, "junit.version");
        properties.appendChild(pin.cloneNode(true));
        assertThrows(AssertionError.class, () -> assertBindings(parent));
        properties.removeChild(pin);
        properties.removeChild(MavenPomTestSupport.directChild(properties, "junit.version"));
        assertThrows(AssertionError.class, () -> assertBindings(parent));
    }

    private static void assertBindings(Element parent) {
        BINDINGS.forEach((coordinate, property) -> MavenVersionTestSupport.managedDependency(parent, coordinate, property));
    }
}
