package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/**
 * Bounded active-face proposals for a small identity-Hessian quadratic program.
 * Face equations use the existing column-pivoted QR kernel. This is a proposal mechanism:
 * cycling, dependent faces or an unfinished correction return no candidate, and the caller
 * independently checks primal feasibility and the original numerical duality gap. Dual
 * active-set background: Goldfarb and Idnani (1983), doi:10.1007/BF02591962. This own bounded
 * proposal reuses Regelsuche's QR and does not implement that paper's full factor updates.
 */
final class AffineSchedulePolisher {
    record Candidate(double[][] point, double[][] boxes, double[] affine,
                     double[][] upper, double[][] lower) {}
    private record Inequality(int first, int second, int sign, double bound, int kind, int row, int column) {
        double norm() { return second < 0 ? 1 : Math.sqrt(2); }
        double value(double[] point) { return sign * (point[first] - (second < 0 ? 0 : point[second])); }
        double[] normal(int dimension) {
            double[] result = new double[dimension];
            result[first] = sign / norm();
            if (second >= 0) result[second] = -sign / norm();
            return result;
        }
    }
    private record Equality(int row, double[] normal, double bound, double norm) {}
    private record Face(double[] point, double[] coefficients, double[][] vectors) {}
    private final double[][] normals, rateBounds;
    private final double[] rhs, lower, upper;
    private final int rows, columns, dimension;
    private final Runnable charge;
    private final List<Equality> equalities = new ArrayList<>();
    private final List<Inequality> inequalities = new ArrayList<>();
    private final List<Double> seeds = new ArrayList<>();

    AffineSchedulePolisher(double[][] normals, double[] rhs, double[] lower, double[] upper,
                           double[][] rateBounds, Runnable charge) {
        this.normals = normals; this.rhs = rhs; this.lower = lower; this.upper = upper;
        this.rateBounds = rateBounds; this.charge = charge;
        rows = normals.length; columns = lower.length; dimension = rows * columns;
    }

    Candidate propose(double[][] boxes, double[][] upperSlews, double[][] lowerSlews) {
        prepare(boxes, upperSlews, lowerSlews);
        var active = initialFace();
        var seen = new HashSet<List<Integer>>();
        for (int attempt = 0; attempt < 128; attempt++) {
            charge.run();
            List<Integer> key = active.stream().sorted().toList();
            if (!seen.add(key)) return null;
            Face face = solve(active);
            if (face == null) {
                if (active.isEmpty()) return null;
                active.remove(active.size() - 1);
                continue;
            }
            int negative = negativeMultiplier(face, active.size());
            if (negative >= 0) { active.remove(negative); continue; }
            int violated = worstViolation(face.point());
            if (violated < 0) return candidate(face, active);
            if (active.contains(violated)) return null;
            if (active.size() + equalities.size() == dimension) {
                int blocking = blockingDual(face, active, violated);
                if (blocking < 0) return null;
                active.remove(blocking);
            }
            active.add(violated);
        }
        return null;
    }

    private void prepare(double[][] boxes, double[][] upperSlews, double[][] lowerSlews) {
        for (int i = 0; i < rows; i++) {
            charge.run();
            double norm = 0;
            for (double value : normals[i]) norm = Math.hypot(norm, value);
            if (norm > 0) {
                double[] vector = new double[dimension];
                for (int j = 0; j < columns; j++) vector[i * columns + j] = normals[i][j] / norm;
                equalities.add(new Equality(i, vector, rhs[i] / norm, norm));
            }
            for (int j = 0; j < columns; j++) {
                int first = i * columns + j;
                add(new Inequality(first, -1, 1, upper[j], 0, i, j), Math.max(0, boxes[i][j]));
                add(new Inequality(first, -1, -1, -lower[j], 0, i, j), Math.max(0, -boxes[i][j]));
                if (i < rows - 1) {
                    add(new Inequality(first, first + columns, -1, rateBounds[i][j], 1, i, j), upperSlews[i][j]);
                    add(new Inequality(first, first + columns, 1, rateBounds[i][j], 2, i, j), lowerSlews[i][j]);
                }
            }
        }
    }

    private void add(Inequality inequality, double seed) { inequalities.add(inequality); seeds.add(seed); }

    private ArrayList<Integer> initialFace() {
        var order = new ArrayList<Integer>();
        for (int i = 0; i < inequalities.size(); i++) if (seeds.get(i) > 0) order.add(i);
        order.sort(Comparator.comparingDouble((Integer i) -> seeds.get(i)).reversed().thenComparingInt(i -> i));
        return new ArrayList<>(order.subList(0, Math.min(order.size(), dimension - equalities.size())));
    }

