package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.DiscriminatingMeasurement;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;

/** Sequential numeric discovery with prospective forecasts and one oracle call per purchased experiment. */
public final class ActiveEquationExperiments {
    private ActiveEquationExperiments() {}

    public enum Policy { DISAGREEMENT_PER_COST, UNIFORM }

    /** A feasible setting; repeated offers for the same coordinates allow independent replicates. */
    public record Offer(double[] inputs, int cost, double absoluteError) {
        public Offer {
            inputs = inputs.clone();
            if (inputs.length == 0 || !Arrays.stream(inputs).allMatch(Double::isFinite) || cost <= 0
                    || !Double.isFinite(absoluteError) || absoluteError < 0) {
                throw new IllegalArgumentException("invalid setting, cost or absolute error");
            }
        }
        @Override public double[] inputs() { return inputs.clone(); }
    }

    public record Options(EquationSearchOptions search, double validationNmse, int maxCandidates,
                          double repeatNoiseMultiplier, Policy policy, long seed) {
        public Options {
            Objects.requireNonNull(search);
            Objects.requireNonNull(policy);
            if (!Double.isFinite(validationNmse) || validationNmse < 0 || maxCandidates < 2
                    || !Double.isFinite(repeatNoiseMultiplier) || repeatNoiseMultiplier < 0) {
                throw new IllegalArgumentException("invalid search or noise parameters");
            }
        }
    }

    /** Prediction intervals are sealed before the reading. Empty means the design could not distinguish models. */
    public record Round(int menuIndex, int cost, double observed, double repeatNoise,
                        Optional<DiscriminatingMeasurement> forecast) {}

    public record Result(List<Round> rounds, long spent, EquationSearchResult equations) {
        public Result { rounds = List.copyOf(rounds); }
    }

    /**
     * Fit all enabled candidate families anew after every reading. Uniform controls use the same oracle, offers,
     * fitter and budget. When no offered setting separates the current hypotheses, draw uniformly to explore.
     * Costs are positive integral units. Menu entries are purchased at most once. Caller owns external action.
     * Noise is the pooled within-setting sample SD; its multiplier is an empirical resolution, not a confidence bound.
     */
    public static Result run(double[][] initialInputs, double[] initialTargets, List<Offer> menu, long budget,
                             Options options, ToDoubleFunction<Offer> observe) {
        return acquire(initialInputs, initialTargets, menu, budget, options, observe, OptionalDouble.empty()).result();
    }

    /** A confirmed prediction refers to the last paid observation and the returned, pre-observation model. */
    public record ConfirmationResult(Result result, OptionalDouble confirmedPrediction) {}

    /**
     * Stop on a new paid reading within the caller's absolute tolerance of a previously fitted prediction.
     * The leading equation must also pass both training-only validation folds. One agreeing measurement
     * is empirical evidence at the purchased setting. Unconfirmed readings participate in the next refit.
     */
    public static ConfirmationResult runUntilConfirmed(double[][] initialInputs, double[] initialTargets,
            List<Offer> menu, long budget, Options options, ToDoubleFunction<Offer> observe, double tolerance) {
        if (!Double.isFinite(tolerance) || tolerance < 0) {
            throw new IllegalArgumentException("confirmation tolerance must be finite and nonnegative");
        }
        return acquire(initialInputs, initialTargets, menu, budget, options, observe, OptionalDouble.of(tolerance));
    }

