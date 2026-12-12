package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.numeric.RootMeanSquareError;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Optional validation-gated refinement after the existing QR structure selection. */
public final class PolynomialFeedbackSelection {
    private PolynomialFeedbackSelection() {}

    /**
     * Keeps the fitting-only comparison and the actual final model separately.
     * The final QR seed uses all supplied training observations, including the
     * validation tail, only after the arm is chosen. A selected refinement gets
     * a new full-data fit with the same per-fit allowance; its status can differ
     * from the fitting-prefix status, and its unchanged seed is a valid fallback.
     */
    public record Result(
            PolynomialFeedback.Model refitted,
            PolynomialFeedback.Model refittingSeed,
            PolynomialFeedback.FittingSelection initialSelection,
            PolynomialFeedbackRefinement.Result fittingRefinement,
            double refinedValidationRmse,
            boolean refinementSelected,
            Optional<PolynomialFeedbackRefinement.Result> refittingRefinement) {
        public double validationRmse() {
            return refinementSelected ? refinedValidationRmse : initialSelection.validationRmse();
        }
    }

    /**
     * Preserves QR structure selection and compares exactly one refinement of
     * that fitting-prefix model. Only a strictly better finite validation RMSE
     * selects refinement; ties and invalid simulations retain the baseline.
     * Accepted partial progress remains eligible when a work limit is reached.
     * This is a local empirical choice, not a stability guarantee.
     * The refinement allowance applies independently to the prefix and final
     * refit, at most twice. Existing menu-selection/QR/validation work is separate.
     */
    public static Optional<Result> select(
            double[] inputs, double[] outputs, int split, int warmup,
            List<PolynomialFeedback.Shape> candidates, double relativeTolerance,
            PolynomialFeedbackRefinement.Options options) {
        Objects.requireNonNull(options, "options");
        var selected = PolynomialFeedback.selectFitted(
                inputs, outputs, split, warmup, candidates, relativeTolerance);
        if (selected.isEmpty()) return Optional.empty();
        var baseline = selected.orElseThrow();
        var refinement = PolynomialFeedbackRefinement.refine(baseline.fitted(),
                Arrays.copyOf(inputs, split), Arrays.copyOf(outputs, split), warmup, options);
        double error = validationRmse(refinement.model(), inputs, outputs, split, warmup);
        boolean useRefinement = Double.isFinite(error) && error < baseline.validationRmse();
        var refit = PolynomialFeedback.fit(inputs, outputs, baseline.fitted().shape());
        if (refit.isEmpty()) return Optional.empty();
        var seed = refit.orElseThrow();
        Optional<PolynomialFeedbackRefinement.Result> finalRefinement = useRefinement
                ? Optional.of(PolynomialFeedbackRefinement.refine(seed, inputs, outputs, warmup, options))
                : Optional.empty();
        var model = finalRefinement.map(PolynomialFeedbackRefinement.Result::model).orElse(seed);
        return Optional.of(new Result(model, seed, baseline, refinement,
                error, useRefinement, finalRefinement));
    }

    private static double validationRmse(PolynomialFeedback.Model model,
            double[] inputs, double[] outputs, int split, int warmup) {
        double[] simulated = model.simulate(Arrays.copyOfRange(inputs, split, inputs.length),
                Arrays.copyOfRange(outputs, split, split + warmup));
        return RootMeanSquareError.compute(Arrays.copyOfRange(outputs, split, outputs.length), simulated, warmup);
    }
}
