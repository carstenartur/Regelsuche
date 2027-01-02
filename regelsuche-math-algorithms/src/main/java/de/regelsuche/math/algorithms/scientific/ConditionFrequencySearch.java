package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/** Infer a single common oscillator with an unknown frequency law from controlled experiments. */
final class ConditionFrequencySearch {
    private static final int MIN_CONDITIONS = 6;
    private static final int MIN_DISTINCT_TIMES = 24;
    private static final int MAX_TIMES_PER_RUN = 512;

    private ConditionFrequencySearch() {}

    record Design(int axis, long[] conditions) {}

    private static final class Series {
        private final double[] first;
        private int rows;

        Series(double[] first) { this.first = first; }
    }

    /** Uses only predictors and series membership. Replicate settings must stay in the same fold. */
    static Design design(double[][] x, long[] series) {
        int width = x[0].length;
        if (width < 2 || width > 4) return null;
        Map<Long, Series> first = new LinkedHashMap<>();
        int time = -1;
        for (int i = 0; i < x.length; i++) {
            var run = first.get(series[i]);
            if (run == null) {
                run = new Series(x[i]);
                first.put(series[i], run);
            }
            run.rows++;
            for (int j = 0; j < width; j++) {
                if (x[i][j] == run.first[j]) continue;
                if (time >= 0 && time != j) return null;
                time = j;
            }
        }
        if (time < 0 || first.values().stream().filter(run -> run.rows >= MIN_DISTINCT_TIMES)
                .limit(MIN_CONDITIONS).count() < MIN_CONDITIONS) return null;
        Map<List<Double>, Long> bySetting = new HashMap<>();
        Map<Long, Long> bySeries = new HashMap<>();
        for (var seriesStart : first.entrySet()) {
            List<Double> controls = new ArrayList<>(width - 1);
            for (int j = 0; j < width; j++) {
                double value = seriesStart.getValue().first[j];
                if (j != time) controls.add(value == 0 ? 0.0 : value);
            }
            long condition = bySetting.computeIfAbsent(controls, ignored -> (long) bySetting.size());
            bySeries.put(seriesStart.getKey(), condition);
        }
        if (bySetting.size() < MIN_CONDITIONS) return null;
        return new Design(time, Arrays.stream(series).map(bySeries::get).toArray());
    }

    private record Frequencies(double[][] settings, double[] radians) {
        Frequencies subset(int[] indices) {
            return new Frequencies(Arrays.stream(indices).mapToObj(i -> settings[i]).toArray(double[][]::new),
                    Arrays.stream(indices).mapToDouble(i -> radians[i]).toArray());
        }
    }

    private record Law(ScientificFormula formula, int terms) {}

    static List<EquationModel> fit(double[][] x, double[] y, long[] series, Design design) {
        var frequencies = observations(x, y, series, design);
        List<EquationModel> models = new ArrayList<>();
        for (Law law : laws(frequencies, design.axis())) {
            var wave = waveform(law, design.axis(), x, y);
            if (wave != null) models.add(wave);
        }
        return models;
    }

    static Optional<FrequencyLawResult> frequencyLaw(double[][] x, double[] y, long[] series, Design design) {
        var data = observations(x, y, series, design);
        // Split using all settings, including ones where a frequency could not be resolved.
        int[][] folds = ValidationDesign.split(data.settings);
        var train = data.subset(folds[0]);
        var interior = data.subset(folds[1]);
        var edge = data.subset(folds[2]);
        double baseline = Arrays.stream(train.radians).filter(Double::isFinite).average().orElse(Double.NaN);
        double baselineInterior = rmse(ScientificFormula.literal(baseline), interior);
        double baselineEdge = rmse(ScientificFormula.literal(baseline), edge);
        if (!Double.isFinite(baselineInterior) || !Double.isFinite(baselineEdge)) return Optional.empty();
        int fitted = (int) Arrays.stream(train.radians).filter(Double::isFinite).count();
        FrequencyLawResult best = null;
        double bestError = Double.POSITIVE_INFINITY;
        for (var law : laws(train, design.axis())) {
            var frequency = law.formula.abs();
            double interiorError = rmse(frequency, interior);
            double edgeError = rmse(frequency, edge);
            double error = Math.max(interiorError, edgeError);
            if (interiorError < baselineInterior && edgeError < baselineEdge && error < bestError) {
                var model = new EquationModel("condition_angular_frequency", frequency.expression(),
                        frequency.boundedOperationCount() + 1, law.terms + 1, frequency);
                best = new FrequencyLawResult(model, design.axis(), fitted, interior.radians.length, edge.radians.length,
                        interiorError, edgeError, baselineInterior, baselineEdge);
                bestError = error;
            }
        }
        return Optional.ofNullable(best);
    }

