package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Finite-memory scalar input/output equations fitted by QR and selected by free simulation. */
public final class PolynomialFeedback {
    private PolynomialFeedback() {}

    /** Includes input lags zero through inputLag, and output lags one through outputLags. */
    public record Shape(int outputLags, int inputLag, int degree, boolean implicitCubic) {
        public Shape {
            if (outputLags < 1
                    || outputLags > 32
                    || inputLag < 0
                    || inputLag > 32
                    || degree < 1
                    || degree > 3) {
                throw new IllegalArgumentException(
                        "expected 1..32 output lags, 0..32 input lag and degree 1..3");
            }
        }

        public int size() {
            return 2 + inputLag + outputLags * degree + (implicitCubic ? 1 : 0);
        }

        public int history() {
            return Math.max(outputLags, inputLag);
        }
    }

    /**
     * Coefficients in order: constant, input taps, powers per output lag, optional left-hand cubic.
     */
    public record Model(Shape shape, double[] coefficients) {
        public Model {
            Objects.requireNonNull(shape);
            coefficients = coefficients.clone();
            if (coefficients.length != shape.size()
                    || !finite(coefficients)
                    || (shape.implicitCubic() && coefficients[coefficients.length - 1] < 0)) {
                throw new IllegalArgumentException("invalid coefficients for shape");
            }
        }

        @Override
        public double[] coefficients() {
            return coefficients.clone();
        }

        /**
         * From the first index after the measured prefix only recursively generated outputs are
         * used.
         */
        public double[] simulate(double[] inputs, double[] prefix) {
            if (prefix.length < shape.history()
                    || prefix.length > inputs.length
                    || !finite(inputs)
                    || !finite(prefix)) {
                throw new IllegalArgumentException("invalid input or known response prefix");
            }
            double[] out = Arrays.copyOf(prefix, inputs.length);
            for (int i = prefix.length; i < inputs.length; i++) {
                int k = 1;
                double right = coefficients[0];
                for (int j = 0; j <= shape.inputLag(); j++)
                    right += coefficients[k++] * inputs[i - j];
                for (int j = 1; j <= shape.outputLags(); j++) {
                    double y = out[i - j], power = y;
                    for (int d = 1; d <= shape.degree(); d++) {
                        right += coefficients[k++] * power;
                        power *= y;
                    }
                }
                out[i] = shape.implicitCubic() ? inverseCubic(right, coefficients[k]) : right;
                if (!Double.isFinite(out[i])) {
                    Arrays.fill(out, i, out.length, Double.NaN);
                    break;
                }
            }
            return out;
        }
    }

    /**
     * The selection error is measured on the tail before fitting the selected shape again on all
     * data.
     */
    public record Selection(Model refitted, double validationRmse) {}

    public static Optional<Model> fit(double[] inputs, double[] outputs, Shape shape) {
        int start = shape.history(), n = outputs.length - start;
        if (inputs.length != outputs.length
                || n < shape.size()
                || !finite(inputs)
                || !finite(outputs)) {
            throw new IllegalArgumentException("invalid or insufficient input/output observations");
        }
        double[][] columns = new double[shape.size()][n];
        Arrays.fill(columns[0], 1.0);
        int k = 1;
        for (int j = 0; j <= shape.inputLag(); j++)
            System.arraycopy(inputs, start - j, columns[k++], 0, n);
        for (int j = 1; j <= shape.outputLags(); j++) {
            for (int d = 1; d <= shape.degree(); d++) {
                for (int i = start; i < outputs.length; i++)
                    columns[k][i - start] = Math.pow(outputs[i - j], d);
                k++;
            }
        }
        if (shape.implicitCubic()) {
            for (int i = start; i < outputs.length; i++)
                columns[k][i - start] = -Math.pow(outputs[i], 3);
        }
        for (double[] column : columns) if (!finite(column)) return Optional.empty();
        double[] coefficients =
                CenteredLeastSquares.solveUncenteredFullRank(
                        columns, Arrays.copyOfRange(outputs, start, outputs.length));
        if (coefficients == null
                || !finite(coefficients)
                || (shape.implicitCubic() && coefficients[k] < 0)) return Optional.empty();
        return Optional.of(new Model(shape, coefficients));
    }

    public static Optional<Selection> select(
            double[] inputs,
            double[] outputs,
            int split,
            int warmup,
            List<Shape> candidates,
            double relativeTolerance) {
        if (outputs.length != inputs.length
                || split <= 0
                || warmup < 1
                || split >= inputs.length - warmup
                || !Double.isFinite(relativeTolerance)
                || relativeTolerance < 0
                || !finite(inputs)
                || !finite(outputs)) {
            throw new IllegalArgumentException("invalid chronological split, samples or tolerance");
        }
        double[] trainU = Arrays.copyOf(inputs, split), trainY = Arrays.copyOf(outputs, split);
        double[] valU = Arrays.copyOfRange(inputs, split, inputs.length);
        double[] prefix = Arrays.copyOfRange(outputs, split, split + warmup);
        double[] errors = new double[candidates.size()];
        Arrays.fill(errors, Double.POSITIVE_INFINITY);
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < candidates.size(); i++) {
            Shape shape = candidates.get(i);
            if (warmup < shape.history())
                throw new IllegalArgumentException("insufficient initialization samples");
            Optional<Model> fit = fit(trainU, trainY, shape);
            if (fit.isEmpty()) continue;
            double[] simulated = fit.orElseThrow().simulate(valU, prefix);
            double sum = 0;
            for (int j = warmup; j < valU.length; j++) {
                double error = simulated[j] - outputs[split + j];
                sum += error * error;
            }
            double rmse = Math.sqrt(sum / (valU.length - warmup));
            if (Double.isFinite(rmse)) {
                errors[i] = rmse;
                best = Math.min(best, rmse);
            }
        }
        int selected = -1;
        for (int i = 0; i < errors.length; i++) {
            if (!Double.isFinite(errors[i]) || errors[i] > best * (1 + relativeTolerance)) continue;
            if (selected < 0
                    || candidates.get(i).size() < candidates.get(selected).size()
                    || (candidates.get(i).size() == candidates.get(selected).size()
                            && errors[i] < errors[selected])) {
                selected = i;
            }
        }
        if (selected < 0) return Optional.empty();
        double error = errors[selected];
        return fit(inputs, outputs, candidates.get(selected))
                .map(model -> new Selection(model, error));
    }

    /** The monotonic cubic has exactly one real root. Both initial bounds lie above the positive root. */
    private static double inverseCubic(double value, double gamma) {
        if (gamma == 0 || value == 0 || !Double.isFinite(value)) return value;
        double abs = Math.abs(value);
        double root = Math.min(abs, Math.cbrt(abs) / Math.cbrt(gamma));
        for (int i = 0; i < 12; i++) {
            double quadratic = gamma * root * root;
            double next = root - (root + quadratic * root - abs) / (1 + 3 * quadratic);
            if (next == root) break;
            root = next;
        }
        return Math.copySign(root, value);
    }

    private static boolean finite(double[] a) {
        for (double x : a) if (!Double.isFinite(x)) return false;
        return true;
    }
}
