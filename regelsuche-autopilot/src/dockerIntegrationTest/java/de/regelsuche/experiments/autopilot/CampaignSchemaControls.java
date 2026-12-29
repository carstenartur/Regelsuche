package de.regelsuche.experiments.autopilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.MountableFile;

/** Verify the already compared campaign in an offline, disposable copy. */
final class CampaignSchemaControls {
    private static final String VERIFIER = "scripts/verify-autopilot-production-campaign.py";
    private static final String RESULT = "/campaign/solver-result.json";
    private static final String INVALID = "autopilot production campaign invalid: ";

    private CampaignSchemaControls() {}

    static void verify(Path context, Path localOutput) throws Exception {
        var image = new ImageFromDockerfile()
            .withFileFromPath("Dockerfile", context.resolve("Dockerfile.maven-verification"));
        try (var worker = new GenericContainer<>(image)
                .withNetworkMode("none")
                .withStartupTimeout(Duration.ofMinutes(5))
                .withCopyFileToContainer(MountableFile.forHostPath(context.resolve(VERIFIER)), "/verify.py")
                .withCopyFileToContainer(MountableFile.forHostPath(context.resolve("docs/schemas")), "/schemas")
                .withCopyFileToContainer(MountableFile.forHostPath(localOutput), "/campaign")) {
            worker.start();
            requireValid(run(worker));
            var json = new ObjectMapper();
            byte[] original = Files.readAllBytes(localOutput.resolve("solver-result.json"));
            ObjectNode result = json.readValue(original, ObjectNode.class);
            ObjectNode malformed = result.deepCopy().put("status", "INVALID_STATUS");
            worker.copyFileToContainer(Transferable.of(json.writeValueAsBytes(malformed)), RESULT);
            requireRejected(run(worker), "schema validation failed for solver-result.json:");

            String hash = result.required("obligationHash").textValue();
            String other = hash.substring(0, hash.length() - 1) + (hash.endsWith("0") ? "1" : "0");
            result.put("obligationHash", other);
            worker.copyFileToContainer(Transferable.of(json.writeValueAsBytes(result)), RESULT);
            requireRejected(run(worker), "solver result obligation binding drift");

            worker.copyFileToContainer(Transferable.of(original), RESULT);
            worker.copyFileToContainer(Transferable.of("{}"), "/campaign/proof-obligation.json");
            requireRejected(run(worker), "deprecated proof-obligation.json must not be emitted");
        }
    }

    private static ExecResult run(GenericContainer<?> worker) throws Exception {
        return worker.execInContainer("python", "-B", "/verify.py",
            "--root", "/campaign", "--schemas", "/schemas");
    }

    static void requireValid(ExecResult result) {
        assertEquals(0, result.getExitCode(), result::getStderr);
        assertEquals(List.of("jsonschema=4.25.1", "autopilot-production-campaign=VERIFIED",
            "required-artifacts=37", "manifest-artifact-roots=36"), result.getStdout().lines().toList());
    }

    static void requireRejected(ExecResult result, String reason) {
        assertEquals(1, result.getExitCode(), result::getStderr);
        assertTrue(result.getStdout().isBlank(), result::getStdout);
        assertTrue(result.getStderr().strip().startsWith(INVALID + reason), result::getStderr);
    }
}