    private static double rmse(ScientificFormula model, Frequencies data) {
        double squared = 0;
        for (int i = 0; i < data.radians.length; i++) {
            double difference = model.applyAsDouble(data.settings[i]) - data.radians[i];
            squared += difference * difference;
        }
        return Math.sqrt(squared / data.radians.length);
    }

    /** Estimate each run separately so repeating an experiment at a different phase cannot cancel its tone. */
    private static Frequencies observations(double[][] x, double[] y, long[] series, Design design) {
        Map<Long, List<Integer>> runs = new LinkedHashMap<>();
        for (int i = 0; i < series.length; i++) runs.computeIfAbsent(series[i], ignored -> new ArrayList<>()).add(i);
        Map<Long, double[]> byCondition = new LinkedHashMap<>();
        Map<Long, List<Double>> resolved = new HashMap<>();
        for (var rows : runs.values()) {
            int first = rows.getFirst();
            long condition = design.conditions[first];
            byCondition.computeIfAbsent(condition, ignored -> {
                double[] settings = x[first].clone();
                settings[design.axis] = 0;
                return settings;
            });
            if (rows.size() < MIN_DISTINCT_TIMES) continue;
            // Spread the spectral budget across the entire observed time interval of long runs.
            List<Integer> sample = rows;
            if (rows.size() > MAX_TIMES_PER_RUN) {
                rows.sort(Comparator.comparingDouble(i -> x[i][design.axis]));
                sample = new ArrayList<>(MAX_TIMES_PER_RUN);
                for (int i = 0; i < MAX_TIMES_PER_RUN; i++) {
                    int rank = (int) ((long) i * (rows.size() - 1) / (MAX_TIMES_PER_RUN - 1));
                    sample.add(rows.get(rank));
                }
            }
            double[][] times = sample.stream().map(i -> new double[]{x[i][design.axis]}).toArray(double[][]::new);
            double[] response = sample.stream().mapToDouble(i -> y[i]).toArray();
            double frequency = frequency(times, response);
            if (Double.isFinite(frequency)) resolved.computeIfAbsent(condition, ignored -> new ArrayList<>()).add(frequency);
        }
        double[] medians = new double[byCondition.size()];
        int i = 0;
        for (long condition : byCondition.keySet()) {
            List<Double> runsAtSetting = resolved.getOrDefault(condition, List.of());
            double[] values = runsAtSetting.stream().mapToDouble(Double::doubleValue).sorted().toArray();
            medians[i++] = values.length == 0 ? Double.NaN
                    : 0.5 * values[values.length / 2] + 0.5 * values[(values.length - 1) / 2];
        }
        return new Frequencies(byCondition.values().toArray(double[][]::new), medians);
    }

