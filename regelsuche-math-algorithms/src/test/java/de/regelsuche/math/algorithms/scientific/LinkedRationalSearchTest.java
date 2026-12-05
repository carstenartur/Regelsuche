package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class LinkedRationalSearchTest {
    @Test
    void recoversRationalRelationsInTheOriginalUnequallyScaledColumnsFromRoundedData() {
        double[][] x = points();
        ToDoubleFunction<double[]> law = v -> (v[0] + 2 * v[1] / 3) / (1 + v[1] * v[1]);
        double[] y = Arrays.stream(x).mapToDouble(row -> (float) law.applyAsDouble(row)).toArray();
        var sources = new IdentityHashMap<EquationModel, EquationModel>();
        var models = SparseRationalSearch.fit(x, y, (free, linked) -> sources.put(linked, free));
        var model = select(models, x, y, 0);
        assertTrue(sources.get(model).family().equals("sparse_rational"));
        assertTrue(models.stream().anyMatch(m -> m == sources.get(model)));
        double[] newPoint = {-12.73, 2.481};
        assertEquals(law.applyAsDouble(newPoint), model.predict(newPoint), 1e-13);
        assertTrue(model.expression().contains("/3") || model.expression().contains("/2"), model::expression);
        assertFalse(model.expression().contains(".0"), model::expression);
    }

    @Test
    void estimatesTwoIndependentCoefficientGroupsInAQuotient() {
        double[][] x = points();
        ToDoubleFunction<double[]> law = v -> (0.373 * (v[0] - 2 * v[1]) + 1.271 * v[1] * v[1])
                / (1 + 0.637 * (v[0] * v[0] + v[1] * v[1]));
        double[] y = Arrays.stream(x).mapToDouble(law).toArray();
        var model = select(SparseRationalSearch.fit(x, y), x, y, 3);
        double[] point = {12.53, 2.29};
        assertEquals(law.applyAsDouble(point), model.predict(point), 1e-11, model::expression);
    }

    @Test
    void unfoldsTranslatedVariablesBeforeComparingCoefficients() {
        double[][] x = points();
        for (double[] row : x) row[0] += 1500;
        ToDoubleFunction<double[]> law = v -> (v[0] + v[1]) / (v[0] - v[1]);
        double[] y = Arrays.stream(x).mapToDouble(law).toArray();
        var model = select(SparseRationalSearch.fit(x, y), x, y, 0);
        assertEquals(5.0 / 3, model.predict(new double[]{4, 1}), 1e-11, model::expression);
        assertFalse(Double.isFinite(model.predict(new double[]{1, 1})));
    }

    @Test
    void exactRationalRootRespectsSignAndItsDomain() {
        double[][] x = points();
        ToDoubleFunction<double[]> law = v -> -2 * Math.sqrt((4 + v[1]) / (1 + v[0] * v[0]));
        double[] y = Arrays.stream(x).mapToDouble(law).toArray();
        var model = select(SparseRationalSearch.fit(x, y), x, y, 0);
        assertEquals(law.applyAsDouble(new double[]{3, -2}), model.predict(new double[]{3, -2}), 1e-13);
        assertTrue(Double.isNaN(model.predict(new double[]{3, -5})), model::expression);
    }

    @Test
    void preciseMeasurementsRejectAFalseIntegerRelation() {
        double[][] x = points();
        ToDoubleFunction<double[]> law = v -> (v[0] + 2.0007 * v[1]) / (1 + 1.0005 * v[1] * v[1]);
        double[] y = Arrays.stream(x).mapToDouble(law).toArray();
        var models = SparseRationalSearch.fit(x, y);
        var winner = models.stream().min(Comparator.comparingDouble(m -> loss(m, x, y))).orElseThrow();
        assertTrue(loss(winner, x, y) < 1e-23);
        assertTrue(models.stream().filter(m -> m.family().equals("linked_rational") && m.fittedParameterCount() == 0)
                .noneMatch(m -> loss(m, x, y) < 1e-12));
    }

    private static EquationModel select(List<EquationModel> models, double[][] x, double[] y, int parameters) {
        return models.stream().filter(m -> m.family().equals("linked_rational") && m.fittedParameterCount() == parameters)
                .min(Comparator.comparingDouble(m -> loss(m, x, y))).orElseThrow();
    }

    private static double loss(EquationModel m, double[][] x, double[] y) {
        double sse = 0;
        for (int i = 0; i < y.length; i++) sse += Math.pow(m.predict(x[i]) - y[i], 2);
        return sse;
    }

    private static double[][] points() {
        var r = new Random(71834);
        double[][] x = new double[240][2];
        for (double[] row : x) {
            row[0] = 8 * (2 * r.nextDouble() - 1);
            row[1] = 0.8 * (2 * r.nextDouble() - 1);
        }
        return x;
    }
}
