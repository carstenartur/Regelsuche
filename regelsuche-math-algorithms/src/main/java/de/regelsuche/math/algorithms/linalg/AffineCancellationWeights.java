package de.regelsuche.math.algorithms.linalg;

import de.regelsuche.math.algorithms.equivalence.Monomial;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.representation.RepresentationBridge.Budget;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.IntStream;

/** Positive primitive integer weights that cancel the variable part of a small affine circuit. */
public final class AffineCancellationWeights {
    public static final int MAX_FORMS = 8;
    private static final int MAX_VARIABLES = 8;
    private static final int MAX_COEFFICIENT = 999_999;

    private AffineCancellationWeights() {}

    /** Returns a witness only for a one-dimensional kernel with every form used. */
    public static Optional<List<Integer>> find(List<Polynomial> forms) {
        if (forms.size() < 2 || forms.size() > MAX_FORMS) return Optional.empty();
        var variables = new TreeSet<String>();
        for (var form : forms) {
            if (form.termCount() > MAX_VARIABLES + 1 || form.coefficientMagnitudeExceeds(MAX_COEFFICIENT)) return Optional.empty();
            for (var monomial : form.terms().keySet()) {
                var powers = monomial.powers();
                if (powers.isEmpty()) continue;
                if (powers.size() != 1 || powers.values().iterator().next() != 1) return Optional.empty();
                variables.add(powers.keySet().iterator().next());
            }
            if (variables.size() > MAX_VARIABLES) return Optional.empty();
        }
        if (variables.isEmpty()) return Optional.empty();
        var rows = new ArrayList<List<Rational>>();
        var origins = new ArrayList<RowOrigin>();
        for (String variable : variables) {
            var term = Monomial.variable(variable);
            rows.add(forms.stream().map(form -> form.terms().getOrDefault(term, Rational.ZERO)).toList());
            origins.add(new RowOrigin(origins.size(), variable));
        }
        var columns = IntStream.range(0, forms.size()).mapToObj(i -> "w" + i).toList();
        var result = new ExactRrefSolver().solveHomogeneous(new ExactMatrix(rows), columns, origins, new Budget(16_384));
        if (result.reduction().isEmpty()) return Optional.empty();
        var basis = result.reduction().orElseThrow().nullspaceBasis();
        if (basis.size() != 1) return Optional.empty();

        // The RREF basis has one free coordinate equal to +1, fixing its orientation.
        var ray = basis.getFirst().values();
        BigInteger denominator = BigInteger.ONE;
        for (var value : ray) {
            if (value.numerator().signum() <= 0) return Optional.empty();
            denominator = denominator.divide(denominator.gcd(value.denominator())).multiply(value.denominator());
            if (denominator.compareTo(BigInteger.valueOf(MAX_COEFFICIENT)) > 0) return Optional.empty();
        }
        var weights = new ArrayList<Integer>();
        for (var value : ray) {
            var weight = denominator.divide(value.denominator()).multiply(value.numerator());
            if (weight.compareTo(BigInteger.valueOf(MAX_COEFFICIENT)) > 0) return Optional.empty();
            weights.add(weight.intValueExact());
        }
        return Optional.of(List.copyOf(weights));
    }
}
