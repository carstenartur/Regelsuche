package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/** Locates arithmetic phase coordinates after an affine detrend. A signed amplitude may cancel a
 * Fourier peak in the response; the response weighted by the putative envelope can recover it. */
final class ModulatedHarmonicSearch {
    private final NestedPhaseSearch detrended;
    private final NestedPhaseSearch envelopeWeighted;

    private ModulatedHarmonicSearch(double[] residual, double[] weighted) {
        detrended = new NestedPhaseSearch(residual, 0.65);
        envelopeWeighted = new NestedPhaseSearch(weighted, 0.65);
    }

    static ModulatedHarmonicSearch screen(double[][] x, double[] y) {
        if (x.length < 36) return null;
        Data sample = Data.from(x, y);
        double[] residual = sample.detrend();
        double meanSquare = energy(residual) / residual.length;
        if (!(meanSquare > 1e-24 && Double.isFinite(meanSquare))) return null;
        double[] weighted = weightedResidual(sample.controls, residual);
        return new ModulatedHarmonicSearch(residual, weighted);
    }

    void consider(ScientificFormula argument, double[] coordinates) {
        detrended.consider(argument, coordinates);
        envelopeWeighted.consider(argument, coordinates);
    }

    void fit(double[][] x, double[] y, List<EquationModel> models) {
        var phases = new LinkedHashSet<>(detrended.coordinates());
        phases.addAll(envelopeWeighted.coordinates());
        if (phases.isEmpty()) return;
        Data data = Data.from(x, y);
        double[] residual = data.detrend();
        double[] weighted = weightedResidual(data.controls, residual);
        double baseline = energy(residual);
        for (var formula : phases) {
            Axis phase = Axis.from(formula, x);
            if (phase == null) continue;
            double[][] z = Arrays.stream(phase.values).mapToObj(v -> new double[] {v}).toArray(double[][]::new);
            double omega = HarmonicFrequencySearch.estimate(z, residual, 0);
            var affine = ModulatedHarmonicFit.start(data, phase, omega, baseline);
            if (affine == null || affine.error() > baseline * 0.1) {
                double alternative = HarmonicFrequencySearch.estimate(z, weighted, 0);
                if (Double.isFinite(alternative) && (!Double.isFinite(omega) || Math.abs(omega - alternative) > 1e-3)) {
                    var next = ModulatedHarmonicFit.start(data, phase, alternative, baseline);
                    if (next != null && (affine == null || next.error() < affine.error())) affine = next;
                }
            }
            if (affine == null || !(affine.error() < 0.65 * baseline)) continue;
            affine.addModel(data, phase, models);
            if (affine.error() > 1e-24 * baseline) {
                var exponential = affine.tryExponential(data, phase);
                if (exponential != null) exponential.addModel(data, phase, models);
            }
        }
    }

    private static double[] weightedResidual(double[][] controls, double[] residual) {
        double[] centered = Arrays.stream(residual).map(Math::abs).toArray();
        center(centered);
        double best = 0;
        double[] weight = null;
        for (double[] column : controls) {
            var magnitude = Arrays.stream(column).map(Math::abs).toArray();
            center(magnitude);
            double norm = energy(magnitude);
            if (!(norm > 0)) continue;
            double dot = 0;
            for (int i = 0; i < magnitude.length; i++) dot += magnitude[i] * centered[i];
            double score = dot * dot / norm;
            if (score > best) {
                best = score;
                weight = column;
            }
        }
        if (weight == null || best < 0.08 * energy(centered)) return centered;
        var weighted = residual.clone();
        for (int i = 0; i < weighted.length; i++) weighted[i] *= Math.signum(weight[i]);
        center(weighted);
        return weighted;
    }

    private static void center(double[] values) {
        double mean = Arrays.stream(values).average().orElseThrow();
        for (int i = 0; i < values.length; i++) values[i] -= mean;
    }

    private static double energy(double[] values) {
        double sum = 0;
        for (double v : values) sum += v * v;
        return sum;
    }

    record Axis(ScientificFormula formula, double[] values) {
        static Axis from(ScientificFormula raw, double[][] x) {
            double low = Double.POSITIVE_INFINITY;
            double high = Double.NEGATIVE_INFINITY;
            double[] values = new double[x.length];
            for (int i = 0; i < values.length; i++) {
                double value = raw.applyAsDouble(x[i]);
                low = Math.min(low, value);
                high = Math.max(high, value);
                values[i] = value;
            }
            double origin = low * 0.5 + high * 0.5;
            double scale = Math.max(high - origin, origin - low);
            if (!(scale > 0 && Double.isFinite(scale))) return null;
            for (int i = 0; i < values.length; i++) values[i] = (values[i] - origin) / scale;
            return new Axis(raw.subtract(ScientificFormula.literal(origin)).divide(ScientificFormula.literal(scale)), values);
        }
    }

    record Data(double[] y, double scale, double[][] controls, List<ScientificFormula> inputs) {
        static Data from(double[][] x, double[] y) {
            var columns = new ArrayList<double[]>();
            var formulas = new ArrayList<ScientificFormula>();
            for (int i = 0; i < x[0].length; i++) {
                Axis axis = Axis.from(ScientificFormula.input(i), x);
                if (axis != null) {
                    columns.add(axis.values);
                    formulas.add(axis.formula);
                }
            }
            double scale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
            double[] scaled = scale > 0 ? Arrays.stream(y).map(v -> v / scale).toArray() : y.clone();
            return new Data(scaled, scale, columns.toArray(double[][]::new), List.copyOf(formulas));
        }

        double[] detrend() {
            return ResidualSpectrumSearch.profile(controls, y, new double[0]).residual();
        }
    }
}
