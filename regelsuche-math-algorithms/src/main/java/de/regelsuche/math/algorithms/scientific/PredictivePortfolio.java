package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Result;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Score;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Study;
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
        public FormulaLeaders leaders() { return selected.leaders(); }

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
     * All certified profile formulas compete on the same validation observations. */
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
        var contest = new Contest(study, validation, targets, toUnits, deadline,
                new FormulaLeaders.Book(study.data.x(), study.data.y(), domain, toUnits));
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
            ApproximateStructure.fit(study.data, deadline, f -> contest.score("structure", f));
        }
        int index = 0;
        for (var profile : profiles) {
            if (deadline.stopRequested()) break;
            var result = profile.discover(x, y, groups, deadline);
            String name = "profile/" + ++index;
            result.bestFormula().ifPresent(f -> contest.propose(name + "/final", f));
            for (var item : result.leaders().entries()) {
                if (deadline.stopRequested()) break;
                contest.propose(name + "/" + item.stage(), item.formula());
            }
        }
        if (structures && !deadline.stopRequested()) {
            LearnedStructureSearch.discover(x, y, groups, domain, seed,
                    LearnedStructureSearch.Routing.VALIDATED, deadline, contest::score);
        }
        return contest.finish(generation.termination() != EquationSearchDiagnostics.Termination.COMPLETED);
    }

    private record Contest(Study study, double[][] validation, double[] targets, DoubleUnaryOperator units,
                           EquationSearchDeadline deadline, FormulaLeaders.Book book) {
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
            book.offer(name, formula, FormulaError.measure(formula, validation, targets, units));
        }

        private static Score scoreOf(FormulaLeaders.Entry entry) {
            return new Score(entry.stage(), entry.validationRmse());
        }

        Selection finish(boolean generationStopped) {
            boolean stopped = generationStopped || deadline.stopRequested();
            var data = study.data;
            var archive = book.snapshot();
            if (archive.entries().isEmpty()) {
                double mean = Arrays.stream(data.y()).average().orElseThrow();
                if (!Double.isFinite(mean)) throw new ArithmeticException("Invalid fallback");
                var constant = ScientificFormula.literal(mean);
                score("fallback", constant);
                var fallback = new Result(constant, data.domain(),
                        new Score("fallback", Double.POSITIVE_INFINITY), List.of(), data.y().length, book.snapshot());
                return new Selection(fallback, fallback, stopped);
            }
            var leaders = archive.assess(validation, targets, units, deadline);
            var winner = leaders.forecast().orElseThrow();
            var scores = leaders.entries().stream().map(Contest::scoreOf).toList();
            var first = leaders.entries().getFirst().formula();
            return new Selection(new Result(first, data.domain(), scores.getFirst(), scores, data.y().length),
                    new Result(winner.formula(), data.domain(), scoreOf(winner), scores, data.y().length, leaders),
                    stopped || deadline.stopRequested());
        }
    }
}
