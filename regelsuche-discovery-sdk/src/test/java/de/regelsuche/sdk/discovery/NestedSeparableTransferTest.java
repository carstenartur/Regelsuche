package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/** Paired laws measured at float precision and tested on fresh double-precision series. */
class NestedSeparableTransferTest {
    private enum Shape {
        SUM, PRODUCT, RECIPROCAL
    }

    private record Law(Shape shape, boolean perturbed) {
        double value(double[] x) {
            double offset = perturbed ? 1.0 / 256 : 0;
            double shift = perturbed ? 1.0 / 128 : 0;
            return switch (shape) {
                case SUM -> offset + Math.sin(x[0] * x[1]) - (1 + shift) * Math.sqrt(x[2]);
                case PRODUCT -> offset + (1 - shift) * Math.sin(x[0] + x[1]) * Math.exp(x[2]);
                case RECIPROCAL -> 1 / (offset + Math.exp(x[0] * x[1]) + (1 + shift) * Math.sqrt(x[2]));
            };
        }
    }

    private record Sample(double[][] x, long[] series) {}
    private record Fit(Law law, EquationModel previous, EquationModel constrained) {}
    private record Error(double maximum, double maximumUlps) {}

    @Test
    void separatesTrueUnitSlopesAndOffsetsFromSmallMeasurableChanges(TestReporter reporter) {
        var fits = new ArrayList<Fit>();
        Sample training = sample(16, 25, 1581277L, false);
        for (Shape shape : Shape.values()) {
            for (boolean perturbed : List.of(false, true)) {
                var law = new Law(shape, perturbed);
                double[] observations = new double[training.x().length];
                for (int i = 0; i < observations.length; i++) {
                    observations[i] = (float) law.value(training.x()[i]);
                }
                var previous = RegelsucheDiscovery.discoverEquations(training.x(), observations, training.series());
                var constrained = RegelsucheDiscovery.discoverEquationsWithOptions(
                        training.x(), observations, training.series(),
                        EquationSearchOptions.standard().withSeparableConstraints());
                fits.add(new Fit(law, previous.best().orElseThrow().model(), constrained.best().orElseThrow().model()));
            }
        }
        List<Sample> panels = List.of(sample(9, 16, 87342L, false), sample(9, 16, 992031L, true));
        for (Fit fit : fits) {
            EquationModel chosen = fit.constrained();
            Error oldError = error(fit.law(), fit.previous(), panels);
            Error chosenError = error(fit.law(), chosen, panels);
            reporter.publishEntry(fit.law().toString(), "oldMax=" + oldError.maximum()
                    + ", newMax=" + chosenError.maximum() + ", oldUlps=" + oldError.maximumUlps()
                    + ", newUlps=" + chosenError.maximumUlps() + ", parameters=" + chosen.fittedParameterCount()
                    + ", expression=" + chosen.expression());
            assertTrue(chosenError.maximum() <= 2e-6, fit.law()::toString);
            if (!fit.law().perturbed()) {
                assertTrue(chosenError.maximumUlps() <= 12, fit.law()::toString);
                assertEquals(0, chosen.fittedParameterCount(), fit.law()::toString);
            }
        }
    }

    private static Error error(Law law, EquationModel model, List<Sample> panels) {
        double maximum = 0;
        double maximumUlps = 0;
        for (Sample panel : panels) {
            for (double[] point : panel.x()) {
                double truth = law.value(point);
                double miss = Math.abs(model.predict(point) - truth);
                maximum = Math.max(maximum, miss);
                maximumUlps = Math.max(maximumUlps, miss / Math.ulp(truth));
            }
        }
        return new Error(maximum, maximumUlps);
    }

    private static Sample sample(int groups, int rows, long seed, boolean exterior) {
        var random = new SplittableRandom(seed);
        var x = new double[groups * rows][3];
        var series = new long[x.length];
        for (int group = 0; group < groups; group++) {
            int extended = exterior ? group % 3 : -1;
            double setting = extended == 2 ? random.nextDouble(1.8, 2.1) : random.nextDouble(0.5, 1.6);
            for (int step = 0; step < rows; step++) {
                int i = group * rows + step;
                x[i][0] = coordinate(random, extended == 0);
                x[i][1] = coordinate(random, extended == 1);
                x[i][2] = setting;
                series[i] = group;
            }
        }
        return new Sample(x, series);
    }

    private static double coordinate(SplittableRandom random, boolean exterior) {
        if (!exterior) return random.nextDouble(-0.65, 0.65);
        return (random.nextBoolean() ? 1 : -1) * random.nextDouble(0.8, 1.1);
    }
}
