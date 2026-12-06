package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Sequential residual periodograms followed by joint frequency and linear-coefficient refinement. */
final class ResidualSpectrumSearch {
    private ResidualSpectrumSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, false);
    }

    static List<EquationModel> fit(double[][] x, double[] y, boolean dynamics) {
        if (y.length < 48 || x[0].length > 4) return List.of();
        double scale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (scale == 0) return List.of();
        double[] response = Arrays.stream(y).map(v -> v / scale).toArray();
        var models = new ArrayList<EquationModel>();
        for (int axis = 0; axis < x[0].length; axis++) {
            Axis coordinate = Axis.from(x, axis);
            if (coordinate != null) search(coordinate, response, scale, models, dynamics);
        }
        return List.copyOf(models);
    }

    record Axis(int index, double min, double max, double origin, double scale, double[] z, double[][] column,
                        double minOmega, double maxOmega) {
        static Axis from(double[][] x, int index) {
            double[] values = Arrays.stream(x).mapToDouble(row -> row[index]).toArray();
            double min = Arrays.stream(values).min().orElseThrow();
            double max = Arrays.stream(values).max().orElseThrow();
            double origin = min * 0.5 + max * 0.5;
            double scale = Math.max(max - origin, origin - min);
            if (!(scale > 0) || !Double.isFinite(scale)) return null;
            double[] z = Arrays.stream(values).map(v -> (v - origin) / scale).toArray();
            long distinct = Arrays.stream(z).distinct().count();
            if (distinct < 24) return null;
            double[][] column = Arrays.stream(z).mapToObj(v -> new double[] {v}).toArray(double[][]::new);
            return new Axis(index, min, max, origin, scale, z, column, 1.5 * Math.PI, Math.PI * Math.min(16, distinct / 4.0));
        }

        boolean resolved(double[] frequencies) {
            for (double frequency : frequencies) {
                if (!(frequency >= minOmega && frequency <= maxOmega)) return false;
            }
            return frequencies.length < 2 || Math.abs(frequencies[0] - frequencies[1]) >= Math.PI;
        }
    }

    private static void search(Axis axis, double[] y, double scale, List<EquationModel> models, boolean dynamics) {
        Fit current = fitAt(axis.z, y, new double[0]);
        Fit trend = current;
        Fit stationary = null;
        double mean = Arrays.stream(y).average().orElseThrow();
        double variation = Arrays.stream(y).map(v -> (v - mean) * (v - mean)).sum();
        // Charge for a frequency, two amplitudes, and the scan over 64 possible peaks.
        double minGain = -Math.expm1(-(3 * Math.log(y.length) + 2 * Math.log(64.0)) / y.length);
        for (int count = 1; count <= 2 && current.sse > 1e-22 * variation; count++) {
            double[] frequencies = Arrays.copyOf(current.omega, count);
            frequencies[count - 1] = HarmonicFrequencySearch.estimate(axis.column, current.residual, 0);
            if (!axis.resolved(frequencies)) break;
            Fit next = refine(axis, y, frequencies);
            if (!(next.sse < (1 - minGain) * current.sse)) break;
            EquationModel candidate = next.model(axis, scale);
            if (candidate == null) break;
            models.add(candidate);
            if (count == 1) stationary = next;
            current = next;
        }
        if (dynamics && trend.sse > 1e-22 * variation) {
            DynamicHarmonicSearch.extend(axis, y, scale, trend, stationary, stationary == null ? trend.sse : stationary.sse, current, models);
            if (current.sse > 1e-22 * trend.sse) searchHigherBand(axis, y, scale, trend, current, models);
        }
    }

    private static void searchHigherBand(Axis axis, double[] y, double scale, Fit trend, Fit previous,
                                         List<EquationModel> models) {
        var peak = HighFrequencySearch.estimate(axis.z, trend.residual);
        if (peak == null) return;
        var band = new Axis(axis.index, axis.min, axis.max, axis.origin, axis.scale, axis.z, axis.column,
                axis.maxOmega, peak.maxOmega());
        Fit stationary = refine(band, y, new double[] {peak.omega()});
        // Charge for the additional band before retaining a high stationary wave alongside the lower ones.
        double scanPenalty = Math.exp(-(3 * Math.log(y.length) + 2 * Math.log(4 * band.maxOmega / Math.PI)) / y.length);
        if (!(stationary.sse < trend.sse * scanPenalty)) return;
        if (stationary.sse < previous.sse) {
            EquationModel candidate = stationary.model(band, scale);
            if (candidate != null) models.add(candidate);
        }
        Fit simpler = stationary.sse < previous.sse ? stationary : previous;
        DynamicHarmonicSearch.extend(band, y, scale, trend, stationary, simpler.sse, simpler, models);
    }

    static Fit refine(Axis axis, double[] y, double[] frequencies) {
        Fit best = fitAt(axis.z, y, frequencies);
        for (int step = 0; step < 12; step++) {
            double[] delta = best.frequencyStep(axis.z);
            double[] next = best.omega.clone();
            // Keep each update inside the neighborhood of its detected peak.
            for (int j = 0; j < next.length; j++) next[j] += Math.clamp(delta[j], -0.5, 0.5);
            if (!axis.resolved(next)) break;
            Fit proposal = fitAt(axis.z, y, next);
            if (!(proposal.sse < best.sse)) break;
            best = proposal;
        }
        return best;
    }

    private static double[][] columns(double[] z, double[] omega) {
        double[][] terms = new double[2 + 2 * omega.length][z.length];
        for (int i = 0; i < z.length; i++) {
            terms[0][i] = z[i];
            terms[1][i] = z[i] * z[i];
            for (int j = 0; j < omega.length; j++) {
                double phase = omega[j] * z[i];
                terms[2 + 2 * j][i] = Math.sin(phase);
                terms[3 + 2 * j][i] = Math.cos(phase);
            }
        }
        return terms;
    }

    record Fit(double[] omega, double[] slopes, double intercept, double[] residual, double sse) {
        double[] frequencyStep(double[] z) {
            double[][] terms = columns(z, omega);
            int linear = terms.length;
            terms = Arrays.copyOf(terms, linear + omega.length);
            for (int j = 0; j < omega.length; j++) {
                int sine = 2 + 2 * j;
                double[] derivative = new double[z.length];
                for (int i = 0; i < z.length; i++) {
                    derivative[i] = z[i] * (slopes[sine] * terms[sine + 1][i] - slopes[sine + 1] * terms[sine][i]);
                }
                terms[linear + j] = derivative;
            }
            double[] adjustment = CenteredLeastSquares.solve(terms, residual.clone());
            return Arrays.copyOfRange(adjustment, linear, adjustment.length);
        }

        EquationModel model(Axis axis, double responseScale) {
            return model(axis, responseScale, omega.length == 1 ? "spectral_trend" : "spectral_two_frequency");
        }

        EquationModel model(Axis axis, double responseScale, String family) {
            double[] b = Arrays.stream(slopes).map(v -> v * responseScale).toArray();
            double constant = intercept * responseScale;
            double[] frequencies = omega;
            int feature = axis.index;
            double origin = axis.origin;
            double scale = axis.scale;
            if (!Double.isFinite(constant) || !Arrays.stream(b).allMatch(Double::isFinite)) return null;
            var angular = Arrays.stream(frequencies).map(v -> v / scale).boxed().toList();
            if (!angular.stream().allMatch(v -> v > 0 && Double.isFinite(v))) return null;
            var tones = new ArrayList<SignalComponent.Tone>();
            for (int j = 0; j < omega.length; j++) {
                double sine = b[2 + 2 * j], cosine = b[3 + 2 * j];
                double amplitude = Math.hypot(sine, cosine);
                if (!Double.isFinite(amplitude)) return null;
                tones.add(new SignalComponent.Tone(angular.get(j), amplitude, Math.atan2(-sine, cosine), origin));
            }
            String z = "((x" + axis.index + "-(" + axis.origin + "))/" + axis.scale + ")";
            var expression = new StringBuilder().append(constant).append("+(").append(b[0]).append(")*").append(z)
                    .append("+(").append(b[1]).append(")*").append(z).append("**2");
            for (int j = 0; j < omega.length; j++) {
                String angle = "(" + omega[j] + "*" + z + ")";
                expression.append("+(").append(b[2 + 2 * j]).append(")*sin(").append(angle).append(")")
                        .append("+(").append(b[3 + 2 * j]).append(")*cos(").append(angle).append(")");
            }
            var coordinate = ScientificFormula.normalizedInput(feature, origin, scale);
            var predictor = coordinate.quadraticTrend(constant, b[0], b[1]);
            for (int j = 0; j < frequencies.length; j++) {
                var phase = ScientificFormula.literal(frequencies[j]).multiply(coordinate);
                var sine = ScientificFormula.literal(b[2 + 2 * j]).multiply(phase.sin());
                var cosine = ScientificFormula.literal(b[3 + 2 * j]).multiply(phase.cos());
                predictor = predictor.add(sine.add(cosine));
            }
            // The existing native loop already shares the coordinate and each tone's phase.
            predictor = predictor.withDirectEvaluator(row -> {
                double t = (row[feature] - origin) / scale;
                double value = constant + b[0] * t + b[1] * t * t;
                for (int j = 0; j < frequencies.length; j++) {
                    double phase = frequencies[j] * t;
                    value += b[2 + 2 * j] * Math.sin(phase) + b[3 + 2 * j] * Math.cos(phase);
                }
                return value;
            }, 7 + 7 * frequencies.length);
            return new EquationModel(family,
                    expression.toString(), 10 + 12 * omega.length, 3 + 3 * omega.length, predictor, new SignalComponent.Periodic(feature, axis.min, axis.max, angular), tones);
        }
    }

    static Fit fitAt(double[] z, double[] y, double[] frequencies) {
        return profile(columns(z, frequencies), y, frequencies);
    }

    static Fit profile(double[][] terms, double[] y, double[] frequencies) {
        double[][] work = Arrays.stream(terms).map(double[]::clone).toArray(double[][]::new);
        double[] slopes = CenteredLeastSquares.solve(work, y.clone());
        double[] residual = y.clone();
        for (int j = 0; j < slopes.length; j++) {
            for (int i = 0; i < y.length; i++) residual[i] -= slopes[j] * terms[j][i];
        }
        double intercept = Arrays.stream(residual).average().orElseThrow();
        for (int i = 0; i < residual.length; i++) residual[i] -= intercept;
        return new Fit(frequencies, slopes, intercept, residual, Arrays.stream(residual).map(v -> v * v).sum());
    }
}
