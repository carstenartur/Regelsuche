package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.CoefficientComparison;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

/** Fixed independently of the search implementation; symbolic constraints are audited from the exported formulas. */
class ScientificCoefficientTransferTest {
    private static final int TRAINING_SIZE = 720;
    private static final int TEST_SIZE = 900;
    private static final double A = 1.37319;
    private static final double B = -0.81877;

    private record Example(String name, int width, boolean positive, boolean correlated, double noise,
                           ToDoubleFunction<double[]> law) {}

    private static final List<Example> EXAMPLES = List.of(
            new Example("A1", 3, false, false, 0, x -> A * (x[0] + 2 * x[1]) + B * x[2]),
            new Example("A2", 4, false, false, 0,
                    x -> A * (x[0] - 3 * x[1]) + B * (x[2] + 0.5 * x[3])),
            new Example("A3", 3, false, false, 0,
                    x -> A * (2 * x[0] * x[1] - 0.5 * x[1] * x[1]) + B * x[2]),
            new Example("A4", 3, false, false, 0, x -> A * (Math.sin(x[0]) - 2 * x[1]) + B * x[2]),
            new Example("A5", 3, false, false, 1e-4, x -> A * (x[0] + 2 * x[1]) + B * x[2]),
            new Example("R1", 2, false, false, 0,
                    x -> A * (x[0] + 2 * x[1]) / (1 + 0.5 * x[0] * x[0] + 1.5 * x[1] * x[1])),
            new Example("R2", 2, true, false, 0,
                    x -> A * (x[0] * x[0] + 3 * x[1] * x[1]) / (2 * x[0] + x[1])),
            new Example("R3", 2, true, false, 0,
                    x -> -A * Math.sqrt((1 + (2.0 / 3) * x[0] * x[0] + x[1] * x[1])
                            / (1 + 1.5 * x[0] * x[0]))),
            new Example("R4", 2, false, false, 0,
                    x -> A * (x[0] + 2 * x[1]) / (1 - B * (x[0] * x[0] + 3 * x[1] * x[1]))),
            new Example("C1", 3, false, false, 0, x -> A * (x[0] + 2.00039 * x[1]) + B * x[2]),
            new Example("C2", 3, false, false, 0, x -> A * x[0] + Math.PI * x[1] + Math.E * x[2]),
            new Example("C3", 2, false, false, 0,
                    x -> A * (x[0] + 2.00039 * x[1]) / (1 + 0.50072 * x[0] * x[0] + 1.5 * x[1] * x[1])),
            new Example("C4", 3, false, true, 0, x -> A * x[0] + (2.013 * A) * x[1] + B * x[2]),
            new Example("C5", 3, false, false, 0, x -> 0.00129 + A * (x[0] + 2 * x[1]) + B * x[2]));

    private static final String HEADER = String.join("\t", "case", "selection", "family", "fitted", "complexity",
            "fit", "interior", "edge", "IDpass", "OODpass", "IDscaled", "OODscaled", "expression");

