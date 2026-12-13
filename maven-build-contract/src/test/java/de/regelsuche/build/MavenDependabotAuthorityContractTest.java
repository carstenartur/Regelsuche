package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Dependency maintenance must reach the authoritative reactor and retain review boundaries. */
class MavenDependabotAuthorityContractTest {
    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory());
    private static final Set<String> ROUTINE_RUNTIME = Set.of(
        "com.fasterxml.jackson.*:*", "org.neo4j.driver:*", "com.google.guava:*",
        "org.junit.jupiter:*", "org.postgresql:*", "org.hibernate.*:*", "org.eclipse:yasson");

    @Test
    void repositoryUpdatesTheRootMavenAuthorityWithoutAnActiveGradleUpdater() throws Exception {
        assertDoesNotThrow(() -> verify(configuration()));
    }

    @Test
    void removingOrNarrowingTheAuthoritativeReactorJobFails() throws Exception {
        ObjectNode gradle = configuration();
        maven(gradle).put("package-ecosystem", "gradle");
        assertThrows(IllegalArgumentException.class, () -> verify(gradle));
        ObjectNode narrowed = configuration();
        maven(narrowed).put("directory", "/app");
        assertThrows(IllegalArgumentException.class, () -> verify(narrowed));
    }

    @Test
    void aSecondUpdaterOrAnOldPluginRegistryCannotChangeTheDependencyAuthority() throws Exception {
        ObjectNode changed = configuration();
        changed.withArray("updates").add(maven(changed).deepCopy().put("package-ecosystem", "gradle"));
        assertThrows(IllegalArgumentException.class, () -> verify(changed));
        ObjectNode registered = configuration();
        maven(registered).putArray("registries").add("gradle-plugin-portal");
        assertThrows(IllegalArgumentException.class, () -> verify(registered));
    }

    @Test
    void groupingCannotHideMajorOrSensitiveUpdatesInsideRoutineMaintenance() throws Exception {
        for (String group : List.of("runtime-maintenance", "build-tooling-maintenance")) {
            ObjectNode changed = configuration();
            ObjectNode maintenance = (ObjectNode) maven(changed).required("groups").required(group);
            maintenance.putArray("update-types").add("minor").add("patch").add("major");
            assertThrows(IllegalArgumentException.class, () -> verify(changed));
        }
        ObjectNode broad = configuration();
        ((ObjectNode) maven(broad).required("groups").required("runtime-maintenance")).putArray("patterns").add("*");
        assertThrows(IllegalArgumentException.class, () -> verify(broad));
        ObjectNode ignored = configuration();
        maven(ignored).putArray("ignore").addObject().put("dependency-name", "*");
        assertThrows(IllegalArgumentException.class, () -> verify(ignored));
    }

    private static ObjectNode configuration() throws Exception {
        return (ObjectNode) YAML.readTree(Path.of(System.getProperty("regelsuche.repositoryRoot"), ".github/dependabot.yml").toFile());
    }

    private static ObjectNode maven(ObjectNode configuration) {
        List<ObjectNode> jobs = new ArrayList<>();
        configuration.required("updates").forEach(job -> {
            if ("maven".equals(job.path("package-ecosystem").asText())) jobs.add((ObjectNode) job);
        });
        require(jobs.size() == 1, "dependency maintenance must have one authoritative Maven job");
        return jobs.getFirst();
    }

    private static void verify(ObjectNode configuration) {
        configuration.required("updates").forEach(job -> require(
            !"gradle".equals(job.path("package-ecosystem").asText()), "historical Gradle builds must not own routine dependency updates"));
        ObjectNode job = maven(configuration);
        require("/".equals(job.path("directory").asText()) && !job.has("directories"), "Maven updates must include the root reactor");
        require("weekly".equals(job.path("schedule").path("interval").asText()), "routine dependency updates must remain weekly");
        for (String field : List.of("registries", "allow", "ignore", "exclude-paths", "exclude-patterns"))
            require(!job.has(field), "Maven dependency updates must retain Central and visible unmatched dependencies: " + field);
        require(!configuration.has("registries"), "no retired plugin registry may change the Central-only Maven authority");
        JsonNode groups = job.required("groups");
        var names = new TreeSet<String>();
        groups.fieldNames().forEachRemaining(names::add);
        require(names.equals(Set.of("runtime-maintenance", "build-tooling-maintenance")), "unexpected dependency grouping changes review boundaries");
        require(strings(groups.required("runtime-maintenance").required("patterns")).equals(ROUTINE_RUNTIME), "routine runtime scope changed");
        require(strings(groups.required("build-tooling-maintenance").required("patterns")).equals(Set.of("org.apache.maven.plugins:*")), "build tooling must target the actual Maven plugins");
        groups.forEach(group -> require(strings(group.required("update-types")).equals(Set.of("minor", "patch")), "major updates must remain separate reviewable pull requests"));
    }

    private static Set<String> strings(JsonNode value) {
        require(value.isArray(), "expected a dependency configuration array");
        var result = new TreeSet<String>();
        value.forEach(item -> require(item.isTextual() && result.add(item.textValue()), "duplicate or nontext dependency configuration entry"));
        return result;
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}
