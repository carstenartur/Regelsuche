package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.DynamicResidualSearch.*;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DynamicResidualSearchTest {
    private static final Budget BUDGET = new Budget(16, 512, 8, 12);
    private static final Predictor ZERO = (u, y) -> new double[u.length];

    private static Series data(int seed) {
        Random random = new Random(seed);
        double[] x = new double[600], y = new double[600];
        for (int i = 1; i < x.length; i++) {
            double v = x[i] = random.nextDouble(-1,1);
            y[i] = 0.6*v + v*v*v + 0.25*y[i-1];
        }
        return new Series(x,y);
    }

    @Test void learnsCausalNonlinearityAndFeedback() {
        var training = List.of(data(1));
        var validation = List.of(data(2));
        var linear = DynamicResidualSearch.select(ZERO, training, validation, BUDGET, Library.LINEAR).orElseThrow();
        var result = DynamicResidualSearch.select(ZERO, training, validation, BUDGET, Library.NONLINEAR).orElseThrow();
        assertEquals(512, result.fitRows());
        assertEquals(13, result.attempted());
        assertTrue(result.validationRmse() < linear.validationRmse()*0.1);
        assertTrue(result.spectralRmse() < linear.spectralRmse());
        var model = DynamicResidualSearch.refit(ZERO, List.of(data(1),data(2)), BUDGET, result.model()).orElseThrow();
        var test = data(3);
        double[] prefix = Arrays.copyOf(test.output(), 16);
        double[] out = model.simulate(test.input(), prefix);
        assertArrayEquals(prefix, Arrays.copyOf(out, 16));
        assertArrayEquals(test.output(), out, 1e-8);
        model.weights()[0] = 42;
        assertArrayEquals(out, model.simulate(test.input(), prefix));
    }

    @Test void rejectsDivergenceAndPrefixSensitivity() {
        Predictor unstable = (u,y) -> {
            double[] p = Arrays.copyOf(y, u.length);
            for (int i = y.length; i < u.length; i++) p[i] = 2*p[i-1];
            return p;
        };
        assertTrue(DynamicResidualSearch.select(unstable, List.of(data(1)), List.of(data(2)),
                BUDGET, Library.NONLINEAR).isEmpty());
        Predictor invalid = (u,y) -> { double[] a = new double[u.length]; a[99]=Double.NaN; return a; };
        assertTrue(DynamicResidualSearch.select(invalid, List.of(data(1)), List.of(data(2)),
                BUDGET, Library.LINEAR).isEmpty());
    }

    @Test void rejectsInvalidInputsAndIsolatesTrajectories() {
        assertThrows(IllegalArgumentException.class, () -> new Budget(8,128,8,2));
        assertThrows(IllegalArgumentException.class, () -> new Series(new double[]{0,1},new double[]{1,Double.NaN}));
        var s = data(42);
        s.input()[0] = 3;
        assertEquals(0, s.input()[0]);
        assertThrows(IllegalArgumentException.class, () -> DynamicResidualSearch.select(ZERO,List.of(s),List.of(),
                BUDGET, Library.LINEAR));
    }

    @Test void extendedLinearFindsMissingDelayedInput() {
        var budget = new Budget(32, 500, 8, 12);
        var random = new Random(7);
        double[] input = random.doubles(1200,-1,1).toArray();
        double[] output = new double[input.length];
        System.arraycopy(input, 0, output, 20, input.length-20);
        Series train = new Series(Arrays.copyOf(input,600),Arrays.copyOf(output,600));
        Series validation = new Series(Arrays.copyOfRange(input,600,1200),Arrays.copyOfRange(output,600,1200));
        var selection = DynamicResidualSearch.select(ZERO,List.of(train),List.of(validation),budget,
                Library.EXTENDED_LINEAR).orElseThrow();
        assertTrue(selection.validationRmse() < 1e-10);
        assertThrows(IllegalArgumentException.class, () -> DynamicResidualSearch.select(
                ZERO,List.of(train),List.of(validation),BUDGET,Library.EXTENDED_LINEAR));
        assertThrows(IllegalArgumentException.class, () -> selection.model().simulate(input, new double[10]));
    }

    @Test void inverseHandlesNoisyMeasurementsAndBudget() {
        double[][] x = new double[120][1];
        double[] y = new double[120];
        Random rand = new Random(11);
        for (int i = 0; i < y.length; i++) {
            x[i][0] = rand.nextDouble(-3,3);
            y[i] = 1/(2.4+0.9*Math.sin(x[i][0]))+rand.nextGaussian()*0.001;
        }
        y[7] += 0.15;
        var ctx = new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
        var deadline = EquationSearchDeadline.unlimited();
        assertNull(RobustInverse.search(ctx,10,deadline).formula());
        var hit = RobustInverse.search(ctx,300_000,deadline);
        assertTrue(hit.work() <= 300_000);
        assertNotNull(hit.formula());
        for (int i = 0; i < 80; i++) {
            double t = 3+i/20.0;
            assertEquals(1/(2.4+0.9*Math.sin(t)),hit.formula().applyAsDouble(new double[]{t}),0.005);
        }
    }

    @Test void reusedPredictionBufferCannotOverwriteEarlierResults() {
        var buffer = new double[600];
        Predictor shared = (input, prefix) -> {
            Arrays.fill(buffer, 0);
            return buffer;
        };
        var flat = new Series(new double[600], new double[600]);
        var model = DynamicResidualSearch.select(shared,List.of(flat),List.of(flat),BUDGET,Library.LINEAR)
                .orElseThrow().model();
        assertEquals(-1,model.variant());
        double[] prefix = new double[16];
        prefix[0] = 3;
        var first = model.simulate(flat.input(),prefix);
        assertEquals(0, buffer[0]);
        model.simulate(flat.input(),new double[16]);
        assertEquals(3,first[0]);
    }
}
