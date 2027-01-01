import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Limits;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Model;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Step;

/** Charge once, then hold. Checks endpoint, interior optimum and work at every offset. */
final class OptimizersTest implements Model<Double> {
    private final int[] calls = new int[24];
    private final double price;

    private OptimizersTest(double price) { this.price = price; }

    @Override public int features() { return 1; }
    @Override public double feature(Double x, int t, int index) { return x; }
    @Override public Limits limits(Double x, int t) { return new Limits(x, t == 0 ? 1 : x); }
    @Override public Step<Double> advance(Double x, int t, double action) {
        Limits range = limits(x, t);
        if (!(action >= range.low() && action <= range.high())) throw new AssertionError(action);
        calls[t]++;
        return new Step<>(action, t == 0 ? action * action : 0);
    }
    @Override public double terminal(Double x) { return -price * x; }

    private void check(boolean grid, double expected, double tolerance) {
        double action = grid ? Optimizers.grid(this, .25) : Optimizers.cem(this, .25, 137L);
        if (!(Math.abs(action - expected) <= tolerance)) throw new AssertionError(action);
        for (int t = 0; t < calls.length; t++) {
            int required = grid ? (t == 0 ? 16 : 256) : 246;
            if (calls[t] != required) throw new AssertionError("Calls at t=" + t + " were " + calls[t]);
        }
    }

    public static void main(String[] args) {
        for (boolean grid : new boolean[]{true, false}) {
            new OptimizersTest(0).check(grid, .25, 0);
            new OptimizersTest(3).check(grid, 1, 0);
            new OptimizersTest(1.3).check(grid, .65, grid ? 1e-12 : .01);
        }
    }
}
