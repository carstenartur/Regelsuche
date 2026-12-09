package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;

/**
 * Jointly refines a small nonlinear parameter vector, profiling outer weights at every trial.
 * Polynomial weights use linear regression; rational weights additionally minimize the direct
 * quotient loss. The existing column-pivoted regression also supplies each Gauss--Newton step.
 * All inputs belong to the fitting fold; this helper does not make model-selection decisions.
 */
final class SeparableCoordinateFit {
    @FunctionalInterface
    interface Design {
        /** One array per linear term; null denotes an undefined or nonfinite trial. */
        double[][] columns(double[] parameters);
    }

    record Fit(double[] parameters, double[][] columns, ResidualSpectrumSearch.Fit linear, boolean quotient) {}

    private SeparableCoordinateFit() {}

    static Fit profile(Design design, double[] parameters, double[] y) {
        return profile(design, parameters, y, false);
    }

    static Fit profile(Design design, double[] parameters, double[] y, boolean quotient) {
        return profile(design, parameters, y, quotient, null);
    }

    private static Fit profile(Design design, double[] parameters, double[] y, boolean quotient, SearchControl control) {
        var columns = design.columns(parameters);
        var linear = profileColumns(columns, y, quotient);
        if (linear != null && quotient) linear = refineOuter(columns, linear, y, control);
        return linear == null ? null : new Fit(parameters.clone(), columns, linear, quotient);
    }

    /** A rational profile fixes the denominator intercept at one and uses the first two columns. */
    static ResidualSpectrumSearch.Fit profileColumns(double[][] columns, double[] y, boolean quotient) {
        if (columns == null || columns.length == 0) return null;
        for (var column : columns) {
            if (column.length != y.length || !Arrays.stream(column).allMatch(Double::isFinite)) return null;
        }
        var design = columns;
        if (quotient) {
            if (columns.length < 2) return null;
            design = Arrays.copyOf(columns, columns.length + 2);
            for (int d = 0; d < 2; d++) {
                design[columns.length + d] = new double[y.length];
                for (int i = 0; i < y.length; i++) {
                    design[columns.length + d][i] = -y[i] * columns[d][i];
                    if (!Double.isFinite(design[columns.length + d][i])) return null;
                }
            }
        }
        var linear = ResidualSpectrumSearch.profile(design, y, new double[0]);
        if (!quotient) return finite(linear) ? linear : null;
        // The implicit regression only proposes coefficients. Its residual cannot establish a
        // quotient fit: N=yD also holds spuriously at N=D=0. Score the actual executable quotient.
        var implicit = finite(linear) ? direct(columns, linear, y) : null;
        // An implicit least-squares minimum can create a pole on the observed domain. The ordinary
        // fit with D=1 is a second, finite starting point for the SAME rational production rule.
        var plain = ResidualSpectrumSearch.profile(columns, y, new double[0]);
        if (!finite(plain)) return implicit;
        var constantDenominator = new ResidualSpectrumSearch.Fit(new double[0],
                Arrays.copyOf(plain.slopes(), columns.length + 2), plain.intercept(), plain.residual(), plain.sse());
        return implicit != null && implicit.sse() < constantDenominator.sse() ? implicit : constantDenominator;
    }

    private static boolean finite(ResidualSpectrumSearch.Fit fit) {
        return Double.isFinite(fit.sse()) && Double.isFinite(fit.intercept())
                && Arrays.stream(fit.slopes()).allMatch(Double::isFinite);
    }

    private static ResidualSpectrumSearch.Fit direct(double[][] columns, ResidualSpectrumSearch.Fit linear, double[] y) {
        var predictions = predictions(columns, linear, true);
        if (predictions == null) return null;
        var residual = new double[y.length];
        double error = 0;
        for (int i = 0; i < y.length; i++) {
            residual[i] = y[i] - predictions[i];
            error += residual[i] * residual[i];
        }
        return Double.isFinite(error)
                ? new ResidualSpectrumSearch.Fit(new double[0], linear.slopes(), linear.intercept(), residual, error) : null;
    }

    /** Optimize outer rational weights using the actual quotient loss, not the implicit loss. */
    private static ResidualSpectrumSearch.Fit refineOuter(double[][] columns, ResidualSpectrumSearch.Fit initial,
                                                          double[] y, SearchControl control) {
        var current = initial;
        for (int step = 0; step < 16 && (control == null || !control.stopped()); step++) {
            if (current.sse() <= 1e-28 * y.length) break;
            var jacobian = linearJacobian(columns, current, true);
            if (jacobian == null) break;
            var delta = CenteredLeastSquares.solve(jacobian, current.residual().clone(), false);
            if (!Arrays.stream(delta).allMatch(Double::isFinite)) break;
            ResidualSpectrumSearch.Fit improved = null;
            for (double damping = 1; damping >= 1.0 / 128 && (control == null || !control.stopped()); damping *= .5) {
                var slopes = current.slopes().clone();
                for (int j = 0; j < slopes.length; j++) slopes[j] += damping * delta[j + 1];
                var trial = new ResidualSpectrumSearch.Fit(new double[0], slopes,
                        current.intercept() + damping * delta[0], current.residual(), current.sse());
                trial = direct(columns, trial, y);
                if (trial != null && trial.sse() < current.sse()) {
                    improved = trial;
                    break;
                }
            }
            if (improved == null) break;
            current = improved;
        }
        return current;
    }

