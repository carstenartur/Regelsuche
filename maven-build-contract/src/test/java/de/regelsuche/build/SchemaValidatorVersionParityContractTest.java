package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SchemaValidatorVersionParityContractTest {
    @Test void managedMavenDependencyAndRuntimeValidatorIdentityAgree() throws Exception {
        var root = MavenPomTestSupport.repositoryRoot();
        var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
        String maven = MavenVersionTestSupport.property(parent, "json.schema.validator.version");
        MavenVersionTestSupport.managedDependency(parent, "com.networknt:json-schema-validator", "json.schema.validator.version");
        MavenVersionTestSupport.dependency(MavenVersionTestSupport.model(root.resolve("regelsuche-release/pom.xml")),
            "com.networknt:json-schema-validator");
        String runtime = version("VALIDATOR_VERSION\\s*=\\s*\"([^\"]+)\"",
                Files.readString(root.resolve("regelsuche-release/src/main/java/de/regelsuche/release/ReleaseEvidenceJson.java")));
        assertEquals(maven, runtime, "Runtime validator identity must bind the actual dependency");
    }

    private static String version(String regex, String text) {
        var matcher = Pattern.compile(regex).matcher(text);
        assertTrue(matcher.find(), "Validator version must be explicit");
        String result = matcher.group(1);
        assertFalse(matcher.find(), "Validator version must be unambiguous");
        return result;
    }
}
