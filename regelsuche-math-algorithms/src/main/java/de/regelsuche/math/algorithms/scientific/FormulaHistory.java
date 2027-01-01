package de.regelsuche.math.algorithms.scientific;

import java.util.HashSet;
import java.util.Set;

/** Write-only from the generators. Never feed validation evidence back into fitting. */
final class FormulaHistory {
    static final ScopedValue<FormulaHistory> CURRENT = ScopedValue.newInstance();
    private final FormulaLeaders.Book book;
    private final double[][] validation;
    private final double[] observed;
    private final Set<Object> seen = new HashSet<>();

    FormulaHistory(double[][] all, double[] targets, double[][] x, double[] y, int[][] folds) {
        book = new FormulaLeaders.Book(all, targets, null, v -> v);
        int n = folds[1].length + folds[2].length;
        validation = new double[n][];
        observed = new double[n];
        int j = 0;
        for (int k = 1; k <= 2; k++) {
            for (int i : folds[k]) {
                validation[j] = x[i];
                observed[j++] = y[i];
            }
        }
    }

    static void fitted(String stage, EquationModel model) {
        if (CURRENT.isBound()) CURRENT.get().model(stage, model);
    }

    void model(String stage, EquationModel model) {
        model.archiveFormula().ifPresentOrElse(f -> record(stage, f),
                () -> SearchTrace.record(stage, "NO_ARCHIVE_FORMULA", null, Double.NaN));
    }

    void record(String stage, ScientificFormula f) {
        if (!SearchGrammar.current().allows(f)) SearchTrace.record(stage, "GRAMMAR", f, Double.NaN);
        else if (!seen.add(f.tree())) SearchTrace.record(stage, "DUPLICATE", f, Double.NaN);
        else book.offer(stage, f, FormulaError.measure(f, validation, observed, v -> v).rmse());
    }

    FormulaLeaders snapshot(EquationSearchDeadline deadline) {
        return book.snapshot().assess(validation, observed, v -> v, deadline);
    }
}
