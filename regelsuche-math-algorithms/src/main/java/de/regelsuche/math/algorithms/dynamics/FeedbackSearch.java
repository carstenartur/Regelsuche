package de.regelsuche.math.algorithms.dynamics;

import java.util.Objects;

/**
 * Deterministic direct search over scalar feedback laws on a finite forecast.
 * A model can carry an arbitrary immutable state. Limits and features are
 * recomputed along each simulated trajectory. No plant I/O or stability claim.
 */
public final class FeedbackSearch {
    private FeedbackSearch() {}

    /** Feasible interval in normalized actuator coordinates. */
    public record Limits(double low, double high) {
        public Limits {
            if (low == 0) low = 0; // Canonicalize signed zero for Math.clamp.
            if (high == 0) high = 0;
            if (!(0 <= low && low <= high && high <= 1)) {
                throw new IllegalArgumentException("Invalid control interval");
            }
        }
    }

    /** A single predicted transition, including its contribution to the loss. */
    public record Step<S>(S state, double cost) {
        public Step {
            Objects.requireNonNull(state);
            finite(cost);
        }
    }

    /**
     * Pure functions of state, forecast offset and data available at planning time.
     * Use features scaled to roughly [-1,1]. Costs can have either sign.
     * Include delayed observations or the last command in S when needed.
     */
    public interface Model<S> {
        int features();
        double feature(S state, int offset, int index);
        Limits limits(S state, int offset);
        Step<S> advance(S state, int offset, double action);
        double terminal(S state);
    }

    /** Clipped affine term plus a step at a learned threshold, possibly on a second feature. */
    public record Rule(double bias, int linear, double gain, int gate, double threshold, double jump) {
        public Rule {
            finite(bias);
            finite(gain);
            finite(threshold);
            finite(jump);
            if (linear < 0 || gate < 0) throw new IllegalArgumentException("Negative feature index");
        }

        /** Reuse only with the same feature schema. Recompute the limits on each call. */
        public <S> double action(Model<S> model, S state, int offset) {
            int count = model.features();
            if ((gain != 0 && linear >= count) || (jump != 0 && gate >= count)) {
                throw new IllegalArgumentException("Unknown feedback feature");
            }
            Limits range = model.limits(state, offset);
            double raw = bias;
            if (gain != 0) raw += gain * finite(model.feature(state, offset, linear));
            if (jump != 0 && finite(model.feature(state, offset, gate)) >= threshold) raw += jump;
            return Math.clamp(finite(raw), range.low(), range.high());
        }
    }

    /** The first feasible command, total forecast cost and work of the entire search. */
    public record Plan(Rule rule, double action, double cost, long transitions) {}

    /** Score one rule in closed loop. Terminal cost is applied exactly once. */
    public static <S> Plan evaluate(Model<S> model, S initial, int horizon, Rule rule) {
        if (horizon < 1) throw new IllegalArgumentException("Empty horizon");
        S state = Objects.requireNonNull(initial);
        double cost = 0;
        double first = 0;
        for (int t = 0; t < horizon; t++) {
            double action = rule.action(model, state, t);
            if (t == 0) first = action;
            Step<S> step = model.advance(state, t, action);
            state = step.state();
            cost += step.cost();
        }
        return new Plan(rule, first, finite(cost + model.terminal(state)), horizon);
    }

    /**
     * Spend exactly candidates * horizon model transitions. Start with constant,
     * proportional and switching laws, then alternate joint exploration with
     * local perturbations of the incumbent. Keep the earlier law on ties.
     * Feature order matters if the budget ends before all pairs are explored.
     */
    public static <S> Plan search(Model<S> model, S initial, int horizon, int candidates) {
        int n = model.features();
        if (n < 1 || candidates < 1) throw new IllegalArgumentException("Empty search");
        Plan best = evaluate(model, initial, horizon, new Rule(0, 0, 0, 0, 0, 0));
        for (int i = 1; i < candidates; i++) {
            Rule proposal = propose(i, n, best.rule());
            Plan trial = evaluate(model, initial, horizon, proposal);
            if (trial.cost() < best.cost()) best = trial;
        }
        return new Plan(best.rule(), best.action(), best.cost(), (long) candidates * horizon);
    }

    private static Rule propose(int i, int n, Rule best) {
        if (i <= 2) return new Rule(1.0 / i, 0, 0, 0, 0, 0);
        int k = i - 3;
        int j = k % n;
        int sweep = k / n;
        if (sweep < 2) return new Rule(sweep, j, 1 - 2 * sweep, j, 0, 0);
        if (sweep < 4) return new Rule(sweep - 2, j, 0, j, 0, 5 - 2 * sweep);
        // Keep a global subsequence even when the incumbent sits on a plateau.
        int r = k - 4 * n;
        int round = r / 12;
        int move = r % 12;
        if (move >= 8) {
            int feature = round % n;
            int gate = (int) (((long) feature + round / n) % n);
            // Shift the switching surface on later passes over the same feature pair.
            double split = round / n < n ? 0 : 2 * ((round * .618033988749895) % 1) - 1;
            return new Rule(.5, feature, (move & 1) == 0 ? 1 : -1,
                    gate, split, move < 10 ? .5 : -.5);
        }
        double delta = Math.scalb((move & 1) == 0 ? 1.0 : -1.0, -1 - round % 7);
        if (move / 2 == 2 && best.jump() == 0) {
            return new Rule(best.bias(), best.linear(), best.gain(), round % n, delta, .5);
        }
        return new Rule(best.bias() + (move < 2 ? delta : 0), best.linear(),
                best.gain() + (move / 2 == 1 ? delta : 0), best.gate(),
                best.threshold() + (move / 2 == 2 ? delta : 0),
                best.jump() + (move / 2 == 3 ? delta : 0));
    }

    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite control value");
        return value;
    }
}
