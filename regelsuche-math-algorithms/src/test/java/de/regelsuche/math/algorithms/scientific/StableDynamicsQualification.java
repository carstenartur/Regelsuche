package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.numeric.RootMeanSquareError;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Executable development protocol frozen in 9b31c52; no external benchmark data are loaded. */
public final class StableDynamicsQualification {
    private StableDynamicsQualification() {}

    private static final long[] SEEDS = {8451193, 8451209, 8451223, 8451239};
    private static final String[] FAMILIES = {"linear_complex", "linear_real", "cubic_input",
            "tanh_input", "wiener_mismatch", "implicit_feedback"};
    private static final ScientificFormula U = ScientificFormula.input(0);
    private static final List<List<ScientificFormula>> BASES = List.of(
            List.of(ScientificFormula.literal(1), U),
            List.of(ScientificFormula.literal(1), U, U.multiply(U), U.multiply(U).multiply(U)),
            List.of(ScientificFormula.literal(1), U, U.tanh()));
    private static final List<PolynomialFeedback.Shape> FEEDBACK = List.of(
            new PolynomialFeedback.Shape(2, 0, 1, false),
            new PolynomialFeedback.Shape(2, 1, 1, false),
            new PolynomialFeedback.Shape(2, 0, 3, false),
            new PolynomialFeedback.Shape(2, 0, 1, true),
            new PolynomialFeedback.Shape(2, 1, 3, true));
    private static final StableSecondOrderDynamics.Limits LIMITS =
            new StableSecondOrderDynamics.Limits(8192, 200_000, 1_000_000);

    private record Data(double[] trainingInput, double[] trainingOutput,
                        double[] validationInput, double[] validationOutput, double[] cleanValidation) {}

    private record Row(String family, long seed, double noise, String method, int candidate,
                       String initialization, String status, double trainingRmse, double validationRmse,
                       double cleanRmse, double poleRadius, StableSecondOrderDynamics.Work fitting,
                       StableSecondOrderDynamics.Work history, StableSecondOrderDynamics.Work forecast,
                       int baselineQrRows, int baselineQrColumns, int baselineSimulationSamples) {
        String csv(boolean selected) {
            return String.join(",", family, Long.toString(seed), Double.toString(noise), method,
                    Integer.toString(candidate), initialization, status, Double.toString(trainingRmse),
                    Double.toString(validationRmse), Double.toString(cleanRmse), Double.toString(poleRadius),
                    work(fitting, 0), work(fitting, 1), work(fitting, 2), work(fitting, 3), work(fitting, 4),
                    work(history, 1), work(history, 2), work(forecast, 2),
                    baselineQrRows < 0 ? "" : Integer.toString(baselineQrRows),
                    baselineQrColumns < 0 ? "" : Integer.toString(baselineQrColumns),
                    baselineSimulationSamples < 0 ? "" : Integer.toString(baselineSimulationSamples),
                    Boolean.toString(selected));
        }

        private static String work(StableSecondOrderDynamics.Work value, int field) {
            if (value == null) return "";
            return switch (field) {
                case 0 -> Integer.toString(value.denominatorEvaluations());
                case 1 -> Integer.toString(value.qrSolves());
                case 2 -> Long.toString(value.reserved());
                case 3 -> Long.toString(value.formulaEvaluations());
                case 4 -> Long.toString(value.filterSteps());
                default -> throw new IllegalArgumentException("unknown work field");
            };
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("expected output directory");
        Path directory = Path.of(args[0]);
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("runtime.txt"), "protocol_commit=9b31c52\njava="
                + System.getProperty("java.runtime.version") + "\nseeds=" + Arrays.toString(SEEDS)
                + "\nmethod=synthetic development train/validation only\n", StandardCharsets.UTF_8);
        try (BufferedWriter writer = Files.newBufferedWriter(directory.resolve("candidates.csv"), StandardCharsets.UTF_8)) {
            writer.write("family,seed,noise,method,candidate,initialization,status,training_rmse,validation_rmse,clean_rmse,"
                    + "pole_radius,fit_denominator_evaluations,fit_qr_solves,fit_reserved_work,fit_formula_evaluations,"
                    + "fit_filter_steps,history_qr_solves,history_reserved_work,forecast_reserved_work,"
                    + "baseline_qr_rows,baseline_qr_columns,baseline_simulation_samples,selected\n");
            for (int family = 0; family < FAMILIES.length; family++) {
                for (long seed : SEEDS) {
                    for (double noise : new double[]{0, .02}) {
                        List<Row> rows = runCase(family, seed, noise);
                        Row bestStable = winner(rows, "stable_best"), bestBaseline = winner(rows, "feedback");
                        Row bestInitial = winner(rows, "stable_initial");
                        for (Row row : rows) {
                            writer.write(row.csv(row == bestStable || row == bestBaseline || row == bestInitial));
                            writer.newLine();
                        }
                        writer.flush();
                        System.out.printf(Locale.ROOT, "%s seed=%d noise=%.2f feedback=%g stable=%g%n",
                                FAMILIES[family], seed, noise, error(bestBaseline), error(bestStable));
                    }
                }
            }
        }
    }

