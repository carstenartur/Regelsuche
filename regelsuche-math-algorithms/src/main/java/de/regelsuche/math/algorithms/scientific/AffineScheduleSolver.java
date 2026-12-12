package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.Optional;
import java.util.concurrent.CancellationException;

/**
 * Dykstra corrections for boxes, affine rows and whole upper/lower slew chains.
 * Nonnegative edge multipliers represent the polar cones of the unbounded chain sets.
 */
final class AffineScheduleSolver {
    private final BoundedAffineScheduleProjection.Options options;
    private final CertificateWork work;
    private final double[] times, targets, reference, scales, lower, upper, rates;
    private final double[][] coefficients;
    private double[][] point, boxes, normals, upperSlews, lowerSlews, rateBounds, rateOffsets;
    private double[] multipliers, rhs, normalizedLower, normalizedUpper;
    private int evaluations, sweeps;

    AffineScheduleSolver(BoundedAffineScheduleProjection.Request request,
                         BoundedAffineScheduleProjection.Options options, CertificateWork work) {
        this.options = options; this.work = work;
        times = request.times(); targets = request.targets(); reference = request.reference();
        scales = request.scales(); lower = request.bounds().lower(); upper = request.bounds().upper();
        rates = request.maximumRates(); coefficients = request.coefficients();
    }

    BoundedAffineScheduleProjection.Result solve() {
        try {
            if (!prepare()) return result(BoundedAffineProjection.Status.INFEASIBLE, null, "LOCAL_AFFINE_ROW_UNREACHABLE");
            while (sweeps < options.maximumSweeps()) {
                projectBoxes();
                projectAffineRows();
                projectSlews();
                sweeps++;
                var accepted = checkedSchedule();
                if (accepted != null) return result(BoundedAffineProjection.Status.FEASIBLE, accepted, "PRIMAL_AND_DUAL_TOLERANCES_MET");
                if (sweeps == 64) {
                    var polished = polish();
                    if (polished != null) return result(BoundedAffineProjection.Status.FEASIBLE, polished, "POLISHED_PRIMAL_AND_DUAL_TOLERANCES_MET");
                }
            }
            return result(BoundedAffineProjection.Status.RESOURCE_LIMIT, null, "SWEEP_LIMIT");
        } catch (EvaluationLimit limit) {
            return result(BoundedAffineProjection.Status.RESOURCE_LIMIT, null, "CONSTRAINT_EVALUATION_LIMIT");
        } catch (ArithmeticException numerical) {
            return result(BoundedAffineProjection.Status.NUMERICAL_FAILURE, null, numerical.getMessage());
        }
    }

    private BoundedAffineScheduleProjection.Schedule polish() {
        int dimension = times.length * reference.length;
        if (dimension > 256) return null;
        long cells = 12L * dimension * dimension + 84L * dimension + 14L * times.length + 8L * reference.length;
        if (cells > 1_000_000 || work != null && cells > work.remainingLimits().maximumTerms()) return null;
        if (work != null) work.cells(cells);
        var polisher = new AffineSchedulePolisher(normals, rhs, normalizedLower, normalizedUpper, rateBounds, this::charge);
        var candidate = polisher.propose(boxes, upperSlews, lowerSlews);
        if (candidate == null) return null;
        double[][] oldPoint = point, oldBoxes = boxes, oldUpper = upperSlews, oldLower = lowerSlews;
        double[] oldAffine = multipliers;
        point = candidate.point(); boxes = candidate.boxes(); multipliers = candidate.affine();
        upperSlews = candidate.upper(); lowerSlews = candidate.lower();
        var accepted = checkedSchedule();
        if (accepted == null) {
            point = oldPoint; boxes = oldBoxes; multipliers = oldAffine; upperSlews = oldUpper; lowerSlews = oldLower;
        }
        return accepted;
    }

