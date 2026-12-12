package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.CancellationException;

/**
 * Optional output-error refinement of an existing finite-memory feedback model.
 * Every objective uses a free simulation after a fixed measured prefix. The
 * observations after that prefix enter the residual, never the feedback state.
 * This is a local optimizer, not a stability certificate or model-order search.
 */
public final class PolynomialFeedbackRefinement {
    private PolynomialFeedbackRefinement() {}

    /**
     * Work units count reserved simulated output samples and scalar recursive
     * sensitivity entries, including rejected objective attempts. QR arithmetic
     * is bounded by the sample, coefficient and Jacobian storage limits, and is
     * not included in this work count. Jacobian cells bound both the sensitivity
     * matrix and its damped QR copy together.
     */
    public record Options(int maximumIterations, int maximumEvaluations, int maximumSamples,
                          long maximumJacobianCells, long maximumWork,
                          double initialDamping, double convergenceTolerance) {
        public Options {
            if (maximumIterations < 1 || maximumIterations > 200
                    || maximumEvaluations < 1 || maximumEvaluations > 10_000
                    || maximumSamples < 2 || maximumSamples > 200_000
                    || maximumJacobianCells < 1 || maximumJacobianCells > 32_000_000
                    || maximumWork < 1 || maximumWork > 1_000_000_000
                    || !(initialDamping > 0) || initialDamping > 1e6 || !Double.isFinite(initialDamping)
                    || !(convergenceTolerance > 0) || convergenceTolerance > .1
                    || !Double.isFinite(convergenceTolerance)) {
                throw new IllegalArgumentException("invalid bounded feedback-refinement options");
            }
        }

        public static Options defaults() {
            return new Options(40, 400, 100_000, 8_000_000, 100_000_000, 1e-3, 1e-10);
        }
    }

    public enum Status { CONVERGED, ITERATION_LIMIT, RESOURCE_LIMIT, NUMERICAL_FAILURE }

    /**
     * The best finite model evaluated so far, or the unchanged seed if no finite
     * evaluation was possible. Infinite RMSE means no finite objective was
     * available. CONVERGED reports local stopping only. No evaluation data are
     * accepted by the fitting API, and these errors describe fitting data only.
     */
    public record Result(PolynomialFeedback.Model model, Status status, double initialRmse,
                         double finalRmse, int iterations, int evaluations,
                         int sensitivityEvaluations, long work, Options limits) {}

    public static Result refine(PolynomialFeedback.Model seed, double[] inputs, double[] outputs,
                                int warmup, Options options) {
        Objects.requireNonNull(seed, "seed");
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(outputs, "outputs");
        Objects.requireNonNull(options, "options");
        cancelled();
        if (inputs.length != outputs.length || warmup < seed.shape().history()
                || warmup >= outputs.length || !finite(inputs) || !finite(outputs)) {
            throw new IllegalArgumentException("finite matching data and sufficient fixed prefix required");
        }
        int samples = inputs.length - warmup, parameters = seed.shape().size();
        long cells = parameters * (2L * samples + parameters);
        if (inputs.length > options.maximumSamples || cells > options.maximumJacobianCells) {
            return new Result(seed, Status.RESOURCE_LIMIT, Double.POSITIVE_INFINITY,
                    Double.POSITIVE_INFINITY, 0, 0, 0, 0, options);
        }
        return new Solver(seed, inputs.clone(), outputs.clone(), warmup, options).run();
    }

    private record Evaluation(PolynomialFeedback.Model model, double[] predicted,
                              double[] residual, double objective) {}

    private static final class Solver {
        private final PolynomialFeedback.Model seed;
        private final double[] inputs, outputs, prefix;
        private final int warmup, count;
        private final Options options;
        private final double scale;
        private Evaluation best;
        private double initial = Double.POSITIVE_INFINITY;
        private int iterations, evaluations, sensitivityEvaluations;
        private long work;

        Solver(PolynomialFeedback.Model seed, double[] inputs, double[] outputs, int warmup, Options options) {
            this.seed = seed;
            this.inputs = inputs;
            this.outputs = outputs;
            this.warmup = warmup;
            this.count = inputs.length - warmup;
            this.prefix = Arrays.copyOf(outputs, warmup);
            this.options = options;
            double magnitude = 0;
            // Only scored observations define the objective's units. An older,
            // unused initialization sample must not change the stopping scale.
            for (int i = warmup; i < outputs.length; i++) {
                magnitude = Math.max(magnitude, Math.abs(outputs[i]));
            }
            scale = magnitude == 0 ? 1 : magnitude;
        }

