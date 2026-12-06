package de.regelsuche.math.algorithms.scientific;

/** Shares the exact internal row assignment with external solvers in the paired SDK benchmark. */
public final class BenchmarkValidationRows {
    private BenchmarkValidationRows() {}

    public static int[][] split(double[][] trainingInputs) {
        if (trainingInputs.length > ScientificEquationSearch.MAX_SAMPLED_ROWS) {
            throw new IllegalArgumentException("Prepare a sample before exporting its folds");
        }
        return ValidationDesign.split(trainingInputs);
    }
}
