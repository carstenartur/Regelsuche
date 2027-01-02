package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.BalancedFlows.OUTSIDE;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.BalancedFlows.Flow;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.CancellationException;

import org.junit.jupiter.api.Test;

class BalancedFlowsTest {
    private static final Runnable CHECK = () -> {};

    @Test void simultaneousTransferAndUnmeasuredNonlinearRate() {
        var rows = new double[][] {{2, 1, 0}, {1, 1.5, .5}, {.75, 1, 1.25}};
        var model = BalancedFlows.fit(rows, 3,
                List.of(new Flow(0, 1, input(0).multiply(input(0))), new Flow(1, 2, input(1))), CHECK);
        assertEquals(.25, model.rates().get(0), 1e-14);
        assertEquals(.5, model.rates().get(1), 1e-14);
        assertArrayEquals(new double[]{.75, .5, .75}, model.step(1, .5, .5), 1e-14);
        assertThrows(IllegalArgumentException.class, () -> model.step(5, 0, 0));
    }

    @Test void exactRatesAndBothFormulaAdapters() {
        for (boolean thermal : List.of(false, true)) {
            var data = simulate(thermal, 2, false);
            var pair = BalancedFlows.pair(data.x, data.y, thermal, CHECK);
            var scalar = thermal ? BalancedFlows.thermal(data.x, data.y, CHECK)
                    : BalancedFlows.reservoir(data.x, data.y, CHECK);
            assertEquals(.7, pair.rates().get(0), 1e-12);
            assertEquals(.17, pair.rates().get(1), 1e-12);
            assertEquals(.09, pair.rates().get(2), 1e-12);
            double[] row = data.test[0];
            assertEquals(data.test[1][1], scalar.applyAsDouble(row), 1e-12);
            if (thermal) assertTrue(pair.flux().get(1).applyAsDouble(new double[]{1, 2, 0}) < 0);
        }
    }

    @Test void invalidTopologyAndData() {
        assertThrows(IllegalArgumentException.class, () -> new Flow(1, 1, input(0)));
        assertThrows(IllegalArgumentException.class, () -> new Flow(-2, 0, input(0)));
        assertThrows(IllegalArgumentException.class, () -> new Flow(0, -2, input(0)));
        assertThrows(IllegalArgumentException.class, () -> new Flow(1, 0, null));
        double[][] rows = {{2}, {1}};
        assertThrows(IllegalArgumentException.class, () -> BalancedFlows.fit(rows, 1, List.of(), CHECK));
        assertThrows(IllegalArgumentException.class, () -> single(rows, new Flow(0, 1, input(0))));
        assertThrows(IllegalArgumentException.class, () -> single(rows, new Flow(1, 0, input(0))));
        assertThrows(IllegalArgumentException.class, () -> single(rows, new Flow(OUTSIDE, 0, input(0))));
        assertThrows(IllegalArgumentException.class, () -> single(rows, new Flow(0, OUTSIDE, input(1))));
        assertThrows(IllegalArgumentException.class, () ->
                single(rows, new Flow(0, OUTSIDE, input(0).multiply(ScientificFormula.literal(-1)))));
        var loss = new Flow(0, OUTSIDE, input(0));
        assertThrows(IllegalArgumentException.class, () -> BalancedFlows.fit(rows, 1, List.of(loss, loss), CHECK));
        assertThrows(IllegalArgumentException.class, () -> single(new double[][]{{1}, {}}, loss));
        assertThrows(IllegalArgumentException.class, () -> single(new double[][]{{1}, {Double.NaN}}, loss));
        assertThrows(IllegalArgumentException.class, () -> single(new double[][]{{-1}, {0}}, loss));
        assertThrows(IllegalArgumentException.class, () -> BalancedFlows.reservoir(rows, new double[0], CHECK));
        double[][] excessive = {{4, 2, 2}, {4.4, 3, 1.2}, {4.48, 3.22, .25}};
        assertThrows(IllegalArgumentException.class, () ->
                BalancedFlows.thermal(excessive, new double[]{3, 3.22, 3.1}, CHECK));
        var data = simulate(false, 0, false);
        assertThrows(CancellationException.class,
                () -> BalancedFlows.thermal(data.x, data.y, () -> { throw new CancellationException(); }));
        data.y[0]++;
        assertThrows(IllegalArgumentException.class, () -> BalancedFlows.thermal(data.x, data.y, CHECK));
    }

