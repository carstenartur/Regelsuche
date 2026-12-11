package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.DiscriminatingMeasurement;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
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
        /** Selects providers through an additive envelope; this record keeps its original six components. */
        public ConfiguredOptions withProviders(EquationProviderConfiguration configuration) {
            return new ConfiguredOptions(this, configuration);
        }
    }

    /** Prediction intervals are sealed before the reading. Empty means the design could not distinguish models. */
    public record Round(int menuIndex, int cost, double observed, double repeatNoise,
                        Optional<DiscriminatingMeasurement> forecast) {}

    public record Result(List<Round> rounds, long spent, EquationSearchResult equations) {
        public Result { rounds = List.copyOf(rounds); }
    }

    public record ConfiguredOptions(Options options, EquationProviderConfiguration providers) {
        public ConfiguredOptions { Objects.requireNonNull(options); Objects.requireNonNull(providers); }
    }

    /** The original result and the immutable evidence of every fit in one configured experiment. */
    public record ConfiguredResult(Result result, List<EquationSearchEvidence> searchHistory) {
        public ConfiguredResult { Objects.requireNonNull(result); searchHistory = List.copyOf(searchHistory); }
        public List<Round> rounds() { return result.rounds(); }
        public long spent() { return result.spent(); }
        public EquationSearchResult equations() { return result.equations(); }
    }

    public record ConfiguredConfirmationResult(ConfiguredResult result, OptionalDouble confirmedPrediction) {
        public ConfiguredConfirmationResult { Objects.requireNonNull(result); Objects.requireNonNull(confirmedPrediction); }
    }

    /**
     * Fit all enabled candidate families anew after every reading. Uniform controls use the same oracle, offers,
     * fitter and budget. When no offered setting separates the current hypotheses, draw uniformly to explore.
     * Costs are positive integral units. Menu entries are purchased at most once. Caller owns external action.
     * Noise is the pooled within-setting sample SD; its multiplier is an empirical resolution, not a confidence bound.
     */
    public static Result run(double[][] initialInputs, double[] initialTargets, List<Offer> menu, long budget,
                             Options options, ToDoubleFunction<Offer> observe) {
        var adapted = new Menu(menu, observe);
        return result(de.regelsuche.discovery.scientific.ActiveEquationExperiments.run(
                initialInputs, initialTargets, adapted.offers, budget, serviceOptions(options), adapted.observer));
    }

    public static ConfiguredResult runConfigured(double[][] initialInputs, double[] initialTargets, List<Offer> menu,
            long budget, ConfiguredOptions options, ToDoubleFunction<Offer> observe) {
        var adapted = new Menu(menu, observe);
        return configuredResult(de.regelsuche.discovery.scientific.ActiveEquationExperiments.runConfigured(
                initialInputs, initialTargets, adapted.offers, budget,
                serviceOptions(options.options()).withProviders(options.providers()), adapted.observer));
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
        var adapted = new Menu(menu, observe);
        var confirmation = de.regelsuche.discovery.scientific.ActiveEquationExperiments.runUntilConfirmed(
                initialInputs, initialTargets, adapted.offers, budget, serviceOptions(options), adapted.observer, tolerance);
        return new ConfirmationResult(result(confirmation.result()), confirmation.confirmedPrediction());
    }

    public static ConfiguredConfirmationResult runUntilConfirmedConfigured(double[][] initialInputs, double[] initialTargets,
            List<Offer> menu, long budget, ConfiguredOptions options, ToDoubleFunction<Offer> observe, double tolerance) {
        var adapted = new Menu(menu, observe);
        var confirmation = de.regelsuche.discovery.scientific.ActiveEquationExperiments.runUntilConfirmedConfigured(
                initialInputs, initialTargets, adapted.offers, budget,
                serviceOptions(options.options()).withProviders(options.providers()), adapted.observer, tolerance);
        return new ConfiguredConfirmationResult(configuredResult(confirmation.result()), confirmation.confirmedPrediction());
    }

    private static final class Menu {
        final List<de.regelsuche.discovery.scientific.ActiveEquationExperiments.Offer> offers = new ArrayList<>();
        final ToDoubleFunction<de.regelsuche.discovery.scientific.ActiveEquationExperiments.Offer> observer;

        Menu(List<Offer> menu, ToDoubleFunction<Offer> observe) {
            Objects.requireNonNull(observe);
            var original = new IdentityHashMap<de.regelsuche.discovery.scientific.ActiveEquationExperiments.Offer, Offer>();
            for (Offer offer : menu) {
                var adapted = new de.regelsuche.discovery.scientific.ActiveEquationExperiments.Offer(
                        offer.inputs, offer.cost, offer.absoluteError);
                offers.add(adapted);
                original.put(adapted, offer);
            }
            observer = paid -> observe.applyAsDouble(original.get(paid));
        }
    }

    private static de.regelsuche.discovery.scientific.ActiveEquationExperiments.Options serviceOptions(Options options) {
        var policy = de.regelsuche.discovery.scientific.ActiveEquationExperiments.Policy.valueOf(options.policy.name());
        return new de.regelsuche.discovery.scientific.ActiveEquationExperiments.Options(
                options.search, options.validationNmse, options.maxCandidates,
                options.repeatNoiseMultiplier, policy, options.seed);
    }

    private static Result result(de.regelsuche.discovery.scientific.ActiveEquationExperiments.Result result) {
        var rounds = result.rounds().stream().map(round -> new Round(round.menuIndex(), round.cost(),
                round.observed(), round.repeatNoise(), round.forecast())).toList();
        return new Result(rounds, result.spent(), result.equations());
    }

    private static ConfiguredResult configuredResult(de.regelsuche.discovery.scientific.ActiveEquationExperiments.ConfiguredResult result) {
        return new ConfiguredResult(result(result.result()), result.searchHistory());
    }
}
