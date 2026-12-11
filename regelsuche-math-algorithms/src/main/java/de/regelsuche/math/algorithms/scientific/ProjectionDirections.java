package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Bounded local-linear outer-product initialization; all arrays belong to one invocation. */
final class ProjectionDirections {
    record Result(List<double[]> directions, int localFits, long distancePairs) {}
    private ProjectionDirections() {}

    static Result estimate(double[][] x, double[] y, int neighbors, int directionLimit) {
        int dimensions = x[0].length;
        double[] scales = scales(x);
        double[][] z = normalized(x, scales);
        if (z == null) return new Result(List.of(), 0, 0);
        var gradients = new ArrayList<double[]>();
        int fits = 0;
        long pairs = 0;
        for (int anchor = 0; anchor < x.length && !Thread.currentThread().isInterrupted(); anchor++) {
            double[] distances = distances(z, anchor);
            pairs += z.length;
            Integer[] order = new Integer[z.length];
            for (int i = 0; i < order.length; i++) order[i] = i;
            Arrays.sort(order, Comparator.comparingDouble((Integer i) -> distances[i]).thenComparingInt(Integer::intValue));
            var gradient = gradient(z, y, anchor, order, distances, Math.min(neighbors, z.length));
            fits++;
            if (gradient != null) gradients.add(gradient);
        }
        return new Result(directions(outerProducts(gradients, dimensions), scales, directionLimit), fits, pairs);
    }

    private static List<double[]> directions(double[][] matrix, double[] scales, int directionLimit) {
        var directions = new ArrayList<double[]>();
        for (int i = 0; i < directionLimit && !Thread.currentThread().isInterrupted(); i++) {
            double[] vector = dominant(matrix);
            if (vector == null) break;
            double eigenvalue = quadraticForm(matrix, vector);
            if (!(eigenvalue > 1e-14) || !Double.isFinite(eigenvalue)) break;
            deflate(matrix, vector, eigenvalue);
            for (int a = 0; a < vector.length; a++) vector[a] /= scales[a];
            if (Arrays.stream(vector).allMatch(Double::isFinite)) directions.add(vector);
        }
        return List.copyOf(directions);
    }

    private static double quadraticForm(double[][] matrix, double[] vector) {
        double result = 0;
        for (int a = 0; a < vector.length; a++) for (int b = 0; b < vector.length; b++) {
            result += vector[a] * matrix[a][b] * vector[b];
        }
        return result;
    }

    private static void deflate(double[][] matrix, double[] vector, double eigenvalue) {
        for (int a = 0; a < vector.length; a++) for (int b = 0; b < vector.length; b++) {
            matrix[a][b] -= eigenvalue * vector[a] * vector[b];
        }
    }

    private static double[] scales(double[][] x) {
        var scales = new double[x[0].length];
        for (int j = 0; j < scales.length; j++) {
            double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
            for (double[] row : x) { low = Math.min(low, row[j]); high = Math.max(high, row[j]); }
            double center = .5 * low + .5 * high;
            scales[j] = Math.max(high - center, center - low);
            if (!(scales[j] > 0)) scales[j] = 1;
        }
        return scales;
    }

    private static double[][] normalized(double[][] x, double[] scales) {
        double[][] result = new double[x.length][scales.length];
        for (int j = 0; j < scales.length; j++) {
            double origin = x[0][j] / scales[j];
            for (int i = 0; i < x.length; i++) {
                result[i][j] = x[i][j] / scales[j] - origin;
                if (!Double.isFinite(result[i][j])) return null;
            }
        }
        return result;
    }

    private static double[] distances(double[][] z, int anchor) {
        var result = new double[z.length];
        for (int i = 0; i < z.length; i++) for (int j = 0; j < z[0].length; j++) {
            double delta = z[i][j] - z[anchor][j];
            result[i] += delta * delta;
        }
        return result;
    }

    private static double[] gradient(double[][] z, double[] y, int anchor, Integer[] order,
                                     double[] distances, int neighbors) {
        double radius = distances[order[neighbors - 1]];
        if (!(radius > 1e-20) || !Double.isFinite(radius)) return null;
        double[][] columns = new double[z[0].length + 1][neighbors];
        double[] response = new double[neighbors];
        for (int i = 0; i < neighbors; i++) {
            int row = order[i];
            double weight = Math.exp(-distances[row] / (2 * radius));
            columns[0][i] = weight;
            response[i] = weight * y[row];
            for (int j = 0; j < z[0].length; j++) columns[j + 1][i] = weight * (z[row][j] - z[anchor][j]);
        }
        var fitted = CenteredLeastSquares.solve(columns, response, false);
        if (!Arrays.stream(fitted).allMatch(Double::isFinite)) return null;
        return Arrays.copyOfRange(fitted, 1, fitted.length);
    }

    private static double[][] outerProducts(List<double[]> gradients, int dimensions) {
        double scale = 0;
        for (double[] gradient : gradients) for (double value : gradient) scale = Math.max(scale, Math.abs(value));
        var result = new double[dimensions][dimensions];
        if (!(scale > 0) || !Double.isFinite(scale)) return result;
        for (double[] gradient : gradients) for (int i = 0; i < dimensions; i++) for (int j = 0; j < dimensions; j++) {
            result[i][j] += (gradient[i] / scale) * (gradient[j] / scale);
        }
        return result;
    }

    private static double[] dominant(double[][] matrix) {
        int initial = 0;
        for (int i = 1; i < matrix.length; i++) if (matrix[i][i] > matrix[initial][initial]) initial = i;
        var vector = new double[matrix.length];
        vector[initial] = 1;
        for (int iteration = 0; iteration < 64; iteration++) {
            var next = new double[vector.length];
            for (int i = 0; i < next.length; i++) for (int j = 0; j < vector.length; j++) next[i] += matrix[i][j] * vector[j];
            double magnitude = 0;
            for (double value : next) magnitude = Math.hypot(magnitude, value);
            if (!(magnitude > 1e-14) || !Double.isFinite(magnitude)) return null;
            for (int i = 0; i < next.length; i++) next[i] /= magnitude;
            vector = next;
        }
        int largest = 0;
        for (int i = 1; i < vector.length; i++) if (Math.abs(vector[i]) > Math.abs(vector[largest])) largest = i;
        if (vector[largest] < 0) for (int i = 0; i < vector.length; i++) vector[i] = -vector[i];
        return vector;
    }
}
