package de.regelsuche.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class AutopilotArchitectureBoundariesTest {
    private static final Path REPO_ROOT = locateRepoRoot();

    @Test
    void compositionModuleOwnsTheLearningExperimentsIntegration() throws IOException {
        String build = Files.readString(
            REPO_ROOT.resolve("regelsuche-autopilot/pom.xml"));

        assertEquals(
            List.of("io.github.carstenartur:regelsuche-experiments", "io.github.carstenartur:regelsuche-learning"),
            MavenModuleModel.productionDependencies(build).stream()
                .filter(coordinate -> coordinate.startsWith("io.github.carstenartur:")).toList());
    }

    @Test
    void experimentsKernelDoesNotDependBackOnLearning() throws IOException {
        String build = Files.readString(
            REPO_ROOT.resolve("regelsuche-experiments/pom.xml"));

        var dependencies = MavenModuleModel.productionDependencies(build);
        assertFalse(dependencies.contains("io.github.carstenartur:regelsuche-learning"));
        assertTrue(dependencies.contains("io.github.carstenartur:regelsuche-search"));
        assertTrue(dependencies.contains("io.github.carstenartur:regelsuche-validation"));
        assertTrue(dependencies.contains("io.github.carstenartur:regelsuche-discovery"));
    }

    @Test
    void allDockerBuildsIncludeTheAutopilotCompositionModule() throws IOException {
        String walkthrough = Files.readString(REPO_ROOT.resolve("Dockerfile.walkthrough"));
        assertTrue(walkthrough.contains("COPY regelsuche-autopilot/build.gradle ./regelsuche-autopilot/build.gradle"));
        assertTrue(walkthrough.contains("COPY regelsuche-autopilot ./regelsuche-autopilot"));
        for (String name : List.of("Dockerfile", "Dockerfile.proof")) {
            String image = Files.readString(REPO_ROOT.resolve(name));
            assertTrue(image.contains("COPY . ."), () -> name + " must receive the tracked Maven modules");
            assertTrue(image.contains("-Pfull -pl app -am"), () -> name + " must build the application reactor");
        }
        assertTrue(Files.readString(REPO_ROOT.resolve("pom.xml"))
            .contains("<module>regelsuche-autopilot</module>"),
            "The full Maven reactor must continue to declare Autopilot");
    }

    private static Path locateRepoRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.exists(current.resolve("README.md"))
                && Files.exists(current.resolve("product-version.properties"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
            "Could not locate repository root from working directory");
    }
}
