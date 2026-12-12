package de.regelsuche.cli;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.scientific.EquationProviderPlan;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScientificMonitorCommandTest {
    @Test
    void portfolioMonitorFitsOnceAndDoesNotUseStreamTargets(@TempDir Path directory) throws Exception {
        Path training = directory.resolve("portfolio-train.csv");
        String calibration = IntStream.range(0, 32).mapToObj(i -> (.5 + i / 32.) + "," + (3.5 + 3 * i / 32.))
                .collect(Collectors.joining("\n"));
        Files.writeString(training, calibration, StandardCharsets.UTF_8);
        var providers = EquationProviderPlan.named("additive-knots");
        var logs = new java.util.ArrayList<String>();
        int index = 0;
        for (var setting : java.util.List.of(new String[]{"--provider", "additive-knots"},
                new String[]{"--provider-config", providers.canonical()})) {
            var messages = new ByteArrayOutputStream();
            try (var out = new PrintStream(messages, true, StandardCharsets.UTF_8)) {
                String stream = index == 0 ? "2,8\n3,11\n" : "2,-9000\n3,8000\n";
                var input = new ByteArrayInputStream(stream.getBytes(StandardCharsets.UTF_8));
                assertEquals(0, ScientificMonitorCommand.run(new String[]{training.toString(), setting[0], setting[1],
                        "--png", directory.resolve("portfolio-" + index++ + ".png").toString()}, input, out),
                        messages.toString(StandardCharsets.UTF_8));
            }
            String log = messages.toString(StandardCharsets.UTF_8);
            assertTrue(log.contains("PROVIDER_CONFIGURATION\t" + providers.canonical()));
            assertEquals(1, log.lines().filter(line -> line.startsWith("OPTIONAL_WORK\tcandidates=")).count());
            assertTrue(log.contains("2 Messpunkte verarbeitet"));
            logs.add(log.lines().filter(line -> line.startsWith("Modell:")).findFirst().orElseThrow());
        }
        assertEquals(logs.getFirst(), logs.getLast());
    }

    @Test
    void monitorRunsSelectedProviderAndRejectsUnsupportedSelection(@TempDir Path directory) throws Exception {
        Path training = directory.resolve("provider-train.csv");
        String calibration = IntStream.range(0, 24).mapToObj(i -> (.5 + i / 24.) + "," + (3.5 + i / 8.))
                .collect(Collectors.joining("\n"));
        Files.writeString(training, calibration, StandardCharsets.UTF_8);
        var messages = new ByteArrayOutputStream();
        try (var out = new PrintStream(messages, true, StandardCharsets.UTF_8)) {
            var input = new ByteArrayInputStream("2,8\n".getBytes(StandardCharsets.UTF_8));
            assertEquals(0, ScientificMonitorCommand.run(new String[]{training.toString(), "--provider", "bidirectional",
                    "--png", directory.resolve("provider.png").toString()}, input, out), messages.toString(StandardCharsets.UTF_8));
            assertTrue(messages.toString(StandardCharsets.UTF_8).contains("PROVIDER_GENERATION\tbidirectional_equation"));
            messages.reset();
            assertEquals(1, ScientificMonitorCommand.run(new String[]{training.toString(), "--provider", "unknown",
                    "--png", directory.resolve("bad.png").toString()}, new ByteArrayInputStream(new byte[0]), out));
            assertTrue(messages.toString(StandardCharsets.UTF_8).contains("Unsupported equation provider"));
        }
    }

    @Test
    void longFormulaEndsWithAVisibleEllipsisAndShortFormulaStaysComplete() {
        var image = new java.awt.image.BufferedImage(300, 50, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            var metrics = g.getFontMetrics();
            String formula = "Formel   cos(t * (ω − ω0)) + sin(t)";
            assertEquals(formula, PredictionPlot.fitLabel(formula, metrics, metrics.stringWidth(formula)));
            int available = metrics.stringWidth("Formel   cos(t…");
            String compact = PredictionPlot.fitLabel(formula, metrics, available);
            assertTrue(compact.endsWith("…"));
            assertTrue(metrics.stringWidth(compact) <= available);
            assertEquals("", PredictionPlot.fitLabel(formula, metrics, 0));
        } finally {
            g.dispose();
        }
    }

    @Test
    void evaluatesEachArrivalOnceAndKeepsGapsAndResidualSign() throws Exception {
        var trace = new PredictionTrace(3);
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        ScientificMonitorCommand.consume(new BufferedReader(new StringReader("0,8\n1,6\n2,8\n3,5\n")), 1, x -> {
            calls.incrementAndGet();
            return x[0] == 2 ? Double.NaN : 2 * x[0];
        }, trace);
        assertEquals(4, calls.get());
        assertEquals(4, trace.count());
        var window = trace.snapshot();
        assertEquals(3, window.size());
        assertEquals(2, window.getFirst().number());
        assertEquals(4, window.getFirst().residual());
        assertEquals(8, window.get(1).observed());
        assertTrue(Double.isNaN(window.get(1).residual()));
        assertEquals(-1, window.getLast().residual());
        trace.add(0, 0);
        assertEquals(2, window.getFirst().number());
    }

    @Test
    void reportsBadInputAtItsSourceLineBeforeUpdatingTheWindow() {
        var trace = new PredictionTrace(4);
        var ex = assertThrows(IllegalArgumentException.class, () ->
                ScientificMonitorCommand.consume(new BufferedReader(new StringReader("1,1\n\n2,4,8\n")), 1, x -> x[0], trace));
        assertTrue(ex.getMessage().contains("Zeile 3"));
        assertEquals(1, trace.count());
    }

    @Test
    void exportsAWindowOfHeldOutStreamRowsAfterDiscovery(@TempDir Path directory) throws Exception {
        Path training = directory.resolve("train.csv");
        String calibration = IntStream.range(0, 35).mapToObj(i -> i + "," + (2 * i + 3)).collect(Collectors.joining("\n"));
        Files.writeString(training, calibration, StandardCharsets.UTF_8);
        Path png = directory.resolve("trace.png");
        var messages = new ByteArrayOutputStream();
        try (var out = new PrintStream(messages, true, StandardCharsets.UTF_8)) {
            var input = new ByteArrayInputStream("36,74\n37,80\n38,79\n".getBytes(StandardCharsets.UTF_8));
            assertEquals(0, ScientificMonitorCommand.run(new String[] {training.toString(), "--window", "2", "--png",
                    png.toString()}, input, out), messages.toString(StandardCharsets.UTF_8));
        }
        String log = messages.toString(StandardCharsets.UTF_8);
        assertTrue(log.contains("Modell:"));
        assertTrue(log.contains("Auswertung:"));
        assertTrue(log.contains("3 Messpunkte verarbeitet, 2 im Diagramm"));
        var image = ImageIO.read(png.toFile());
        assertTrue(image.getWidth() >= 800 && image.getHeight() >= 480);
    }
}