    private boolean prepare() {
        checkCancellation();
        int rows = times.length, columns = reference.length;
        if (work != null) work.cells(20L * rows * columns + 14L * rows + 8L * columns);
        point = new double[rows][columns]; boxes = new double[rows][columns];
        normals = new double[rows][columns]; upperSlews = new double[rows - 1][columns];
        lowerSlews = new double[rows - 1][columns]; rateOffsets = new double[rows][columns];
        rateBounds = new double[rows - 1][columns]; multipliers = new double[rows]; rhs = new double[rows];
        normalizedLower = new double[columns]; normalizedUpper = new double[columns];
        for (int j = 0; j < columns; j++) {
            normalizedLower[j] = finite((lower[j] - reference[j]) / scales[j]);
            normalizedUpper[j] = finite((upper[j] - reference[j]) / scales[j]);
            if (lower[j] != reference[j] && normalizedLower[j] == 0
                    || upper[j] != reference[j] && normalizedUpper[j] == 0)
                throw new ArithmeticException("BOX_SCALE_UNDERFLOW");
        }
        for (int i = 0; i < rows; i++) {
            charge();
            if (!prepareRow(i)) return false;
            if (i > 0) for (int j = 0; j < columns; j++) {
                double allowed = finite(rates[j] * (times[i] - times[i - 1]));
                if (rates[j] != 0 && allowed == 0) throw new ArithmeticException("RATE_SCALE_UNDERFLOW");
                rateBounds[i - 1][j] = finite(allowed / scales[j]);
                if (allowed != 0 && rateBounds[i - 1][j] == 0) throw new ArithmeticException("RATE_SCALE_UNDERFLOW");
                rateOffsets[i][j] = finite(rateOffsets[i - 1][j] + rateBounds[i - 1][j]);
            }
        }
        return true;
    }

    private boolean prepareRow(int i) {
        double minimum = 0, maximum = 0, magnitude = Math.abs(targets[i]), origin = 0, norm = 0;
        for (int j = 0; j < reference.length; j++) {
            double a = coefficients[i][j];
            double first = finite(a * lower[j]), second = finite(a * upper[j]);
            minimum = finite(minimum + Math.min(first, second));
            maximum = finite(maximum + Math.max(first, second));
            magnitude = finite(magnitude + Math.max(Math.abs(first), Math.abs(second)));
            origin = finite(Math.fma(a, reference[j], origin));
            normals[i][j] = finite(a * scales[j]);
            if (a != 0 && normals[i][j] == 0) throw new ArithmeticException("AFFINE_SCALE_UNDERFLOW");
            norm = finite(Math.hypot(norm, normals[i][j]));
        }
        double tolerance = tolerance(magnitude);
        if (targets[i] < minimum - tolerance || targets[i] > maximum + tolerance) return false;
        rhs[i] = finite(targets[i] - origin);
        if (norm == 0) return Math.abs(rhs[i]) <= tolerance;
        rhs[i] = finite(rhs[i] / norm);
        for (int j = 0; j < reference.length; j++) {
            double old = normals[i][j];
            normals[i][j] /= norm;
            if (old != 0 && normals[i][j] == 0) throw new ArithmeticException("AFFINE_NORMAL_UNDERFLOW");
        }
        return true;
    }

    private void projectBoxes() {
        for (int i = 0; i < times.length; i++) for (int j = 0; j < reference.length; j++) {
            charge();
            double input = finite(point[i][j] + boxes[i][j]);
            point[i][j] = Math.clamp(input, normalizedLower[j], normalizedUpper[j]);
            boxes[i][j] = finite(input - point[i][j]);
        }
    }

    private void projectAffineRows() {
        for (int i = 0; i < times.length; i++) {
            charge();
            double dot = 0, normSquared = 0;
            for (int j = 0; j < reference.length; j++) {
                point[i][j] = finite(Math.fma(multipliers[i], normals[i][j], point[i][j]));
                dot = finite(Math.fma(normals[i][j], point[i][j], dot));
                normSquared = finite(Math.fma(normals[i][j], normals[i][j], normSquared));
            }
            if (normSquared == 0) continue;
            multipliers[i] = finite((dot - rhs[i]) / normSquared);
            for (int j = 0; j < reference.length; j++)
                point[i][j] = finite(Math.fma(-multipliers[i], normals[i][j], point[i][j]));
        }
    }

