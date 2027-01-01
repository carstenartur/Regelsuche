import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Limits;
import de.regelsuche.math.algorithms.dynamics.FeedbackSearch.Model;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

/** Receding-horizon references on a normalized scalar state. Both spend 5,904 transitions. */
final class Optimizers {
    private static final int HORIZON = 24;
    private static final int BINS = 15;
    private static final int ELITES = 6;

    private Optimizers() {}

    // Include both endpoints exactly, even when adding the interval width would round upwards.
    private static double decode(Limits range, double fraction) {
        if (fraction == 1) return range.high();
        return Math.min(range.high(), range.low() + fraction * (range.high() - range.low()));
    }

    /** Grid Bellman recursion, 23 * 16 * 16 + 16 transitions. */
    static double grid(Model<Double> model, double state) {
        double[] value = new double[BINS + 1];
        for (int j = 0; j <= BINS; j++) value[j] = model.terminal((double) j / BINS);
        for (int t = HORIZON - 1; t >= 1; t--) {
            double[] previous = new double[BINS + 1];
            for (int j = 0; j <= BINS; j++) {
                previous[j] = bellman(model, (double) j / BINS, t, value).cost();
            }
            value = previous;
        }
        return bellman(model, state, 0, value).action();
    }

    private record Choice(double action, double cost) {}

    private static Choice bellman(Model<Double> model, double state, int t, double[] value) {
        Limits range = model.limits(state, t);
        double selected = range.low();
        double minimum = Double.POSITIVE_INFINITY;
        for (int j = 0; j <= BINS; j++) {
            double action = decode(range, (double) j / BINS);
            var step = model.advance(state, t, action);
            double index = step.state() * BINS;
            int left = Math.min(BINS - 1, (int) index);
            double fraction = index - left;
            double cost = step.cost() + (1 - fraction) * value[left] + fraction * value[left + 1];
            if (cost < minimum) {
                minimum = cost;
                selected = action;
            }
        }
        return new Choice(selected, minimum);
    }

    private record Trial(double[] fractions, double cost) {}

    /** Cross-entropy search, 6 generations of 41 complete trajectories. */
    static double cem(Model<Double> model, double state, long seed) {
        Random random = new Random(seed);
        double[] mean = new double[HORIZON];
        double[] deviation = new double[HORIZON];
        Arrays.fill(mean, .5);
        Arrays.fill(deviation, .5);
        Trial best = null;
        Trial[] population = new Trial[41];
        for (int round = 0; round < 6; round++) {
            for (int j = 0; j < population.length; j++) {
                double[] fractions = mean.clone();
                if (round == 0 && j < 2) {
                    Arrays.fill(fractions, j);
                } else if (j != 2) {
                    for (int t = 0; t < HORIZON; t++) {
                        fractions[t] = Math.clamp(mean[t] + deviation[t] * random.nextGaussian(), 0, 1);
                    }
                }
                population[j] = new Trial(fractions, score(model, state, fractions));
            }
            Arrays.sort(population, Comparator.comparingDouble(Trial::cost));
            if (best == null || population[0].cost < best.cost) best = population[0];
            if (round < 5) update(population, mean, deviation);
        }
        return decode(model.limits(state, 0), best.fractions[0]);
    }

    private static double score(Model<Double> model, double state, double[] fractions) {
        double total = 0;
        for (int t = 0; t < HORIZON; t++) {
            double action = decode(model.limits(state, t), fractions[t]);
            var step = model.advance(state, t, action);
            total += step.cost();
            state = step.state();
        }
        return total + model.terminal(state);
    }

    private static void update(Trial[] population, double[] mean, double[] deviation) {
        for (int t = 0; t < HORIZON; t++) {
            double centre = 0;
            for (int j = 0; j < ELITES; j++) centre += population[j].fractions[t];
            centre /= ELITES;
            double variance = 0;
            for (int j = 0; j < ELITES; j++) {
                double residual = population[j].fractions[t] - centre;
                variance += residual * residual;
            }
            mean[t] = .2 * mean[t] + .8 * centre;
            deviation[t] = Math.max(.03, .2 * deviation[t] + .8 * Math.sqrt(variance / ELITES));
        }
    }
}
