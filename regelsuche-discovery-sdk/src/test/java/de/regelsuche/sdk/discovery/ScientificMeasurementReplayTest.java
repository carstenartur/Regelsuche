package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.CoefficientComparison;
import de.regelsuche.math.algorithms.scientific.CoefficientMeasurement;
import de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Retrospective choice among observed oscillator settings with responses withheld until all menus are frozen. */
class ScientificMeasurementReplayTest {
    private static final String FILE = "lsr_synth_phys_osc_po3.bin";
    private static final double[] RMS_FRACTIONS = {1e-6, 1e-5, 1e-4, 1e-3};
    private record Matrix(double[][] x, double[] y) {}
    private record Design(double fraction, double error, Optional<CoefficientMeasurement> point) {}
    private record Menu(String split, double[][] inputs, List<Design> decisions) {}

    @Test
    @EnabledIfSystemProperty(named = "scientificMeasurementReplayData", matches = ".+")
    void evaluatesThePublishedFreeAndParsimoniousFitsWithProspectiveBounds() throws IOException {
        Path data = Path.of(System.getProperty("scientificMeasurementReplayData"));
        Matrix train = read(data.resolve("train").resolve(FILE), true);
        var fit = RegelsucheDiscovery.discoverEquations(train.x, train.y);
        String target = fit.parsimonious().orElseThrow().model().expression();
        CoefficientComparison pair = fit.coefficientComparisons().stream()
                .filter(c -> c.restricted().model().expression().equals(target))
                .filter(c -> c.restricted().model().fittedParameterCount() == 2)
                .filter(c -> c.unrestricted().model().fittedParameterCount() == 4)
                .min(Comparator.comparingDouble((CoefficientComparison c) -> c.unrestricted().selectionScore())
                        .thenComparing(c -> c.unrestricted().model().expression()))
                .orElseThrow(() -> new IllegalStateException("The specified po3 comparison is unavailable"));
        double rms = Math.sqrt(Arrays.stream(train.y).map(v -> v * v).average().orElseThrow());
        var menus = new ArrayList<Menu>();
        for (String split : List.of("id", "ood")) {
            double[][] inputs = read(data.resolve(split).resolve(FILE), false).x;
            var designs = new ArrayList<Design>();
            for (double fraction : RMS_FRACTIONS) {
                double error = fraction * rms;
                designs.add(new Design(fraction, error, pair.designMeasurement(inputs, error)));
            }
            menus.add(new Menu(split, inputs, designs));
        }

        var report = new ArrayList<String>();
        report.add("split\tprecision_fraction\tprecision_absolute\tchoice\tactive_decision\tuniform_restricted"
                + "\tuniform_free\tuniform_both\tuniform_neither\tmax_prediction_gap");
        for (Menu menu : menus) {
            Matrix revealed = read(data.resolve(menu.split).resolve(FILE), true);
            assertTrue(Arrays.deepEquals(menu.inputs, revealed.x));
            for (Design design : menu.decisions) report.add(evaluate(pair, menu, design, revealed.y));
        }
        Path output = Path.of(System.getProperty("scientificEquationOutput", "target/scientific-equation-benchmark"));
        Files.createDirectories(output);
        Files.write(output.resolve("measurement-replay-po3.tsv"), report, StandardCharsets.UTF_8);
    }

    private static String evaluate(CoefficientComparison pair, Menu menu, Design design, double[] observations) {
        int[] frequencies = new int[Agreement.values().length];
        double widest = 0;
        for (int i = 0; i < observations.length; i++) {
            double free = pair.unrestricted().model().predict(menu.inputs[i]);
            double restricted = pair.restricted().model().predict(menu.inputs[i]);
            widest = Math.max(widest, Math.abs(free - restricted));
            frequencies[CoefficientMeasurement.assess(free, restricted, observations[i], design.error).ordinal()]++;
        }
        assertEquals(observations.length, Arrays.stream(frequencies).sum());
        int index = design.point.map(CoefficientMeasurement::candidateIndex).orElse(-1);
        String outcome = design.point.map(p -> p.assess(observations[p.candidateIndex()]).name()).orElse("ABSTAIN");
        return String.join("\t", menu.split, Double.toString(design.fraction), Double.toString(design.error),
                Integer.toString(index), outcome, Integer.toString(frequencies[Agreement.RESTRICTED_ONLY.ordinal()]),
                Integer.toString(frequencies[Agreement.UNRESTRICTED_ONLY.ordinal()]),
                Integer.toString(frequencies[Agreement.BOTH.ordinal()]), Integer.toString(frequencies[Agreement.NEITHER.ordinal()]),
                Double.toString(widest));
    }

    private static Matrix read(Path file, boolean revealTargets) throws IOException {
        try (var stream = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            int rows = stream.readInt();
            int columns = stream.readInt();
            if (rows < 1 || columns != 2 || Files.size(file) != 8L + 24L * rows) {
                throw new IOException("Unexpected two-coordinate oscillator data in " + file);
            }
            double[][] inputs = new double[rows][columns];
            double[] targets = new double[revealTargets ? rows : 0];
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < columns; j++) inputs[i][j] = stream.readDouble();
                if (revealTargets) targets[i] = stream.readDouble();
                else stream.skipNBytes(Double.BYTES);
            }
            return new Matrix(inputs, targets);
        }
    }
}