    private void projectSlews() {
        for (int j = 0; j < reference.length; j++) {
            projectChain(j, 1, lowerSlews);
            projectChain(j, -1, upperSlews);
        }
    }

    /**
     * sign=1: u[i]-u[i+1] <= bound; sign=-1: u[i+1]-u[i] <= bound.
     * The shift sign*u[i]+cumulativeBound[i] turns either chain into a nondecreasing cone.
     * Its correction is A^T lambda with lambda>=0, not an arbitrary finite-support vector.
     */
    private void projectChain(int column, int sign, double[][] multipliersByEdge) {
        int count = times.length;
        double[] input = new double[count], shifted = new double[count];
        double inputMagnitude = 1;
        boolean alreadyFeasible = true;
        for (int i = 0; i < count; i++) {
            charge();
            double edge = i < count - 1 ? multipliersByEdge[i][column] : 0;
            double previous = i > 0 ? multipliersByEdge[i - 1][column] : 0;
            input[i] = finite(point[i][column] + sign * (edge - previous));
            inputMagnitude = Math.max(inputMagnitude, Math.abs(input[i]));
            shifted[i] = finite(sign * input[i] + rateOffsets[i][column]);
            if (i > 0) alreadyFeasible &= sign * (input[i - 1] - input[i]) <= rateBounds[i - 1][column];
        }
        if (alreadyFeasible) {
            for (int i = 0; i < count; i++) {
                point[i][column] = input[i];
                if (i < count - 1) multipliersByEdge[i][column] = 0;
            }
            return;
        }
        double[] projected = MonotoneChainProjection.project(shifted, this::charge);
        double prefix = 0, normalTolerance = finite(128 * Math.ulp(inputMagnitude) * count);
        for (int i = 0; i < count; i++) {
            charge();
            double correction = finite(input[i] - sign * (projected[i] - rateOffsets[i][column]));
            prefix = finite(prefix + correction);
            if (i < count - 1) {
                double multiplier = sign * prefix;
                if (multiplier < -normalTolerance) throw new ArithmeticException("MONOTONE_POLAR_CONE_UNRESOLVED");
                multipliersByEdge[i][column] = Math.max(0, multiplier);
            }
        }
        if (Math.abs(prefix) > normalTolerance) throw new ArithmeticException("MONOTONE_NORMAL_SUM_UNRESOLVED");
        // Reconstruct from nonnegative multipliers: the dual correction lies in the chain's
        // polar cone even when pooling arithmetic leaves a tiny nonzero total residual.
        for (int i = 0; i < count; i++) {
            charge();
            double edge = i < count - 1 ? multipliersByEdge[i][column] : 0;
            double previous = i > 0 ? multipliersByEdge[i - 1][column] : 0;
            point[i][column] = finite(input[i] - sign * (edge - previous));
        }
    }

    private BoundedAffineScheduleProjection.Schedule checkedSchedule() {
        int rows = times.length, columns = reference.length;
        double[][] controls = new double[rows][columns], normalized = new double[rows][columns];
        double maxResidual = 0, maxRateExcess = 0, squareDistance = 0;
        boolean feasible = true;
        for (int i = 0; i < rows; i++) {
            charge();
            double value = 0, magnitude = Math.abs(targets[i]);
            for (int j = 0; j < columns; j++) {
                controls[i][j] = Math.clamp(finite(Math.fma(scales[j], point[i][j], reference[j])), lower[j], upper[j]);
                normalized[i][j] = finite((controls[i][j] - reference[j]) / scales[j]);
                squareDistance = finite(Math.fma(normalized[i][j], normalized[i][j], squareDistance));
                value = finite(Math.fma(coefficients[i][j], controls[i][j], value));
                magnitude = finite(magnitude + Math.abs(finite(coefficients[i][j] * controls[i][j])));
                if (i > 0) {
                    charge();
                    double distance = Math.abs(finite(controls[i][j] - controls[i - 1][j]));
                    double allowed = finite(rates[j] * (times[i] - times[i - 1]));
                    double excess = Math.max(0, finite(distance - allowed));
                    maxRateExcess = Math.max(maxRateExcess, excess);
                    feasible &= excess <= tolerance(Math.max(distance, allowed));
                }
            }
            double residual = Math.abs(finite(value - targets[i]));
            maxResidual = Math.max(maxResidual, residual);
            feasible &= residual <= tolerance(magnitude);
        }
        if (!feasible) return null;
        double gap = dualityGap(normalized, squareDistance);
        if (gap > finite(options.dualityTolerance() * Math.max(1, squareDistance))) return null;
        return new BoundedAffineScheduleProjection.Schedule(controls, maxResidual, maxRateExcess, squareDistance, gap);
    }

