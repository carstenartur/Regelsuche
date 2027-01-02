package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Empirical agreement on specified points, in response units. Radii are hard
 * absolute bounds, not standard deviations. No probability or identity claim.
 * The caller reserves independent labels for {@link Report#confirm} and final scoring.
 */
public final class FormulaValidation {
    private FormulaValidation() {}

    public enum Status { ACCEPTED, NO_FIT, AMBIGUOUS, DOMAIN, STOPPED, HOLDOUT_FAILED }

    /** Index in the original proposal list, first incompatible row (-1 for a fit), successful deletions. */
    public record Audit(int candidate, int firstViolation, int deletions) {}

    /** Only ACCEPTED has a formula. A nonnegative nextProbe identifies the largest resolvable separation. */
    public record Report(Status status, Optional<ScientificFormula> formula, int nextProbe, List<Audit> audit) {
        public Report {
            audit = List.copyOf(audit);
            if ((status == Status.ACCEPTED) != formula.isPresent())
                throw new IllegalArgumentException("Only accepted reports carry a model");
        }

        /** Check exactly the locked model. A failed check releases no replacement. */
        public Report confirm(double[][] x, double[] y, double[] radius, EquationSearchDeadline deadline) {
            if (formula.isEmpty()) return this;
            var rows = new Rows(x, y, radius, deadline);
            int violation = rows.violation(formula.orElseThrow());
            if (deadline.stopRequested()) return decline(Status.STOPPED, audit);
            return violation < 0 ? this : decline(Status.HOLDOUT_FAILED, audit);
        }
    }

    private static Report decline(Status status, List<Audit> audit) {
        return new Report(status, Optional.empty(), -1, audit);
    }

    /** Probes are feasible, unlabelled coordinates outside the observations. No observed row is optional. */
    public static Report check(List<ScientificFormula> candidates, double[][] x, double[] y, double[] radius,
                               double[][] probes, double[] probeRadius, EquationSearchDeadline deadline) {
        var rows = new Rows(x, y, radius, deadline);
        validate(probes, probeRadius, x[0].length);
        var known = new java.util.TreeSet<double[]>(Arrays::compare);
        known.addAll(Arrays.asList(x));
        for (var point : probes) if (known.contains(point))
            throw new IllegalArgumentException("Probe already observed");

        var audit = new ArrayList<Audit>();
        var fits = new ArrayList<ScientificFormula>();
        for (var formula : candidates) {
            int violation = rows.violation(formula);
            int before = fits.size();
            if (violation < 0) rows.simplify(formula, fits);
            if (deadline.stopRequested()) return decline(Status.STOPPED, audit);
            audit.add(new Audit(audit.size(), violation, Math.max(0, fits.size() - before - 1)));
        }
        if (fits.isEmpty()) return decline(Status.NO_FIT, audit);
        return decide(fits, probes, probeRadius, deadline, audit);
    }

    static void validate(double[][] x, double[] radius, int width) {
        if (x.length == 0 || x.length != radius.length || width < 1 || width > ScientificFormula.MAX_INPUTS)
            throw new IllegalArgumentException("Expected coordinates with one absolute radius per row");
        for (int i = 0; i < x.length; i++) {
            if (x[i] == null || x[i].length != width || !Arrays.stream(x[i]).allMatch(Double::isFinite))
                throw new IllegalArgumentException("Invalid coordinates at " + i);
            CoefficientMeasurement.checkError(radius[i]);
        }
    }

    private record Rows(double[][] x, double[] y, double[] radius, EquationSearchDeadline deadline) {
        Rows {
            if (x.length != y.length || x.length == 0 || x[0] == null || !Arrays.stream(y).allMatch(Double::isFinite))
                throw new IllegalArgumentException("Expected paired finite observations");
            validate(x, radius, x[0].length);
        }

        int violation(ScientificFormula f) {
            for (int i = 0; i < y.length; i++) {
                if ((i & 63) == 0 && deadline.stopRequested()) return i;
                double value = f.applyAsDouble(x[i]);
                if (!Double.isFinite(value) || !CoefficientMeasurement.compatible(value, y[i], radius[i])) return i;
            }
            return -1;
        }

        // A simplified fit must never conceal a conflicting original at an unmeasured point.
        void simplify(ScientificFormula f, List<ScientificFormula> fits) {
            fits.add(f);
            if (!FormulaTreeOps.withinBounds(f, x[0].length, EquationCandidateBudget.standard())) return;
            while (!deadline.stopRequested()) {
                var smaller = removeOne(f);
                if (smaller == null) return;
                fits.add(smaller);
                f = smaller;
            }
        }

        // Greedy preorder. Try either summand and the minuend, preserving the signs of retained terms.
        private ScientificFormula removeOne(ScientificFormula f) {
            var nodes = FormulaTreeOps.subtrees(f.tree());
            for (int i = 0; i < nodes.size() && !deadline.stopRequested(); i++) {
                if (!(nodes.get(i) instanceof FunctionExpr fn) || ScientificFormula.isLiteral(fn)) continue;
                int count = switch (ScientificFormula.operation(fn)) {
                    case ADD -> 2;
                    case SUBTRACT -> 1;
                    default -> 0;
                };
                for (int j = 0; j < count; j++) {
                    var tree = FormulaTreeOps.replace(f.tree(), i, fn.arguments().get(j));
                    var candidate = ScientificFormula.fromPortableTree(tree, x[0].length);
                    if (violation(candidate) < 0) return candidate;
                }
            }
            return null;
        }
    }

    private static Report decide(List<ScientificFormula> fits, double[][] probes, double[] radius,
                                 EquationSearchDeadline deadline, List<Audit> audit) {
        CoefficientMeasurement.Separation best = null;
        int next = -1;
        boolean conflict = false;
        for (int i = 0; i < probes.length; i++) {
            double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
            for (var f : fits) {
                if (deadline.stopRequested()) return decline(Status.STOPPED, audit);
                double value = f.applyAsDouble(probes[i]);
                if (!Double.isFinite(value)) return decline(Status.DOMAIN, audit);
                low = Math.min(low, value);
                high = Math.max(high, value);
            }
            // Closed intervals overlap iff their extreme centres are at most two radii apart.
            // Separation handles overflow exactly. Its roundoff guard affects measurement advice only.
            var gap = CoefficientMeasurement.Separation.at(low, high, radius[i]);
            if (gap != null && (best == null || gap.exceeds(best))) {
                best = gap;
                next = i;
            }
            if (Double.isFinite(2 * radius[i]) && !CoefficientMeasurement.compatible(low, high, 2 * radius[i]))
                conflict = true;
        }
        if (deadline.stopRequested()) return decline(Status.STOPPED, audit);
        if (conflict || best != null) return new Report(Status.AMBIGUOUS, Optional.empty(), next, audit);
        return new Report(Status.ACCEPTED, fits.stream().min(ScientificFormula::compareSize), -1, audit);
    }
}
