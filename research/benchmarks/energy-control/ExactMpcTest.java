import java.util.Random;

/** Standalone cross-check by full enumeration of short paths on nested dyadic grids. */
final class ExactMpcTest {
    private ExactMpcTest() {}

    public static void main(String[] args) {
        var cheap = new ExactMpc.Stage(1, 0, 1, new double[0], new double[]{1});
        check(.25, ExactMpc.next(.25, new ExactMpc.Stage[]{cheap}, -1));
        check(1, ExactMpc.next(.25, new ExactMpc.Stage[]{cheap}, -1, true));
        check(.25, ExactMpc.next(.25, new ExactMpc.Stage[]{cheap}, -Math.nextDown(1.0), true));
        var demand = new ExactMpc.Stage(.97, -.6, 0, new double[0], new double[]{2});
        check(.6 / .97, ExactMpc.next(0, new ExactMpc.Stage[]{cheap, demand}, 0));
        check(1, ExactMpc.next(.2, new ExactMpc.Stage[]{cheap}, -2));
        var idle = new ExactMpc.Stage(.7, 0, 0, new double[0], new double[]{0});
        check(.35, ExactMpc.next(.5, new ExactMpc.Stage[]{idle}, -3));
        Random random = new Random(4105);
        for (int trial = 0; trial < 500; trial++) {
            double initial = random.nextInt(5) * .25;
            double terminal = random.nextInt(9) - 4;
            var stages = new ExactMpc.Stage[3];
            for (int i = 0; i < stages.length; i++) {
                double price = random.nextInt(7) - 3;
                stages[i] = new ExactMpc.Stage(random.nextBoolean() ? .5 : 1,
                        -.25 * (1 + random.nextInt(4)), .25 * (1 + random.nextInt(4)),
                        new double[]{0}, new double[]{price, price + random.nextInt(4)});
            }
            check(enumerate(initial, stages, 0, terminal).next, ExactMpc.next(initial, stages, terminal));
        }
    }

    private record Choice(double next, double cost) {}

    // All corners lie on these grids: forward steps at most double the denominator,
    // inverse steps multiply differences by one or two. Tied optima take the lowest y.
    private static Choice enumerate(double x, ExactMpc.Stage[] stages, int i, double terminal) {
        if (i == stages.length) return new Choice(x, terminal * x);
        ExactMpc.Stage stage = stages[i];
        double[] slopes = stage.slopes();
        Choice best = new Choice(Double.NaN, Double.POSITIVE_INFINITY);
        for (double y = 0; y <= 1; y += .125 / (1 << i)) {
            double delta = y - stage.retention() * x;
            if (delta < stage.minDelta() || delta > stage.maxDelta()) continue;
            double total = slopes[delta < 0 ? 0 : 1] * delta + enumerate(y, stages, i + 1, terminal).cost;
            if (total < best.cost) best = new Choice(y, total);
        }
        return best;
    }

    private static void check(double expected, double actual) {
        if (!(Math.abs(expected - actual) < 1e-12)) throw new AssertionError(expected + " != " + actual);
    }
}
