package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.PowerProductSearch.Factor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.BiConsumer;

/** Regression on disjoint groups of measured coordinates, using only the fitting fold. */
final class SeparableEquationSearch {
    private static final int SCREEN_ROWS = 48;
    private static final int SHORTLIST = 8;
    private static final double MIN_VARIANCE = 1e-12;

    private SeparableEquationSearch() {}

    /** Retains the established unconstrained candidates and their fitting cost. */
    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, null);
    }

    /** A pair recorder enables nested restrictions and their comparison to the originating fit. */
    static List<EquationModel> fit(double[][] x, double[] y, BiConsumer<EquationModel, EquationModel> recordPair) {
        int width = x[0].length;
        if (width < 2 || width > 6 || y.length < 24) return List.of();
        int n = Math.min(y.length, SCREEN_ROWS);
        double[][] sample = new double[n][];
        double[] response = new double[n];
        for (int i = 0; i < n; i++) {
            int row = i * y.length / n;
            sample[i] = x[row];
            response[i] = y[row];
        }
        List<Block> blocks = blocks(sample, x);
        var models = new ArrayList<EquationModel>();
        for (Link link : Link.values()) {
            double[] target = Arrays.stream(response).map(link::forward).toArray();
            if (!normalize(target) || !center(target)) continue;
            double[] covariances = new double[blocks.size()];
            for (int i = 0; i < blocks.size(); i++) covariances[i] = dot(blocks.get(i).values, target);
            var additive = new Shortlist();
            var product = new Shortlist();
            for (int i = 0; i < blocks.size(); i++) {
                Block u = blocks.get(i);
                for (int j = i + 1; j < blocks.size(); j++) {
                    Block v = blocks.get(j);
                    if ((u.axes & v.axes) == 0) {
                        screen(u, v, target, covariances[i], covariances[j], additive, product);
                    }
                }
            }
            double[] full = Arrays.stream(y).map(link::forward).toArray();
            if (Arrays.stream(full).allMatch(Double::isFinite)) {
                for (Shortlist shortlist : List.of(additive, product)) {
                    shortlist.best.stream().sorted(ORDER).forEach(p -> p.refit(x, full, link, models, recordPair));
                }
            }
        }
        return models;
    }

    private enum Link {
        DIRECT {
            @Override double forward(double value) { return value; }
            @Override double inverse(double value) { return value; }
            @Override String expression(String inner) { return inner; }
        },
        LOG {
            @Override double forward(double value) { return Math.log(value); }
            @Override double inverse(double value) { return Math.exp(value); }
            @Override String expression(String inner) { return "exp(" + inner + ")"; }
        },
        RECIPROCAL {
            @Override double forward(double value) { return 1 / value; }
            @Override double inverse(double value) { return 1 / value; }
            @Override String expression(String inner) { return "(1/(" + inner + "))"; }
        };
        abstract double forward(double value);
        abstract double inverse(double value);
        abstract String expression(String inner);
    }

    private record Block(int axes, Factor factor, double[] values, double mean, double variance) {}

    private static List<Block> blocks(double[][] x, double[][] fitting) {
        var result = new ArrayList<Block>();
        var language = SearchGrammar.current();
        for (int i = 0; i < x[0].length; i++) {
            var input = ScientificFormula.input(i);
            String u = "x" + i;
            var axis = new ArrayList<Factor>();
            axis.add(new Factor(u, 1, input));
            axis.add(new Factor("(" + u + "**2)", 3, input.multiply(input)));
            if (language.allows(FormulaOperator.SQRT)) {
                axis.add(new Factor("sqrt(" + u + ")", 2, input.sqrt()));
            } else if (language.allows(FormulaOperator.EXP) && language.allows(FormulaOperator.LOG)
                    && (language.allows(FormulaOperator.DIVIDE) || language.allows(FormulaOperator.MULTIPLY))
                    && positiveColumn(fitting, i)) {
                // This new factor needs positive inputs on the entire fitting fold, beyond the screen.
                var halfLog = language.allows(FormulaOperator.DIVIDE)
                        ? input.log().divide(ScientificFormula.literal(2))
                        : ScientificFormula.literal(0.5).multiply(input.log());
                var root = halfLog.exp();
                axis.add(new Factor(root.expression(), 5, root));
            }
            axis.add(new Factor("(1/" + u + ")", 3, ScientificFormula.literal(1).divide(input)));
            ElementaryFactors.addAxis(axis, i);
            if (language.restricted()) {
                // Add independent, typed candidates over raw inputs. Leave guarded native factors intact.
                axis.add(new Factor("log(" + u + ")", 2, input.log()));
                axis.add(new Factor("exp(" + u + ")", 2, input.exp()));
            }
            addBlocks(result, 1 << i, axis, x);
            for (int j = i + 1; j < x[0].length; j++) {
                var pair = new ArrayList<Factor>();
                ElementaryFactors.addPair(pair, i, j, true);
                addBlocks(result, (1 << i) | (1 << j), pair, x);
            }
        }
        return result;
    }

    private static boolean positiveColumn(double[][] x, int column) {
        for (double[] row : x) if (!(row[column] > 0) || !Double.isFinite(row[column])) return false;
        return true;
    }

    private static void addBlocks(List<Block> result, int axes, List<Factor> factors, double[][] x) {
        var language = SearchGrammar.current();
        for (Factor factor : factors) {
            if (language.restricted() && (!(factor.value() instanceof ScientificFormula f) || !language.allows(f)))
                continue;
            double[] values = Arrays.stream(x).mapToDouble(factor.value()).toArray();
            if (!normalize(values)) continue;
            double mean = Arrays.stream(values).average().orElseThrow();
            double variance = 0;
            for (double value : values) variance += (value - mean) * (value - mean);
            if (variance > MIN_VARIANCE) result.add(new Block(axes, factor, values, mean, variance));
        }
    }

    private static boolean normalize(double[] values) {
        double scale = 0;
        for (double value : values) scale = Math.max(scale, Math.abs(value));
        if (!(scale > 0) || !Double.isFinite(scale)) return false;
        for (int i = 0; i < values.length; i++) values[i] /= scale;
        return true;
    }

    private static boolean center(double[] values) {
        double mean = Arrays.stream(values).average().orElseThrow();
        for (int i = 0; i < values.length; i++) values[i] -= mean;
        double norm = Math.sqrt(dot(values, values));
        if (!(norm > 0)) return false;
        for (int i = 0; i < values.length; i++) values[i] /= norm;
        return true;
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }

    private static void screen(Block u, Block v, double[] y, double uy, double vy,
                               Shortlist additive, Shortlist product) {
        double sum = 0;
        double square = 0;
        double py = 0;
        double pu = 0;
        double pv = 0;
        for (int i = 0; i < y.length; i++) {
            double p = u.values[i] * v.values[i];
            sum += p;
            square += p * p;
            py += p * y[i];
            pu += p * u.values[i];
            pv += p * v.values[i];
        }
        double uv = sum - y.length * u.mean * v.mean;
        additive.consider(pairScore(u.variance, v.variance, uv, uy, vy), u.factor, v.factor, Shape.SUM);
        double variance = square - sum * sum / y.length;
        if (variance <= MIN_VARIANCE) return;
        product.consider(py * py / variance, u.factor, v.factor, Shape.PRODUCT);
        product.consider(pairScore(variance, u.variance, pu - sum * u.mean, py, uy),
                u.factor, v.factor, Shape.SHIFTED_PRODUCT);
        product.consider(pairScore(variance, v.variance, pv - sum * v.mean, py, vy),
                v.factor, u.factor, Shape.SHIFTED_PRODUCT);
    }

    // Squared projection onto two centered columns. y has unit norm.
    private static double pairScore(double uu, double vv, double uv, double uy, double vy) {
        double remaining = vv - uv / uu * uv;
        if (remaining <= MIN_VARIANCE * vv) return 0;
        double residual = vy - uv / uu * uy;
        double score = uy / uu * uy + residual / remaining * residual;
        return score > Math.max(uy * uy / uu, vy * vy / vv) + MIN_VARIANCE ? score : 0;
    }

    private enum Shape { SUM, PRODUCT, SHIFTED_PRODUCT }

    private static final Comparator<Proposal> ORDER = Comparator.comparingDouble(Proposal::score).reversed()
            .thenComparingInt(Proposal::complexity).thenComparing(p -> p.left.text())
            .thenComparing(p -> p.right.text()).thenComparing(Proposal::shape);

    private static final class Shortlist {
        final PriorityQueue<Proposal> best = new PriorityQueue<>(ORDER.reversed());
        void consider(double score, Factor left, Factor right, Shape shape) {
            if (!(score >= 0.90)) return;
            // Treat fits indistinguishable at screening precision equally and prefer a simpler form.
            score = Math.min(score, 1 - 1e-10);
            if (best.size() == SHORTLIST && score < best.element().score) return;
            int complexity = left.complexity() + right.complexity() + (shape == Shape.SHIFTED_PRODUCT ? 3 : 1);
            var proposal = new Proposal(left, right, shape, score, complexity);
            if (best.size() == SHORTLIST) {
                if (ORDER.compare(proposal, best.element()) >= 0) return;
                best.remove();
            }
            best.add(proposal);
        }
    }

    private record Proposal(Factor left, Factor right, Shape shape, double score, int complexity) {
        void refit(double[][] x, double[] y, Link link, List<EquationModel> output,
                   BiConsumer<EquationModel, EquationModel> recordPair) {
            boolean single = shape == Shape.PRODUCT;
            double[][] original = new double[single ? 1 : 2][y.length];
            for (int i = 0; i < y.length; i++) {
                double u = left.value().applyAsDouble(x[i]);
                double v = right.value().applyAsDouble(x[i]);
                original[0][i] = shape == Shape.SUM ? u : u * v;
                if (!single) original[1][i] = shape == Shape.SUM ? v : u;
                if (!Double.isFinite(original[0][i]) || !single && !Double.isFinite(original[1][i])) return;
            }
            double[][] work = Arrays.stream(original).map(double[]::clone).toArray(double[][]::new);
            double[] slopes = CenteredLeastSquares.solve(work, y.clone());
            for (int j = 0; j < slopes.length; j++) {
                slopes[j] = snap(slopes[j]);
                if (slopes[j] == 0 || !Double.isFinite(slopes[j])) return;
            }
            double magnitude = 0;
            double offset = 0;
            for (int i = 0; i < y.length; i++) {
                double residual = y[i] - slopes[0] * original[0][i];
                if (!single) residual -= slopes[1] * original[1][i];
                offset += residual / y.length;
                magnitude = Math.max(magnitude, Math.abs(y[i]));
            }
            if (!Double.isFinite(offset)) return;
            double intercept = Math.abs(offset) <= 64 * Math.ulp(magnitude) ? 0 : snap(offset);
            int parameters = slopes.length + (intercept == 0 ? 0 : 1);
            EquationModel raw = model(slopes, intercept, link, parameters, false);
            EquationModel free = SimpleConstantSearch.withVariant(raw, () -> {
                double[] fixed = Arrays.stream(slopes).map(SimpleConstantSearch::unit).toArray();
                double offsetUnit = SimpleConstantSearch.unit(intercept);
                if (offsetUnit == intercept && Arrays.equals(slopes, fixed)) return null;
                int remaining = (int) Arrays.stream(fixed).filter(slope -> Math.abs(slope) != 1).count();
                if (offsetUnit != 0 && Math.abs(offsetUnit) != 1) remaining++;
                return model(fixed, offsetUnit, link, remaining, true);
            });
            output.add(free);
            if (recordPair == null) return;
            for (var fit : NestedSeparableFits.fit(original, y, magnitude, intercept, slopes)) {
                EquationModel restricted = model(fit.slopes(), fit.offset(), link, fit.parameters(), true);
                output.add(restricted);
                recordPair.accept(free, restricted);
            }
        }

        private EquationModel model(double[] slopes, double intercept, Link link, int parameters, boolean restricted) {
            boolean single = shape == Shape.PRODUCT;
            double a = slopes[0];
            double b = single ? 0 : slopes[1];
            String u = left.text(), v = right.text();
            String inner = switch (shape) {
                case SUM -> scaled(a, u, restricted) + "+" + scaled(b, v, restricted);
                case PRODUCT -> scaled(a, "(" + u + "*" + v + ")", restricted);
                case SHIFTED_PRODUCT -> u + "*(" + scaled(a, v, restricted) + "+(" + b + "))";
            };
            if (intercept != 0) inner = intercept + "+(" + inner + ")";
            String family = shape == Shape.SUM ? "separable_additive" : "separable_product";
            if (restricted) family = "constrained_" + family;
            int cost = complexity + (intercept == 0 ? 0 : 2) + (a == 1 ? 0 : 2)
                    + (shape == Shape.SUM && b != 1 ? 2 : 0) + (link == Link.DIRECT ? 0 : 2);
            if (restricted && a == -1) cost--;
            if (restricted && shape == Shape.SUM && b == -1) cost--;
            if (left.value() instanceof ScientificFormula l && right.value() instanceof ScientificFormula r) {
                var slopeA = ScientificFormula.literal(a);
                var slopeB = ScientificFormula.literal(b);
                var combined = switch (shape) {
                    case SUM -> slopeA.multiply(l).add(slopeB.multiply(r));
                    case PRODUCT -> slopeA.multiply(l.multiply(r));
                    case SHIFTED_PRODUCT -> l.multiply(slopeA.multiply(r).add(slopeB));
                };
                var value = ScientificFormula.literal(intercept).add(combined);
                var prediction = switch (link) {
                    case DIRECT -> value;
                    case LOG -> value.exp();
                    case RECIPROCAL -> ScientificFormula.literal(1).divide(value);
                };
                return new EquationModel(family, link.expression(inner), cost, parameters, prediction);
            }
            java.util.function.ToDoubleFunction<double[]> prediction = row -> {
                double l = left.value().applyAsDouble(row);
                double r = right.value().applyAsDouble(row);
                double value = switch (shape) {
                    case SUM -> a * l + b * r;
                    case PRODUCT -> a * (l * r);
                    case SHIFTED_PRODUCT -> l * (a * r + b);
                };
                return link.inverse(intercept + value);
            };
            var nativeLeft = ScientificNativeProgram.of(left.value());
            var nativeRight = ScientificNativeProgram.of(right.value());
            if (nativeLeft.isPresent() && nativeRight.isPresent()) {
                prediction = new NativePredictor(prediction, () -> {
                    var l = nativeLeft.orElseThrow();
                    var r = nativeRight.orElseThrow();
                    var slopeA = ScientificNativeProgram.literal(a);
                    var slopeB = ScientificNativeProgram.literal(b);
                    var combined = switch (shape) {
                        case SUM -> slopeA.multiply(l).add(slopeB.multiply(r));
                        case PRODUCT -> slopeA.multiply(l.multiply(r));
                        case SHIFTED_PRODUCT -> l.multiply(slopeA.multiply(r).add(slopeB));
                    };
                    var value = ScientificNativeProgram.literal(intercept).add(combined);
                    return switch (link) {
                        case DIRECT -> value;
                        case LOG -> value.exp();
                        case RECIPROCAL -> ScientificNativeProgram.literal(1).divide(value);
                    };
                });
            }
            return new EquationModel(family, link.expression(inner), cost, parameters, prediction);
        }
    }

    static final class NativePredictor extends NativeSourcePredictor {
        private final java.util.function.ToDoubleFunction<double[]> prediction;

        private NativePredictor(java.util.function.ToDoubleFunction<double[]> prediction,
                java.util.function.Supplier<ScientificNativeProgram> factory) {
            super(factory);
            this.prediction = prediction;
        }

        @Override public double applyAsDouble(double[] row) { return prediction.applyAsDouble(row); }
    }

    private static String scaled(double factor, String term, boolean restricted) {
        if (restricted && factor == -1) return "-(" + term + ")";
        return factor == 1 ? term : "(" + factor + ")*" + term;
    }

    private static double snap(double value) {
        double nearest = Math.rint(value);
        return nearest != 0 && Math.abs(nearest) < 1e6 && Math.abs(value - nearest) <= 32 * Math.ulp(value)
                ? nearest : value;
    }
}
