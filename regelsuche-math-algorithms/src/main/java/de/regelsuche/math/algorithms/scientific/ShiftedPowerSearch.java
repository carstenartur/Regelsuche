package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Profiles a single continuous origin in a product of powers using only fitting observations. */
final class ShiftedPowerSearch {
    private static final int MAX_FEATURES = 8;
    private static final int MAX_PROFILE_ROWS = 96;
    private static final int REFINEMENTS = 35;
    // Origin relative to the centre and half-range of the measured input, independent of units.
    private static final double[] GRID = {-64, -12, -3, -1.25, -1.01, -.75, -.5, -.25,
            0, .25, .5, .75, 1.01, 1.25, 3, 12, 64};
    private static final double GOLDEN = (Math.sqrt(5) - 1) / 2;

    private ShiftedPowerSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (x[0].length > MAX_FEATURES) return List.of();
        var candidates = new ArrayList<EquationModel>();
        for (int feature = 0; feature < x[0].length; feature++) {
            Profile profile = Profile.of(x, y, feature);
            if (profile == null) continue;
            double origin = profile.bestOrigin();
            double shift = -(profile.center + profile.halfRange * origin);
            if (!Double.isFinite(shift) || shift == 0) continue;
            candidates.addAll(PowerProductSearch.fitShifted(x, y, feature, shift));
        }
        return List.copyOf(candidates);
    }

    private record Profile(double center, double halfRange, double[] coordinate, double[][] nuisance, double[] response) {
        static Profile of(double[][] x, double[] y, int feature) {
            double minimum = Double.POSITIVE_INFINITY;
            double maximum = Double.NEGATIVE_INFINITY;
            for (double[] row : x) {
                minimum = Math.min(minimum, row[feature]);
                maximum = Math.max(maximum, row[feature]);
            }
            double half = maximum * .5 - minimum * .5;
            if (!(half > 0)) return null;
            double center = minimum * .5 + maximum * .5;
            int samples = Math.min(MAX_PROFILE_ROWS, x.length);
            double[] coords = new double[samples];
            double[] response = new double[samples];
            double[][] nuisance = new double[x[0].length - 1][samples];
            int count = 0;
            for (int i = 0; i < samples; i++) {
                int row = (int) ((long) i * (x.length - 1) / (samples - 1));
                if (y[row] == 0) continue;
                int j = 0;
                for (int c = 0; c < x[row].length; c++) {
                    if (c == feature) continue;
                    if (x[row][c] == 0) break;
                    nuisance[j++][count] = Math.log(Math.abs(x[row][c]));
                }
                if (j < nuisance.length) continue;
                coords[count] = (x[row][feature] - center) / half;
                response[count] = Math.log(Math.abs(y[row]));
                count++;
            }
            if (count < Math.max(8, nuisance.length + 4)) return null;
            response = Arrays.copyOf(response, count);
            subtractMean(response);
            for (int j = 0; j < nuisance.length; j++) {
                nuisance[j] = Arrays.copyOf(nuisance[j], count);
                subtractMean(nuisance[j]);
            }
            return new Profile(center, half, Arrays.copyOf(coords, count), nuisance, response);
        }

        /** Nuisance powers and the response scale are refitted for every trial origin. */
        double loss(double origin) {
            double[] shifted = new double[coordinate.length];
            for (int r = 0; r < shifted.length; r++) {
                shifted[r] = Math.log(Math.abs(coordinate[r] - origin));
                if (!Double.isFinite(shifted[r])) return Double.POSITIVE_INFINITY;
            }
            subtractMean(shifted);
            double[][] design = new double[nuisance.length + 1][];
            for (int j = 0; j < nuisance.length; j++) design[j] = nuisance[j].clone();
            design[nuisance.length] = shifted.clone();
            double[] slopes = CenteredLeastSquares.solve(design, response.clone());
            double loss = 0;
            for (int r = 0; r < response.length; r++) {
                double residual = response[r] - slopes[nuisance.length] * shifted[r];
                for (int j = 0; j < nuisance.length; j++) residual -= slopes[j] * nuisance[j][r];
                loss += residual * residual;
            }
            return Double.isFinite(loss) ? loss : Double.POSITIVE_INFINITY;
        }

        double bestOrigin() {
            int best = 0;
            double score = Double.POSITIVE_INFINITY;
            for (int i = 0; i < GRID.length; i++) {
                double error = loss(GRID[i]);
                if (error < score) {
                    best = i;
                    score = error;
                }
            }
            if (!Double.isFinite(score)) return Double.NaN;
            double low = GRID[Math.max(0, best - 1)];
            double high = GRID[Math.min(GRID.length - 1, best + 1)];
            double a = high - GOLDEN * (high - low);
            double b = low + GOLDEN * (high - low);
            double fa = loss(a);
            double fb = loss(b);
            for (int i = 0; i < REFINEMENTS; i++) {
                if (fa <= fb) {
                    high = b;
                    b = a;
                    fb = fa;
                    a = high - GOLDEN * (high - low);
                    fa = loss(a);
                } else {
                    low = a;
                    a = b;
                    fa = fb;
                    b = low + GOLDEN * (high - low);
                    fb = loss(b);
                }
            }
            if (score <= Math.min(fa, fb)) return GRID[best];
            return fa < fb ? a : b;
        }
    }

    private static void subtractMean(double[] values) {
        double origin = values[0];
        double sum = 0;
        for (double value : values) sum += value - origin;
        double centeredMean = sum / values.length;
        for (int i = 0; i < values.length; i++) values[i] = (values[i] - origin) - centeredMean;
    }
}