    private static List<Law> laws(Frequencies observations, int axis) {
        var resolved = IntStream.range(0, observations.radians.length)
                .filter(i -> Double.isFinite(observations.radians[i])).toArray();
        if (resolved.length < MIN_CONDITIONS || resolved.length * 2 < observations.radians.length) return List.of();
        var fit = observations.subset(resolved);
        var range = Arrays.stream(fit.radians).summaryStatistics();
        // Independently refined copies of a constant tone may differ by a few binary ulps.
        if (range.getMax() - range.getMin() <= 128 * Math.ulp(range.getMax())) return List.of();
        List<ScientificFormula> linear = new ArrayList<>();
        List<Law> result = new ArrayList<>();
        for (int j = 0; j < fit.settings[0].length; j++) {
            if (j == axis) continue;
            var a = ScientificFormula.input(j);
            linear.add(a);
            candidate(List.of(a), fit.settings, fit.radians, result);
            // Periods and angular frequencies often depend on inverse powers of a positive control.
            if (Arrays.stream(fit.settings).allMatch(row -> a.applyAsDouble(row) > 0)) {
                candidate(List.of(ScientificFormula.literal(1).divide(a.sqrt())), fit.settings, fit.radians, result);
            }
            for (int k = j; k < fit.settings[0].length; k++) {
                if (k != axis) candidate(List.of(a.multiply(ScientificFormula.input(k))), fit.settings, fit.radians, result);
            }
        }
        if (linear.size() == 3) {
            for (int i = 0; i < linear.size(); i++) {
                for (int j = i + 1; j < linear.size(); j++) {
                    candidate(List.of(linear.get(i), linear.get(j)), fit.settings, fit.radians, result);
                }
            }
        }
        if (linear.size() > 1) candidate(linear, fit.settings, fit.radians, result);
        return result;
    }

    private static double frequency(double[][] coordinates, double[] values) {
        var axis = ResidualSpectrumSearch.Axis.from(coordinates, 0);
        if (axis == null) return Double.NaN;
        double scale = Arrays.stream(values).map(Math::abs).max().orElseThrow();
        if (scale == 0) return Double.NaN;
        double[] scaled = Arrays.stream(values).map(v -> v / scale).toArray();
        var background = ResidualSpectrumSearch.fitAt(axis.z(), scaled, new double[0]);
        if (!JointSpectrum.repeatedOscillation(axis.z(), background.residual(), background.sse())) return Double.NaN;
        int intervals = JointSpectrum.latticeIntervals(axis.z());
        var peaks = JointSpectrum.peaks(axis.z(), background.residual(), intervals);
        if (peaks.isEmpty()) return Double.NaN;
        double upper = JointSpectrum.maximumFrequency(values.length, intervals);
        var range = new ResidualSpectrumSearch.Axis(axis.index(), axis.min(), axis.max(), axis.origin(),
                axis.scale(), axis.z(), axis.column(), 1.25 * Math.PI, upper);
        var fit = ResidualSpectrumSearch.refine(range, scaled, new double[]{peaks.getFirst().frequency()});
        // A carrier must account for most residual variation beyond a quadratic trend.
        if (!(fit.sse() < 0.5 * background.sse())) return Double.NaN;
        return fit.omega()[0] / axis.scale();
    }

    private static void candidate(List<ScientificFormula> basis, double[][] settings, double[] measured,
                                  List<Law> laws) {
        double[][] columns = new double[basis.size()][settings.length];
        for (int j = 0; j < basis.size(); j++) {
            for (int i = 0; i < settings.length; i++) columns[j][i] = basis.get(j).applyAsDouble(settings[i]);
        }
        var coefficients = signedFit(columns, measured);
        if (coefficients == null) return;
        var law = ScientificFormula.literal(coefficients.intercept());
        for (int j = 0; j < basis.size(); j++) {
            law = law.add(ScientificFormula.literal(coefficients.slopes()[j]).multiply(basis.get(j)));
        }
        laws.add(new Law(law, basis.size()));
    }