    @Test
    void predictsFixedCoordinateShiftsAndReportsTheCoefficientComparisons() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        var pairs = new ArrayList<String>();
        pairs.add("case\twithin_interior\twithin_edge\tparent_parameters\tchild_parameters\tunrestricted\trestricted");
        for (int index = 0; index < EXAMPLES.size(); index++) {
            Example example = EXAMPLES.get(index);
            long seed = 30_845_729L + 14_737L * index;
            double[][] training = sample(example, TRAINING_SIZE, seed, false);
            double[] targets = new double[training.length];
            SplittableRandom noise = new SplittableRandom(98_571L + index);
            for (int row = 0; row < targets.length; row++) {
                targets[row] = example.law.applyAsDouble(training[row]) + example.noise * noise.nextDouble(-1, 1);
            }
            var result = RegelsucheDiscovery.discoverEquations(training, targets);
            assertEquals(TRAINING_SIZE, result.fitRows() + result.interiorValidationRows()
                    + result.edgeValidationRows());
            for (CoefficientComparison pair : result.coefficientComparisons()) {
                assertTrue(result.ranked().contains(pair.restricted()));
                assertTrue(result.ranked().contains(pair.unrestricted()));
                assertEquals(pair.withinInteriorStandardError() && pair.withinEdgeStandardError(),
                        pair.withinOneStandardError());
                var free = pair.unrestricted().model();
                var tied = pair.restricted().model();
                assertTrue(free.fittedParameterCount() > tied.fittedParameterCount(), tied::expression);
                pairs.add(String.join("\t", example.name, Boolean.toString(pair.withinInteriorStandardError()),
                        Boolean.toString(pair.withinEdgeStandardError()), Integer.toString(free.fittedParameterCount()),
                        Integer.toString(tied.fittedParameterCount()), free.expression(), tied.expression()));
            }
            lines.add(evaluate(example, seed, result, "best", result.best().orElseThrow()));
            lines.add(evaluate(example, seed, result, "parsimonious", result.parsimonious().orElseThrow()));
        }
        assertTrue(pairs.size() > 1, "Expected validated comparisons of linked and free coefficients");
        String output = System.getProperty("scientificCoefficientTransferOutput");
        if (output != null && !output.isBlank()) {
            Path target = Path.of(output).toAbsolutePath();
            Files.createDirectories(target.getParent());
            Files.write(target, lines, StandardCharsets.UTF_8);
            Files.write(target.resolveSibling(target.getFileName() + ".comparisons.tsv"), pairs, StandardCharsets.UTF_8);
        }
    }

    private static double[][] sample(Example example, int count, long seed, boolean outside) {
        var random = new SplittableRandom(seed);
        double[][] points = new double[count][example.width];
        for (double[] point : points) {
            for (int j = 0; j < point.length; j++) {
                point[j] = example.positive ? random.nextDouble(0.55, 2.2) : random.nextDouble(-1.4, 1.4);
            }
            if (outside) {
                int j = random.nextInt(point.length);
                point[j] = example.positive ? random.nextDouble(2.6, 3.8)
                        : (random.nextBoolean() ? 1 : -1) * random.nextDouble(1.7, 3.0);
            } else if (example.correlated) {
                point[1] = 0.75 * point[0] + 0.005 * point[1];
            }
        }
        return points;
    }

    private record Score(boolean passed, double maximumScaledError) {}

    private static Score score(Example example, RankedEquation hypothesis, double[][] test) {
        boolean passed = true;
        double maximum = 0;
        for (double[] point : test) {
            double truth = example.law.applyAsDouble(point);
            double estimate = hypothesis.model().predict(point);
            double error = Math.abs(estimate - truth);
            passed &= Double.isFinite(estimate) && error <= 0.1 * Math.abs(truth);
            maximum = Math.max(maximum, error / (1 + Math.abs(truth)));
        }
        return new Score(passed, maximum);
    }

    private static String evaluate(Example example, long seed, EquationSearchResult result,
                                   String selection, RankedEquation hypothesis) {
        Score interior = score(example, hypothesis, sample(example, TEST_SIZE, seed + 190_011L, false));
        Score outer = score(example, hypothesis, sample(example, TEST_SIZE, seed + 190_211L, true));
        assertTrue(interior.passed && outer.passed, () -> example.name + " " + selection + " " + hypothesis.model().expression());
        var model = hypothesis.model();
        return String.join("\t", example.name, selection, model.family(), Integer.toString(model.fittedParameterCount()),
                Integer.toString(model.complexity()), Integer.toString(result.fitRows()),
                Integer.toString(result.interiorValidationRows()), Integer.toString(result.edgeValidationRows()),
                interior.passed ? "1" : "0", outer.passed ? "1" : "0", Double.toString(interior.maximumScaledError),
                Double.toString(outer.maximumScaledError), model.expression());
    }
}
