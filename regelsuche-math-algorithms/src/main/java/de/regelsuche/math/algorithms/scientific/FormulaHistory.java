package de.regelsuche.math.algorithms.scientific;

import java.util.HashSet;
import java.util.Set;

/** Write-only from the generators. Never feed validation evidence back into fitting. */
final class FormulaHistory {
    static final ScopedValue<FormulaHistory> CURRENT = ScopedValue.newInstance();
    private final FormulaLeaders.Book book;
    private final double[][] x;
    private final double[] y;
    private final int[][] folds;
    private final Set<Object> seen = new HashSet<>();

    FormulaHistory(double[][] all, double[] targets, double[][] x, double[] y, int[][] folds) {
        book = new FormulaLeaders.Book(all, targets, null, v -> v);
        this.x = x;
        this.y = y;
        this.folds = folds;
    }

    static void fitted(String stage, EquationModel model) {
        if (CURRENT.isBound()) CURRENT.get().model(stage, model);
    }

    void model(String stage, EquationModel model) {
        model.archiveFormula().ifPresent(f -> record(stage, f));
    }

    void record(String stage, ScientificFormula f) {
        if (!SearchGrammar.current().allows(f) || !seen.add(f.tree())) return;
        double sum = 0;
        for (int k = 1; k <= 2; k++) {
            for (int i : folds[k]) {
                double d = f.applyAsDouble(x[i]) - y[i];
                sum += d * d;
            }
        }
        book.offer(stage, f, Math.sqrt(sum / (folds[1].length + folds[2].length)));
    }

    FormulaLeaders snapshot(EquationSearchDeadline deadline) {
        var result = book.snapshot();
        if (deadline.stopRequested() || result.entries().isEmpty()) return result;
        int n = folds[1].length + folds[2].length;
        var rows = new double[n][];
        var targets = new double[n];
        int j = 0;
        for (int k = 1; k <= 2; k++) {
            for (int i : folds[k]) {
                rows[j] = x[i];
                targets[j++] = y[i];
            }
        }
        return result.assess(rows, targets, v -> v, deadline);
    }
}
