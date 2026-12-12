package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Searches for a common measured multiplier and profiles the shape of the remaining response. */
final class FactoredResponseSearch {
    private FactoredResponseSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        int dimensions = x[0].length;
        if (dimensions < 2 || dimensions > 6 || x.length < 48) return List.of();
        var pairs = new ArrayList<Pair>();
        for (int factor = 0; factor < dimensions; factor++) {
            for (int driver = 0; driver < dimensions; driver++) {
                if (driver == factor) continue;
                Pair pair = Pair.of(x, y, factor, driver);
                if (pair != null) pairs.add(pair);
            }
        }
        // Independent input coordinates will generally produce a rough quotient. Profile only the
        // two smoothest plausible pairs to bound the number of nonlinear fits.
        pairs.sort(Comparator.comparingDouble(Pair::roughness));
        var result = new ArrayList<EquationModel>();
        for (int i = 0; i < Math.min(2, pairs.size()); i++) pairs.get(i).models(result);
        return result;
    }

    private record Pair(int factor, int driver, double[][] coordinate, double[] quotient, double scale, double roughness) {
        static Pair of(double[][] x, double[] y, int factor, int driver) {
            double[] response = new double[y.length];
            double[][] argument = new double[y.length][];
            int n = 0;
            double magnitude = 0;
            for (int i = 0; i < x.length; i++) {
                double multiplier = x[i][factor];
                if (multiplier == 0) {
                    if (y[i] != 0) return null;
                    continue; // At zero the product is known, but the quotient is undetermined.
                }
                double value = y[i] / multiplier;
                if (!Double.isFinite(value) || (value == 0 && y[i] != 0)) return null;
                magnitude = Math.max(magnitude, Math.abs(value));
                response[n] = value;
                argument[n++] = new double[] {x[i][driver]};
            }
            if (n < 40 || magnitude == 0) return null;
            Integer[] order = new Integer[n];
            Arrays.setAll(order, i -> i);
            Arrays.sort(order, Comparator.comparingDouble(i -> argument[i][0]));
            // An exact binary rescaling also protects the subsequent losses, which square residuals.
            double scale = Math.scalb(1.0, Math.getExponent(magnitude));
            for (int i = 0; i < n; i++) response[i] /= scale;
            double steps = 0, mean = 0, squares = 0;
            double origin = response[order[0]];
            for (int i = 0; i < n; i++) {
                double value = response[order[i]] - origin;
                double delta = value - mean;
                mean += delta / (i + 1);
                squares += delta * (value - mean);
                if (i > 0) {
                    double change = response[order[i]] - response[order[i - 1]];
                    steps += change * change;
                }
            }
            // Adjacent differences in sorted order estimate the unresolved conditional variation.
            double roughness = steps / (2 * squares);
            if (!(roughness >= 0 && roughness < 0.25)) return null;
            return new Pair(factor, driver, Arrays.copyOf(argument, n), Arrays.copyOf(response, n), scale, roughness);
        }

        void models(List<EquationModel> models) {
            for (var inner : GrowthProfileSearch.fit(coordinate, quotient)) {
                String formula = "x" + factor + "*(" + scale + "*(" + inner.expression().replace("x0", "x" + driver) + "))";
                ToDoubleFunction<double[]> prediction = row -> row[factor] * (scale * inner.predict(new double[] {row[driver]}));
                var nativeInner = inner.nativeProgram();
                if (nativeInner.isPresent()) {
                    prediction = new NativePredictor(prediction, () -> ScientificNativeProgram.input(factor)
                            .multiply(ScientificNativeProgram.literal(scale).multiply(nativeInner.orElseThrow().remapColumns(driver))));
                }
                models.add(new EquationModel("factored_" + inner.family(), formula, inner.complexity() + 2,
                        inner.fittedParameterCount(), prediction));
            }
            var range = Arrays.stream(coordinate).mapToDouble(row -> row[0]).summaryStatistics();
            double center = 0.5 * range.getMin() + 0.5 * range.getMax();
            double span = Math.max(range.getMax() - center, center - range.getMin());
            if (!(span > 0 && Double.isFinite(span))) return;
            double[] u = Arrays.stream(coordinate).mapToDouble(row -> (row[0] - center) / span).toArray();
            double frequency = HarmonicFrequencySearch.estimate(coordinate, quotient, 0) * span;
            if (!(frequency > 0 && Double.isFinite(frequency))) return;
            Profile wave = Profile.fit(u, quotient, frequency, 0);
            if (wave == null) return;
            Profile refinedWave = wave.refine(u, quotient);
            models.add(refinedWave.model(this, center, span));
            Profile best = null;
            // Try both exponential directions with the measured frequency seed. All amplitudes
            // and the common frequency are re-estimated after adding the new trend.
            for (double rate : new double[] {-8, -2, -0.5, 0.5, 2, 8}) {
                Profile proposal = Profile.fit(u, quotient, refinedWave.frequency, rate);
                if (proposal != null && (best == null || proposal.loss < best.loss)) best = proposal;
            }
            if (best != null) {
                Profile combined = best.refine(u, quotient);
                if (combined.loss < refinedWave.loss) models.add(combined.model(this, center, span));
            }
        }
    }

    private record Profile(double frequency, double rate, double[] coefficients, double offset, double loss) {
        static Profile fit(double[] u, double[] y, double frequency, double rate) {
            double[][] terms = basis(u, frequency, rate);
            double[][] work = Arrays.stream(terms).map(double[]::clone).toArray(double[][]::new);
            double[] coefficients = CenteredLeastSquares.solve(work, y.clone());
            double offset = Arrays.stream(y).average().orElseThrow();
            for (int k = 0; k < terms.length; k++) {
                offset -= coefficients[k] * Arrays.stream(terms[k]).average().orElseThrow();
            }
            double loss = 0;
            for (int i = 0; i < y.length; i++) {
                double residual = (y[i] - offset) - linear(terms, coefficients, i);
                loss += residual * residual;
            }
            return Double.isFinite(loss) ? new Profile(frequency, rate, coefficients, offset, loss) : null;
        }

        static double[][] basis(double[] u, double w, double k) {
            double[][] terms = new double[k == 0 ? 2 : 3][u.length];
            for (int i = 0; i < u.length; i++) {
                terms[0][i] = Math.sin(w * u[i]);
                terms[1][i] = Math.cos(w * u[i]);
                if (k != 0) terms[2][i] = Math.exp(k * u[i]);
            }
            return terms;
        }

        private static double linear(double[][] terms, double[] coefficients, int i) {
            double prediction = 0;
            for (int k = 0; k < coefficients.length; k++) prediction += terms[k][i] * coefficients[k];
            return prediction;
        }

        private double[] nonlinearStep(double[] u, double[] y) {
            double[][] terms = basis(u, frequency, rate);
            int count = terms.length;
            double[][] jacobian = Arrays.copyOf(terms, count + (rate == 0 ? 1 : 2));
            jacobian[count] = new double[u.length];
            if (rate != 0) jacobian[count + 1] = new double[u.length];
            double[] residual = new double[y.length];
            for (int i = 0; i < u.length; i++) {
                residual[i] = (y[i] - offset) - linear(terms, coefficients, i);
                jacobian[count][i] = u[i] * (coefficients[0] * terms[1][i] - coefficients[1] * terms[0][i]);
                if (rate != 0) jacobian[count + 1][i] = u[i] * coefficients[2] * terms[2][i];
            }
            double[] step = CenteredLeastSquares.solve(jacobian, residual);
            return Arrays.copyOfRange(step, count, step.length);
        }

        Profile refine(double[] u, double[] y) {
            Profile best = this;
            for (int step = 0; step < 18; step++) {
                double[] delta = best.nonlinearStep(u, y);
                Profile next = null;
                for (double damping = 1; damping >= 0.125; damping *= 0.5) {
                    double w = best.frequency + damping * Math.clamp(delta[0], -0.75, 0.75);
                    double k = rate == 0 ? 0 : best.rate + damping * Math.clamp(delta[1], -2.0, 2.0);
                    if (!(w > 0 && Math.abs(k) < 32) || (rate != 0 && Math.abs(k) < 1e-6)) continue;
                    Profile attempt = fit(u, y, w, k);
                    if (attempt != null && attempt.loss < best.loss) {
                        next = attempt;
                        break;
                    }
                }
                if (next == null) break;
                best = next;
            }
            return best;
        }

        EquationModel model(Pair pair, double center, double span) {
            int driver = pair.driver, factor = pair.factor;
            String u = "((x" + driver + "-(" + center + "))/" + span + ")";
            String expression = "x" + factor + "*(" + pair.scale + "*(" + offset + "+(" + coefficients[0] + ")*sin(" + frequency + "*" + u
                    + ")+(" + coefficients[1] + ")*cos(" + frequency + "*" + u + ")"
                    + (rate == 0 ? "" : "+(" + coefficients[2] + ")*exp(" + rate + "*" + u + ")") + "))";
            ToDoubleFunction<double[]> prediction = row -> {
                double z = (row[driver] - center) / span;
                double value = offset + coefficients[0] * Math.sin(frequency * z) + coefficients[1] * Math.cos(frequency * z);
                if (rate != 0) value += coefficients[2] * Math.exp(rate * z);
                return row[factor] * (pair.scale * value);
            };
            prediction = new NativePredictor(prediction, () -> {
                var z = ScientificNativeProgram.input(driver).subtract(ScientificNativeProgram.literal(center))
                        .divide(ScientificNativeProgram.literal(span));
                var phase = ScientificNativeProgram.literal(frequency).multiply(z);
                var value = ScientificNativeProgram.literal(offset)
                        .add(ScientificNativeProgram.literal(coefficients[0]).multiply(phase.sin()))
                        .add(ScientificNativeProgram.literal(coefficients[1]).multiply(phase.cos()));
                if (rate != 0) value = value.add(ScientificNativeProgram.literal(coefficients[2])
                        .multiply(ScientificNativeProgram.literal(rate).multiply(z).exp()));
                return ScientificNativeProgram.input(factor).multiply(ScientificNativeProgram.literal(pair.scale).multiply(value));
            });
            return new EquationModel(rate == 0 ? "factored_harmonic" : "factored_harmonic_exponential",
                    expression, rate == 0 ? 13 : 18, rate == 0 ? 4 : 6, prediction);
        }
    }

    static final class NativePredictor extends NativeSourcePredictor {
        private final ToDoubleFunction<double[]> prediction;

        private NativePredictor(ToDoubleFunction<double[]> prediction, java.util.function.Supplier<ScientificNativeProgram> factory) {
            super(factory);
            this.prediction = prediction;
        }

        @Override public double applyAsDouble(double[] row) { return prediction.applyAsDouble(row); }
    }
}
