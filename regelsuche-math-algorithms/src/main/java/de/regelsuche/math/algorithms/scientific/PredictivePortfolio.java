package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Result;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Score;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Study;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/**
 * Opt-in comparison of certified grouped, adaptive and approximate symbolic fits.
 * Supply a disjoint validation set (for forecasting, the next time window), never
 * test labels. Validation targets are in deployment units. The returned formula
 * still predicts in training units. The shared deadline is cooperative.
 */
public final class PredictivePortfolio {
    private PredictivePortfolio() {}

    /** Baseline is the first certified refit in internal rank order. If no model
     * finishes, both entries hold the training mean with an infinite score.
     * Stopped covers the generation slice and the overall cooperative deadline. */
    public record Selection(Result baseline, Result selected, boolean stopped) {
        /**
         * Optional final comparison with one independently generated proposal.
         * Supply original fitting and validation targets in deployment units.
         * Does not rerank the internal search or consume test labels.
         */
        public FinalistSelection.Decision compareWith(LearnedStructureSearch.Proposal other,
                double[][] fitX, double[] fitY, double[][] validationX, double[] validationY,
                DoubleUnaryOperator toUnits, EquationSearchDeadline deadline) {
            return FinalistSelection.choose(selected.formula(), other.formula(), selected.domain(),
                    fitX, fitY, validationX, validationY, toUnits, deadline);
        }
    }

    public static Selection fit(double[][] x, double[] y, long[] groups, Domain domain, long seed,
                                double[][] validation, double[] targets, DoubleUnaryOperator toUnits,
                                EquationSearchDeadline deadline, boolean structures) {
        return fit(x, y, groups, domain, seed, validation, targets, toUnits, deadline, structures, List.of());
    }

    /** Each optional profile retains its own limits within the same overall deadline.
     * Only its final formula and the first three portable ranks compete. */
    public static Selection fit(double[][] x, double[] y, long[] groups, Domain domain, long seed,
                                double[][] validation, double[] targets, DoubleUnaryOperator toUnits,
                                EquationSearchDeadline deadline, boolean structures, List<ScientificSearch> profiles) {
        Objects.requireNonNull(deadline);
        Objects.requireNonNull(toUnits);
        if (targets.length == 0 || targets.length != validation.length)
            throw new IllegalArgumentException("Expected paired validation observations");
        for (int i = 0; i < targets.length; i++) {
            domain.check(validation[i]);
            if (!Double.isFinite(targets[i])) throw new IllegalArgumentException("Invalid validation target");
        }
        // Preserve the last third for full refits, validation and optional challengers.
        long remaining = deadline.remainingNanos();
        var generation = deadline.limited()
                ? new EquationSearchDeadline(remaining - remaining / 3, () -> -deadline.remainingNanos(), deadline)
                : deadline;
        var study = new Study(x, y, groups, domain, seed, generation);
        var contest = new Contest(study, validation, targets, toUnits, deadline);
        AdaptiveFormulaSearch.populate(study, y, 3);
        for (var trial : study.ranked()) {
            if (deadline.stopRequested()) break;
            try {
                var fit = trial.recipe().fit().apply(study.data);
                contest.offer(trial.recipe().name(), fit);
            } catch (ArithmeticException ignored) {
                // A fold recipe may fail on full refit.
            }
        }
        if (structures && !deadline.stopRequested()) {
            var fit = ApproximateStructure.fit(study.data, deadline);
            if (fit != null) contest.offer("structure", fit);
        }
        int index = 0;
        for (var profile : profiles) {
            if (deadline.stopRequested()) break;
            var result = profile.discover(x, y, groups, deadline);
            String name = "profile/" + ++index;
            result.bestFormula().ifPresent(f -> contest.propose(name + "/final", f));
            int rank = 0;
            for (var item : result.run().result().ranked()) {
                if (deadline.stopRequested() || rank == 3) break;
                var formula = item.model().archiveFormula();
                if (formula.isPresent()) contest.propose(name + "/" + ++rank, formula.get());
            }
        }
        return contest.finish(generation.termination() != EquationSearchDiagnostics.Termination.COMPLETED);
    }

    private static final class Contest {
        private final Study study;
        private final EquationSearchDeadline deadline;
        private final double[][] validation;
        private final double[] targets;
        private final DoubleUnaryOperator units;
        private final List<Score> scores = new ArrayList<>();
        private ScientificFormula first;
        private ScientificFormula winner;
        private Score best;

        Contest(Study study, double[][] validation, double[] targets, DoubleUnaryOperator units,
                EquationSearchDeadline deadline) {
            this.deadline = deadline;
            this.study = study;
            this.validation = validation;
            this.targets = targets;
            this.units = units;
        }

        void offer(String name, SymbolicFit fit) {
            if (deadline.stopRequested()) return;
            ScientificFormula formula;
            try {
                formula = study.data.domain().certify(fit);
            } catch (ArithmeticException rejected) {
                return;
            }
            score(name, formula);
        }

        void propose(String name, ScientificFormula formula) {
            if (!deadline.stopRequested() && study.data.domain().accepts(formula)) score(name, formula);
        }

        private void score(String name, ScientificFormula formula) {
            double sum = 0;
            for (int i = 0; i < targets.length; i++) {
                double delta = units.applyAsDouble(formula.applyAsDouble(validation[i])) - targets[i];
                sum += delta * delta;
            }
            if (!Double.isFinite(sum) || deadline.stopRequested()) return;
            var score = new Score(name, Math.sqrt(sum / targets.length));
            scores.add(score);
            if (first == null) first = formula;
            if (best == null || score.validationRmse() < best.validationRmse()) {
                best = score;
                winner = formula;
            }
        }

        Selection finish(boolean generationStopped) {
            boolean stopped = generationStopped || deadline.stopRequested();
            var data = study.data;
            if (first == null) {
                double mean = Arrays.stream(data.y()).average().orElseThrow();
                if (!Double.isFinite(mean)) throw new ArithmeticException("Invalid fallback");
                var fallback = new Result(ScientificFormula.literal(mean), data.domain(),
                        new Score("fallback", Double.POSITIVE_INFINITY), List.of(), data.y().length);
                return new Selection(fallback, fallback, stopped);
            }
            return new Selection(new Result(first, data.domain(), scores.getFirst(), scores, data.y().length),
                    new Result(winner, data.domain(), best, scores, data.y().length), stopped);
        }
    }
}