    /** Dual support functions of boxes, hyperplanes and shifted monotone cones.
     * Each chain correction is A^T lambda with lambda >= 0; its support is lambda^T bounds. */
    private double dualityGap(double[][] candidate, double squareDistance) {
        double gap = 0, magnitude = 1 + squareDistance;
        for (int i = 0; i < times.length; i++) for (int j = 0; j < reference.length; j++) {
            charge();
            double sum = finite(boxes[i][j] + multipliers[i] * normals[i][j]);
            if (i > 0) sum = finite(sum + upperSlews[i - 1][j] - lowerSlews[i - 1][j]);
            if (i < times.length - 1) sum = finite(sum - upperSlews[i][j] + lowerSlews[i][j]);
            double stationary = finite(candidate[i][j] + sum);
            gap = finite(Math.fma(.5 * stationary, stationary, gap));
            double support = finite(boxes[i][j] * ((boxes[i][j] >= 0 ? normalizedUpper[j] : normalizedLower[j]) - candidate[i][j]));
            gap = finite(gap + support); magnitude = finite(magnitude + Math.abs(support));
        }
        for (int i = 0; i < times.length; i++) {
            charge();
            double dot = 0;
            for (int j = 0; j < reference.length; j++) dot = finite(Math.fma(normals[i][j], candidate[i][j], dot));
            double support = finite(multipliers[i] * (rhs[i] - dot));
            gap = finite(gap + support); magnitude = finite(magnitude + Math.abs(support));
        }
        for (int i = 0; i < times.length - 1; i++) for (int j = 0; j < reference.length; j++) {
            charge();
            double difference = candidate[i + 1][j] - candidate[i][j];
            double support = finite(upperSlews[i][j] * (rateBounds[i][j] - difference)
                    + lowerSlews[i][j] * (rateBounds[i][j] + difference));
            gap = finite(gap + support); magnitude = finite(magnitude + Math.abs(support));
        }
        // A tolerance-feasible primal point can have tiny negative slack. Material negativity is
        // not an optimality certificate and must not be hidden by clipping the reported gap.
        if (gap < -finite(options.dualityTolerance() * magnitude)) return Double.MAX_VALUE;
        return Math.max(0, gap);
    }

    private double tolerance(double magnitude) {
        return finite(options.absoluteTolerance() + options.relativeTolerance() * magnitude);
    }
    private void charge() {
        checkCancellation();
        if (evaluations == options.maximumEvaluations()) throw new EvaluationLimit();
        if (work != null) work.charge(1);
        evaluations++;
    }
    private void checkCancellation() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("schedule projection interrupted");
        if (work != null) work.charge(0);
    }
    private BoundedAffineScheduleProjection.Result result(BoundedAffineProjection.Status status,
            BoundedAffineScheduleProjection.Schedule schedule, String reason) {
        return new BoundedAffineScheduleProjection.Result(Optional.ofNullable(schedule), status, sweeps, evaluations, reason);
    }
    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new ArithmeticException("NONFINITE_SCHEDULE_ARITHMETIC");
        return value;
    }
    private static final class EvaluationLimit extends RuntimeException {
        private static final long serialVersionUID = 1L;
        EvaluationLimit() { super(null, null, false, false); }
    }
}
