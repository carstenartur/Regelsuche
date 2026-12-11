package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.program.ProgramPlan;
import de.regelsuche.discovery.program.ProgramPlanJson;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProgramPlanCliTest {
    @Test void ordinaryCliListsRunsAndExportsConditionalProgramEvidence(@TempDir Path temp) throws Exception {
        var output = new ByteArrayOutputStream();
        String provider = ProgramPlanDomainProvider.class.getName();
        assertEquals(0, DiscoveryCli.execute(new String[]{"list", provider}, new PrintStream(output), getClass().getClassLoader()));
        assertTrue(output.toString().contains("program-plan@v1"));
        var limits = new IterationLimits(200_000, 30_000, 10_000);
        var power = new ProgramPlan(List.of(new ProgramPlan.BinaryPowerLoop("state-machine", BigInteger.valueOf(511), true)),
            List.of(), ProgramPlan.Weights.structural(), limits);
        Path seed = Files.writeString(temp.resolve("power.json"), ProgramPlanJson.encode(power));
        Path evidence = temp.resolve("power-evidence.json");
        assertEquals(0, DiscoveryCli.execute(new String[]{"run", provider, "program-plan@v1", "program-cli",
            seed.toString(), evidence.toString()}, new PrintStream(output), getClass().getClassLoader()));
        assertTrue(Files.readString(evidence).contains("sdk.provider.artifactSha256"));
        var scalar = new ProgramPlan(List.of(new ProgramPlan.ArrayReduction("histogram-fold", OrderedScalarReduction.Scalar.INT32,
            1, List.of(OrderedScalarReduction.Axis.TERM, OrderedScalarReduction.Axis.BLOCK), 8, 24)),
            List.of(), ProgramPlan.Weights.structural(), limits);
        Files.writeString(seed, ProgramPlanJson.encode(scalar));
        Path conditional = temp.resolve("conditional-evidence.json");
        assertEquals(4, DiscoveryCli.execute(new String[]{"run", provider, "program-plan@v1", "conditional-cli",
            seed.toString(), conditional.toString()}, new PrintStream(output), getClass().getClassLoader()));
        assertTrue(Files.readString(conditional).contains("OPEN_CALLER_OBLIGATIONS"));
    }
}
