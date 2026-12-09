package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class MultiCoordinateSearchTest {
    @Test
    void recoversTwoCompositeCoordinatesUsedInSeveralTerms() {
        for (int seed : new int[]{713, 941}) {
            assertTransfers(seed, row -> {
                double a = Math.sin(row[0] + row[1]);
                double b = Math.cos(row[1] / row[2]);
                return .31 + 1.27 * a - .61 * b + .83 * a * b + .37 * a * a - .23 * b * b;
            });
        }
    }

    @Test
    void refinesBothInnerArgumentsInsteadOfOnlyTheirOuterWeights() {
        assertTransfers(2361, row -> {
            double a = Math.sin(.83 * (row[0] + row[1]) + .19);
            double b = Math.cos(1.17 * (row[1] / row[2]) - .13);
            return .31 + 1.27 * a - .61 * b + .83 * a * b + .37 * a * a - .23 * b * b;
        });
    }

    @Test
    void recoversARationalInteractionAndRefinesItsTwoInnerCoordinates() {
        assertTransfers(82631, row -> {
            double a = Math.sin(.91 * (row[0] + row[1]) + .14);
            double b = Math.cos(1.09 * (row[1] / row[2]) - .11);
            return (.27 + 1.1 * a - .43 * b + .67 * a * b + .12 * a * a) / (1 + .18 * a - .16 * b);
        });
    }

    @Test
    void refinesDomainShiftsInTwoNonperiodicCoordinates() {
        var random = new SplittableRandom(81731);
        var x = new double[160][3];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(.65, 2.4));
        ToDoubleFunction<double[]> law = row -> {
            double a = Math.log(row[0] + row[1] + .23);
            double b = Math.sqrt(row[1] / row[2] + .17);
            return .34 + .73 * a - .41 * b + 1.27 * a * b + .19 * a * a;
        };
        var models = search(x, Arrays.stream(x).mapToDouble(law).toArray());
        var external = new double[96][3];
        var heldOut = new SplittableRandom(41719);
        for (var row : external) Arrays.setAll(row, ignored -> heldOut.nextDouble(.3, 3.2));
        assertTrue(passes(models, law, external));
    }

    @Test
    void transferSurvivesReorderedRowsAndAnonymizedInputColumns() {
        var original = inputs(39131, 160, false);
        var reordered = new double[original.length][3];
        var y = new double[original.length];
        ToDoubleFunction<double[]> law = row -> {
            double a = Math.sin(row[0] + row[1]);
            double b = Math.cos(row[1] / row[2]);
            return .17 - .91 * a + .63 * b + 1.21 * a * b - .28 * a * a;
        };
        for (int i = 0; i < original.length; i++) {
            var row = original[original.length - 1 - i];
            reordered[i] = new double[]{row[2], row[0], row[1]};
            y[i] = law.applyAsDouble(row);
        }
        var external = inputs(72913, 96, true);
        for (int i = 0; i < external.length; i++) {
            var row = external[i];
            external[i] = new double[]{row[2], row[0], row[1]};
        }
        ToDoubleFunction<double[]> anonymous = row -> law.applyAsDouble(new double[]{row[1], row[2], row[0]});
        assertTrue(passes(search(reordered, y), anonymous, external));
    }

    @Test
    void doesNotDivideByAnIntermediateThatCanBeZero() {
        var x = inputs(731, 144, false);
        for (int i = 0; i < x.length; i += 9) x[i][1] = -x[i][0];
        ToDoubleFunction<double[]> law = row -> {
            double a = Math.sin(row[0] + row[1]);
            double b = Math.cos(row[1] / row[2]);
            return .4 * a + .2 * b + .7 * a * b + .3 * b * b;
        };
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        assertTrue(passes(search(x, y), law, inputs(173, 64, true)));
    }

    @Test
    void checksEveryFitPointAndRejectsIndependentNoise() {
        var x = inputs(239, 144, false);
        var random = new SplittableRandom(81731);
        double[] y = Arrays.stream(x).mapToDouble(row -> {
            double a = Math.sin(row[0] + row[1]);
            double b = Math.cos(row[1] / row[2]);
            return .2 + a + b + .7 * a * b;
        }).toArray();
        y[1] += .2; // The evenly spaced screening sets do not contain this row.
        assertTrue(search(x, y).isEmpty());
        Arrays.setAll(y, ignored -> random.nextDouble(-1, 1));
        assertTrue(search(x, y).isEmpty());
    }

    @Test
    void doesNotTurnSmallAmplitudeNoiseIntoExactLaws() {
        var x = inputs(73191, 96, false);
        var y = new double[x.length];
        var random = new SplittableRandom(91837);
        Arrays.setAll(y, ignored -> 1e-14 * random.nextDouble(-1, 1));
        assertTrue(search(x, y).isEmpty(), "Changing target units must not turn independent noise into a law");
    }

    @Test
    void aLargeResponseCannotHideAContradictorySmallObservation() {
        var random = new SplittableRandom(73191);
        var x = new double[96][2];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(-1, 1));
        x[1][0] = 0;
        var y = Arrays.stream(x).mapToDouble(row -> 1e16 * row[0] * row[1]).toArray();
        y[1] = 16;
        assertTrue(search(x, y).isEmpty(),
                "A few ULP at the largest response must not erase a small, separately represented observation");
    }

    @Test
    void preservesNonconstantSubnormalObservations() {
        var x = inputs(73191, 96, false);
        var random = new SplittableRandom(71837);
        var y = new double[x.length];
        Arrays.setAll(y, ignored -> random.nextInt(-16, 17) * Double.MIN_VALUE);
        assertTrue(search(x, y).isEmpty(), "A ULP allowance must not erase subnormal target values");
    }

    @Test
    void relevantInputsCanMoveToTheLastColumnsAtTheDimensionLimit() {
        var random = new SplittableRandom(713);
        var x = new double[160][8];
        for (var row : x) {
            row[0] = random.nextDouble(-1.1, 1.1);
            row[1] = random.nextDouble(-1.1, 1.1);
            for (int j = 2; j < row.length; j++) row[j] = random.nextDouble(.85, 1.7);
        }
        ToDoubleFunction<double[]> law = row -> {
            double a = Math.sin(row[0] + row[1]);
            double b = Math.cos(row[1] / row[2]);
            return .31 + 1.27 * a - .61 * b + .83 * a * b + .37 * a * a - .23 * b * b;
        };
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        var first = search(x, y);
        var last = search(moveActiveColumns(x), y);
        var external = new double[96][8];
        var heldOut = new SplittableRandom(81913);
        for (var row : external) {
            row[0] = heldOut.nextDouble(-1.6, 1.6);
            row[1] = heldOut.nextDouble(-1.6, 1.6);
            for (int j = 2; j < row.length; j++) row[j] = heldOut.nextDouble(.7, 1.9);
        }
        ToDoubleFunction<double[]> moved = row -> law.applyAsDouble(moveActiveColumns(new double[][]{row})[0]);
        assertTrue(passes(first, law, external), "The first three columns must remain recoverable");
        assertTrue(passes(last, moved, moveActiveColumns(external)), "Moving the same inputs to the last columns must preserve coverage");
        assertEquals(first.size(), last.size(), "A column permutation must retain the same bounded candidate decisions");
    }

    @Test
    void changingTheTargetUnitsPreservesAnActualSignal() {
        var x = inputs(73191, 128, false);
        var external = inputs(83713, 64, true);
        ToDoubleFunction<double[]> law = row -> {
            double a = Math.sin(row[0] + row[1]);
            double b = Math.cos(row[1] / row[2]);
            return .31 + .78 * a - .24 * b + 1.17 * a * b;
        };
        for (double units : new double[]{1e-14, 1e12}) {
            var y = Arrays.stream(x).mapToDouble(row -> units * law.applyAsDouble(row)).toArray();
            var models = search(x, y);
            assertTrue(models.stream().anyMatch(model -> Arrays.stream(external).allMatch(row ->
                    Math.abs(model.predict(row) / units - law.applyAsDouble(row)) <= 1e-8)),
                    "Restoring the original units must also preserve external predictions");
        }
    }

    @Test
    void anUnaffordableCompletePilotReportsTheWorkLimit() {
        var x = inputs(137, 96, false);
        var y = Arrays.stream(x).mapToDouble(row -> Math.sin(row[0]) + Math.cos(row[1])).toArray();
        var control = new SearchControl(new EquationSearchBudget(20_000, 1, 96, 3));
        var trace = new SearchDiagnostics(true).stage("multi_coordinate", 0);
        assertTrue(MultiCoordinateSearch.fit(x, y, 0, control, trace).isEmpty());
        assertEquals(0, control.refits());
        assertEquals(EquationSearchDiagnostics.Termination.REFIT_LIMIT, control.termination());
    }

    @Test
    void preservesInputsAndAWorkLimitAcrossProgressiveLevels() {
        var x = inputs(137, 96, false);
        var y = Arrays.stream(x).mapToDouble(row -> Math.sin(row[0]) + Math.cos(row[1])).toArray();
        var savedX = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        var savedY = y.clone();
        var control = new SearchControl(new EquationSearchBudget(20_000, 1, 96, 3));
        var diagnostics = new SearchDiagnostics(true);
        for (int level = 0; level < 3; level++) {
            MultiCoordinateSearch.fit(x, y, level, control, diagnostics.stage("multi_coordinate", level));
        }
        assertTrue(control.refits() <= 1);
        for (int i = 0; i < x.length; i++) assertArrayEquals(savedX[i], x[i]);
        assertArrayEquals(savedY, y);
    }

    @Test
    void honorsInterruptionBeforeScreeningAndRestoresNoThreadState() {
        var x = inputs(181, 96, false);
        var y = Arrays.stream(x).mapToDouble(row -> Math.sin(row[0]) + Math.cos(row[1])).toArray();
        var control = new SearchControl(new EquationSearchBudget(20_000, 128, 192, 3));
        var diagnostics = new SearchDiagnostics(true);
        Thread.currentThread().interrupt();
        try {
            assertTrue(MultiCoordinateSearch.fit(x, y, 0, control,
                    diagnostics.stage("multi_coordinate", 0)).isEmpty());
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(0, control.refits());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void stopsDuringScreeningWhenTheCooperativeDeadlineExpires() {
        var x = inputs(181, 96, false);
        var y = Arrays.stream(x).mapToDouble(row -> Math.sin(row[0]) + Math.cos(row[1])).toArray();
        var clock = new AtomicLong();
        var control = new SearchControl(new EquationSearchBudget(1, 128, 192, 3),
                () -> clock.getAndAdd(100_000));
        var diagnostics = new SearchDiagnostics(true);
        assertTrue(MultiCoordinateSearch.fit(x, y, 0, control, diagnostics.stage("multi_coordinate", 0)).isEmpty());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, control.termination());
        assertTrue(control.refits() <= x[0].length + 1, "Only bounded, explicitly charged pilot work may precede the deadline");
        int used = control.refits();
        assertEquals(used, diagnostics.snapshot(control.termination()).stages().getFirst().refits());
        assertTrue(MultiCoordinateSearch.fit(x, y, 1, control, diagnostics.stage("multi_coordinate", 1)).isEmpty());
        assertEquals(used, control.refits(), "No further work may begin after the deadline");
    }

    private static void assertTransfers(int seed, ToDoubleFunction<double[]> law) {
        var x = inputs(seed, 160, false);
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        var models = search(x, y);
        assertFalse(models.isEmpty());
        assertTrue(passes(models, law, inputs(seed + 397, 96, true)),
                () -> models.stream().map(EquationModel::expression).toList().toString());
        for (var model : models) {
            assertEquals("multi_coordinate", model.family());
            assertTrue(model.formula().orElseThrow().portableTree().isPresent());
        }
    }

    private static List<EquationModel> search(double[][] x, double[] y) {
        var control = new SearchControl(new EquationSearchBudget(20_000, 128, 192, 3));
        var diagnostics = new SearchDiagnostics(true);
        var models = new ArrayList<EquationModel>();
        for (int level = 0; level < 3; level++) {
            models.addAll(MultiCoordinateSearch.fit(x, y, level, control,
                    diagnostics.stage("multi_coordinate", level)));
        }
        return models;
    }

    private static double[][] moveActiveColumns(double[][] x) {
        var result = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < 3; j++) {
                result[i][j] = x[i][j + 5];
                result[i][j + 5] = x[i][j];
            }
        }
        return result;
    }

    private static boolean passes(List<EquationModel> models, ToDoubleFunction<double[]> law, double[][] external) {
        return models.stream().anyMatch(model -> Arrays.stream(external).allMatch(row ->
                Double.isFinite(model.predict(row))
                        && Math.abs(model.predict(row) - law.applyAsDouble(row)) <= 1e-8 + 1e-8 * Math.abs(law.applyAsDouble(row))));
    }

    private static double[][] inputs(int seed, int count, boolean external) {
        var random = new SplittableRandom(seed);
        var x = new double[count][3];
        for (var row : x) {
            row[0] = random.nextDouble(external ? -1.6 : -1.1, external ? 1.6 : 1.1);
            row[1] = random.nextDouble(external ? -1.6 : -1.1, external ? 1.6 : 1.1);
            row[2] = random.nextDouble(external ? .7 : .85, external ? 1.9 : 1.7);
        }
        return x;
    }
}
