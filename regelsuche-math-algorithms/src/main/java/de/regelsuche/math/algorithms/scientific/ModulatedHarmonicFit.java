package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.ModulatedHarmonicSearch.Axis;
import de.regelsuche.math.algorithms.scientific.ModulatedHarmonicSearch.Data;
import java.util.Arrays;
import java.util.List;

/** Variable projection. At each nonlinear step refit background, sine and cosine in the
 * original response. In the affine model both quadratures may depend on the controls. */
final class ModulatedHarmonicFit {
    private final double omega;
    private final double rate;
    private final int envelope;
    private final double[][] columns;
    private final ResidualSpectrumSearch.Fit fit;

    private ModulatedHarmonicFit(Data data, Axis phase, double omega, int envelope, double rate) {
        this.omega = omega;
        this.rate = rate;
        this.envelope = envelope;
        int n = data.controls().length;
        boolean affine = envelope < 0;
        columns = Arrays.copyOf(data.controls(), n + 2 + (affine ? 2 * n : 0));
        for (int j = n; j < columns.length; j++) columns[j] = new double[data.y().length];
        for (int i = 0; i < data.y().length; i++) {
            double angle = omega * phase.values()[i];
            double amplitude = affine ? 1 : Math.exp(rate * data.controls()[envelope][i]);
            columns[n][i] = Math.sin(angle) * amplitude;
            columns[n + 1][i] = Math.cos(angle) * amplitude;
            if (affine) {
                for (int j = 0; j < n; j++) {
                    columns[n + 2 + 2 * j][i] = columns[n][i] * data.controls()[j][i];
                    columns[n + 3 + 2 * j][i] = columns[n + 1][i] * data.controls()[j][i];
                }
            }
        }
        fit = ResidualSpectrumSearch.profile(columns, data.y(), new double[0]);
    }

    static ModulatedHarmonicFit start(Data data, Axis phase, double omega, double baseline) {
        if (!(omega > 0 && Double.isFinite(omega))) return null;
        var initial = new ModulatedHarmonicFit(data, phase, omega, -1, 0);
        return initial.error() < 0.85 * baseline ? initial.refine(data, phase) : null;
    }

    double error() {
        return fit.sse();
    }

    ModulatedHarmonicFit tryExponential(Data data, Axis phase) {
        int n = data.controls().length;
        double[] slopes = fit.slopes();
        int strongest = -1;
        double strength = 0;
        for (int j = 0; j < n; j++) {
            double magnitude = Math.hypot(slopes[n + 2 + 2 * j], slopes[n + 3 + 2 * j]);
            if (magnitude > strength) {
                strongest = j;
                strength = magnitude;
            }
        }
        if (strongest < 0) return null;
        var alternative = new ModulatedHarmonicFit(data, phase, omega, strongest, 0).refine(data, phase);
        return Math.abs(alternative.rate) > 1e-6 && alternative.error() < error() ? alternative : null;
    }

    private ModulatedHarmonicFit refine(Data data, Axis phase) {
        var current = this;
        for (int step = 0; step < 12; step++) {
            double[] delta = current.adjustment(data, phase);
            var next = current;
            for (double fraction = 1; fraction >= 0.125; fraction *= 0.5) {
                double w = current.omega + fraction * delta[0];
                double k = current.rate + fraction * delta[1];
                if (!(w > 0 && w <= 17 * Math.PI && Math.abs(k) <= 8) || w == current.omega && k == current.rate) continue;
                var candidate = new ModulatedHarmonicFit(data, phase, w, envelope, k);
                if (candidate.error() < current.error()) {
                    next = candidate;
                    break;
                }
            }
            if (next == current) break;
            current = next;
        }
        return current;
    }

    private double[] adjustment(Data data, Axis phase) {
        int n = data.controls().length;
        double[] b = fit.slopes();
        int derivatives = envelope < 0 ? 1 : 2;
        int count = columns.length;
        // The QR solver mutates its columns, including the linear nuisance directions.
        double[][] jacobian = new double[count + derivatives][];
        for (int j = 0; j < count; j++) jacobian[j] = columns[j].clone();
        for (int j = count; j < jacobian.length; j++) jacobian[j] = new double[data.y().length];
        for (int i = 0; i < data.y().length; i++) {
            double sineScale = b[n];
            double cosineScale = b[n + 1];
            if (envelope < 0) {
                for (int j = 0; j < n; j++) {
                    sineScale += b[n + 2 + 2 * j] * data.controls()[j][i];
                    cosineScale += b[n + 3 + 2 * j] * data.controls()[j][i];
                }
            } else {
                jacobian[count + 1][i] = data.controls()[envelope][i] * (sineScale * columns[n][i] + cosineScale * columns[n + 1][i]);
            }
            jacobian[count][i] = phase.values()[i] * (sineScale * columns[n + 1][i] - cosineScale * columns[n][i]);
        }
        double[] delta = CenteredLeastSquares.solve(jacobian, fit.residual().clone());
        return new double[] {Math.clamp(delta[count], -1.5, 1.5), derivatives == 2 ? Math.clamp(delta[count + 1], -2, 2) : 0};
    }

    void addModel(Data data, Axis phase, List<EquationModel> models) {
        double[] b = Arrays.stream(fit.slopes()).map(v -> v * data.scale()).toArray();
        double intercept = fit.intercept() * data.scale();
        if (!Double.isFinite(intercept) || !Arrays.stream(b).allMatch(Double::isFinite)) return;
        int n = data.controls().length;
        // Normalized controls have magnitude at most one on the fitting rows. Remove only
        // roundoff-scale contributions on those rows; the resulting tree is independently scored.
        double floor = 8 * Math.ulp(data.scale());
        double background = Math.abs(intercept) <= floor ? 0 : intercept;
        var trend = ScientificFormula.literal(background);
        var sina = ScientificFormula.literal(Math.abs(b[n]) <= floor ? 0 : b[n]);
        var cosa = ScientificFormula.literal(Math.abs(b[n + 1]) <= floor ? 0 : b[n + 1]);
        int parameters = 4;
        for (int j = 0; j < n; j++) {
            var control = data.inputs().get(j);
            if (Math.abs(b[j]) > floor) {
                trend = trend.add(ScientificFormula.literal(b[j]).multiply(control));
                parameters++;
            }
            if (envelope < 0 && Math.abs(b[n + 2 + 2 * j]) > floor) {
                sina = sina.add(ScientificFormula.literal(b[n + 2 + 2 * j]).multiply(control));
                parameters++;
            }
            if (envelope < 0 && Math.abs(b[n + 3 + 2 * j]) > floor) {
                cosa = cosa.add(ScientificFormula.literal(b[n + 3 + 2 * j]).multiply(control));
                parameters++;
            }
        }
        var angle = ScientificFormula.literal(omega).multiply(phase.formula());
        var wave = sina.multiply(angle.sin()).add(cosa.multiply(angle.cos()));
        if (envelope >= 0) {
            wave = ScientificFormula.literal(rate).multiply(data.inputs().get(envelope)).exp().multiply(wave);
            parameters++;
        }
        var formula = trend.add(wave);
        models.add(new EquationModel("modulated_harmonic", formula.expression(), 1 + formula.boundedOperationCount(), parameters, formula));
    }
}
