package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Column;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Reuses fitted predictors as executable baselines and searches their signed fit-fold residuals. */
final class ResidualEquationSearch {
    private ResidualEquationSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y, List<EquationModel> fitted, EquationModel seed) {
        if (y.length < 12 || x[0].length > 6) return List.of();
        double magnitude = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (magnitude == 0) return List.of();
        var sources = selectSources(x, y, fitted, seed, magnitude);
        var result = new ArrayList<EquationModel>();
        List<Column> dictionary = null;
        for (EquationModel source : sources) {
            double[] residual = new double[y.length];
            double largest = 0;
            for (int i = 0; i < y.length; i++) {
                residual[i] = y[i] - source.predict(x[i]);
                largest = Math.max(largest, Math.abs(residual[i]));
            }
            // Differences at working precision are unsuited to a second regression.
            if (largest <= 32 * Math.ulp(magnitude)) continue;
            var baseColumn = column(source, x);
            if (baseColumn != null && source.complexity() < Integer.MAX_VALUE - 4) {
                var affine = ForwardEquationSearch.refit(List.of(baseColumn), y, magnitude, "residual_recalibration");
                if (affine != null) result.add(withInheritedParameters(affine, source.fittedParameterCount()));
            }
            if (!Double.isFinite(largest)) continue;
            if (dictionary == null) dictionary = dictionary(x);
            for (EquationModel correction : fitCorrections(x, residual, dictionary, largest)) {
                var combined = combine(source, correction);
                result.add(combined);
                // The first fit may have absorbed part of the missing term. Once its shape is
                // known, also let both output scales compete on the original fitting targets.
                if (baseColumn != null && combined.complexity() <= Integer.MAX_VALUE - 8) {
                    var correctionColumn = column(correction, x);
                    var joint = correctionColumn == null ? null : ForwardEquationSearch.refit(
                            List.of(baseColumn, correctionColumn), y, magnitude, "residual_recalibration");
                    if (joint != null) result.add(withInheritedParameters(joint, combined.fittedParameterCount()));
                }
            }
        }
        return result;
    }

    private static LinkedHashSet<EquationModel> selectSources(double[][] x, double[] y, List<EquationModel> fitted,
                                                              EquationModel seed, double magnitude) {
        var sources = new LinkedHashSet<EquationModel>();
        if (seed != null) sources.add(seed);
        // Compete a small expression, an intermediate expression and the most accurate fit.
        // Only fitting rows take part here; the two holdouts later judge each complete formula.
        var winners = new EquationModel[3];
        double[] losses = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        int probes = Math.min(64, y.length);
        for (EquationModel model : fitted) {
            double loss = 0;
            for (int i = 0; i < probes; i++) {
                int row = i * (y.length - 1) / (probes - 1);
                double error = model.predict(x[row]) / magnitude - y[row] / magnitude;
                loss += error * error;
            }
            int first = model.complexity() <= 6 ? 0 : model.complexity() <= 18 ? 1 : 2;
            for (int slot = first; slot < winners.length; slot++) {
                if (loss < losses[slot]) {
                    winners[slot] = model;
                    losses[slot] = loss;
                }
            }
        }
        for (EquationModel winner : winners) if (winner != null) sources.add(winner);
        return sources;
    }

    private static List<EquationModel> fitCorrections(double[][] x, double[] residual, List<Column> dictionary,
                                                       double largest) {
        var corrections = new ArrayList<>(ForwardEquationSearch.fitDictionary(x, residual, dictionary,
                "residual_term", 2));
        // A constant residual is already the complete correction. ForwardEquationSearch
        // returns additions beyond its mean stage, so retain the offset explicitly here.
        double normalizedOffset = 0;
        for (double value : residual) normalizedOffset += value / largest;
        double offset = (normalizedOffset / residual.length) * largest;
        if (offset != 0 && Double.isFinite(offset)) {
            var constant = ScientificFormula.literal(offset);
            corrections.add(new EquationModel("residual_offset", constant.expression(), 1, 1, constant));
        }
        return corrections;
    }

    private static EquationModel combine(EquationModel source, EquationModel correction) {
        ToDoubleFunction<double[]> predictor = row -> source.predict(row) + correction.predict(row);
        if (source.formula().isPresent() && correction.formula().isPresent()) {
            predictor = source.formula().orElseThrow().add(correction.formula().orElseThrow());
        } else if (source.nativeProgram().isPresent() && correction.nativeProgram().isPresent()) {
            predictor = new NativePredictor(predictor,
                    () -> source.nativeProgram().orElseThrow().add(correction.nativeProgram().orElseThrow()));
        }
        int complexity = (int) Math.min(Integer.MAX_VALUE, 1L + source.complexity() + correction.complexity());
        int count = source.fittedParameterCount() < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE,
                (long) source.fittedParameterCount() + correction.fittedParameterCount());
        var expression = "(" + source.expression() + ")+(" + correction.expression() + ")";
        return new EquationModel("residual_refinement", expression, complexity, count, predictor);
    }

    static final class NativePredictor extends NativeSourcePredictor {
        private final ToDoubleFunction<double[]> prediction;

        private NativePredictor(ToDoubleFunction<double[]> prediction, java.util.function.Supplier<ScientificNativeProgram> factory) {
            super(factory);
            this.prediction = prediction;
        }

        @Override public double applyAsDouble(double[] row) { return prediction.applyAsDouble(row); }
    }

    private static EquationModel withInheritedParameters(EquationModel fitted, int inherited) {
        int count = inherited < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, (long) inherited + fitted.fittedParameterCount());
        return new EquationModel(fitted.family(), fitted.expression(), fitted.complexity(), count, fitted.evaluator());
    }

    private static Column column(EquationModel model, double[][] x) {
        return SparseAdditiveSearch.column(x, "(" + model.expression() + ")", model.complexity(), model.evaluator());
    }

    private static List<Column> dictionary(double[][] x) {
        var columns = new ArrayList<Column>();
        for (int i = 0; i < x[0].length; i++) {
            var coordinate = ScientificFormula.input(i);
            add(columns, x, coordinate);
            add(columns, x, coordinate.sin());
            add(columns, x, coordinate.cos());
            add(columns, x, coordinate.multiply(coordinate));
            for (int j = 0; j < x[0].length; j++) {
                if (i == j) continue;
                var other = ScientificFormula.input(j);
                add(columns, x, coordinate.divide(other));
                if (i < j) add(columns, x, coordinate.multiply(other));
            }
        }
        return columns;
    }

    private static void add(List<Column> columns, double[][] x, ScientificFormula formula) {
        SparseAdditiveSearch.add(columns, x, formula.expression(), 1 + 2 * formula.operationCount(), formula);
    }
}