    private Face solve(List<Integer> active) {
        int count = equalities.size() + active.size();
        if (count == 0) return new Face(new double[dimension], new double[0], new double[0][]);
        double[][] vectors = new double[count][];
        double[] response = new double[count];
        for (int i = 0; i < equalities.size(); i++) {
            vectors[i] = equalities.get(i).normal(); response[i] = equalities.get(i).bound();
        }
        for (int i = 0; i < active.size(); i++) {
            Inequality constraint = inequalities.get(active.get(i));
            vectors[equalities.size() + i] = constraint.normal(dimension);
            response[equalities.size() + i] = constraint.bound() / constraint.norm();
        }
        double[] coefficients = solveCoefficients(vectors, response);
        if (coefficients == null) return null;
        double[] point = new double[dimension];
        for (int i = 0; i < count; i++) {
            charge.run();
            if (!Double.isFinite(coefficients[i])) return null;
            for (int j = 0; j < dimension; j++) point[j] = Math.fma(coefficients[i], vectors[i][j], point[j]);
        }
        for (double value : point) if (!Double.isFinite(value)) return null;
        return new Face(point, coefficients, vectors);
    }

    private double[] solveCoefficients(double[][] vectors, double[] response) {
        int count = vectors.length;
        double[][] gram = new double[count][count];
        for (int i = 0; i < count; i++) for (int j = 0; j < count; j++) {
            charge.run();
            for (int k = 0; k < dimension; k++) gram[i][j] = Math.fma(vectors[i][k], vectors[j][k], gram[i][j]);
        }
        // Reserve one bounded column-pair unit per QR deflation; inner vector lengths are <=256.
        for (int i = 0; i < count; i++) for (int j = 0; j < count; j++) charge.run();
        return CenteredLeastSquares.solveUncenteredFullRank(gram, response);
    }

    /** At a full face a new violated normal is dependent. Move in dual space until one
     * existing nonnegative multiplier blocks that direction, and release that inequality. */
    private int blockingDual(Face face, List<Integer> active, int entering) {
        double[] normal = inequalities.get(entering).normal(dimension);
        double[] response = new double[face.vectors().length];
        for (int i = 0; i < response.length; i++) {
            charge.run();
            for (int j = 0; j < dimension; j++) response[i] = Math.fma(face.vectors()[i][j], normal[j], response[i]);
        }
        double[] direction = solveCoefficients(face.vectors(), response);
        if (direction == null) return -1;
        double distance = Double.POSITIVE_INFINITY;
        int blocking = -1;
        for (int i = 0; i < active.size(); i++) {
            double change = direction[equalities.size() + i];
            if (change > 1e-12) {
                double step = Math.max(0, -face.coefficients()[equalities.size() + i]) / change;
                if (step < distance) { distance = step; blocking = i; }
            }
        }
        return blocking;
    }

    private int negativeMultiplier(Face face, int activeSize) {
        double largestPositiveCoefficient = 1e-12;
        int remove = -1;
        for (int i = 0; i < activeSize; i++) {
            double coefficient = face.coefficients()[equalities.size() + i];
            if (coefficient > largestPositiveCoefficient) { largestPositiveCoefficient = coefficient; remove = i; }
        }
        return remove;
    }

    private int worstViolation(double[] point) {
        double worst = 1e-12;
        int index = -1;
        for (int i = 0; i < inequalities.size(); i++) {
            charge.run();
            Inequality constraint = inequalities.get(i);
            double violation = (constraint.value(point) - constraint.bound()) / constraint.norm();
            if (violation > worst) { worst = violation; index = i; }
        }
        return index;
    }

    private Candidate candidate(Face face, List<Integer> active) {
        double[][] point = new double[rows][columns], boxes = new double[rows][columns];
        double[][] up = new double[rows - 1][columns], down = new double[rows - 1][columns];
        double[] affine = new double[rows];
        for (int i = 0; i < rows; i++) System.arraycopy(face.point(), i * columns, point[i], 0, columns);
        for (int i = 0; i < equalities.size(); i++) affine[equalities.get(i).row()] = -face.coefficients()[i] / equalities.get(i).norm();
        for (int i = 0; i < active.size(); i++) {
            Inequality constraint = inequalities.get(active.get(i));
            double multiplier = Math.max(0, -face.coefficients()[equalities.size() + i]) / constraint.norm();
            if (constraint.kind() == 0) boxes[constraint.row()][constraint.column()] += constraint.sign() * multiplier;
            else if (constraint.kind() == 1) up[constraint.row()][constraint.column()] = multiplier;
            else down[constraint.row()][constraint.column()] = multiplier;
        }
        return new Candidate(point, boxes, affine, up, down);
    }
}
