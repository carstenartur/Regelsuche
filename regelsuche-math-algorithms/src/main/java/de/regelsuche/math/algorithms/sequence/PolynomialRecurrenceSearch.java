package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Limits;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Model;

/** Exact bounded search. Each series contributes training windows and reserves its final available window for validation. */
final class PolynomialRecurrenceSearch {
    private PolynomialRecurrenceSearch() {}

    private record Shape(int order, int nDegree, int xDegree) {
        int block() { return (nDegree + 1) * (xDegree + 1); }
        int width() { return (order + 1) * block(); }
    }

    /** Independent scaling of each homogeneous equation leaves its nullspace unchanged. */
    interface Window {
        List<BigInteger> integers(int start, int width, RecurrenceWork work);
    }

    record Series(BigInteger parameter, int firstIndex, int length, Window window) {}

    static Optional<Model> search(List<Series> samples, Limits limits, RecurrenceWork work) {
        int count = limits.maximumOrder() * (limits.maximumIndexDegree() + 1) * (limits.maximumParameterDegree() + 1);
        work.charge((long) count * (3 + Integer.SIZE - Integer.numberOfLeadingZeros(count)));
        var shapes = new ArrayList<Shape>(count);
        for (int order = 1; order <= limits.maximumOrder(); order++) {
            for (int n = 0; n <= limits.maximumIndexDegree(); n++) {
                for (int x = 0; x <= limits.maximumParameterDegree(); x++) shapes.add(new Shape(order, n, x));
            }
        }
        shapes.sort(Comparator.comparingInt(Shape::width).thenComparingInt(Shape::order)
                .thenComparingInt(Shape::nDegree).thenComparingInt(Shape::xDegree));
        for (Shape shape : shapes) {
            var model = fit(samples, shape, limits, work);
            if (model != null) return Optional.of(model);
        }
        return Optional.empty();
    }

    private static Model fit(List<Series> samples, Shape shape, Limits limits, RecurrenceWork work) {
        work.charge(samples.size());
        long rows = 0;
        for (Series series : samples) rows += Math.max(0, series.length() - shape.order() - 1);
        if (rows < shape.width() - 1) return null;
        var kernel = new IntegerRowKernel(shape.width(), work);
        for (Series series : samples) {
            if (series.length() <= shape.order() + 1) continue;
            var powers = powers(series.parameter(), shape.xDegree(), work);
            for (int start = 0; start < series.length() - shape.order() - 1; start++) {
                kernel.append(row(series, start, shape, powers, work));
                if (kernel.fullRank()) return null;
            }
        }
        BigInteger[] direction = kernel.uniqueDirection();
        if (direction == null) return null;
        work.charge(3L * shape.width());
        if (!hasLag(direction, 0, shape.block()) || !hasLag(direction, shape.order(), shape.block())) {
            return null;
        }
        var model = new Model(shape.order(), shape.nDegree(), shape.xDegree(), direction, limits);
        return validate(samples, model, work) ? model : null;
    }

    private static BigInteger[] powers(BigInteger base, int degree, RecurrenceWork work) {
        work.charge(degree + 1L);
        var powers = new BigInteger[degree + 1];
        powers[0] = BigInteger.ONE;
        for (int i = 1; i <= degree; i++) powers[i] = work.multiply(powers[i - 1], base);
        return powers;
    }

    private static BigInteger[] row(Series series, int start, Shape shape, BigInteger[] parameters, RecurrenceWork work) {
        work.charge(shape.width());
        var row = new BigInteger[shape.width()];
        var terms = series.window().integers(start, shape.order() + 1, work);
        var n = powers(BigInteger.valueOf(series.firstIndex() + start), shape.nDegree(), work);
        for (int i = 0; i < n.length; i++) {
            for (int j = 0; j < parameters.length; j++) {
                var basis = work.multiply(n[i], parameters[j]);
                for (int k = 0; k <= shape.order(); k++) {
                    row[(k * n.length + i) * parameters.length + j] = work.multiply(basis, terms.get(k));
                }
            }
        }
        return row;
    }

    private static boolean hasLag(BigInteger[] direction, int lag, int block) {
        for (int i = 0; i < block; i++) if (direction[lag * block + i].signum() != 0) return true;
        return false;
    }

    private static boolean validate(List<Series> samples, Model model, RecurrenceWork work) {
        boolean checkedPrediction = false;
        for (Series series : samples) {
            int last = series.length() - model.order() - 1;
            for (int start = 0; start <= last; start++) {
                var terms = series.window().integers(start, model.order() + 1, work);
                BigInteger sum = BigInteger.ZERO;
                for (int k = 0; k <= model.order(); k++) {
                    var coefficient = model.polynomial(k, series.firstIndex() + start, series.parameter(), work);
                    sum = work.add(sum, work.multiply(coefficient, terms.get(k)));
                    if (start == last && k == model.order() && coefficient.signum() != 0) checkedPrediction = true;
                }
                if (sum.signum() != 0) return false;
            }
        }
        return checkedPrediction;
    }
}
