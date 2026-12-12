package de.regelsuche.discovery.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import de.regelsuche.discovery.scientific.EquationProviderPlan;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ActiveExperimentCommandTest {
    @Test
    void namedAndCanonicalPortfoliosReachTheSameOfflineAcquisition(@TempDir Path temp) throws Exception {
        var train = temp.resolve("train.csv");
        var menu = Files.writeString(temp.resolve("menu.csv"), "1.25,1,.01,5.75\n", StandardCharsets.UTF_8);
        var rows = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            double x = .5 + i / 32.;
            rows.append(x).append(',').append(2 + 3 * x).append('\n');
        }
        Files.writeString(train, rows, StandardCharsets.UTF_8);
        var providers = EquationProviderPlan.named("additive-knots");
        for (var setting : java.util.List.of(new String[]{"--provider", "additive-knots"},
                new String[]{"--provider-config", providers.canonical()})) {
            var bytes = new ByteArrayOutputStream();
            try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
                assertEquals(0, ActiveExperimentCommand.run(new String[]{train.toString(), menu.toString(),
                        "1", "17", setting[0], setting[1]}, out), bytes.toString(StandardCharsets.UTF_8));
            }
            String log = bytes.toString(StandardCharsets.UTF_8);
            assertTrue(log.contains("spent=1"));
            assertTrue(log.contains("SEARCH_1_PROVIDER_CONFIGURATION\t" + providers.canonical()));
            assertTrue(log.contains("SEARCH_1_OPTIONAL_WORK\tcandidates="));
            assertTrue(log.contains("SEARCH_2_PROVIDER_CONFIGURATION\t" + providers.canonical()));
        }
    }

    @Test
    void reportsMalformedUtf8InEitherInput(@TempDir Path temp) throws Exception {
        var valid = Files.writeString(temp.resolve("valid.csv"), "1,2\n");
        var invalid = Files.write(temp.resolve("invalid.csv"), new byte[]{(byte) 0xff});
        for (var inputs : java.util.List.of(new Path[]{invalid, valid}, new Path[]{valid, invalid})) {
            var bytes = new ByteArrayOutputStream();
            assertEquals(1, ActiveExperimentCommand.run(new String[]{
                    inputs[0].toString(), inputs[1].toString(), "1", "17"}, new PrintStream(bytes)));
            assertTrue(bytes.toString().startsWith("Experiment: "), bytes::toString);
        }
    }

    @Test
    void purchasesTheCheapSeparatingOfferAndPrintsItsPrePurchaseModels(@TempDir Path temp) throws Exception {
        var train = temp.resolve("train.csv");
        var menu = temp.resolve("menu.csv");
        var csv = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            double v = i / 15. - 2;
            csv.append(v).append(',').append(v).append(',').append(1.25 * v + .35).append('\n');
        }
        Files.writeString(train, csv);
        Files.writeString(menu, "1,1,1,.01,unread\n1,-1,2,.01,unread\n1,-1,1,.01,7654.5\n");
        var bytes = new ByteArrayOutputStream();
        assertEquals(0, ActiveExperimentCommand.run(new String[]{
                train.toString(), menu.toString(), "1", "17"}, new PrintStream(bytes)), bytes::toString);
        var output = bytes.toString();
        assertTrue(output.contains("menuIndex=2 cost=1 observed=7654.5"));
        assertTrue(output.contains("spent=1"));
        var predictions = output.lines().map(String::strip)
                .filter(line -> line.startsWith("forecast=") && line.contains(" model="))
                .map(line -> Double.parseDouble(line.substring("forecast=".length(), line.indexOf(" model="))))
                .toList();
        assertTrue(predictions.stream().anyMatch(value -> Math.abs(value - 1.6) < 1e-6), output);
        assertTrue(predictions.stream().anyMatch(value -> Math.abs(value + .9) < 1e-6), output);
    }
}
