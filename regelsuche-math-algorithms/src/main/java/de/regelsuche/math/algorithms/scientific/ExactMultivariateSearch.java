package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ModularKernel;
import de.regelsuche.math.algorithms.scientific.ObservedPolynomialBases.Term;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

/** Bounded exact regression. A verified one-dimensional kernel determines the coefficients uniquely. */
final class ExactMultivariateSearch {
    private static final int SCREEN_ROWS = 24;
    private static final int WORK_PER_DESIGN = 150_000;
    private static final int TOTAL_WORK = 5_000_000;

    private ExactMultivariateSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y, int[][] folds) {
        var targets = new ExactRational[y.length];
        for (int i = 0; i < y.length; i++) {
            targets[i] = ExactObservedPolynomial.observed(y[i]);
            if (targets[i] == null) return List.of();
        }
        var models = new LinkedHashMap<String, EquationModel>();
        long remaining = TOTAL_WORK;
        for (var terms : ObservedPolynomialBases.designs(x, folds[0])) {
            if (remaining <= 0) break;
            var matrix = screeningDesign(terms, targets, folds[0]);
            if (matrix == null) continue;
            var limits = ModularKernel.Limits.defaults(new IterationLimits(Math.min(WORK_PER_DESIGN, remaining), 512, 2000));
            var result = ModularKernel.search(matrix, ModularKernel.Strength.COMPLETE_KERNEL, limits, () -> false);
            remaining -= result.work();
            result.certificate().ifPresent(certificate -> {
                var model = accepted(terms, targets, certificate, folds);
                if (model != null) models.putIfAbsent(model.expression(), model);
            });
        }
        return List.copyOf(models.values());
    }

    private static ExactMatrix screeningDesign(List<Term> terms, ExactRational[] y, int[] fit) {
        int count = Math.min(SCREEN_ROWS, fit.length);
        if (count <= terms.size() + 1) return null;
        var rows = new ArrayList<List<Rational>>(count);
        var distinct = new HashSet<List<Rational>>();
        for (int i = 0; i < count; i++) {
            int index = fit[i * (fit.length - 1) / (count - 1)];
            var row = new ArrayList<Rational>(terms.size()+2);
            row.add(Rational.ONE);
            for (Term term : terms) row.add(Rational.fromExact(term.values()[index]));
            distinct.add(List.copyOf(row));
            row.add(Rational.fromExact(y[index].negate()));
            rows.add(row);
        }
        return distinct.size() > terms.size()+1 ? new ExactMatrix(rows) : null;
    }

    private static EquationModel accepted(List<Term> terms, ExactRational[] y, ModularKernel.Certificate proof, int[][] folds) {
        int target = terms.size()+1;
        if (!proof.freeColumns().equals(List.of(target))) return null;
        var coefficients = new ExactRational[target];
        int axes = 0;
        for (int i = 0; i < coefficients.length; i++) {
            coefficients[i] = proof.projection().rows().get(i).get(target).exactValue();
            if (i > 0 && !coefficients[i].isZero()) axes |= terms.get(i-1).axes();
        }
        if (Integer.bitCount(axes) < 2 || !ExactObservedPolynomial.representable(coefficients)) return null;
        for (int[] rows : folds) {
            if (!matches(terms, coefficients, y, rows)) return null;
        }
        ScientificFormula formula = formula(terms, coefficients);
        return new EquationModel("observed_exact_multivariate", formula.expression(), formula.boundedOperationCount()+1, 0, formula);
    }

    private static boolean matches(List<Term> terms, ExactRational[] coeff, ExactRational[] y, int[] rows) {
        for (int row : rows) {
            ExactRational predicted = coeff[0];
            for (int i = 0; i < terms.size(); i++) {
                predicted = predicted.add(coeff[i+1].multiply(terms.get(i).values()[row]));
            }
            if (!predicted.equals(y[row])) return false;
        }
        return true;
    }

    private static ScientificFormula formula(List<Term> terms, ExactRational[] coeff) {
        ScientificFormula sum = coeff[0].isZero() ? null : ExactObservedPolynomial.fraction(coeff[0]);
        for (int i = 0; i < terms.size(); i++) {
            var c = coeff[i + 1];
            if (c.isZero()) continue;
            var term = terms.get(i).expression();
            if (!c.equals(ExactRational.ONE)) term = ExactObservedPolynomial.fraction(c).multiply(term);
            sum = sum == null ? term : sum.add(term);
        }
        return sum;
    }
}