    static Fit refine(Design design, double[] parameters, double[] y, int steps, SearchControl control) {
        return refine(design, parameters, y, steps, control, false);
    }

    static Fit refine(Design design, double[] parameters, double[] y, int steps, SearchControl control, boolean quotient) {
        if (control.stopped()) return null;
        var current = profile(design, parameters, y, quotient, control);
        if (current == null || parameters.length == 0) return current;
        for (int iteration = 0; iteration < steps && !control.stopped(); iteration++) {
            if (current.linear().sse() <= 1e-28 * y.length) break;
            double[] delta = step(design, current, control);
            if (delta == null) break;
            // A large nearly singular step must not skip the local domain or jump many wave periods.
            double largest = 0;
            for (int j = 0; j < parameters.length; j++) {
                if (!Double.isFinite(delta[j])) return current;
                largest = Math.max(largest, Math.abs(delta[j]) / Math.max(1, Math.abs(current.parameters()[j])));
            }
            if (largest == 0) break;
            double damping = Math.min(1, 2 / largest);
            Fit improved = null;
            for (int backtrack = 0; backtrack < 10 && !control.stopped(); backtrack++, damping *= .5) {
                var next = current.parameters().clone();
                for (int j = 0; j < next.length; j++) next[j] += damping * delta[j];
                var trial = profile(design, next, y, quotient, control);
                if (trial != null && trial.linear().sse() < current.linear().sse()) {
                    improved = trial;
                    break;
                }
            }
            if (improved == null) break;
            current = improved;
        }
        return current;
    }

    private static double[] step(Design design, Fit fit, SearchControl control) {
        int nonlinear = fit.parameters().length;
        int linear = fit.linear().slopes().length;
        int rows = fit.linear().residual().length;
        var jacobian = new double[nonlinear + linear + 1][rows];
        for (int j = 0; j < nonlinear; j++) {
            if (control.stopped()) return null;
            double h = Math.cbrt(Math.ulp(1.0)) * Math.max(1, Math.abs(fit.parameters()[j]));
            var upper = fit.parameters().clone();
            var lower = fit.parameters().clone();
            upper[j] += h;
            lower[j] -= h;
            var plus = predictions(design.columns(upper), fit.linear(), fit.quotient());
            var minus = predictions(design.columns(lower), fit.linear(), fit.quotient());
            if (plus == null && minus == null) return null;
            double distance = plus != null && minus != null ? 2 * h : h;
            if (plus == null) plus = predictions(fit.columns(), fit.linear(), fit.quotient());
            if (minus == null) minus = predictions(fit.columns(), fit.linear(), fit.quotient());
            for (int i = 0; i < rows; i++) jacobian[j][i] = (plus[i] - minus[i]) / distance;
            if (!Arrays.stream(jacobian[j]).allMatch(Double::isFinite)) return null;
        }
        var outer = linearJacobian(fit.columns(), fit.linear(), fit.quotient());
        if (outer == null) return null;
        System.arraycopy(outer, 0, jacobian, nonlinear, outer.length);
        // Rank-revealing rather than full-rank: zero slopes or redundant outer terms must not make
        // an otherwise identifiable inner update fail. No coefficient from this solve is emitted.
        return CenteredLeastSquares.solve(jacobian, fit.linear().residual().clone(), false);
    }

    private static double[][] linearJacobian(double[][] columns, ResidualSpectrumSearch.Fit fit, boolean quotient) {
        var prediction = predictions(columns, fit, quotient);
        if (prediction == null) return null;
        var jacobian = new double[fit.slopes().length + 1][prediction.length];
        for (int i = 0; i < prediction.length; i++) {
            double denominator = denominator(columns, fit, quotient, i);
            jacobian[0][i] = 1 / denominator;
            for (int j = 0; j < columns.length; j++) jacobian[1 + j][i] = columns[j][i] / denominator;
            if (quotient) {
                for (int j = 0; j < 2; j++) jacobian[1 + columns.length + j][i] = -prediction[i] * columns[j][i] / denominator;
            }
        }
        for (var column : jacobian) if (!Arrays.stream(column).allMatch(Double::isFinite)) return null;
        return jacobian;
    }

    private static double denominator(double[][] columns, ResidualSpectrumSearch.Fit fit, boolean quotient, int row) {
        if (!quotient) return 1;
        return 1 + fit.slopes()[columns.length] * columns[0][row]
                + fit.slopes()[columns.length + 1] * columns[1][row];
    }

    static double[] predictions(double[][] columns, ResidualSpectrumSearch.Fit fit, boolean quotient) {
        if (columns == null) return null;
        var result = new double[columns[0].length];
        for (int i = 0; i < result.length; i++) {
            double numerator = fit.intercept();
            for (int term = 0; term < columns.length; term++) numerator += fit.slopes()[term] * columns[term][i];
            double denominator = denominator(columns, fit, quotient, i);
            if (denominator == 0 || !Double.isFinite(denominator)) return null;
            if (quotient) {
                double magnitude = 1 + Math.abs(fit.slopes()[columns.length] * columns[0][i])
                        + Math.abs(fit.slopes()[columns.length + 1] * columns[1][i]);
                // A denominator surviving only through rounding cancellation cannot establish
                // a law at that observation, even if its 0/0 roundoff ratio happens to match y.
                if (!Double.isFinite(magnitude) || Math.abs(denominator) <= 32 * Math.ulp(magnitude)) return null;
            }
            result[i] = numerator / denominator;
            if (!Double.isFinite(result[i])) return null;
        }
        return result;
    }
}
