package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import de.regelsuche.math.algorithms.scientific.ResidualSpectrumSearch.Axis;
import de.regelsuche.math.algorithms.scientific.ResidualSpectrumSearch.Fit;

/** Joint multi-tone fits initialized by peak groups, including close pairs beneath a single maximum. */
final class JointFrequencySearch {
    private JointFrequencySearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (y.length < 48 || x[0].length > 4) return List.of();
        double scale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (!(scale > 0)) return List.of();
        double[] response = Arrays.stream(y).map(v -> v / scale).toArray();
        var result = new ArrayList<EquationModel>();
        for (int i = 0; i < x[0].length; i++) {
            Axis axis = Axis.from(x, i);
            if (axis != null) search(axis, response, scale, result);
        }
        return result;
    }

    private static void search(Axis axis, double[] y, double scale, List<EquationModel> models) {
        Fit trend = ResidualSpectrumSearch.fitAt(axis.z(), y, new double[0]);
        double mean = Arrays.stream(y).average().orElseThrow();
        double variation = Arrays.stream(y).map(value -> (value - mean) * (value - mean)).sum();
        if (!(trend.sse() > 1e-24 * variation)) return;
        if (!JointSpectrum.repeatedOscillation(axis.z(), trend.residual(), trend.sse())) return;
        int intervals = JointSpectrum.latticeIntervals(axis.z());
        double maxOmega = JointSpectrum.maximumFrequency(y.length, intervals);
        var peaks = JointSpectrum.peaks(axis.z(), trend.residual(), intervals);
        if (peaks.isEmpty()) return;
        Fit[] bySize = new Fit[Math.max(5, peaks.size() + 2)];
        double[] strongest = peaks.stream().mapToDouble(JointSpectrum.Peak::frequency).toArray();
        for (int size = 1; size <= strongest.length; size++) {
            fitGroup(axis, y, Arrays.copyOf(strongest, size), bySize, maxOmega);
            if (exact(bySize, size, trend)) break;
            for (int index = 0; index < Math.min(3, size); index++) {
                double[] pair = Arrays.copyOf(strongest, size + 1);
                pair[size] = pair[index] + .4 * Math.PI;
                pair[index] -= .4 * Math.PI;
                fitGroup(axis, y, pair, bySize, maxOmega);
            }
            if (exact(bySize, size + 1, trend)) break;
        }
        if (intervals == 0) addMaskedLines(axis, y, trend, bySize, maxOmega);
        double previous = trend.sse();
        double minRatio = Math.exp(-3 * Math.log(y.length) / y.length);
        for (Fit best : bySize) {
            if (best == null || !(best.sse() < previous * minRatio)) continue;
            EquationModel model = best.model(axis, scale, "joint_spectral");
            if (model != null) models.add(model);
            previous = best.sse();
            if (previous <= trend.sse() * 1e-24) break;
        }
    }

    /** Irregular windows can put sampling side lobes of strong lines above real weak lines.
     * Remove one coherent fitted group, propose a weak group on its residual, then jointly
     * refit all parameters against the original observations. */
    private static void addMaskedLines(Axis axis, double[] y, Fit trend, Fit[] bySize, double maxOmega) {
        for (Fit fit : bySize) if (fit != null && fit.sse() <= 1e-24 * trend.sse()) return;
        Fit pair = bySize[2];
        Fit anchor = pair != null && bySize[1] != null && pair.sse() < .85 * bySize[1].sse() ? pair : bySize[1];
        if (anchor == null || anchor.sse() > .5 * trend.sse()) return;
        var weak = JointSpectrum.peaks(axis.z(), anchor.residual(), 0).stream()
                .filter(p -> Arrays.stream(anchor.omega()).allMatch(w -> Math.abs(w - p.frequency()) > .5 * Math.PI))
                .limit(2).toList();
        for (int count = 1; count <= weak.size(); count++) {
            double[] group = Arrays.copyOf(anchor.omega(), anchor.omega().length + count);
            for (int j = 0; j < count; j++) group[anchor.omega().length + j] = weak.get(j).frequency();
            fitGroup(axis, y, group, bySize, maxOmega);
            if (exact(bySize, group.length, trend)) return;
        }
    }

    private static boolean exact(Fit[] bySize, int size, Fit trend) {
        return bySize[size] != null && bySize[size].sse() <= trend.sse() * 1e-24;
    }

    private static void fitGroup(Axis axis, double[] y, double[] seed, Fit[] bySize, double maxOmega) {
        Arrays.sort(seed);
        if (seed[0] <= 0 || seed[seed.length - 1] >= maxOmega) return;
        Fit current = ResidualSpectrumSearch.fitAt(axis.z(), y, seed);
        for (int step = 0; step < 24; step++) {
            double[] delta = current.frequencyStep(axis.z());
            Fit next = improve(axis.z(), y, seed, current, delta, maxOmega);
            if (next == null) break;
            current = next;
        }
        int count = seed.length;
        if (bySize[count] == null || current.sse() < bySize[count].sse()) bySize[count] = current;
    }

    private static Fit improve(double[] z, double[] y, double[] seed, Fit current, double[] delta, double maxOmega) {
        double largest = Arrays.stream(delta).map(Math::abs).max().orElse(0);
        if (!(largest > 1e-13) || !Double.isFinite(largest)) return null;
        double scale = Math.min(1, .5 * Math.PI / largest);
        for (int line = 0; line < 7; line++, scale *= .5) {
            double[] next = current.omega().clone();
            boolean feasible = true;
            for (int j = 0; j < next.length; j++) {
                next[j] += scale * delta[j];
                if (next[j] < Math.PI / 4 || next[j] >= maxOmega || Math.abs(next[j] - seed[j]) > Math.PI
                        || (j > 0 && next[j] - next[j - 1] < .05 * Math.PI)) feasible = false;
            }
            if (!feasible) continue;
            Fit proposal = ResidualSpectrumSearch.fitAt(z, y, next);
            if (proposal.sse() < current.sse()) return proposal;
        }
        return null;
    }
}
