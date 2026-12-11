package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MultipleShootingPureEvaluationTest {
    @Test void pureEvaluationDoesNotReserveAnUnusedJacobian() {
        var model = new MultipleShooting.Model() {
            @Override public int stateDimension() { return 128; }
            @Override public int parameterDimension() { return 128; }
            @Override public int outputDimension() { return 64; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) { return new double[128]; }
            @Override public double[] output(double time, double[] state, double[] parameters) { return new double[64]; }
        };
        var series = new ArrayList<MultipleShooting.Series>();
        double[] times = new double[100];
        for (int i = 0; i < times.length; i++) times[i] = i;
        for (int i = 0; i < 3; i++) series.add(new MultipleShooting.Series(List.of(
            new MultipleShooting.Segment(times, new double[100][64], new double[128]))));
        var bounds = MultipleShooting.Bounds.uniform(128, 0, 0);
        var problem = new MultipleShooting.Problem(model, series, new double[128], bounds, bounds);
        var options = new MultipleShooting.Options(1, 1, 512, 20_000, 500, 1, 1, 1e-8, 1e-5, 1e-8);
        var result = MultipleShooting.evaluate(problem, options);
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.status());
        assertEquals(1, result.evaluations());
        assertEquals(297, result.integrationSteps());
        assertEquals(0, result.estimate().orElseThrow().observationRms());
        var pureOptions = new MultipleShooting.EvaluationOptions(512, 20_000, 500, 1, 1, 1e-8);
        var pure = MultipleShooting.evaluate(problem, pureOptions);
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, pure.status());
        assertEquals(pureOptions, pure.limits());
        assertEquals(result.integrationSteps(), pure.integrationSteps());
        assertEquals(MultipleShooting.Status.RESOURCE_LIMIT, MultipleShooting.fit(problem, options).status());
    }
}
