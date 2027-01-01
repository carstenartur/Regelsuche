package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/**
 * Compare two frozen, certified finalists. Supply disjoint fitting and validation
 * rows with observed targets in deployment units. Never include a test row.
 * The reported pooled errors measure agreement on known rows, not generalization.
 */
public final class FinalistSelection {
    private FinalistSelection() {}

    public record Errors(double fitRmse, double validationRmse, double pooledRmse) {}
    public record Decision(ScientificFormula selected, Errors incumbent, Errors challenger,
                           boolean changedFromValidation) {}

    /** Use one vote per known row. Break exact ties by validation error, then incumbent. */
    public static Decision choose(ScientificFormula incumbent, ScientificFormula challenger, Domain domain,
                                  double[][] fitX, double[] fitY, double[][] validationX, double[] validationY,
                                  DoubleUnaryOperator toUnits, EquationSearchDeadline deadline) {
        Objects.requireNonNull(toUnits);
        Objects.requireNonNull(deadline);
        if (!domain.accepts(incumbent) || !domain.accepts(challenger))
            throw new IllegalArgumentException("Expected two certified finalists");
        var fit = score(incumbent, challenger, domain, fitX, fitY, toUnits, deadline);
        var validation = score(incumbent, challenger, domain, validationX, validationY, toUnits, deadline);
        boolean previous = validation[1] < validation[0];
        boolean replace = preferSecond(fit[0], fit[1], validation[0], validation[1]);
        return new Decision(replace ? challenger : incumbent,
                errors(fit[0], validation[0], fitY.length, validationY.length),
                errors(fit[1], validation[1], fitY.length, validationY.length), replace != previous);
    }

    static boolean preferSecond(double fitA, double fitB, double validationA, double validationB) {
        double a = fitA + validationA;
        double b = fitB + validationB;
        if (!Double.isFinite(a) || !Double.isFinite(b)) throw new ArithmeticException("Invalid finalist error");
        return b < a || (b == a && validationB < validationA);
    }

    private static Errors errors(double fit, double validation, int n, int m) {
        return new Errors(Math.sqrt(fit / n), Math.sqrt(validation / m),
                Math.sqrt((fit + validation) / ((long) n + m)));
    }

    private static double[] score(ScientificFormula a, ScientificFormula b, Domain domain,
                                  double[][] x, double[] y, DoubleUnaryOperator units,
                                  EquationSearchDeadline deadline) {
        if (x.length == 0 || x.length != y.length) throw new IllegalArgumentException("Expected paired rows");
        double[] loss = new double[2];
        for (int i = 0; i < y.length; i++) {
            if (deadline.stopRequested()) throw new java.util.concurrent.CancellationException("Incomplete comparison");
            domain.check(x[i]);
            if (!Double.isFinite(y[i])) throw new IllegalArgumentException("Nonfinite observation");
            double da = units.applyAsDouble(a.applyAsDouble(x[i])) - y[i];
            double db = units.applyAsDouble(b.applyAsDouble(x[i])) - y[i];
            loss[0] += da * da;
            loss[1] += db * db;
        }
        return loss;
    }
}
