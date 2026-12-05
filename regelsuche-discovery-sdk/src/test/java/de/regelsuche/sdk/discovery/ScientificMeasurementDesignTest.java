package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.CoefficientComparison;
import de.regelsuche.math.algorithms.scientific.CoefficientMeasurement;
import de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** One prospective measurement from a declared menu, with an exactly averaged uniform one-point control. */
class ScientificMeasurementDesignTest {
    private static final int REPEATS = 24;
    private static final int POOL_SIZE = 48;
    private static final int TRAINING_ROWS = 480;

    /** Both devices use two independent settings A and B; for the energy sensor A and B are squared amplitudes. */
    private enum Sensor {
        LINEAR, ENERGY;

        double[] inputs(double a, double b) {
            return this == LINEAR ? new double[] {a, b} : new double[] {Math.sqrt(a), Math.sqrt(b)};
        }
    }

    private enum World { RESTRICTED, UNRESTRICTED, LOW_RESOLUTION, NEITHER }

    private record Trial(double gain, double contrast, Sensor sensor) {
        double tied(double a, double b) {
            return gain * (a + 2 * b);
        }

        double free(double a, double b) {
            return tied(a, b) + contrast * (b - 0.64 * a);
        }

        double truth(World world, double a, double b) {
            double difference = b - 0.64 * a;
            return switch (world) {
                case RESTRICTED, LOW_RESOLUTION -> tied(a, b);
                case UNRESTRICTED -> free(a, b);
                case NEITHER -> 0.5 * (tied(a, b) + free(a, b)) + 4 * contrast * difference * difference;
            };
        }

        Optional<CoefficientComparison> fit(SplittableRandom random) {
            double[][] inputs = new double[TRAINING_ROWS][];
            double[] targets = new double[TRAINING_ROWS];
            for (int i = 0; i < targets.length; i++) {
                double a = random.nextDouble(0.2, 1.8);
                double b = 0.64 * a + random.nextDouble(-0.05, 0.05);
                inputs[i] = sensor.inputs(a, b);
                targets[i] = free(a, b);
            }
            EquationSearchResult result = RegelsucheDiscovery.discoverEquations(inputs, targets);
            return result.coefficientComparisons().stream().filter(this::specifiedCalibrationPair)
                    .min(Comparator.comparingDouble((CoefficientComparison pair) -> pair.unrestricted().selectionScore())
                            .thenComparingDouble(pair -> pair.restricted().selectionScore()));
        }

        // This is a test of a specified 2:1 restriction conditional on its discovery. Match using only the
        // calibration device and frozen formulas; follow-up observations have not been generated.
        private boolean specifiedCalibrationPair(CoefficientComparison pair) {
            EquationModel freeModel = pair.unrestricted().model();
            EquationModel tiedModel = pair.restricted().model();
            if (!freeModel.family().equals("sparse_additive") || !tiedModel.family().equals("linked_additive")
                    || freeModel.fittedParameterCount() != 2 || tiedModel.fittedParameterCount() != 1) return false;
            double slope = tiedModel.predict(sensor.inputs(1, 0));
            if (!Double.isFinite(slope) || Math.abs(slope - gain) > 0.01 * gain) return false;
            for (double[] ab : new double[][]{{1, 0}, {0, 1}, {0.3, 1.4}}) {
                double[] point = sensor.inputs(ab[0], ab[1]);
                if (!(Math.abs(freeModel.predict(point) - free(ab[0], ab[1])) <= 1e-7 * gain)
                        || !(Math.abs(tiedModel.predict(point) - slope * (ab[0] + 2 * ab[1])) <= 1e-7 * gain)) {
                    return false;
                }
            }
            return true;
        }
    }

    private static final class Counts {
        final int[] targeted = new int[Agreement.values().length];
        final int[] uniform = new int[Agreement.values().length];
        int matchedPairs;
        int proposals;

