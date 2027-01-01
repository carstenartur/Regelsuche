import java.util.Arrays;
import java.util.Random;

/** Verify causality, unit balances, analytic marginal prices and the actuator mapping. */
final class PlantTest {
    private PlantTest() {}
    private static void close(double a, double b) {
        if (!(Math.abs(a - b) < 1e-9)) throw new AssertionError(a + " != " + b);
    }

    public static void main(String[] args) {
        var rng = new Random(1101);
        for (var area : Plant.Area.values()) {
            for (int unit = 1; unit <= 3; unit++) {
                Plant plant = Plant.of(area, unit);
                causality(plant);
                for (int i = 0; i < 1000; i++) {
                    var weather = new Plant.Observation(rng.nextDouble(-12, 32),
                            rng.nextDouble(0, 3), rng.nextDouble(0, 11));
                    Plant.Hour hour = plant.hour(i % 24, weather);
                    double state = rng.nextDouble();
                    var bounds = hour.limits(state);
                    double next = bounds.low() + (bounds.high() - bounds.low()) * rng.nextDouble();
                    close(next, hour.execute(state, next, hour));
                    checkMarginal(hour, state, next);
                    var flow = hour.flow(state, next);
                    if (area == Plant.Area.HEAT) {
                        close(plant.capacity() * (next - state), flow.grid() * hour.cop
                                - plant.conductance() * (20 + 2 * state - Math.min(20, weather.outdoor())));
                        if (flow.grid() * hour.cop > plant.power() + 1e-9) throw new AssertionError("Heat limit");
                    } else {
                        double stored = plant.capacity() * (next - state);
                        double ac = stored > 0 ? stored / Plant.ETA : stored * Plant.ETA;
                        close(weather.pv() + flow.grid(), weather.load() + flow.export() + flow.spill() + ac);
                        if (Math.abs(ac) > plant.power() + 1e-9 || flow.export() > plant.exportLimit()) {
                            throw new AssertionError("PV limit");
                        }
                    }
                }
            }
        }
    }

    private static void checkMarginal(Plant.Hour hour, double x, double next) {
        double base = hour.limits(x).low();
        double held = hour.stage.retention() * x;
        double previous = base;
        double value = hour.expense(x, base);
        double[] kinks = hour.stage.breaks();
        double[] slopes = hour.stage.slopes();
        for (int i = 0; i < slopes.length; i++) {
            double end = i == kinks.length ? next : Math.clamp(held + kinks[i], previous, next);
            value += slopes[i] * (end - previous);
            previous = end;
        }
        close(value, hour.expense(x, next));
    }

    private static void causality(Plant plant) {
        var data = new Plant.Observation[96];
        Arrays.fill(data, 0, 72, new Plant.Observation(-3, .5, 6));
        for (int history : new int[]{1, 3}) {
            var past = plant.forecast(Arrays.copyOf(data, 72), 72, history);
            Arrays.fill(data, 72, 96, new Plant.Observation(30, 7, 0));
            var changed = plant.forecast(data, 72, history);
            for (var method : EnergyStudy.Method.values()) {
                close(method.plan(past, .5, 72), method.plan(changed, .5, 72));
                past.calls = 0;
                changed.calls = 0;
            }
        }
    }
}
