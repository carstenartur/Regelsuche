package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class StableSecondOrderDynamicsTest {
    private static final StableSecondOrderDynamics.Limits LIMITS = StableSecondOrderDynamics.Limits.defaults();
    private static final ScientificFormula U = ScientificFormula.input(0);

    @Test
    void reflectionCornersCoverRealRepeatedAndConjugateStablePoles() {
        for (double radius : new double[]{1e-160, .3, .97, StableSecondOrderDynamics.MAXIMUM_POLE_RADIUS}) {
            for (double first : new double[]{-1, -.4, 0, .4, 1}) {
                for (double second : new double[]{-1, -.5, 0, .5, 1}) {
                    var denominator = StableSecondOrderDynamics.Denominator.fromReflection(first, second, radius);
                    assertTrue(denominator.poleRadius() <= radius, denominator.toString());
                    assertTrue(denominator.poleRadius() < 1);
                    assertTrue(1 + denominator.first() + denominator.second() > 0);
                    assertTrue(1 - denominator.first() + denominator.second() > 0);
                }
            }
        }
        var oscillator = new StableSecondOrderDynamics.Denominator(-1.6, .81);
        assertEquals(.9, oscillator.poleRadius(), 1e-14);
        assertTrue(Math.abs(oscillator.first()) + Math.abs(oscillator.second()) > 1);
        assertEquals(.85, new StableSecondOrderDynamics.Denominator(-1.2, .2975).poleRadius(), 1e-14);
    }

    @Test
    void unitPolesUnstableCoefficientsAndUnreasonableRadiusAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new StableSecondOrderDynamics.Denominator(-2, 1));
        assertThrows(IllegalArgumentException.class, () -> new StableSecondOrderDynamics.Denominator(0, -1));
        assertThrows(IllegalArgumentException.class, () -> new StableSecondOrderDynamics.Denominator(-2.01, .99));
        assertThrows(IllegalArgumentException.class, () -> new StableSecondOrderDynamics.Denominator(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class,
                () -> StableSecondOrderDynamics.Denominator.fromReflection(0, 0, Math.nextDown(1.0)));
        assertThrows(IllegalArgumentException.class,
                () -> StableSecondOrderDynamics.Denominator.fromReflection(1.01, 0, .99));
    }

    @Test
    void impulseAndTypedStateContinuationMatchTheDifferenceEquation() {
        var model = new StableSecondOrderDynamics.Model(
                new StableSecondOrderDynamics.Denominator(-1.6, .81), U);
        double[] input = {1, 0, 0, 0, 0};
        var all = model.simulate(input, StableSecondOrderDynamics.State.zero(), LIMITS).rollout().orElseThrow();
        assertArrayEquals(new double[]{1, 1.6, 1.75, 1.504, .9889}, all.outputs(), 1e-14);
        var left = model.simulate(Arrays.copyOf(input, 2), StableSecondOrderDynamics.State.zero(), LIMITS)
                .rollout().orElseThrow();
        var right = model.simulate(Arrays.copyOfRange(input, 2, input.length), left.finalState(), LIMITS)
                .rollout().orElseThrow();
        assertArrayEquals(Arrays.copyOfRange(all.outputs(), 2, input.length), right.outputs());
        assertEquals(all.finalState(), right.finalState());
        double[] exposed = all.outputs();
        exposed[0] = 123;
        assertEquals(1, all.outputs()[0]);
    }

    @Test
    void historyQrRecoversAnUnseenInitialStateWithoutFutureTargets() {
        var model = truth();
        double[] inputs = input(200, 1903);
        var complete = model.simulate(inputs, new StableSecondOrderDynamics.State(.7, -.4), LIMITS)
                .rollout().orElseThrow();
        double[] historyInput = Arrays.copyOf(inputs, 64);
        double[] historyOutput = Arrays.copyOf(complete.outputs(), 64);
        var history = model.initialize(historyInput, historyOutput, LIMITS);
        assertEquals(StableSecondOrderDynamics.Status.COMPLETED, history.status());
        assertEquals(1, history.work().qrSolves());
        assertEquals(64, history.work().formulaEvaluations());
        assertTrue(history.historyRmse() < 1e-12);
        var future = model.simulate(Arrays.copyOfRange(inputs, 64, inputs.length), history.state().orElseThrow(), LIMITS);
        assertArrayEquals(Arrays.copyOfRange(complete.outputs(), 64, inputs.length),
                future.rollout().orElseThrow().outputs(), 2e-12);
        assertArrayEquals(Arrays.copyOf(complete.outputs(), 64), historyOutput);
        assertArrayEquals(Arrays.copyOf(inputs, 64), historyInput);
    }

    @Test
    void stateEstimatorAlsoWorksWhenTheSecondDenominatorCoefficientIsZero() {
        var model = new StableSecondOrderDynamics.Model(new StableSecondOrderDynamics.Denominator(-.7, 0), U);
        double[] inputs = input(30, 1905);
        var simulation = model.simulate(inputs, new StableSecondOrderDynamics.State(.4, -.2), LIMITS)
                .rollout().orElseThrow();
        var initialized = model.initialize(inputs, simulation.outputs(), LIMITS);
        assertEquals(StableSecondOrderDynamics.Status.COMPLETED, initialized.status());
        assertEquals(simulation.finalState().first(), initialized.state().orElseThrow().first(), 1e-13);
        assertEquals(simulation.finalState().second(), initialized.state().orElseThrow().second(), 1e-13);
    }

    @Test
    void exactSymbolicInputDynamicsAreRecoveredFromTrainingOnly() {
        double[] inputs = input(320, 811), outputs = independentResponse(inputs);
        double[] inputBefore = inputs.clone(), outputBefore = outputs.clone();
        var result = StableSecondOrderDynamics.fit(inputs, outputs, configuration(64, LIMITS));
        var estimate = result.estimate().orElseThrow();
        assertTrue(estimate.trainingRmse() < 1e-11, result.toString());
        assertEquals(-1.6, estimate.model().denominator().first(), 1e-10);
        assertEquals(.81, estimate.model().denominator().second(), 1e-10);
        for (double u : new double[]{-2, -.3, 0, .6, 2}) {
            assertEquals(.1 + .2 * u + .05 * u * u * u,
                    estimate.model().excitation().applyAsDouble(new double[]{u}), 1e-10);
        }
        assertArrayEquals(outputs, estimate.model().simulate(inputs, estimate.trainingInitialState(), LIMITS)
                .rollout().orElseThrow().outputs(), 1e-10);
        assertArrayEquals(inputBefore, inputs);
        assertArrayEquals(outputBefore, outputs);
    }

    @Test
    void evaluationAndWorkLimitsKeepTheActualFiniteInitialFit() {
        double[] inputs = input(160, 813), outputs = independentResponse(inputs);
        for (int i = 0; i < outputs.length; i++) outputs[i] += .02 * Math.sin(i * 1.77);
        var first = StableSecondOrderDynamics.fit(inputs, outputs, configuration(1, LIMITS));
        assertEquals(StableSecondOrderDynamics.Status.RESOURCE_LIMIT, first.status());
        assertEquals(1, first.work().denominatorEvaluations());
        assertEquals(first.initialEstimate(), first.estimate());
        assertTrue(Double.isFinite(first.estimate().orElseThrow().trainingRmse()));
        var limited = new StableSecondOrderDynamics.Limits(8192, 200_000, first.work().reserved());
        var exhausted = StableSecondOrderDynamics.fit(inputs, outputs, configuration(64, limited));
        assertEquals(StableSecondOrderDynamics.Status.RESOURCE_LIMIT, exhausted.status());
        assertEquals(1, exhausted.work().denominatorEvaluations());
        assertEquals(first.estimate().orElseThrow().trainingRmse(), exhausted.estimate().orElseThrow().trainingRmse());
        assertTrue(exhausted.work().reserved() <= limited.maximumWork());
    }

    @Test
    void samplesCellsAndWorkAreReservedBeforeAnyFalseFitCanEscape() {
        double[] inputs = input(100, 814), outputs = independentResponse(inputs);
        for (var limits : List.of(new StableSecondOrderDynamics.Limits(20, 200_000, 1_000_000),
                new StableSecondOrderDynamics.Limits(8192, 1, 1_000_000),
                new StableSecondOrderDynamics.Limits(8192, 200_000, 1))) {
            var result = StableSecondOrderDynamics.fit(inputs, outputs, configuration(64, limits));
            assertEquals(StableSecondOrderDynamics.Status.RESOURCE_LIMIT, result.status());
            assertTrue(result.estimate().isEmpty());
            assertTrue(result.initialEstimate().isEmpty());
            assertEquals(0, result.work().denominatorEvaluations());
            assertEquals(0, result.work().qrSolves());
            assertEquals(0, result.work().reserved());
        }
        var afterFeatures = StableSecondOrderDynamics.fit(inputs, outputs,
                configuration(64, new StableSecondOrderDynamics.Limits(8192, 200_000, 650)));
        assertTrue(afterFeatures.estimate().isEmpty());
        assertEquals(0, afterFeatures.work().denominatorEvaluations());
        assertTrue(afterFeatures.work().reserved() > 0);
    }

    @Test
    void forecastingAndHistoryHaveTheirOwnCheckedBudgets() {
        var model = truth();
        var none = new StableSecondOrderDynamics.Limits(8192, 200_000, 1);
        assertTrue(model.simulate(new double[]{1, 2}, StableSecondOrderDynamics.State.zero(), none).rollout().isEmpty());
        var init = model.initialize(new double[]{1, 2}, new double[]{.1, .2}, none);
        assertTrue(init.state().isEmpty());
        assertEquals(0, init.work().qrSolves());
        assertEquals(0, init.work().reserved());
        var empty = model.simulate(new double[0], new StableSecondOrderDynamics.State(.2, .1), LIMITS);
        assertEquals(new StableSecondOrderDynamics.State(.2, .1), empty.rollout().orElseThrow().finalState());
    }

    @Test
    void undefinedExcitationDoesNotBecomeAClaimOfGlobalStability() {
        var model = new StableSecondOrderDynamics.Model(new StableSecondOrderDynamics.Denominator(-.2, 0), U.log());
        var forecast = model.simulate(new double[]{1, -1}, StableSecondOrderDynamics.State.zero(), LIMITS);
        assertEquals(StableSecondOrderDynamics.Status.NUMERICAL_FAILURE, forecast.status());
        assertTrue(forecast.rollout().isEmpty());
        var history = model.initialize(new double[]{1, -1}, new double[]{1, 1}, LIMITS);
        assertEquals(StableSecondOrderDynamics.Status.NUMERICAL_FAILURE, history.status());
        assertTrue(history.state().isEmpty());
        var options = StableSecondOrderDynamics.Configuration.defaults(List.of(U.log()));
        var fit = StableSecondOrderDynamics.fit(input(20, 55), new double[20], options);
        assertEquals(StableSecondOrderDynamics.Status.NUMERICAL_FAILURE, fit.status());
        assertTrue(fit.estimate().isEmpty());
    }

    @Test
    void unidentifiableBasisIsReportedRatherThanSilentlyDroppingCoefficients() {
        var duplicate = StableSecondOrderDynamics.Configuration.defaults(List.of(U, U));
        double[] inputs = input(40, 817);
        var result = StableSecondOrderDynamics.fit(inputs, independentResponse(inputs), duplicate);
        assertEquals(StableSecondOrderDynamics.Status.NUMERICAL_FAILURE, result.status());
        assertTrue(result.estimate().isEmpty());
    }

    @Test
    void formulaWidthNodesDepthAndInputsAreBounded() {
        assertThrows(IllegalArgumentException.class, () -> StableSecondOrderDynamics.Configuration.defaults(
                java.util.Collections.nCopies(9, U)));
        assertThrows(IllegalArgumentException.class, () -> StableSecondOrderDynamics.Configuration.defaults(
                List.of(ScientificFormula.input(1))));
        ScientificFormula wide = U;
        for (int i = 0; i < 8; i++) wide = wide.add(wide);
        ScientificFormula tooWide = wide;
        assertThrows(IllegalArgumentException.class,
                () -> StableSecondOrderDynamics.Configuration.defaults(List.of(tooWide)));
        ScientificFormula deep = U;
        for (int i = 0; i < 33; i++) deep = deep.sin();
        ScientificFormula tooDeep = deep;
        assertThrows(IllegalArgumentException.class,
                () -> StableSecondOrderDynamics.Configuration.defaults(List.of(tooDeep)));
        assertThrows(IllegalArgumentException.class, () -> StableSecondOrderDynamics.Configuration.defaults(
                List.of(U.withDirectEvaluator(row -> row[0], 0))));
        var mutable = new ArrayList<>(List.of(U));
        var copied = StableSecondOrderDynamics.Configuration.defaults(mutable);
        mutable.clear();
        assertEquals(1, copied.basis().size());
    }

    @Test
    void cancellationIsNotConvertedToNumericalFailure() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> StableSecondOrderDynamics.fit(
                    new double[20], new double[20], configuration(64, LIMITS)));
            assertThrows(CancellationException.class, () -> truth().simulate(new double[20],
                    StableSecondOrderDynamics.State.zero(), LIMITS));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    private static StableSecondOrderDynamics.Configuration configuration(int evaluations,
                                                                          StableSecondOrderDynamics.Limits limits) {
        return new StableSecondOrderDynamics.Configuration(List.of(ScientificFormula.literal(1), U, U.multiply(U).multiply(U)),
                limits, evaluations, .999, 1e-8);
    }

    private static StableSecondOrderDynamics.Model truth() {
        return new StableSecondOrderDynamics.Model(new StableSecondOrderDynamics.Denominator(-1.6, .81),
                ScientificFormula.literal(.1).add(ScientificFormula.literal(.2).multiply(U))
                        .add(ScientificFormula.literal(.05).multiply(U).multiply(U).multiply(U)));
    }

    private static double[] input(int count, long seed) {
        var random = new Random(seed);
        double[] result = new double[count];
        for (int i = 0; i < count; i++) result[i] = 3 * random.nextDouble() - 1.5;
        return result;
    }

    private static double[] independentResponse(double[] inputs) {
        double previous = .2, previousPrevious = -.1;
        double[] result = new double[inputs.length];
        for (int i = 0; i < result.length; i++) {
            double u = inputs[i];
            double y = 1.6 * previous - .81 * previousPrevious + .1 + .2 * u + .05 * u * u * u;
            result[i] = y;
            previousPrevious = previous;
            previous = y;
        }
        return result;
    }
}
