package de.regelsuche.math.algorithms.linalg;

import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactVector;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.representation.RepresentationBridge.Budget;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Exact coefficient matching for y'' = forcing, with increasing powers of x. */
public final class PolynomialBoundaryProblem {
    private PolynomialBoundaryProblem() {}

    public record Condition(int derivative, Rational x, Rational value) {
        public Condition {
            if (derivative < 0 || derivative > 1) throw new IllegalArgumentException("Use y or y'");
            java.util.Objects.requireNonNull(x);
            java.util.Objects.requireNonNull(value);
        }
    }

    public static ExactRrefSolver.Result solve(int degree, List<Rational> forcing,
            List<Condition> conditions, Budget budget) {
        if (degree < 2 || degree > 20 || forcing.size() > 32 || conditions.size() > 32) {
            throw new IllegalArgumentException("Problem outside polynomial benchmark bounds");
        }
        var rows = new ArrayList<List<Rational>>();
        var rhs = new ArrayList<Rational>();
        var origins = new ArrayList<RowOrigin>();
        var variables = IntStream.rangeClosed(0, degree).mapToObj(i -> "a" + i).toList();
        for (int power = 0; power < Math.max(degree - 1, forcing.size()); power++) {
            int k = power + 2;
            rows.add(IntStream.rangeClosed(0, degree)
                .mapToObj(i -> i == k ? Rational.of(k * (k - 1)) : Rational.ZERO).toList());
            rhs.add(power < forcing.size() ? forcing.get(power) : Rational.ZERO);
            origins.add(new RowOrigin(origins.size(), "residual x^" + power));
        }
        for (Condition c : conditions) {
            var row = new ArrayList<Rational>();
            Rational power = Rational.ONE;
            if (c.derivative() == 1) row.add(Rational.ZERO);
            for (int i = c.derivative(); i <= degree; i++) {
                row.add(c.derivative() == 0 ? power : power.multiply(Rational.of(i)));
                power = power.multiply(c.x());
            }
            rows.add(row);
            rhs.add(c.value());
            origins.add(new RowOrigin(origins.size(), c.toString()));
        }
        var result = new ExactRrefSolver().solveCoefficients(new ExactMatrix(rows), new ExactVector(rhs),
            variables, origins, budget);
        result.reduction().flatMap(ExactRrefReduction::particularSolution).ifPresent(candidate -> {
            if (!verifies(candidate.values(), forcing, conditions)) {
                throw new IllegalStateException("Nonzero residual or boundary mismatch");
            }
        });
        return result;
    }

    public static boolean verifies(List<Rational> a, List<Rational> forcing, List<Condition> conditions) {
        for (int i = 2; i < Math.max(a.size(), forcing.size() + 2); i++) {
            Rational actual = i < a.size() ? a.get(i).multiply(Rational.of((long) i * (i - 1))) : Rational.ZERO;
            Rational expected = i - 2 < forcing.size() ? forcing.get(i - 2) : Rational.ZERO;
            if (!actual.equals(expected)) return false;
        }
        for (Condition c : conditions) {
            Rational y = Rational.ZERO;
            Rational slope = Rational.ZERO;
            for (int i = a.size() - 1; i >= 0; i--) {
                slope = slope.multiply(c.x()).add(y);
                y = y.multiply(c.x()).add(a.get(i));
            }
            if (!(c.derivative() == 0 ? y : slope).equals(c.value())) return false;
        }
        return true;
    }
}
