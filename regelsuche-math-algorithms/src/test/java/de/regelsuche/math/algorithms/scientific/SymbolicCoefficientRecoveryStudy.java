package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.Locale;
import java.util.Random;

/** Fixed coefficient-reconstruction controls; these are not an end-to-end search benchmark. */
public final class SymbolicCoefficientRecoveryStudy {
    private SymbolicCoefficientRecoveryStudy() {}

    public static void main(String[] args) {
        System.out.println("family\tperturbation\tqualified\texact_tree\tbefore_error\tafter_error\tbefore\tafter");
        for (int family = 0; family < 8; family++) {
            for (double perturbation : new double[]{1e-10, -1e-10, 1e-8}) {
                var expected = formula(family, 0);
                var fitted = formula(family, perturbation);
                var raw = new EquationModel("control", fitted.expression(), fitted.boundedOperationCount() + 1, 4, fitted);
                var candidate = SymbolicCoefficientRecovery.variant(raw);
                double[][] x = new double[48][2];
                double[] y = new double[x.length];
                int[] rows = new int[x.length];
                for (int i = 0; i < x.length; i++) {
                    x[i][0] = -1 + 2.0 * i / (x.length - 1);
                    x[i][1] = Math.sin(i * 1.31);
                    y[i] = expected.applyAsDouble(x[i]);
                    rows[i] = i;
                }
                boolean qualified = candidate != null && SymbolicCoefficientRecovery.compatible(raw, candidate, x, y, rows);
                boolean exact = candidate != null && candidate.formula().orElseThrow().tree().equals(expected.tree());
                double before = 0, after = 0;
                var random = new Random(8191 + family);
                for (int i = 0; i < 129; i++) {
                    double[] row = {3 * random.nextDouble() - 1.5, 3 * random.nextDouble() - 1.5};
                    double actual = expected.applyAsDouble(row);
                    before = Math.max(before, ModelValidation.relativeDiscrepancy(raw.predict(row), actual));
                    after = Math.max(after, candidate == null ? Double.POSITIVE_INFINITY
                            : ModelValidation.relativeDiscrepancy(candidate.predict(row), actual));
                }
                System.out.printf(Locale.ROOT, "%d\t%s\t%s\t%s\t%.17g\t%.17g\t%s\t%s%n", family,
                        perturbation, qualified, exact, before, after, raw.expression(),
                        candidate == null ? "" : candidate.expression());
            }
        }
    }

    private static ScientificFormula formula(int family, double perturbation) {
        var a = coefficient(3, 1, perturbation);
        var b = coefficient(2, 3, perturbation);
        var c = coefficient(-4, 5, perturbation);
        var d = coefficient(0, 1, perturbation);
        var x = input(0);
        var z = input(1);
        return switch (family) {
            case 0 -> a.multiply(x).add(b.multiply(z)).add(c).add(d);
            case 1 -> a.multiply(x.add(b)).multiply(z.add(c)).add(d);
            case 2 -> a.multiply(x).add(b).divide(literal(3).add(c.multiply(z))).add(d);
            case 3 -> a.multiply(b.multiply(x).add(c.multiply(z)).sin()).add(d);
            case 4 -> a.multiply(b.multiply(x).add(c.multiply(z)).exp()).add(d);
            case 5 -> a.multiply(literal(3).add(b.multiply(x)).add(c.multiply(z)).log()).add(d);
            case 6 -> a.multiply(literal(3).add(b.multiply(x)).add(c.multiply(z)).sqrt()).add(d);
            default -> a.multiply(x.sin()).add(b.multiply(z.cos())).add(c).add(d);
        };
    }

    private static ScientificFormula coefficient(int numerator, int denominator, double perturbation) {
        if (perturbation != 0) return literal((double) numerator / denominator + perturbation);
        return denominator == 1 ? literal(numerator) : literal(numerator).divide(literal(denominator));
    }
}
