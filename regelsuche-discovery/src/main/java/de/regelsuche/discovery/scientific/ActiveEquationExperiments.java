package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.DiscriminatingMeasurement;
import de.regelsuche.math.algorithms.scientific.CalibratedMeasurementDesign;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.ResidualCalibration;
import java.util.ArrayList;
import java.util.Arrays;
import de.regelsuche.math.algorithms.scientific.PooledRepeatNoise;
import de.regelsuche.math.algorithms.scientific.OfferSelection;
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

    public record Options(EquationSearchConfiguration search, double validationNmse, int maxCandidates,
                          double repeatNoiseMultiplier, Policy policy, long seed,
                          Optional<ResidualCalibration> residualCalibration) {
        public Options {
            Objects.requireNonNull(search);
            Objects.requireNonNull(policy);
            Objects.requireNonNull(residualCalibration);
            if (!Double.isFinite(validationNmse) || validationNmse < 0 || maxCandidates < 2
                    || !Double.isFinite(repeatNoiseMultiplier) || repeatNoiseMultiplier < 0) {
                throw new IllegalArgumentException("invalid search or noise parameters");
            }
        }

        public Options(EquationSearchConfiguration search, double validationNmse, int maxCandidates,
                       double repeatNoiseMultiplier, Policy policy, long seed) {
            this(search, validationNmse, maxCandidates, repeatNoiseMultiplier, policy, seed, Optional.empty());
        }

        /**
         * Adds fixed, held-out rows used after each refit solely to calibrate prospective residual radii.
         * The caller must exclude these observations from initial training and future paid observations.
         * Repeated adaptive use is empirical and does not change the separate confirmation tolerance.
         */
        public Options withResidualCalibration(ResidualCalibration calibration) {
            return new Options(search, validationNmse, maxCandidates, repeatNoiseMultiplier, policy, seed,
                    Optional.of(Objects.requireNonNull(calibration)));
        }
    }

    /** Prediction intervals are sealed before the reading. Empty means the design could not distinguish models. */
    public record Round(int menuIndex, int cost, double observed, double repeatNoise,
                        Optional<DiscriminatingMeasurement> forecast) {}

    /** The selected equations and immutable evidence of every fit, including the initial search. */
    public record Result(List<Round> rounds, long spent, EquationSearchResult equations,
                         List<EquationSearchEvidence> searchHistory) {
        public Result {
            rounds = List.copyOf(rounds);
            Objects.requireNonNull(equations, "equations");
            searchHistory = List.copyOf(searchHistory);
        }
    }

    /**
     * Fit all enabled candidate families anew after every reading. Uniform controls use the same oracle, offers,
     * fitter and budget. When no offered setting separates the current hypotheses, draw uniformly to explore.
     * Costs are positive integral units. Menu entries are purchased at most once. Caller owns external action.
     * Noise is the pooled within-setting sample SD; its multiplier is an empirical resolution, not a confidence bound.
     * One provider allowance covers the initial search and all refits; local preprocessing limits apply per invocation.
     */
    public static Result run(double[][] initialInputs, double[] initialTargets, List<Offer> menu, long budget,
                             Options options, ToDoubleFunction<Offer> observe) {
        return run(initialInputs, initialTargets, menu, budget, options, observe, EquationSearchDeadline.unlimited());
    }

    /** Shares one allowance across fitting and acquisition boundaries; an in-flight observation is cooperative. */
    public static Result run(double[][] initialInputs, double[] initialTargets, List<Offer> menu, long budget,
                             Options options, ToDoubleFunction<Offer> observe, EquationSearchDeadline deadline) {
        return acquire(initialInputs, initialTargets, menu, budget, options, observe, OptionalDouble.empty(), deadline).result();
    }

    /** A confirmed prediction refers to the last paid observation and the returned, pre-observation model. */
    public record ConfirmationResult(Result result, OptionalDouble confirmedPrediction) {
        public ConfirmationResult { Objects.requireNonNull(result); Objects.requireNonNull(confirmedPrediction); }
    }

    /**
     * Stop on a new paid reading within the caller's absolute tolerance of a previously fitted prediction.
     * The leading equation must also pass both training-only validation folds. One agreeing measurement
     * is empirical evidence at the purchased setting. Unconfirmed readings participate in the next refit.
     */
    public static ConfirmationResult runUntilConfirmed(double[][] initialInputs, double[] initialTargets,
            List<Offer> menu, long budget, Options options, ToDoubleFunction<Offer> observe, double tolerance) {
        return runUntilConfirmed(initialInputs, initialTargets, menu, budget, options, observe, tolerance,
                EquationSearchDeadline.unlimited());
    }

    /** The same invocation allowance covers every search and the boundary before purchasing another observation. */
    public static ConfirmationResult runUntilConfirmed(double[][] initialInputs, double[] initialTargets,
            List<Offer> menu, long budget, Options options, ToDoubleFunction<Offer> observe, double tolerance,
            EquationSearchDeadline deadline) {
        if (!Double.isFinite(tolerance) || tolerance < 0) {
            throw new IllegalArgumentException("confirmation tolerance must be finite and nonnegative");
        }
        return acquire(initialInputs, initialTargets, menu, budget, options, observe, OptionalDouble.of(tolerance), deadline);
    }

    private static ConfirmationResult acquire(double[][] initialInputs, double[] initialTargets,
            List<Offer> menu, long budget, Options options,
            ToDoubleFunction<Offer> observe, OptionalDouble tolerance, EquationSearchDeadline deadline) {
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(observe);
        if (budget < 0 || initialInputs.length != initialTargets.length) {
            throw new IllegalArgumentException("invalid budget or training row count");
        }
        var points = new ArrayList<double[]>(initialInputs.length);
        for (var point : initialInputs) points.add(point.clone());
        var targets = new ArrayList<Double>(Arrays.stream(initialTargets).boxed().toList());
        var session = new ConfiguredEquationSearch.Session(options.search(), deadline);
        var equations = fit(points, targets, session);
        if (options.residualCalibration().isPresent()
                && options.residualCalibration().orElseThrow().featureCount() != equations.featureCount()) {
            throw new IllegalArgumentException("calibration dimension differs from training data");
        }
        var offers = List.copyOf(menu);
        var remaining = menuIndices(offers, equations.featureCount());
        var noise = new PooledRepeatNoise();
        for (int i = 0; i < points.size(); i++) noise.add(points.get(i), targets.get(i));
        var rounds = new ArrayList<Round>();
        var random = new SplittableRandom(options.seed);
        long spent = 0;
        while (spent < budget && !deadline.stopRequested()) {
            long left = budget - spent;
            remaining.removeIf(index -> offers.get(index).cost > left);
            if (remaining.isEmpty()) break;
            double sd = noise.sd();
            var choice = chooseOffer(equations, offers, remaining, sd, options, random);
            var offer = offers.get(choice.index());
            var prediction = confirmationForecast(equations, offer, options, tolerance);
            if (deadline.stopRequested()) break;
            double observed = observe.applyAsDouble(offer);
            if (!Double.isFinite(observed)) throw new IllegalArgumentException("observation must be finite");
            rounds.add(new Round(choice.index(), offer.cost, observed, sd, choice.forecast()));
            remaining.remove(Integer.valueOf(choice.index()));
            spent += offer.cost;
            if (prediction.isPresent() && Math.abs(observed - prediction.getAsDouble()) <= tolerance.orElseThrow()) {
                return new ConfirmationResult(new Result(rounds, spent, equations, session.history()), prediction);
            }
            points.add(offer.inputs());
            targets.add(observed);
            noise.add(offer.inputs, observed);
            equations = fit(points, targets, session);
        }
        return new ConfirmationResult(new Result(rounds, spent, equations, session.history()), OptionalDouble.empty());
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

    private static OfferSelection.Choice chooseOffer(EquationSearchResult equations, List<Offer> offers, List<Integer> remaining,
                                      double sd, Options options, SplittableRandom random) {
        // All offers for this fitted result share one preparation. Calibration targets never enter fit or observe.
        var calibration = options.residualCalibration().map(rows -> equations.calibrateMeasurementDesign(
                rows, options.validationNmse, options.maxCandidates));
        // Both policies consume one seeded draw per purchase, including rounds with a separating offer.
        int fallback = remaining.get(random.nextInt(remaining.size()));
        if (options.policy == Policy.DISAGREEMENT_PER_COST) {
            var best = OfferSelection.bestPerCost(remaining, i -> offers.get(i).cost(),
                    i -> singleForecast(equations, offers.get(i), sd, options, calibration));
            if (best.isPresent()) return best.orElseThrow();
        }
        return new OfferSelection.Choice(fallback, singleForecast(equations, offers.get(fallback), sd, options, calibration));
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
            double sd, Options options, Optional<CalibratedMeasurementDesign> calibration) {
        double resolution = Math.max(offer.absoluteError, options.repeatNoiseMultiplier * sd);
        if (calibration.isPresent()) {
            return Double.isFinite(resolution) ? calibration.orElseThrow().designMeasurement(
                    new double[][] {offer.inputs}, resolution) : Optional.empty();
        }
        return equations.designMeasurement(new double[][] {offer.inputs}, resolution,
                options.validationNmse, options.maxCandidates);
    }

    private static EquationSearchResult fit(List<double[]> points, List<Double> targets,
                                           ConfiguredEquationSearch.Session session) {
        return session.discover(points.toArray(double[][]::new),
                targets.stream().mapToDouble(Double::doubleValue).toArray()).result();
    }
}