        void add(CoefficientComparison pair, Trial trial, World world, double[][] settings,
                 double[][] inputs, SplittableRandom noise) {
            matchedPairs++;
            double error = (world == World.LOW_RESOLUTION ? 3 : 0.48) * Math.abs(trial.contrast);
            Optional<CoefficientMeasurement> proposal = pair.designMeasurement(inputs, error);
            // Seal the design before reading the response. Enumerating every uniform index scores the
            // expectation of one random observation, not a decision using the labels of all 48 locations.
            int choice = proposal.map(CoefficientMeasurement::candidateIndex).orElse(-1);
            if (choice >= 0) proposals++;
            for (int i = 0; i < inputs.length; i++) {
                double observation = trial.truth(world, settings[i][0], settings[i][1])
                        + noise.nextDouble(-0.35, 0.35) * error;
                Agreement agreement = CoefficientMeasurement.assess(pair.unrestricted().model().predict(inputs[i]),
                        pair.restricted().model().predict(inputs[i]), observation, error);
                uniform[agreement.ordinal()]++;
                if (i == choice) {
                    Agreement active = proposal.orElseThrow().assess(observation);
                    assertEquals(agreement, active);
                    targeted[active.ordinal()]++;
                }
            }
        }

        String row(World world) {
            var values = new ArrayList<String>();
            values.add(world.name());
            values.add(Integer.toString(2 * REPEATS));
            values.add(Integer.toString(matchedPairs));
            values.add(Integer.toString(proposals));
            for (Agreement a : Agreement.values()) values.add(Integer.toString(targeted[a.ordinal()]));
            for (Agreement a : Agreement.values()) values.add(Integer.toString(uniform[a.ordinal()]));
            return String.join("\t", values);
        }
    }

    @Test
    void prospectiveChoiceAndUniformControlShareTheSameMenuAndInstrument() throws IOException {
        Counts[] counts = new Counts[World.values().length];
        Arrays.setAll(counts, ignored -> new Counts());
        for (Sensor sensor : Sensor.values()) {
            for (int replicate = 0; replicate < REPEATS; replicate++) {
                long seed = 845_173L + 1_009L * replicate + (sensor == Sensor.ENERGY ? 87_011L : 0);
                SplittableRandom random = new SplittableRandom(seed);
                double gain = random.nextDouble(0.9, 1.9);
                double contrast = gain * random.nextDouble(0.001, 0.0025) * (random.nextBoolean() ? 1 : -1);
                Trial trial = new Trial(gain, contrast, sensor);
                Optional<CoefficientComparison> pair = trial.fit(random);
                if (pair.isEmpty()) continue;
                double[][] settings = new double[POOL_SIZE][2];
                double[][] inputs = new double[POOL_SIZE][];
                for (int i = 0; i < POOL_SIZE; i++) {
                    settings[i][0] = random.nextDouble(0, 2);
                    settings[i][1] = random.nextDouble(0, 2);
                    inputs[i] = sensor.inputs(settings[i][0], settings[i][1]);
                }
                long noiseSeed = random.nextLong();
                for (World world : World.values()) {
                    counts[world.ordinal()].add(pair.orElseThrow(), trial, world, settings, inputs,
                            new SplittableRandom(noiseSeed));
                }
            }
        }
        List<String> output = new ArrayList<>();
        StringBuilder header = new StringBuilder("world\tcalibrations\tmatched_pairs\ttargeted_acquisitions");
        for (String arm : List.of("targeted", "uniform_pool")) {
            for (Agreement a : Agreement.values()) header.append('\t').append(arm).append('_').append(a);
        }
        output.add(header.toString());
        for (World world : World.values()) output.add(counts[world.ordinal()].row(world));
        String out = System.getProperty("scientificMeasurementDesignOutput");
        if (out != null && !out.isBlank()) {
            Path path = Path.of(out).toAbsolutePath();
            Files.createDirectories(path.getParent());
            Files.write(path, output, StandardCharsets.UTF_8);
        }
        for (World world : List.of(World.RESTRICTED, World.UNRESTRICTED)) {
            Counts current = counts[world.ordinal()];
            assertEquals(2 * REPEATS, current.matchedPairs);
            Agreement correct = world == World.RESTRICTED ? Agreement.RESTRICTED_ONLY : Agreement.UNRESTRICTED_ONLY;
            assertEquals(current.proposals, current.targeted[correct.ordinal()]);
            assertTrue(current.targeted[correct.ordinal()] * POOL_SIZE > current.uniform[correct.ordinal()]);
        }
        assertEquals(0, counts[World.LOW_RESOLUTION.ordinal()].proposals);
        assertTrue(counts[World.NEITHER.ordinal()].targeted[Agreement.NEITHER.ordinal()] > 0);
    }
}