    private static EquationModel waveform(Law frequency, int axis, double[][] x, double[] y) {
        var angle = ScientificFormula.input(axis).multiply(frequency.formula);
        double[][] wave = new double[2][x.length];
        for (int i = 0; i < x.length; i++) {
            double argument = angle.applyAsDouble(x[i]);
            wave[0][i] = Math.cos(argument);
            wave[1][i] = Math.sin(argument);
        }
        double scale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (scale == 0) return null;
        double[] scaled = Arrays.stream(y).map(v -> v / scale).toArray();
        var fit = ResidualSpectrumSearch.profile(wave, scaled, new double[0]);
        double mean = Arrays.stream(scaled).average().orElseThrow();
        double variation = Arrays.stream(scaled).map(v -> (v - mean) * (v - mean)).sum();
        if (!(fit.sse() < 0.25 * variation)) return null;
        double offset = fit.intercept() * scale;
        double cosine = fit.slopes()[0] * scale;
        double sine = fit.slopes()[1] * scale;
        if (!Double.isFinite(offset) || !Double.isFinite(cosine) || !Double.isFinite(sine)) return null;
        var expression = ScientificFormula.literal(offset)
                .add(ScientificFormula.literal(cosine).multiply(angle.cos()))
                .add(ScientificFormula.literal(sine).multiply(angle.sin()));
        return new EquationModel("condition_frequency", expression.expression(), expression.boundedOperationCount() + 1,
                4 + frequency.terms, expression);
    }

    /**
     * A real oscillation reveals the magnitude of its frequency. Fit signed affine laws by
     * assigning orientations to a spanning set of settings; reversing every sign is equivalent
     * after the common sine/cosine fit. Refit each orientation using all frequency estimates.
     */
    private static ResidualSpectrumSearch.Fit signedFit(double[][] columns, double[] measured) {
        int[] anchors = spanningRows(columns);
        if (anchors.length == 0) return null;
        double mean = Arrays.stream(measured).average().orElseThrow();
        double variation = Arrays.stream(measured).map(v -> (v - mean) * (v - mean)).sum();
        double bestLoss = 0.25 * variation;
        ResidualSpectrumSearch.Fit best = null;
        double[][] design = Arrays.stream(columns)
                .map(c -> Arrays.stream(anchors).mapToDouble(i -> c[i]).toArray()).toArray(double[][]::new);
        for (int signs = 0; signs < 1 << (anchors.length - 1); signs++) {
            double[] target = new double[anchors.length];
            for (int j = 0; j < anchors.length; j++) {
                target[j] = (signs & (1 << j)) == 0 ? measured[anchors[j]] : -measured[anchors[j]];
            }
            var seed = ResidualSpectrumSearch.profile(design, target, new double[0]);
            double[] oriented = measured.clone();
            for (int i = 0; i < measured.length; i++) {
                double prediction = seed.intercept();
                for (int j = 0; j < columns.length; j++) prediction += seed.slopes()[j] * columns[j][i];
                oriented[i] = Math.copySign(measured[i], prediction);
            }
            var fit = ResidualSpectrumSearch.profile(columns, oriented, new double[0]);
            if (fit.sse() < bestLoss) {
                bestLoss = fit.sse();
                best = fit;
            }
        }
        return best;
    }

    /** Pivoted Gram-Schmidt selects independent, separated conditions in scaled coordinates. */
    private static int[] spanningRows(double[][] columns) {
        int terms = columns.length + 1;
        double[][] residual = new double[columns[0].length][terms];
        for (double[] row : residual) row[0] = 1;
        for (int j = 0; j < columns.length; j++) {
            double scale = Arrays.stream(columns[j]).map(Math::abs).max().orElseThrow();
            if (!(scale > 0) || !Double.isFinite(scale)) return new int[0];
            for (int i = 0; i < residual.length; i++) residual[i][j + 1] = columns[j][i] / scale;
        }
        int[] anchors = new int[terms];
        for (int j = 0; j < terms; j++) {
            int pivot = 0;
            double norm = 0;
            for (int i = 0; i < residual.length; i++) {
                double size = dot(residual[i], residual[i]);
                if (size > norm) {
                    pivot = i;
                    norm = size;
                }
            }
            if (!(norm > 1e-20)) return new int[0];
            anchors[j] = pivot;
            double[] direction = residual[pivot].clone();
            for (double[] row : residual) {
                double projection = dot(row, direction) / norm;
                for (int k = 0; k < terms; k++) row[k] -= direction[k] * projection;
            }
        }
        return anchors;
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int j = 0; j < a.length; j++) sum += a[j] * b[j];
        return sum;
    }
}