    private static Row winner(List<Row> rows, String method) {
        Row selected = null;
        for (Row row : rows) {
            if (!row.method.equals(method) || !(row.initialization.equals("history")
                    || row.initialization.equals("prefix")) || !Double.isFinite(row.validationRmse)) continue;
            if (selected == null || row.validationRmse < selected.validationRmse) selected = row;
        }
        return selected;
    }

    private static double error(Row row) { return row == null ? Double.POSITIVE_INFINITY : row.validationRmse; }

    private static List<Row> runCase(int family, long seed, double noise) {
        Data data = generate(family, seed, noise);
        var rows = new ArrayList<Row>();
        for (int candidate = 0; candidate < FEEDBACK.size(); candidate++) {
            PolynomialFeedback.Shape shape = FEEDBACK.get(candidate);
            var fitted = PolynomialFeedback.fit(data.trainingInput, data.trainingOutput, shape);
            double training = Double.POSITIVE_INFINITY, observed = Double.POSITIVE_INFINITY, clean = Double.POSITIVE_INFINITY;
            if (fitted.isPresent()) {
                var model = fitted.orElseThrow();
                training = rmse(model.simulate(data.trainingInput, Arrays.copyOf(data.trainingOutput, shape.history())),
                        data.trainingOutput, shape.history());
                double[] prediction = model.simulate(data.validationInput, Arrays.copyOf(data.validationOutput, 64));
                observed = rmse(prediction, data.validationOutput, 64);
                clean = rmse(prediction, data.cleanValidation, 64);
            }
            rows.add(new Row(FAMILIES[family], seed, noise, "feedback", candidate, "prefix",
                    fitted.isPresent() ? (Double.isFinite(observed) ? "FITTED" : "NON_FINITE_ROLLOUT") : "NO_IDENTIFIABLE_FIT",
                    training, observed, clean, Double.NaN, null, null, null,
                    512 - shape.history(), shape.size(), fitted.isPresent() ? 512 - shape.history() + 256 : 0));
        }
        for (int candidate = 0; candidate < BASES.size(); candidate++) {
            var configuration = new StableSecondOrderDynamics.Configuration(BASES.get(candidate), LIMITS, 64, .999, 1e-8);
            var fit = StableSecondOrderDynamics.fit(data.trainingInput, data.trainingOutput, configuration);
            appendStable(rows, data, family, seed, noise, candidate, "stable_best", "history",
                    fit.estimate().orElse(null), fit.status().name(), fit.work());
            appendStable(rows, data, family, seed, noise, candidate, "stable_best", "last2",
                    fit.estimate().orElse(null), fit.status().name(), fit.work());
            appendStable(rows, data, family, seed, noise, candidate, "stable_best", "zero",
                    fit.estimate().orElse(null), fit.status().name(), fit.work());
            appendStable(rows, data, family, seed, noise, candidate, "stable_initial", "history",
                    fit.initialEstimate().orElse(null), "INITIAL_EVALUATION", fit.initialWork().orElse(null));
        }
        return rows;
    }

