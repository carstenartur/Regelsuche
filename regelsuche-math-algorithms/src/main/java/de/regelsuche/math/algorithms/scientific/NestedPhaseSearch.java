package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Finds candidate one-dimensional coordinates before fitting a free angular frequency in their units. */
final class NestedPhaseSearch {
    private static final int LIMIT = 3;
    private record Axis(ScientificFormula argument, double roughness, long signature) {}
    private final double ceiling;
    private final double[] target;
    private final double energy;
    private final Integer[] order;
    private final List<Axis> axes = new ArrayList<>();

    NestedPhaseSearch(double[] centered) {
        this(centered, 0.35);
    }

    NestedPhaseSearch(double[] centered, double ceiling) {
        this.ceiling = ceiling;
        target = centered;
        double sum = 0;
        order = new Integer[centered.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
            sum += centered[i] * centered[i];
        }
        energy = sum;
    }

    void consider(ScientificFormula argument, double[] values) {
        for (double value : values) if (!Double.isFinite(value)) return;
        Arrays.sort(order, Comparator.comparingDouble(i -> values[i]));
        double min = values[order[0]];
        double max = values[order[order.length - 1]];
        double span = max - min;
        if (!(span > 0 && Double.isFinite(span))) return;
        double sum = 0;
        for (int i = 1; i < order.length; i++) {
            double step = target[order[i]] - target[order[i - 1]];
            sum += step * step;
        }
        double roughness = sum / (2 * energy);
        if (!(roughness < ceiling) || axes.size() == LIMIT && roughness >= axes.getLast().roughness) return;
        // Equivalent up to an offset, sign or unit conversion: the free frequency and phase already cover it.
        long signature = 1;
        double orientation = 1;
        for (double value : values) {
            if (value != values[0]) {
                orientation = Math.signum(value - values[0]);
                break;
            }
        }
        for (double value : values) signature = signature * 31 + Math.round((value - values[0]) / span * orientation * 1e8);
        for (var axis : axes) if (axis.signature == signature) return;
        axes.add(new Axis(argument, roughness, signature));
        axes.sort(Comparator.comparingDouble(Axis::roughness));
        if (axes.size() > LIMIT) axes.removeLast();
    }

    List<ScientificFormula> coordinates() {
        return axes.stream().map(Axis::argument).toList();
    }

    void fit(double[][] x, double[] y, List<EquationModel> models) {
        for (var axis : axes) {
            var coordinates = new double[x.length][1];
            for (int i = 0; i < x.length; i++) coordinates[i][0] = axis.argument.applyAsDouble(x[i]);
            double omega = HarmonicFrequencySearch.estimate(coordinates, y, 0);
            if (!(omega > 0 && Double.isFinite(omega))) continue;
            var phase = ScientificFormula.literal(omega).multiply(axis.argument);
            double[] sine = new double[x.length];
            double[] cosine = new double[x.length];
            for (int i = 0; i < x.length; i++) {
                double angle = coordinates[i][0] * omega;
                sine[i] = Math.sin(angle);
                cosine[i] = Math.cos(angle);
            }
            double[] c = CenteredLeastSquares.solve(new double[][] {sine.clone(), cosine.clone()}, y.clone());
            double offset = 0;
            for (int i = 0; i < x.length; i++) offset += (y[i] - c[0] * sine[i] - c[1] * cosine[i]) / y.length;
            if (!Double.isFinite(offset) || !Double.isFinite(c[0]) || !Double.isFinite(c[1])) continue;
            var formula = ScientificFormula.literal(offset).add(ScientificFormula.literal(c[0]).multiply(phase.sin()))
                    .add(ScientificFormula.literal(c[1]).multiply(phase.cos()));
            NestedArgumentSearch.add(models, formula, 4);
        }
    }
}
