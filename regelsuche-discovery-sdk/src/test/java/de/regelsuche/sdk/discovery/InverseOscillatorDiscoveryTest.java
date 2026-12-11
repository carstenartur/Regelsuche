package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.BoundedAffineProjection;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import java.util.List;
import org.junit.jupiter.api.Test;

class InverseOscillatorDiscoveryTest {
    @Test void publicFacadeDesignsAndEvaluatesUsingTheSharedCore() {
        var problem = new InverseOscillatorDesign.Problem(List.of(
                new InverseOscillatorDesign.Sample(0, 1, 0, 0, 2),
                new InverseOscillatorDesign.Sample(1, 1, 0, 0, 2)),
                new MultipleShooting.Bounds(new double[] {.1, 1}, new double[] {1, 3}),
                new InverseOscillatorDesign.Control(.4, 1.5), new InverseOscillatorDesign.Control(1, 2));
        var result = DynamicsDiscovery.designOscillator(problem, InverseOscillatorDesign.Options.defaults());
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status());
        var schedule = result.schedule().orElseThrow();
        var segment = new MultipleShooting.Segment(new double[] {0, .5, 1},
                new double[][] {{1}, {1}, {1}}, new double[] {1, 0});
        var forward = new MultipleShooting.Problem(schedule.model(t -> 2),
                List.of(new MultipleShooting.Series(List.of(segment))), new double[0],
                MultipleShooting.Bounds.uniform(0, 0, 0),
                new MultipleShooting.Bounds(new double[] {1, 0}, new double[] {1, 0}));
        var evaluated = DynamicsDiscovery.evaluateStateSpace(forward, MultipleShooting.Options.defaults());
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, evaluated.status());
        assertEquals(1, evaluated.evaluations());
        assertTrue(evaluated.estimate().orElseThrow().observationRms() < 1e-8);
    }
}