    private static void single(double[][] x, Flow edge) {
        BalancedFlows.fit(x, 1, List.of(edge), CHECK);
    }

    private record Trial(double[][] x, double[] y, double[][] test) {}

    private static Trial simulate(boolean thermal, int seed, boolean noisy) {
        var random = new SplittableRandom(seed);
        double[][] values = new double[115][3];
        double a = 4, b = 8;
        for (int t = 0; t < values.length; t++) {
            double u = thermal ? 1 + .6*Math.cos(.4*t) + .4*random.nextDouble()
                    : random.nextDouble() < .25 ? 8*random.nextDouble() : 0;
            values[t] = new double[]{a, b, u};
            double q = .17*(thermal ? a-b : a)*(seed % 2 == 0 ? 1 : 1 + .12*a/(1+a));
            a += .7*u - q;
            b += q - .09*b;
        }
        if (noisy)
            for (int t = 0; t < 66; t++)
                for (int j = 0; j < 2; j++) values[t][j] *= 1 + random.nextDouble(-.02, .02);
        double[] y = new double[65];
        Arrays.setAll(y, t -> values[t+1][1]);
        return new Trial(Arrays.copyOf(values, 65), y, Arrays.copyOfRange(values, 66, 115));
    }

    private static EquationModel baseline(double[][] x, int target) {
        var next = new double[x.length-1];
        Arrays.setAll(next, i -> x[i+1][target]);
        return RobustEquationFit.leastSquares(Arrays.copyOf(x, next.length), next,
                List.of(input(0), input(1), input(2))).orElseThrow();
    }

    @Test void blindRolloutsKeepTheBalance() {
        for (boolean thermal : List.of(false, true)) {
            int start = thermal ? 74500 : 74800;
            for (int seed = start; seed < start+12; seed++) {
                var data = simulate(thermal, seed, true);
                for (int arm = 0; arm < 2; arm++)
                    evaluate(data, thermal, seed, (seed+arm) % 2 == 0);
            }
        }
    }

    private static void evaluate(Trial data, boolean thermal, int seed, boolean constrained) {
        var cpu = ManagementFactory.getThreadMXBean();
        boolean report = Boolean.getBoolean("balance.report");
        long begin = report ? cpu.getCurrentThreadCpuTime() : 0;
        Runnable guard = report ? () -> assertTrue(begin >= 0
                && cpu.getCurrentThreadCpuTime() - begin <= 1_000_000_000L) : CHECK;
        var pair = constrained ? BalancedFlows.pair(data.x, data.y, thermal, guard) : null;
        var first = constrained ? null : baseline(data.x, 0);
        var second = constrained ? null : baseline(data.x, 1);
        double err = 0;
        var state = data.test[0];
        for (int i = 1; i < data.test.length; i++) {
            var row = new double[]{state[0], state[1], data.test[i-1][2]};
            state = constrained ? pair.step(row) : new double[]{first.predict(row), second.predict(row)};
            if (constrained) {
                double input = pair.flux().get(0).applyAsDouble(row);
                double loss = pair.flux().get(2).applyAsDouble(row);
                assertEquals(row[0]+row[1]+input-loss, state[0]+state[1], 1e-12);
            }
            for (int k = 0; k < 2; k++) err += Math.pow(state[k] - data.test[i][k], 2);
        }
        guard.run();
        assertTrue(Double.isFinite(err));
        if (report)
            System.out.printf(java.util.Locale.ROOT, "%d,%s,%.10f,%d%n", seed, constrained,
                    Math.sqrt(err / (2*(data.test.length-1))), cpu.getCurrentThreadCpuTime() - begin);
    }
}
