package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.OriginalPolynomialBasis.Group;
import de.regelsuche.math.algorithms.scientific.SparseRationalSearch.Fitted;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Nested fits of a quotient in which selected polynomial coefficients have exact small rational ratios. */
final class LinkedRationalSearch {
    private LinkedRationalSearch() {}

    static List<EquationModel> fit(Fitted fit, double[][] x, double[] y, EquationModel free) {
        double[] magnitudes = new double[x[0].length];
        for (double[] row : x) {
            for (int j = 0; j < row.length; j++) magnitudes[j] = Math.max(magnitudes[j], Math.abs(row[j]));
        }
        var results = new ArrayList<EquationModel>();
        var tried = new java.util.HashSet<List<OriginalPolynomialBasis>>();
        for (double tolerance : new double[]{2e-6, 0.001}) {
            var numerator = OriginalPolynomialBasis.of(fit.numerator(), magnitudes, tolerance);
            var denominator = OriginalPolynomialBasis.of(fit.denominator(), magnitudes, tolerance);
            if (numerator != null && denominator != null && tried.add(List.of(numerator, denominator))) {
                results.addAll(candidates(fit, x, y, free, numerator, denominator));
            }
        }
        return results;
    }

    private static List<EquationModel> candidates(Fitted fit, double[][] x, double[] y, EquationModel free,
                                                  OriginalPolynomialBasis numerator, OriginalPolynomialBasis denominator) {
        var shape = refit(numerator.groups(), denominator.groups(), x, y, fit);
        if (shape == null) return List.of();
        var results = new ArrayList<EquationModel>(2);
        double allowed = 1.3 * loss(free, fit, x, y) + 1e-24 * y.length;
        if (!Double.isFinite(allowed)) return List.of();
        if (numerator.restricted() || denominator.restricted()) {
            EquationModel linked = shape.model(Double.toString(shape.scale), shape.scale, true);
            if (loss(linked, fit, x, y) <= allowed) results.add(linked);
        }
        SmallRatio scale = SmallRatio.near(shape.scale, 0.001);
        if (scale != null) {
            var fixed = shape.model(scale.expression(), scale.value(), false);
            if (loss(fixed, fit, x, y) <= allowed) results.add(fixed);
        }
        return results;
    }

    private static double loss(EquationModel model, Fitted fit, double[][] x, double[] response) {
        double loss = 0;
        for (int i = 0; i < x.length; i++) {
            double actual = fit.rootSign() == 0 ? response[i] : fit.rootSign() * Math.sqrt(response[i]);
            double residual = model.predict(x[i]) / fit.scale() - actual;
            if (!Double.isFinite(residual)) return Double.POSITIVE_INFINITY;
            loss += residual * residual;
        }
        return loss;
    }

    // Fix the first denominator-group coefficient to one. The remaining normalized parameters
    // enter linearly in P - yQ = 0. Paired opposite rows enforce the zero-intercept fit with the shared QR.
    private static Shape refit(List<Group> p, List<Group> q, double[][] x, double[] y, Fitted fit) {
        int columns = p.size() + q.size() - 1;
        double[][] design = new double[columns][2 * x.length];
        double[] response = new double[2 * x.length];
        for (int i = 0; i < x.length; i++) {
            double target = q.getFirst().value(x[i]) * y[i];
            if (!Double.isFinite(target)) return null;
            oppositeRows(response, x.length, i, target);
            for (int j = 0; j < columns; j++) {
                double value = j < p.size() ? p.get(j).value(x[i]) : -y[i] * q.get(j - p.size() + 1).value(x[i]);
                if (!Double.isFinite(value)) return null;
                oppositeRows(design[j], x.length, i, value);
            }
        }
        double[] weights = CenteredLeastSquares.solve(design, response);
        if (Arrays.stream(weights).anyMatch(v -> !Double.isFinite(v))) return null;
        double leading = weights[0];
        if (leading == 0) return null;
        var numerator = new ArrayList<Weighted>(p.size());
        for (int i = 0; i < p.size(); i++) numerator.add(new Weighted(p.get(i), weights[i] / leading));
        var denominator = new ArrayList<Weighted>(q.size());
        denominator.add(new Weighted(q.getFirst(), 1));
        for (int i = 1; i < q.size(); i++) denominator.add(new Weighted(q.get(i), weights[p.size() + i - 1]));
        double factor = fit.rootSign() == 0 ? leading : fit.rootSign() * Math.sqrt(Math.abs(leading));
        double scale = fit.scale() * factor;
        if (!Double.isFinite(scale) || scale == 0) return null;
        return new Shape(new Sum(numerator), new Sum(denominator), scale, fit.rootSign() != 0,
                fit.rootSign() != 0 && leading < 0);
    }

