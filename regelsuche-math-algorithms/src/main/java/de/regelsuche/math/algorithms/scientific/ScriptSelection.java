package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Choose a compiled search program using only the supplied training rows. */
public final class ScriptSelection {
    private final EquationSearchDeadline total;
    private final List<SearchScript> plans;
    private final double[][] rows;
    private final double[] targets;
    private final int cut;

    /** Zero-based winner and inner errors in portfolio order. The formula is a fresh all-row refit. */
    public record Result(int selected, List<Double> validationRmse, ScientificFormula formula) {
        public Result { validationRmse = List.copyOf(validationRmse); }
    }

    /**
     * Reserve the last validationRows training rows for comparing programs, then refit the winner.
     * Ties retain the earlier program. Only finite validation errors are eligible. A failed
     * program or exhausted shared process-CPU budget aborts the selection. Callers must
     * keep independent evaluation rows outside this method.
     */
    public static Result fit(List<SearchScript> portfolio, double[][] x, double[] y,
                             int validationRows, long milliseconds) {
        var job = new ScriptSelection(portfolio, x, y, validationRows, milliseconds);
        var errors = job.score(false).validation();
        int selected = best(errors);
        var refit = job.refit(selected);
        SearchTrace.record("script/" + selected, "REFIT", refit, errors.get(selected));
        var result = new Result(selected, errors, refit);
        job.check();
        return result;
    }

    ScriptSelection(List<SearchScript> portfolio, double[][] x, double[] y, int validationRows, long milliseconds) {
        if (milliseconds < 1) throw new IllegalArgumentException("Expected a positive CPU budget");
        total = new EquationSearchDeadline(milliseconds, SearchSession.CPU);
        plans = List.copyOf(portfolio);
        if (plans.isEmpty() || x.length != y.length || validationRows < 1 || validationRows >= y.length)
            throw new IllegalArgumentException("Expected programs and disjoint, nonempty fitting and validation rows");
        for (var plan : plans)
            if (plan.resultType() != SearchScript.Type.Formula) throw new IllegalArgumentException("Expected Formula programs");
        cut = y.length - validationRows;
        rows = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        targets = y.clone();
        for (int i = cut; i < rows.length; i++)
            if (rows[i].length != rows[0].length) throw new IllegalArgumentException("Inconsistent validation width");
    }

    record Scores(List<Double> training, List<Double> validation) {}

    /** The matched-work experiment also scores the same fitted formulas on their own fitting rows. */
    Scores score(boolean includeTraining) {
        var train = Arrays.copyOf(rows, cut);
        var labels = Arrays.copyOf(targets, cut);
        var held = Arrays.copyOfRange(rows, cut, rows.length);
        var truth = Arrays.copyOfRange(targets, cut, targets.length);
        var training = new ArrayList<Double>();
        var validation = new ArrayList<Double>();
        for (int i = 0; i < plans.size(); i++) {
            var model = run(plans.get(i), train, labels);
            if (includeTraining) training.add(FormulaError.measure(model, train, labels, v -> v).rmse());
            double error = FormulaError.measure(model, held, truth, v -> v).rmse();
            SearchTrace.record("script/" + i, "VALIDATION", model, error);
            validation.add(error);
        }
        check();
        return new Scores(List.copyOf(training), List.copyOf(validation));
    }

    static int best(List<Double> errors) {
        int selected = -1;
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < errors.size(); i++) {
            double error = errors.get(i);
            if (error < lowest) {
                selected = i;
                lowest = error;
            }
        }
        if (selected < 0) throw new IllegalArgumentException("No finite error");
        return selected;
    }

    ScientificFormula refit(int index) { return run(plans.get(index), rows, targets); }

    private ScientificFormula run(SearchScript plan, double[][] x, double[] y) {
        check();
        var session = plan.debug(x, y);
        while (session.result().isEmpty()) session.stepWithin(total);
        check();
        return session.result().orElseThrow();
    }

    private void check() {
        if (total.stopRequested()) throw new IllegalStateException("Script selection stopped: " + total.termination());
    }
}