    private static void appendStable(List<Row> rows, Data data, int family, long seed, double noise, int candidate,
                                     String method, String initialization, StableSecondOrderDynamics.Estimate estimate,
                                     String fittingStatus, StableSecondOrderDynamics.Work fitting) {
        double observed = Double.POSITIVE_INFINITY, clean = Double.POSITIVE_INFINITY;
        StableSecondOrderDynamics.Work historyWork = null, forecastWork = null;
        String status = fittingStatus;
        if (estimate != null) {
            var model = estimate.model();
            StableSecondOrderDynamics.State state;
            if (initialization.equals("history")) {
                var history = model.initialize(Arrays.copyOf(data.validationInput, 64),
                        Arrays.copyOf(data.validationOutput, 64), LIMITS);
                historyWork = history.work();
                state = history.state().orElse(null);
                if (state == null) status += "_INIT_" + history.status();
            } else if (initialization.equals("last2")) {
                state = model.stateFromPreviousOutputs(data.validationOutput[63], data.validationOutput[62]);
            } else {
                state = StableSecondOrderDynamics.State.zero();
            }
            if (state != null) {
                var forecast = model.simulate(Arrays.copyOfRange(data.validationInput, 64, 320), state, LIMITS);
                forecastWork = forecast.work();
                if (forecast.rollout().isPresent()) {
                    double[] prediction = forecast.rollout().orElseThrow().outputs();
                    observed = rmse(prediction, Arrays.copyOfRange(data.validationOutput, 64, 320), 0);
                    clean = rmse(prediction, Arrays.copyOfRange(data.cleanValidation, 64, 320), 0);
                } else status += "_FORECAST_" + forecast.status();
            }
        }
        rows.add(new Row(FAMILIES[family], seed, noise, method, candidate, initialization, status,
                estimate == null ? Double.POSITIVE_INFINITY : estimate.trainingRmse(), observed, clean,
                estimate == null ? Double.NaN : estimate.model().denominator().poleRadius(),
                fitting, historyWork, forecastWork, -1, -1, -1));
    }

    private static Data generate(int family, long seed, double noise) {
        long trainingSeed = seed + 1_000_003L * family, validationSeed = trainingSeed ^ 0x5deece66dL;
        double[] trainU = inputs(512, trainingSeed), valU = inputs(320, validationSeed);
        double[] cleanTrain = response(family, trainU, .3, -.2);
        double[] cleanVal = response(family, valU, .7, -.4);
        double standardDeviation = standardDeviation(cleanTrain);
        return new Data(trainU, noisy(cleanTrain, noise * standardDeviation, trainingSeed + 17),
                valU, noisy(cleanVal, noise * standardDeviation, validationSeed + 17), cleanVal);
    }

    private static double[] inputs(int count, long seed) {
        var random = new Random(seed);
        double[] values = new double[count];
        for (int i = 0; i < count; i++) values[i] = 3 * random.nextDouble() - 1.5;
        return values;
    }

    private static double[] noisy(double[] clean, double sigma, long seed) {
        double[] output = clean.clone();
        var random = new Random(seed);
        for (int i = 0; i < output.length; i++) output[i] += sigma * random.nextGaussian();
        return output;
    }

    private static double[] response(int family, double[] input, double first, double second) {
        double radius = switch (family) { case 2 -> .975; case 3 -> .94; default -> .96; };
        double angle = switch (family) { case 2 -> .37; case 3 -> .25; default -> .28; };
        double a1 = family == 1 ? -1.2 : -2 * radius * Math.cos(angle);
        double a2 = family == 1 ? .85 * .35 : radius * radius;
        double[] output = new double[input.length];
        for (int i = 0; i < output.length; i++) {
            double u = input[i];
            if (family == 5) {
                double right = 1.65 * first - .81 * second + .2 * u;
                double y = right;
                for (int step = 0; step < 30; step++) y -= (y + .3 * y * y * y - right) / (1 + .9 * y * y);
                output[i] = y;
                second = first;
                first = y;
            } else {
                double drive = switch (family) {
                    case 0 -> .01 + .12 * u;
                    case 2 -> .08 * u + .16 * u * u * u;
                    case 3 -> .05 * u + .35 * Math.tanh(u);
                    default -> .15 * u;
                };
                double z = drive + first;
                first = -a1 * z + second;
                second = -a2 * z;
                output[i] = family == 4 ? Math.tanh(1.7 * z) : z;
            }
            if (!Double.isFinite(output[i])) throw new ArithmeticException("non-finite frozen generator");
        }
        return output;
    }

    private static double rmse(double[] prediction, double[] target, int start) {
        return RootMeanSquareError.compute(target, prediction, start);
    }

    private static double standardDeviation(double[] values) {
        double mean = Arrays.stream(values).average().orElseThrow(), squared = 0;
        for (double value : values) squared += (value - mean) * (value - mean);
        return Math.sqrt(squared / values.length);
    }
}