    private static void oppositeRows(double[] column, int n, int row, double value) {
        column[row] = value;
        column[row + n] = -value;
    }

    private record Weighted(Group group, double weight) {
        String expression() {
            return weight == 1 ? group.expression() : "(" + weight + ")*" + group.expression();
        }
    }

    private record Sum(List<Weighted> groups) {
        int boundWeights() {
            return (int) groups.stream().skip(1).filter(g -> g.weight != SimpleConstantSearch.unit(g.weight)).count();
        }

        Sum bind() {
            return new Sum(groups.stream().map(g -> new Weighted(g.group, SimpleConstantSearch.unit(g.weight))).toList());
        }

        boolean unit() {
            return groups.size() == 1 && groups.getFirst().weight == 1 && groups.getFirst().group.unit();
        }

        double value(double[] x, boolean denominator) {
            double sum = 0;
            double norm = 0;
            for (Weighted group : groups) {
                sum += group.weight * group.group.value(x);
                if (denominator) norm += Math.abs(group.weight) * group.group.magnitude(x);
            }
            return denominator && Math.abs(sum) <= 32 * Math.ulp(norm) ? Double.NaN : sum;
        }

        ScientificNativeProgram program(boolean denominator) {
            var sum = ScientificNativeProgram.literal(0);
            var norm = ScientificNativeProgram.literal(0);
            for (Weighted group : groups) {
                sum = sum.add(ScientificNativeProgram.literal(group.weight).multiply(group.group.program(false)));
                if (denominator) norm = norm.add(ScientificNativeProgram.literal(Math.abs(group.weight))
                        .multiply(group.group.program(true)));
            }
            return denominator ? ScientificNativeProgram.guardedDenominator(sum, norm, false) : sum;
        }

        String expression() {
            if (groups.size() == 1) return groups.getFirst().expression();
            return "(" + String.join("+", groups.stream().map(Weighted::expression).toList()) + ")";
        }

        int complexity() {
            int cost = groups.size() - 1;
            for (Weighted group : groups) cost += group.group.complexity() + (group.weight == 1 ? 0 : 2);
            return cost;
        }
    }

    private record Shape(Sum numerator, Sum denominator, double scale, boolean root, boolean negateQuotient) {
        EquationModel model(String scaleText, double amplitude, boolean freeScale) {
            return model(scaleText, amplitude, freeScale, numerator.groups.size() + denominator.groups.size() - 2);
        }

        private EquationModel model(String scaleText, double amplitude, boolean freeScale, int freeWeights) {
            String expression = numerator.expression();
            int complexity = numerator.complexity();
            if (!denominator.unit()) {
                expression = "(" + expression + "/(" + denominator.expression() + "))";
                complexity += 1 + denominator.complexity();
            }
            if (negateQuotient) expression = "(-(" + expression + "))";
            if (root) expression = "sqrt(" + expression + ")";
            if (amplitude != 1) expression = scaleText + "*(" + expression + ")";
            int parameters = freeWeights + (freeScale ? 1 : 0);
            complexity += (negateQuotient ? 1 : 0) + (root ? 1 : 0) + (amplitude == 1 ? 0 : 2);
            var fraction = numerator.program(false).divide(denominator.program(true));
            if (negateQuotient) fraction = fraction.negate();
            var prediction = ScientificNativeProgram.literal(amplitude).multiply(root ? fraction.sqrt() : fraction);
            var raw = new EquationModel("linked_rational", expression, complexity, parameters, prediction);
            return SimpleConstantSearch.withVariant(raw, () -> {
                Sum p = numerator.bind(), q = denominator.bind();
                double bound = SimpleConstantSearch.unit(amplitude);
                if (p.equals(numerator) && q.equals(denominator) && bound == amplitude) return null;
                return new Shape(p, q, bound, root, negateQuotient)
                        .model(bound == amplitude ? scaleText : Double.toString(bound), bound, freeScale && bound == amplitude,
                                freeWeights - numerator.boundWeights() - denominator.boundWeights());
            });
        }
    }
}
