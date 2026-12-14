package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ActiveEquationExperimentsTest {
    @Test void cancelledExperimentNeverPurchasesAnotherObservation() {
        var x = new double[16][1];
        var y = new double[16];
        for (int i = 0; i < x.length; i++) { x[i][0] = i; y[i] = 2 * i + 3; }
        var offers = List.of(new ActiveEquationExperiments.Offer(new double[] {17}, 1, .01));
        var calls = new AtomicInteger();
        try {
            Thread.currentThread().interrupt();
            var stopped = RegelsucheDiscovery.runEquationExperiment(x, y, offers, 1,
                    options(ActiveEquationExperiments.Policy.UNIFORM, 17), offer -> { calls.incrementAndGet(); return 37; });
            assertEquals(0, calls.get());
            assertEquals(0, stopped.spent());
            assertTrue(stopped.rounds().isEmpty());
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, stopped.searchHistory().getLast().termination());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void sharedAllowanceCoversAcquisitionAndKeepsAlreadyPaidReadings() {
        var x = new double[16][1];
        var y = new double[16];
        for (int i = 0; i < x.length; i++) { x[i][0] = i; y[i] = 2 * i + 3; }
        var offer = new ActiveEquationExperiments.Offer(new double[] {17}, 1, .01);
        var offers = List.of(offer, offer);
        var policy = options(ActiveEquationExperiments.Policy.UNIFORM, 17);
        var calls = new AtomicInteger();
        var deadline = EquationSearchDeadline.unlimited();
        var stopped = RegelsucheDiscovery.runEquationExperiment(x, y, offers, 2, policy, paid -> {
            calls.incrementAndGet();
            deadline.cancel();
            return 37;
        }, deadline);
        assertEquals(1, calls.get());
        assertEquals(1, stopped.spent());
        assertEquals(1, stopped.rounds().size());
        assertEquals(37, stopped.rounds().getFirst().observed());
        assertEquals(2, stopped.searchHistory().size());
        assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, stopped.searchHistory().getLast().termination());
        var expired = RegelsucheDiscovery.runEquationExperimentUntilConfirmed(x, y, offers, 2, policy,
                paid -> { throw new AssertionError("expired invocation purchased an observation"); }, .01,
                EquationSearchDeadline.afterMillis(0));
        assertEquals(0, expired.result().spent());
        assertTrue(expired.confirmedPrediction().isEmpty());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, expired.result().searchHistory().getLast().termination());
    }

    private static ActiveEquationExperiments.Options options(ActiveEquationExperiments.Policy policy, long seed) {
        return new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 16, 2, policy, seed);
    }

    private static double truth(double[] x, int driver, double slope) {
        return slope * x[driver] + .35;
    }

    @Test
    void boundedSequentialExperimentsShareTheFitterMenuAndBlindEvaluation() {
        int activeSeparations = 0, randomSeparations = 0;
        double[] loss = new double[2];
        int replicates = 0;
        for (int seed : new int[] {31, 47, 59, 97}) {
            for (int driver = 0; driver < 2; driver++) {
                replicates++;
                var data = new SplittableRandom(seed);
                double slope = data.nextDouble(.8, 1.6);
                var x = new double[60][2];
                var y = new double[x.length];
                for (int i = 0; i < x.length; i++) {
                    double value = data.nextDouble(-2, 2);
                    x[i] = new double[] {value, value};
                    y[i] = truth(x[i], driver, slope);
                }
                var offers = new ArrayList<ActiveEquationExperiments.Offer>();
                for (int i = 0; i < 18; i++) {
                    var value = i / 5. - 1.5;
                    offers.add(new ActiveEquationExperiments.Offer(new double[] {value, value}, 1, .01));
                }
                // Same information at two prices; an unaffordable additional offer stays unobserved.
                offers.add(new ActiveEquationExperiments.Offer(new double[] {1., -1.}, 3, .01));
                offers.add(new ActiveEquationExperiments.Offer(new double[] {1., -1.}, 1, .01));
                offers.add(new ActiveEquationExperiments.Offer(new double[] {4., -5.}, 30, .01));
                for (var policy : ActiveEquationExperiments.Policy.values()) {
                    var calls = new AtomicInteger();
                    int column = driver;
                    var result = RegelsucheDiscovery.runEquationExperiment(x, y, offers, 3, options(policy, seed), offer -> {
                        calls.incrementAndGet();
                        assertTrue(offer.cost() <= 3);
                        return truth(offer.inputs(), column, slope);
                    });
                    assertEquals(result.rounds().size(), calls.get());
                    assertEquals(3, result.spent());
                    assertEquals(calls.get(), result.rounds().stream().map(r -> r.menuIndex()).distinct().count());
                    var first = result.rounds().getFirst();
                    boolean separated = first.forecast().stream()
                            .anyMatch(f -> f.compatibleWith(first.observed()).size() < f.predictions().size());
                    if (policy == ActiveEquationExperiments.Policy.DISAGREEMENT_PER_COST) {
                        assertEquals(19, first.menuIndex());
                        if (separated) activeSeparations++;
                    } else if (separated) randomSeparations++;
                    var model = result.equations().ranked().getFirst().model();
                    for (double[] heldOut : List.of(new double[] {-.76, 1.21}, new double[] {1.67, -1.32})) {
                        loss[policy.ordinal()] += Math.abs(model.predict(heldOut) - truth(heldOut, column, slope));
                    }
                    assertEquals(x.length + calls.get(), result.equations().fitRows()
                            + result.equations().interiorValidationRows() + result.equations().edgeValidationRows());
                }
            }
        }
        assertTrue(activeSeparations > randomSeparations);
        assertTrue(loss[0] < 1e-5 && loss[1] > 1.0);
        System.out.printf(java.util.Locale.ROOT,
                "Calibrations=%d first-separation active=%d uniform=%d final holdout MAE active=%.6f uniform=%.6f%n",
                replicates, activeSeparations, randomSeparations, loss[0] / (2 * replicates), loss[1] / (2 * replicates));
    }

    @Test
    void noiseUsesOnlyPreviouslyMeasuredReplicatesAndStopsAtBudget() {
        var x = new double[48][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 2;
            y[i] = x[i][0] + (i % 2 == 0 ? -.1 : .1);
        }
        var offer = new ActiveEquationExperiments.Offer(new double[]{2.}, 2, .01);
        var policy = options(ActiveEquationExperiments.Policy.UNIFORM, 21);
        var outcome = RegelsucheDiscovery.runEquationExperiment(x, y, List.of(offer, offer, offer), 5, policy,
                ignored -> 2.2);
        assertEquals(4, outcome.spent());
        assertEquals(2, outcome.rounds().size());
        assertEquals(Math.sqrt(.02), outcome.rounds().getFirst().repeatNoise(), 1e-12);
        assertNotEquals(outcome.rounds().getFirst().repeatNoise(), outcome.rounds().getLast().repeatNoise());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.runEquationExperiment(x, y, List.of(offer),
                2, policy, ignored -> Double.NaN));
    }
    @Test
    void returnsTheModelThatPredictedThePaidObservationAndAccountsForRejections() {
        var x = new double[60][1];
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = i / 10.;
            y[i] = 3 * x[i][0] + 2;
        }
        var offer = new ActiveEquationExperiments.Offer(new double[] {2.75}, 2, .01);
        var offers = List.of(offer, offer, offer);
        var policy = options(ActiveEquationExperiments.Policy.UNIFORM, 17);
        var reads = new AtomicInteger();
        var accepted = RegelsucheDiscovery.runEquationExperimentUntilConfirmed(x, y, offers, 6, policy, paid -> {
            reads.incrementAndGet();
            return 3 * paid.inputs()[0] + 2.005;
        }, .01);
        assertEquals(1, reads.get());
        assertEquals(2, accepted.result().spent());
        assertEquals(10.25, accepted.confirmedPrediction().orElseThrow(), 1e-8);
        assertEquals(accepted.confirmedPrediction().orElseThrow(),
            accepted.result().equations().ranked().getFirst().model().predict(offer.inputs()), 0.0);
        var rejected = RegelsucheDiscovery.runEquationExperimentUntilConfirmed(x, y, offers, 2, policy, ignored -> -77., .01);
        assertTrue(rejected.confirmedPrediction().isEmpty());
        assertEquals(2, rejected.result().spent());
        var noBudget = RegelsucheDiscovery.runEquationExperimentUntilConfirmed(x, y, offers, 1, policy,
            ignored -> { throw new AssertionError("unaffordable observation"); }, .01);
        assertTrue(noBudget.confirmedPrediction().isEmpty());
        assertTrue(noBudget.result().rounds().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.runEquationExperimentUntilConfirmed(
            x, y, offers, 6, policy, ignored -> 0., Double.NaN));
    }
}
