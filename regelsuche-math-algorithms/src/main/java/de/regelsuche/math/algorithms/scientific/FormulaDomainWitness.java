package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayDeque;
import java.util.Optional;

/** Bounded search for an actual undefined prediction; absence of a witness is not a certificate. */
final class FormulaDomainWitness {
    private static final int BOX_LIMIT = 256;
    private static final int DEPTH_LIMIT = 64;

    private FormulaDomainWitness() {}

    static Optional<double[]> find(ScientificFormula formula, double[] lower, double[] upper) {
        if (formula.portableTree().isEmpty() || formula.depth() > 128 || formula.operationCount() > 1024) {
            return Optional.empty();
        }
        var pending = new ArrayDeque<Box>();
        pending.push(new Box(lower.clone(), upper.clone(), 0));
        for (int examined = 0; examined < BOX_LIMIT && !pending.isEmpty(); examined++) {
            var box = pending.pop();
            // Only a conservative enclosure can remove a whole box without probing it.
            if (FormulaDomain.finiteOn(formula, box.lower, box.upper)) continue;
            var middle = new double[lower.length];
            for (int i = 0; i < middle.length; i++) middle[i] = midpoint(box.lower[i], box.upper[i]);
            for (var point : new double[][] {middle, box.lower, box.upper}) {
                if (!Double.isFinite(formula.applyAsDouble(point))) return Optional.of(point.clone());
            }
            if (box.depth >= DEPTH_LIMIT) continue;
            for (int i = 0; i < middle.length; i++) {
                int axis = (i + box.depth) % middle.length;
                if (middle[axis] <= box.lower[axis] || middle[axis] >= box.upper[axis]) continue;
                var leftUpper = box.upper.clone();
                var rightLower = box.lower.clone();
                leftUpper[axis] = middle[axis];
                rightLower[axis] = middle[axis];
                pending.push(new Box(rightLower, box.upper, box.depth + 1));
                pending.push(new Box(box.lower, leftUpper, box.depth + 1));
                break;
            }
        }
        return Optional.empty();
    }

    private static double midpoint(double lower, double upper) {
        if (lower < 0 && upper > 0) return lower * .5 + upper * .5;
        return Math.fma(.5, upper - lower, lower);
    }

    private record Box(double[] lower, double[] upper, int depth) {}
}