    private static ConfirmationResult acquire(double[][] initialInputs, double[] initialTargets,
            List<Offer> menu, long budget, Options options, ToDoubleFunction<Offer> observe, OptionalDouble tolerance) {
        Objects.requireNonNull(options);
        Objects.requireNonNull(observe);
        if (budget < 0 || initialInputs.length != initialTargets.length) {
            throw new IllegalArgumentException("invalid budget or training row count");
        }
        var points = new ArrayList<double[]>(initialInputs.length);
        for (var point : initialInputs) points.add(point.clone());
        var targets = new ArrayList<Double>(Arrays.stream(initialTargets).boxed().toList());
        var equations = fit(points, targets, options);
        var offers = List.copyOf(menu);
        var remaining = menuIndices(offers, equations.featureCount());
        var noise = new RepeatNoise();
        for (int i = 0; i < points.size(); i++) noise.add(points.get(i), targets.get(i));
        var rounds = new ArrayList<Round>();
        var random = new SplittableRandom(options.seed);
        long spent = 0;
        while (spent < budget) {
            long left = budget - spent;
            remaining.removeIf(index -> offers.get(index).cost > left);
            if (remaining.isEmpty()) break;
            double sd = noise.sd();
            var choice = chooseOffer(equations, offers, remaining, sd, options, random);
            var offer = offers.get(choice.index());
            var prediction = confirmationForecast(equations, offer, options, tolerance);
            double observed = observe.applyAsDouble(offer);
            if (!Double.isFinite(observed)) throw new IllegalArgumentException("observation must be finite");
            rounds.add(new Round(choice.index(), offer.cost, observed, sd, choice.forecast()));
            remaining.remove(Integer.valueOf(choice.index()));
            spent += offer.cost;
            if (prediction.isPresent() && Math.abs(observed - prediction.getAsDouble()) <= tolerance.orElseThrow()) {
                return new ConfirmationResult(new Result(rounds, spent, equations), prediction);
            }
            points.add(offer.inputs());
            targets.add(observed);
            noise.add(offer.inputs, observed);
            equations = fit(points, targets, options);
        }
        return new ConfirmationResult(new Result(rounds, spent, equations), OptionalDouble.empty());
    }

    private static ArrayList<Integer> menuIndices(List<Offer> offers, int featureCount) {
        var indices = new ArrayList<Integer>(offers.size());
        for (int index = 0; index < offers.size(); index++) {
            if (offers.get(index).inputs.length != featureCount)
                throw new IllegalArgumentException("menu dimension differs from training data");
            indices.add(index);
        }
        return indices;
    }

    private record Choice(int index, Optional<DiscriminatingMeasurement> forecast) {}

    private static Choice chooseOffer(EquationSearchResult equations, List<Offer> offers, List<Integer> remaining,
                                      double sd, Options options, SplittableRandom random) {
        // Both policies consume one seeded draw per purchase, including rounds with a separating offer.
        int fallback = remaining.get(random.nextInt(remaining.size()));
        if (options.policy == Policy.DISAGREEMENT_PER_COST) {
            double bestGain = 0;
            Choice best = null;
            for (int index : remaining) {
                var offer = offers.get(index);
                var forecast = singleForecast(equations, offer, sd, options);
                if (forecast.isEmpty()) continue;
                var measurement = forecast.orElseThrow();
                double gain = (double) (measurement.predictions().size() - measurement.worstCaseRemaining()) / offer.cost;
                if (gain > bestGain) {
                    best = new Choice(index, forecast);
                    bestGain = gain;
                }
            }
            if (best != null) return best;
        }
        return new Choice(fallback, singleForecast(equations, offers.get(fallback), sd, options));
    }

    private static OptionalDouble confirmationForecast(EquationSearchResult equations, Offer offer,
                                                       Options options, OptionalDouble tolerance) {
        if (tolerance.isEmpty() || equations.ranked().isEmpty()) return OptionalDouble.empty();
        var leader = equations.ranked().getFirst();
        if (Math.max(leader.interiorNmse(), leader.edgeNmse()) <= options.validationNmse) {
            double value = leader.model().predict(offer.inputs());
            if (Double.isFinite(value)) return OptionalDouble.of(value);
        }
        return OptionalDouble.empty();
    }

    private static Optional<DiscriminatingMeasurement> singleForecast(EquationSearchResult equations, Offer offer,
                                                                       double sd, Options options) {
        double resolution = Math.max(offer.absoluteError, options.repeatNoiseMultiplier * sd);
        return equations.designMeasurement(new double[][] {offer.inputs}, resolution,
                options.validationNmse, options.maxCandidates);
    }

    private static EquationSearchResult fit(List<double[]> points, List<Double> targets, Options options) {
        return RegelsucheDiscovery.discoverEquationsWithOptions(points.toArray(double[][]::new),
                targets.stream().mapToDouble(Double::doubleValue).toArray(), options.search);
    }

    private static final class RepeatNoise {
        private final HashMap<List<Double>, double[]> groups = new HashMap<>();
        private int freedom;
        private double sumSquares;

        void add(double[] point, double target) {
            var stats = groups.computeIfAbsent(Arrays.stream(point).boxed().toList(), ignored -> new double[2]);
            double delta = target - stats[1];
            stats[1] += delta / ++stats[0];
            if (stats[0] > 1) {
                sumSquares += delta * (target - stats[1]);
                freedom++;
            }
        }

        double sd() { return freedom == 0 ? 0 : Math.sqrt(Math.max(0, sumSquares) / freedom); }
    }
}
