package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Benchmark runtimes and annotation processors retain their declared measurement identities. */
class MavenJmhRuntimeVersionContractTest {
    @Test void applicationBenchmarksKeepTheFrozenRuntimeAndFactorizationUsesTheCurrentRuntime() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        String expected = new ObjectMapper().readTree(root.resolve(
            "config/quality/jmh-regression-policy-more-warmup-v1.json"
        ).toFile()).path("execution").path("jmhVersion").asText();
        assertFalse(expected.isBlank(), "The measurement policy must name its JMH runtime");
        var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
        assertEquals(expected, MavenVersionTestSupport.property(parent, "jmh.regression.version"));
        for (String artifact : List.of("jmh-core", "jmh-generator-annprocess"))
            MavenVersionTestSupport.managedDependency(parent, "org.openjdk.jmh:" + artifact, "jmh.version");
        for (String module : List.of("regelsuche-jmh", "regelsuche-sympy-jmh")) {
            var model = MavenVersionTestSupport.model(root.resolve(module).resolve("pom.xml"));
            var properties = MavenPomTestSupport.directChild(model, "properties");
            var pins = properties == null ? List.of()
                : MavenPomTestSupport.directChildTexts(properties, "jmh.version");
            assertEquals(module.equals("regelsuche-jmh") ? List.of("${jmh.regression.version}") : List.of(), pins,
                "only the application benchmark module may select the frozen regression runtime");
            if (properties != null)
                assertTrue(MavenPomTestSupport.directChildTexts(properties, "jmh.regression.version").isEmpty(),
                    "benchmark modules must retain the central frozen regression pin");
            MavenVersionTestSupport.dependency(model, "org.openjdk.jmh:jmh-core");
            var compiler = MavenVersionTestSupport.plugin(model, "org.apache.maven.plugins:maven-compiler-plugin");
            var processor = MavenVersionTestSupport.unique(MavenVersionTestSupport.coordinates(compiler,
                "path", "org.openjdk.jmh:jmh-generator-annprocess"), module + " measurement processor");
            assertNull(MavenPomTestSupport.directChild(processor, "version"),
                "annotation processing and runtime must share the managed JMH identity");
        }
    }

    @Test void missingAndDuplicateRuntimePinsAreRejected() throws Exception {
        var parent = MavenVersionTestSupport.model(MavenPomTestSupport.repositoryRoot().resolve("pom.xml"));
        var properties = MavenPomTestSupport.directChild(parent, "properties");
        for (String name : List.of("jmh.version", "jmh.regression.version")) {
            var pin = MavenPomTestSupport.directChild(properties, name);
            assertNotNull(pin, name);
            properties.appendChild(pin.cloneNode(true));
            assertThrows(AssertionError.class, () -> MavenVersionTestSupport.property(parent, name));
            properties.removeChild(pin);
            properties.removeChild(MavenPomTestSupport.directChild(properties, name));
            assertThrows(AssertionError.class, () -> MavenVersionTestSupport.property(parent, name));
        }
    }
}
