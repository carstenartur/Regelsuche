package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class PhaseBlockCandidatesTest {
    private static EquationCandidateContext data(int seed, ToDoubleFunction<double[]> f) {
        var random = new Random(seed);
        double[][] x = new double[96][3];
        for (var row : x) Arrays.setAll(row, j -> 2.6 * random.nextDouble() - 1.3);
        return new EquationCandidateContext(x, Arrays.stream(x).mapToDouble(f).toArray(),
                List.of(), EquationCandidateBudget.standard());
    }

    private static void recovers(ToDoubleFunction<double[]> f) {
        var candidate = new PhaseBlockCandidates().propose(data(27, f)).getFirst();
        for (var row : data(29, f).measurements()) {
            row[0] += 2.7;
            assertEquals(f.applyAsDouble(row), candidate.applyAsDouble(row), 1e-8);
        }
    }

    @Test void foldsAcrossSeveralTurningPoints() {
        recovers(x -> Math.sin(2.4 + 3.2 * x[0] - 3.7 * x[1]));
        recovers(x -> Math.cos(3.2 + 3.1 * Math.sin(x[0]) + 3.7 * Math.cos(x[1])));
    }

    @Test void recoversProductOverThirdBlock() {
        recovers(x -> (.8 + .5 * x[0]) * (.7 - .3 * x[1]) / (1 + .2 * x[2]));
    }

    @Test void limitedAndInconsistentInputsDoNotProduceAnswers() {
        var search = new PhaseBlockCandidates();
        assertTrue(search.propose(data(17, x -> -1)).isEmpty());
        assertTrue(search.propose(data(17, x -> 1e-90 * Math.exp(x[0] * x[1]))).isEmpty());
        var c = data(32, x -> Math.sin(x[0] + x[1]));
        assertTrue(search.generate(c, 1).proposals().isEmpty());
        var y = c.targets().clone();
        y[y.length - 1] += .01;
        assertTrue(search.propose(new EquationCandidateContext(c.measurements(), y, List.of(), c.budget()))
                .isEmpty());
    }
}
