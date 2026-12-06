package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fits sums of two Laurent monomials and their reciprocals from anonymous numerical observations. */
final class TwoPowerProductSearch {
    private static final int PILOT_ROWS = 144;
    private static final int MAX_ITERATIONS = 48;
    private static final int MAX_POWER = 4;

    private TwoPowerProductSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        int dimensions = x[0].length;
        if (dimensions < 2 || dimensions > 8 || x.length < 64) return List.of();
        int signedAxis = -1;
        for (int axis = 0; axis < dimensions; axis++) {
            boolean changesSign = false;
            for (double[] row : x) {
                if (row[axis] == 0) return List.of(); // Log coordinates required during structure fitting.
                if (Math.signum(row[axis]) != Math.signum(x[0][axis])) changesSign = true;
            }
            if (changesSign) {
                if (signedAxis >= 0) return List.of();
                signedAxis = axis;
            }
        }
        var pilot = new Pilot(x, signedAxis);
        var models = new LinkedHashMap<String, EquationModel>();
        fitResponse(x, y, false, pilot, models);
        var inverse = new double[y.length];
        for (int i = 0; i < y.length; i++) {
            inverse[i] = 1 / y[i];
            if (!Double.isFinite(inverse[i])) return List.copyOf(models.values());
        }
        fitResponse(x, inverse, true, pilot, models);
        return List.copyOf(models.values());
    }

    private static void fitResponse(double[][] x, double[] target, boolean inverse, Pilot pilot,
                                    Map<String, EquationModel> models) {
        int n = pilot.u.length;
        double[] z = new double[n], weights = new double[n];
        for (int i = 0; i < n; i++) z[i] = target[pilot.index[i]];
        double unit = medianAbs(z);
        if (unit == 0) return;
        for (int i = 0; i < n; i++) {
            z[i] /= unit;
            if (Math.abs(z[i]) > 1e12) return;
            weights[i] = 1 / Math.max(.1, Math.abs(z[i]));
        }
        var starts = pilot.starts(z);
        var tried = new HashSet<String>();
        for (double[] start : starts) {
            for (int parity = 0; parity < (pilot.signedAxis >= 0 ? 3 : 1); parity++) {
                int[][] powers = pilot.optimize(start, z, weights, parity);
                if (powers == null) continue;
                if (Arrays.compare(powers[0], powers[1]) > 0) {
                    int[] swap = powers[0];
                    powers[0] = powers[1];
                    powers[1] = swap;
                }
                if (!tried.add(Arrays.deepToString(powers))) continue;
                var model = refit(x, target, inverse, powers);
                if (model != null) models.putIfAbsent(model.expression(), model);
            }
        }
    }

    private static double medianAbs(double[] a) {
        double[] sorted = Arrays.stream(a).map(Math::abs).sorted().toArray();
        return sorted[sorted.length / 2];
    }

    /** Log input coordinates centered and scaled using only pilot rows. */
    private static final class Pilot {
        final int[] index;
        final int signedAxis;
        final double[][] u;
        final double[] scale, sign;

        Pilot(double[][] x, int signedAxis) {
            this.signedAxis = signedAxis;
            int n = Math.min(PILOT_ROWS, x.length), d = x[0].length;
            index = new int[n];
            u = new double[n][d];
            scale = new double[d];
            sign = new double[n];
            double[] mean = new double[d];
            for (int i = 0; i < n; i++) {
                index[i] = i * (x.length - 1) / (n - 1);
                double[] row = x[index[i]];
                sign[i] = signedAxis < 0 ? 1 : Math.signum(row[signedAxis]);
                for (int j = 0; j < d; j++) {
                    u[i][j] = Math.log(Math.abs(row[j]));
                    mean[j] += u[i][j] / n;
                }
            }
            for (double[] row : u) {
                for (int j = 0; j < d; j++) {
                    row[j] -= mean[j];
                    scale[j] += row[j] * row[j] / n;
                }
            }
            for (int j = 0; j < d; j++) scale[j] = scale[j] <= 1e-20 ? 1 : Math.sqrt(scale[j]);
            for (double[] row : u) for (int j = 0; j < d; j++) row[j] /= scale[j];
        }

        List<double[]> starts(double[] z) {
            int n = z.length, d = scale.length;
            double[] log = new double[n];
            for (int i = 0; i < n; i++) log[i] = Math.log(Math.max(1e-10, Math.abs(z[i])));
            // The curvature of log|a exp(p·u)+b exp(q·u)| has its varying direction along p−q.
            double[][] quadratic = new double[d + d * (d + 1) / 2][n];
            for (int r = 0; r < n; r++) {
                int col = d;
                for (int i = 0; i < d; i++) {
                    quadratic[i][r] = u[r][i];
                    for (int j = i; j < d; j++) quadratic[col++][r] = u[r][i] * u[r][j];
                }
            }
            double[] coefficients = CenteredLeastSquares.solve(quadratic, log.clone());
            double[][] curvature = new double[d][d];
            int col = d;
            for (int i = 0; i < d; i++) for (int j = i; j < d; j++) {
                curvature[i][j] = curvature[j][i] = coefficients[col++] * (i == j ? 1 : .5);
            }
            double[] dir = dominantDirection(curvature);
            double[] coordinate = new double[n];
            for (int r = 0; r < n; r++) coordinate[r] = dot(dir, u[r]);
            double[] ordered = coordinate.clone();
            Arrays.sort(ordered);
            var starts = new ArrayList<double[]>();
            addSplit(starts, log, coordinate, ordered[n / 2]);
            addSplit(starts, log, z, 0);
            var global = slopes(log, coordinate, Double.NEGATIVE_INFINITY, true);
            if (global != null) {
                double[] start = new double[2 + 2 * d];
                for (int j = 0; j < d; j++) {
                    start[2 + j] = global[j] + .6 * dir[j];
                    start[2 + d + j] = global[j] - .6 * dir[j];
                }
                starts.add(start);
            }
            return starts;
        }

        private void addSplit(List<double[]> starts, double[] log, double[] coordinate, double threshold) {
            double[] first = slopes(log, coordinate, threshold, true);
            double[] second = slopes(log, coordinate, threshold, false);
            if (first == null || second == null) return;
            double[] start = new double[2 + 2 * first.length];
            System.arraycopy(first, 0, start, 2, first.length);
            System.arraycopy(second, 0, start, 2 + first.length, first.length);
            starts.add(start);
        }

        private double[] slopes(double[] log, double[] coordinate, double threshold, boolean above) {
            int n = 0, d = scale.length;
            for (double v : coordinate) if ((v > threshold) == above) n++;
            if (n <= d + 1) return null;
            var columns = new double[d][n];
            var response = new double[n];
            int r = 0;
            for (int i = 0; i < coordinate.length; i++) if ((coordinate[i] > threshold) == above) {
                for (int j = 0; j < d; j++) columns[j][r] = u[i][j];
                response[r++] = log[i];
            }
            return CenteredLeastSquares.solve(columns, response);
        }

        int[][] optimize(double[] initial, double[] z, double[] weights, int parity) {
            int d = scale.length;
            double[] theta = initial.clone();
            double[][] jac = new double[theta.length][z.length];
            double[] residual = new double[z.length];
            loss(theta, z, weights, parity, jac, residual);
            double[] rhs = new double[z.length];
            for (int i = 0; i < z.length; i++) rhs[i] = z[i] * weights[i];
            double[] amplitudes = CenteredLeastSquares.solve(new double[][]{jac[0].clone(), jac[1].clone()}, rhs, false);
            theta[0] = amplitudes[0];
            theta[1] = amplitudes[1];
            double base = loss(theta, z, weights, parity, jac, residual);
            double damping = .001;
            for (int iteration = 0; iteration < MAX_ITERATIONS && Double.isFinite(base); iteration++) {
                double[] delta = dampedStep(jac, residual, damping);
                if (delta == null) break;
                double[] trial = theta.clone();
                for (int j = 0; j < theta.length; j++) trial[j] += delta[j];
                double next = loss(trial, z, weights, parity, null, null);
                if (next < base) {
                    theta = trial;
                    if (base - next <= 1e-11 * base) break;
                    base = loss(theta, z, weights, parity, jac, residual);
                    damping = Math.max(1e-12, damping * .3);
                } else {
                    damping *= 8;
                    if (damping > 1e12) break;
                }
            }
            int[][] powers = new int[2][d];
            for (int k = 0; k < 2; k++) for (int j = 0; j < d; j++) {
                double p = theta[2 + d * k + j] / scale[j], rounded = Math.rint(p);
                if (!(Math.abs(p - rounded) <= .2 && Math.abs(rounded) <= MAX_POWER)) return null;
                powers[k][j] = (int) rounded;
            }
            return Arrays.equals(powers[0], powers[1]) ? null : powers;
        }

        private double loss(double[] theta, double[] z, double[] weights, int parity, double[][] jac, double[] resid) {
            int d = scale.length;
            double sse = 0;
            for (int i = 0; i < z.length; i++) {
                double first = 0, second = 0;
                for (int j = 0; j < d; j++) {
                    first += theta[2 + j] * u[i][j];
                    second += theta[2 + d + j] * u[i][j];
                }
                // Reject divergent trial steps instead of clipping their derivatives.
                if (!(Math.abs(first) < 45 && Math.abs(second) < 45)) return Double.POSITIVE_INFINITY;
                double a = Math.exp(first) * weights[i] * (parity == 2 ? sign[i] : 1);
                double b = Math.exp(second) * weights[i] * (parity != 0 ? sign[i] : 1);
                double error = weights[i] * z[i] - (theta[0] * a + theta[1] * b);
                sse += error * error;
                if (jac != null) {
                    resid[i] = error;
                    jac[0][i] = a;
                    jac[1][i] = b;
                    for (int j = 0; j < d; j++) {
                        jac[2 + j][i] = a * theta[0] * u[i][j];
                        jac[2 + d + j][i] = b * theta[1] * u[i][j];
                    }
                }
            }
            return sse;
        }
    }

    private static double[] dominantDirection(double[][] symmetric) {
        int d = symmetric.length, start = 0;
        for (int j = 1; j < d; j++) if (dot(symmetric[j], symmetric[j]) > dot(symmetric[start], symmetric[start])) start = j;
        double[] v = new double[d];
        v[start] = 1;
        for (int k = 0; k < 24; k++) {
            double[] next = new double[d];
            for (int j = 0; j < d; j++) next[j] = dot(symmetric[j], v);
            double norm = Math.sqrt(dot(next, next));
            if (!(norm > 0)) break;
            for (int j = 0; j < d; j++) v[j] = next[j] / norm;
        }
        return v;
    }

    /** Small damped Gauss–Newton step, solved on the column-normalized positive-definite system. */
    private static double[] dampedStep(double[][] jac, double[] residual, double damping) {
        int n = jac.length;
        double[][] lower = new double[n][n];
        double[] scale = new double[n], rhs = new double[n];
        for (int i = 0; i < n; i++) {
            scale[i] = Math.sqrt(dot(jac[i], jac[i]));
            if (scale[i] == 0) scale[i] = 1;
            rhs[i] = dot(jac[i], residual) / scale[i];
            for (int j = 0; j <= i; j++) {
                double value = dot(jac[i], jac[j]) / scale[i] / scale[j] + (i == j ? damping : 0);
                for (int k = 0; k < j; k++) value -= lower[i][k] * lower[j][k];
                if (i == j) {
                    if (!(value > 0)) return null;
                    lower[i][j] = Math.sqrt(value);
                } else lower[i][j] = value / lower[j][j];
            }
            for (int j = 0; j < i; j++) rhs[i] -= lower[i][j] * rhs[j];
            rhs[i] /= lower[i][i];
        }
        for (int i = n - 1; i >= 0; i--) {
            for (int j = i + 1; j < n; j++) rhs[i] -= lower[j][i] * rhs[j];
            rhs[i] /= lower[i][i];
        }
        for (int i = 0; i < n; i++) rhs[i] /= scale[i];
        return rhs;
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }

    private static EquationModel refit(double[][] x, double[] y, boolean inverse, int[][] powers) {
        double unit = medianAbs(y);
        if (unit == 0) return null;
        double[][] design = new double[2][x.length];
        double[] response = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double scaled = y[i] / unit;
            if (!Double.isFinite(scaled)) return null;
            double weight = 1 / Math.max(.1, Math.abs(scaled));
            response[i] = scaled * weight;
            for (int j = 0; j < 2; j++) {
                design[j][i] = monomial(x[i], powers[j]) * weight;
                if (!Double.isFinite(design[j][i])) return null;
            }
        }
        var co = CenteredLeastSquares.solve(design, response, false);
        for (int i = 0; i < 2; i++) {
            co[i] *= unit;
            if (!Double.isFinite(co[i]) || co[i] == 0) return null;
        }
        var raw = model(inverse, powers, co, 2);
        return SimpleConstantSearch.withVariant(raw, () -> {
            double[] bound = {SimpleConstantSearch.unit(co[0]), SimpleConstantSearch.unit(co[1])};
            if (Arrays.equals(co, bound)) return null;
            int free = (Math.abs(bound[0]) == 1 ? 0 : 1) + (Math.abs(bound[1]) == 1 ? 0 : 1);
            return model(inverse, powers, bound, free);
        });
    }

    private static EquationModel model(boolean inverse, int[][] powers, double[] co, int parameters) {
        var expression = new StringBuilder();
        int complexity = 3;
        for (int i = 0; i < 2; i++) {
            if (i > 0) expression.append('+');
            expression.append('(').append(co[i]).append(')');
            for (int j = 0; j < powers[i].length; j++) if (powers[i][j] != 0) {
                expression.append("*x").append(j);
                complexity += 2;
                if (powers[i][j] != 1) {
                    expression.append("**(").append(powers[i][j]).append(')');
                    complexity += 2;
                }
            }
        }
        return new EquationModel("two_power_products", inverse ? "1/(" + expression + ")" : expression.toString(),
                inverse ? complexity + 2 : complexity, parameters, row -> {
                    double sum = co[0] * monomial(row, powers[0]) + co[1] * monomial(row, powers[1]);
                    if (!Double.isFinite(sum) || inverse && sum == 0) return Double.NaN;
                    return inverse ? 1 / sum : sum;
                });
    }

    private static double monomial(double[] row, int[] powers) {
        double log = 0;
        boolean negative = false, zero = false;
        for (int i = 0; i < powers.length; i++) {
            int power = powers[i];
            if (power == 0) continue;
            double v = row[i];
            if (v == 0 && power < 0) return Double.NaN;
            if (v == 0) zero = true;
            else log += power * Math.log(Math.abs(v));
            if (v < 0 && (power & 1) != 0) negative = !negative;
        }
        if (zero) return 0;
        double magnitude = Math.exp(log);
        if (magnitude == 0) return Double.NaN;
        return negative ? -magnitude : magnitude;
    }
}
