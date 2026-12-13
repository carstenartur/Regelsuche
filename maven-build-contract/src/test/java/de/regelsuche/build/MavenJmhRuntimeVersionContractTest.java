package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Maven runtime and annotation processor must preserve the frozen measurement identity. */
class MavenJmhRuntimeVersionContractTest {
    @Test void bothBenchmarkModulesUseTheFrozenManagedMeasurementRuntime() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        String expected = new ObjectMapper().readTree(root.resolve(
            "config/quality/jmh-regression-policy-more-warmup-v1.json"
        ).toFile()).path("execution").path("jmhVersion").asText();
        assertFalse(expected.isBlank(), "The measurement policy must name its JMH runtime");
        var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
        assertEquals(expected, MavenVersionTestSupport.property(parent, "jmh.version"));
        for (String artifact : List.of("jmh-core", "jmh-generator-annprocess"))
            MavenVersionTestSupport.managedDependency(parent, "org.openjdk.jmh:" + artifact, "jmh.version");
        for (String module : List.of("regelsuche-jmh", "regelsuche-sympy-jmh")) {
            var model = MavenVersionTestSupport.model(root.resolve(module).resolve("pom.xml"));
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
        var pin = MavenPomTestSupport.directChild(properties, "jmh.version");
        properties.appendChild(pin.cloneNode(true));
        assertThrows(AssertionError.class, () -> MavenVersionTestSupport.property(parent, "jmh.version"));
        properties.removeChild(pin);
        properties.removeChild(MavenPomTestSupport.directChild(properties, "jmh.version"));
        assertThrows(AssertionError.class, () -> MavenVersionTestSupport.property(parent, "jmh.version"));
    }
}
