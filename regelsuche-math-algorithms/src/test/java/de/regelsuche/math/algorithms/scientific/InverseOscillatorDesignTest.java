package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class InverseOscillatorDesignTest {
    @Test void reconstructsVaryingStiffnessAndValidatesBetweenDesignKnots() {
        var result = InverseOscillatorDesign.design(linearTarget(false), InverseOscillatorDesign.Options.defaults());
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status());
        assertEquals(17, result.samplesSolved());
        var schedule = result.schedule().orElseThrow();
        for (int i = 0; i <= 80; i++) {
            var control = schedule.at(i / 80.0);
            assertEquals(.4, control.damping());
            assertEquals(2 + .2 * i / 80.0, control.stiffness(), 1e-9);
        }
        var rollout = evaluate(schedule, new double[] {1, 1});
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, rollout.status());
        assertEquals(1, rollout.evaluations());
        assertTrue(rollout.estimate().orElseThrow().observationRms() < 1e-8);
    }

    @Test void pointwiseSuccessDoesNotCertifyInconsistentDerivativesOrInitialStates() {
        var inconsistent = InverseOscillatorDesign.design(linearTarget(true), InverseOscillatorDesign.Options.defaults());
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, inconsistent.status());
        assertTrue(evaluate(inconsistent.schedule().orElseThrow(), new double[] {1, 0})
                .estimate().orElseThrow().observationRms() > .1);
        var correct = InverseOscillatorDesign.design(linearTarget(false), InverseOscillatorDesign.Options.defaults());
        assertTrue(evaluate(correct.schedule().orElseThrow(), new double[] {1, 0})
                .estimate().orElseThrow().observationRms() > .1);
    }

    @Test void singularUnreachableSampleAndTotalBudgetsReturnNoPartialSchedule() {
        var base = linearTarget(false);
        var samples = new ArrayList<>(base.samples());
        samples.set(5, new InverseOscillatorDesign.Sample(5 / 16.0, 0, 0, 0, 1));
        var problem = new InverseOscillatorDesign.Problem(samples, base.bounds(), base.reference(), base.scales());
        var failed = InverseOscillatorDesign.design(problem, InverseOscillatorDesign.Options.defaults());
        assertEquals(BoundedAffineProjection.Status.INFEASIBLE, failed.status());
        assertEquals(5, failed.failedSample());
        assertTrue(failed.schedule().isEmpty());
        var limited = InverseOscillatorDesign.design(base, new InverseOscillatorDesign.Options(17, 1,
                BoundedAffineProjection.Options.defaults()));
        assertEquals(BoundedAffineProjection.Status.RESOURCE_LIMIT, limited.status());
        assertEquals(1, limited.projectionEvaluations());
        assertTrue(limited.schedule().isEmpty());
        assertEquals(0, InverseOscillatorDesign.design(base, new InverseOscillatorDesign.Options(2, 100,
                BoundedAffineProjection.Options.defaults())).projectionEvaluations());
    }

    @Test void schedulePreservesItsBoundsAndDoesNotExtrapolate() {
        double[] times = {0, 1};
        var schedule = new InverseOscillatorDesign.Schedule(times, List.of(
                new InverseOscillatorDesign.Control(.1, 1), new InverseOscillatorDesign.Control(.9, 3)));
        times[0] = -9;
        schedule.times()[1] = 9;
        assertEquals(new InverseOscillatorDesign.Control(.5, 2), schedule.at(.5));
        assertThrows(IllegalArgumentException.class, () -> schedule.at(-.01));
        assertThrows(IllegalArgumentException.class, () -> schedule.at(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> schedule.at(1.01));
        assertEquals(schedule.at(0), schedule.at(-0.0));
    }

    @Test void negativeToZeroIntervalAcceptsIntegratorRoundoffButNoPublicExtrapolation() {
        var control = new InverseOscillatorDesign.Control(0, 0);
        var schedule = new InverseOscillatorDesign.Schedule(new double[] {-1, 0}, List.of(control, control));
        assertEquals(schedule.at(0), schedule.at(-0.0));
        var segment = new MultipleShooting.Segment(new double[] {-1, 0}, new double[][] {{1}, {1}}, new double[] {1, 0});
        var problem = new MultipleShooting.Problem(schedule.model(t -> 0), List.of(new MultipleShooting.Series(List.of(segment))),
                new double[0], MultipleShooting.Bounds.uniform(0, 0, 0),
                new MultipleShooting.Bounds(new double[] {1, 0}, new double[] {1, 0}));
        var options = new MultipleShooting.Options(1, 1, 8, 8, 100, .1, 1, 1e-8, 1e-5, 1e-8);
        var result = MultipleShooting.evaluate(problem, options);
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.status());
        assertEquals(0, result.estimate().orElseThrow().observationRms());
        assertThrows(IllegalArgumentException.class, () -> schedule.at(1e-12));
    }

    private static InverseOscillatorDesign.Problem linearTarget(boolean inconsistent) {
        List<InverseOscillatorDesign.Sample> samples = new ArrayList<>();
        for (int i = 0; i <= 16; i++) {
            double t = i / 16.0;
            samples.add(new InverseOscillatorDesign.Sample(t, 1 + t, inconsistent ? 0 : 1, 0, forcing(t)));
        }
        return new InverseOscillatorDesign.Problem(samples,
                new MultipleShooting.Bounds(new double[] {.4, 1}, new double[] {.4, 4}),
                new InverseOscillatorDesign.Control(.4, 2), new InverseOscillatorDesign.Control(.5, 2));
    }

    private static double forcing(double time) { return .4 + (2 + .2 * time) * (1 + time); }

    private static MultipleShooting.ForwardEvaluation evaluate(InverseOscillatorDesign.Schedule schedule, double[] initial) {
        double[] times = new double[129];
        double[][] observations = new double[times.length][1];
        for (int i = 0; i < times.length; i++) {
            times[i] = i / 128.0;
            observations[i][0] = 1 + times[i];
        }
        var segment = new MultipleShooting.Segment(times, observations, initial);
        var problem = new MultipleShooting.Problem(schedule.model(InverseOscillatorDesignTest::forcing),
                List.of(new MultipleShooting.Series(List.of(segment))), new double[0],
                MultipleShooting.Bounds.uniform(0, 0, 0), new MultipleShooting.Bounds(initial, initial));
        return MultipleShooting.evaluate(problem, MultipleShooting.Options.defaults());
    }
}