        Result run() {
            try {
                best = evaluate(seed.coefficients());
                initial = rms(best.objective);
                double damping = options.initialDamping;
                for (int iteration = 0; iteration < options.maximumIterations; iteration++) {
                    cancelled();
                    if (best.objective <= options.convergenceTolerance * options.convergenceTolerance) {
                        return result(Status.CONVERGED);
                    }
                    // A Jacobian is useless without allowance for a subsequent objective attempt.
                    if (evaluations == options.maximumEvaluations) return result(Status.RESOURCE_LIMIT);
                    charge((long) count * seed.shape().size());
                    sensitivityEvaluations++;
                    double[][] jacobian = sensitivities(best.model, inputs, best.predicted, warmup);
                    double[] step = step(jacobian, best.residual, damping, scale);
                    if (step == null || !finite(step)) return result(Status.NUMERICAL_FAILURE);
                    iterations++;
                    double before = best.objective;
                    boolean accepted = false;
                    double[] current = best.model.coefficients();
                    for (int attempt = 0; attempt < 8; attempt++) {
                        double[] trial = current.clone();
                        double fraction = Math.scalb(1.0, -attempt);
                        for (int j = 0; j < trial.length; j++) trial[j] += fraction * step[j];
                        if (seed.shape().implicitCubic()) {
                            // Project the active bound before assessing the full
                            // simulated objective; other coefficients can improve
                            // even when the unconstrained gamma step is negative.
                            int gamma = trial.length - 1;
                            trial[gamma] = Math.max(0, trial[gamma]);
                        }
                        Evaluation candidate;
                        try { candidate = evaluate(trial); }
                        catch (ArithmeticException invalid) { continue; }
                        if (candidate.objective < best.objective) {
                            best = candidate;
                            accepted = true;
                            break;
                        }
                    }
                    if (accepted) {
                        damping = Math.max(1e-15, damping * .3);
                        if ((before - best.objective) / before <= options.convergenceTolerance) {
                            return result(Status.CONVERGED);
                        }
                    } else {
                        damping *= 10;
                        if (!Double.isFinite(damping) || damping > 1e12) return result(Status.CONVERGED);
                    }
                }
                return result(Status.ITERATION_LIMIT);
            } catch (Limit exhausted) {
                return result(Status.RESOURCE_LIMIT);
            } catch (ArithmeticException invalid) {
                return result(Status.NUMERICAL_FAILURE);
            }
        }

        private Evaluation evaluate(double[] coefficients) {
            cancelled();
            if (evaluations == options.maximumEvaluations) throw new Limit();
            charge(count);
            evaluations++;
            PolynomialFeedback.Model model;
            try { model = new PolynomialFeedback.Model(seed.shape(), coefficients); }
            catch (IllegalArgumentException invalid) { throw new ArithmeticException("invalid trial coefficients"); }
            double[] predicted = model.simulate(inputs, prefix);
            double[] residual = new double[count];
            double sum = 0;
            for (int i = 0; i < count; i++) {
                residual[i] = predicted[warmup + i] / scale - outputs[warmup + i] / scale;
                sum += residual[i] * residual[i];
            }
            if (!Double.isFinite(sum)) throw new ArithmeticException("nonfinite recursive objective");
            return new Evaluation(model, predicted, residual, sum / count);
        }

        private void charge(long amount) {
            cancelled();
            if (amount > options.maximumWork - work) throw new Limit();
            work += amount;
        }

        private double rms(double objective) { return Math.sqrt(objective) * scale; }

        private Result result(Status status) {
            return new Result(best == null ? seed : best.model, status, initial,
                    best == null ? Double.POSITIVE_INFINITY : rms(best.objective),
                    iterations, evaluations, sensitivityEvaluations, work, options);
        }
    }

    /** Derivatives of the same free simulation; fixed prefix sensitivities are zero. */
    static double[][] sensitivities(PolynomialFeedback.Model model, double[] inputs,
                                    double[] predicted, int warmup) {
        var shape = model.shape();
        double[] coefficients = model.coefficients();
        double[][] columns = new double[coefficients.length][inputs.length - warmup];
        for (int t = warmup; t < inputs.length; t++) {
            cancelled();
            int row = t - warmup, k = 1;
            columns[0][row] = 1;
            for (int lag = 0; lag <= shape.inputLag(); lag++) columns[k++][row] = inputs[t - lag];
            for (int lag = 1; lag <= shape.outputLags(); lag++) {
                double y = predicted[t - lag], power = 1, derivative = 0;
                for (int degree = 1; degree <= shape.degree(); degree++) {
                    derivative += degree * coefficients[k] * power;
                    power *= y;
                    columns[k++][row] += power;
                }
                if (row >= lag) {
                    for (double[] column : columns) column[row] += derivative * column[row - lag];
                }
            }
            if (shape.implicitCubic()) {
                double y = predicted[t], gamma = coefficients[k];
                // This direct term is added to the recursively accumulated sensitivity.
                columns[k][row] -= y * y * y;
                double denominator = 1 + 3 * gamma * y * y;
                if (!(denominator > 0) || !Double.isFinite(denominator)) {
                    throw new ArithmeticException("nonfinite implicit derivative");
                }
                for (double[] column : columns) column[row] /= denominator;
            }
            for (double[] column : columns) if (!Double.isFinite(column[row])) {
                throw new ArithmeticException("nonfinite recursive sensitivity");
            }
        }
        return columns;
    }

    private static double[] step(double[][] jacobian, double[] residual, double damping, double responseScale) {
        int parameters = jacobian.length, count = residual.length;
        double[][] augmented = new double[parameters][count + parameters];
        double[] target = new double[count + parameters];
        for (int row = 0; row < count; row++) target[row] = -residual[row];
        for (int p = 0; p < parameters; p++) {
            double magnitude = 0;
            for (int row = 0; row < count; row++) {
                double derivative = jacobian[p][row] / responseScale;
                if (!Double.isFinite(derivative)) return null;
                augmented[p][row] = derivative;
                magnitude = Math.max(magnitude, Math.abs(derivative));
            }
            // Column-relative damping avoids an absolute parameter-unit floor.
            augmented[p][count + p] = Math.sqrt(damping) * (magnitude == 0 ? 1 : magnitude);
            if (!Double.isFinite(augmented[p][count + p])) return null;
        }
        return CenteredLeastSquares.solveUncenteredFullRank(augmented, target);
    }

    private static boolean finite(double[] values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }

    private static void cancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("feedback refinement interrupted");
    }

    @SuppressWarnings("serial")
    private static final class Limit extends RuntimeException {}
}
