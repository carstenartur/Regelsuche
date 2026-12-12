package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class BoundedAffineScheduleProjectionTest {
    @Test void boundedFaceProposalUsesTheSamePrimalAndDualAcceptanceForAFeasibleLongSchedule() {
        int count = 65;
        double[] times = new double[count], targets = new double[count];
        double[][] coefficients = new double[count][2];
        for (int i = 0; i < count; i++) {
            times[i] = i / 64.0;
            double position = 2 + .4 * Math.sin(6 * times[i]), velocity = 2.4 * Math.cos(6 * times[i]);
            coefficients[i][0] = velocity; coefficients[i][1] = position;
            targets[i] = (.4 + .05 * times[i]) * velocity + (2 + .08 * times[i]) * position;
        }
        var request = new BoundedAffineScheduleProjection.Request(times, coefficients, targets,
                new double[]{.1, 1.2}, new double[]{.3, 1}, new BoxBounds(new double[]{.05, 1}, new double[]{1, 3}), new double[]{.3, .3});
        var result = BoundedAffineScheduleProjection.project(request,
                new BoundedAffineScheduleProjection.Options(64, 4_000_000, 1e-9, 1e-9, 1e-9));
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status(), result.reason());
        assertEquals("POLISHED_PRIMAL_AND_DUAL_TOLERANCES_MET", result.reason());
        assertTrue(result.schedule().orElseThrow().maximumRateExcess() <= 1e-8);
        var memoryBounded = BoundedAffineScheduleProjection.project(request,
                new BoundedAffineScheduleProjection.Options(64, 4_000_000, 1e-9, 1e-9, 1e-9),
                new CertificateWork(new IterationLimits(4_000_000, 100000, 30000), () -> false));
        assertEquals(BoundedAffineProjection.Status.RESOURCE_LIMIT, memoryBounded.status());
        assertTrue(memoryBounded.schedule().isEmpty());
    }

    @Test void fullChainProjectionSolvesAFieldThatLocalUpdatesDiffuseAcrossSlowly() {
        int count = 129;
        double[] times = new double[count], targets = new double[count];
        double[][] coefficients = new double[count][2];
        for (int i = 0; i < count; i++) {
            times[i] = i / (double) (count - 1);
            targets[i] = 1;
            coefficients[i][0] = 1;
            coefficients[i][1] = i % 2 == 0 ? 1 : -1;
        }
        var request = new BoundedAffineScheduleProjection.Request(times, coefficients, targets,
                new double[]{0, 0}, new double[]{1, 1}, BoxBounds.uniform(2, -2, 2), new double[]{0, 0});
        var result = BoundedAffineScheduleProjection.project(request,
                new BoundedAffineScheduleProjection.Options(5000, 200000, 1e-9, 1e-9, 1e-9));
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status(), result.reason());
        for (double[] control : result.schedule().orElseThrow().controls())
            assertArrayEquals(new double[]{1, 0}, control, 1e-7);
    }

    @Test void jointlyChangesEarlierControlsInsteadOfGreedilyRejectingTheNextKnot() {
        var request = request(new double[][]{{1, 1}, {1, 0}}, new double[]{1, 1}, new double[]{0, 10});
        var result = BoundedAffineScheduleProjection.project(request, precise());
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status(), result.reason());
        double[][] controls = result.schedule().orElseThrow().controls();
        assertArrayEquals(new double[]{1, 0}, controls[0], 2e-8);
        assertArrayEquals(new double[]{1, 0}, controls[1], 2e-8);
        assertTrue(result.schedule().orElseThrow().numericalDualityGap() < 1e-8);
        // A greedy choice at the first row is (.5,.5), from which the second row is unreachable
        // when the first control is held constant. The coupled problem is nevertheless feasible.
    }

    @Test void respectsAnActiveRateBoundAndReturnsTheIndependentAnalyticOptimum() {
        var request = request(new double[][]{{1, 0}, {1, 1}}, new double[]{1, 1}, new double[]{.1, 10});
        var result = BoundedAffineScheduleProjection.project(request, precise());
        double[][] controls = result.schedule().orElseThrow().controls();
        assertArrayEquals(new double[]{1, 0}, controls[0], 2e-8);
        assertArrayEquals(new double[]{.9, .1}, controls[1], 2e-8);
        assertEquals(1.82, result.schedule().orElseThrow().scaledSquaredDeparture(), 2e-8);
    }

    @Test void matchesIndependentActiveConstraintEnumerationOnSmallFeasibleProblems() {
        Random random = new Random(378251);
        for (int trial = 0; trial < 24; trial++) {
            double[][] rows = {{.5 + random.nextDouble(), .5 + random.nextDouble()},
                    {.5 + random.nextDouble(), -.5 - random.nextDouble()}};
            double[] targets = {.1 + .4 * random.nextDouble(), -.2 + .4 * random.nextDouble()};
            var request = new BoundedAffineScheduleProjection.Request(new double[]{0, 1}, rows, targets,
                    new double[]{0, 0}, new double[]{1, 1}, BoxBounds.uniform(2, -.8, .8), new double[]{.25, .3});
            double[] expected = enumerateOptimum(request);
            assertNotNull(expected);
            var actual = BoundedAffineScheduleProjection.project(request, precise());
            assertEquals(BoundedAffineProjection.Status.FEASIBLE, actual.status(), "trial " + trial + ": " + actual.reason());
            double[][] found = actual.schedule().orElseThrow().controls();
            assertArrayEquals(expected, new double[]{found[0][0], found[0][1], found[1][0], found[1][1]}, 3e-7);
            var proposal = new AffineSchedulePolisher(rows, targets, new double[]{-.8, -.8}, new double[]{.8, .8},
                    new double[][]{{.25, .3}}, () -> {}).propose(new double[2][2], new double[1][2], new double[1][2]);
            assertNotNull(proposal, "independent face proposal " + trial);
            double[][] polished = proposal.point();
            assertArrayEquals(expected, new double[]{polished[0][0], polished[0][1], polished[1][0], polished[1][1]}, 3e-7);
        }
    }

    @Test void scalesUnitsAndIrregularTimeIntervalsExplicitly() {
        var original = request(new double[][]{{1, 0}, {1, 1}}, new double[]{1, 1}, new double[]{.1, 10});
        var converted = new BoundedAffineScheduleProjection.Request(new double[]{0, 2},
                new double[][]{{.001, 0}, {.001, 1}}, new double[]{1, 1}, new double[]{0, 0},
                new double[]{1000, 1}, new BoxBounds(new double[]{-5000, -5}, new double[]{5000, 5}),
                new double[]{50, 5});
        var a = BoundedAffineScheduleProjection.project(original, precise()).schedule().orElseThrow();
        var b = BoundedAffineScheduleProjection.project(converted, precise()).schedule().orElseThrow();
        assertEquals(a.scaledSquaredDeparture(), b.scaledSquaredDeparture(), 1e-8);
        for (int i = 0; i < 2; i++) {
            assertEquals(a.controls()[i][0], b.controls()[i][0] / 1000, 1e-8);
            assertEquals(a.controls()[i][1], b.controls()[i][1], 1e-8);
        }
    }

    @Test void impossibleLocalRowAndUnresolvedCoupledConstraintsHaveDifferentStatuses() {
        var local = request(new double[][]{{0, 0}, {1, 1}}, new double[]{1, 1}, new double[]{1, 1});
        assertEquals(BoundedAffineProjection.Status.INFEASIBLE,
                BoundedAffineScheduleProjection.project(local, precise()).status());
        var coupled = request(new double[][]{{1, 0}, {1, 0}}, new double[]{0, 1}, new double[]{0, 0});
        var bounded = new BoundedAffineScheduleProjection.Options(10, 1000, 1e-11, 1e-11, 1e-11);
        var result = BoundedAffineScheduleProjection.project(coupled, bounded);
        assertEquals(BoundedAffineProjection.Status.RESOURCE_LIMIT, result.status());
        assertTrue(result.schedule().isEmpty());
    }

    @Test void budgetsCancellationAndScalingFailureAreNotFeasibilityClaims() {
        var request = request(new double[][]{{1, 1}, {1, 0}}, new double[]{1, 1}, new double[]{0, 10});
        assertEquals(BoundedAffineProjection.Status.RESOURCE_LIMIT, BoundedAffineScheduleProjection.project(request,
                new BoundedAffineScheduleProjection.Options(10, 1, 1e-11, 1e-11, 1e-11)).status());
        var ledger = new CertificateWork(new IterationLimits(20, 10000, 10000), () -> false);
        assertThrows(CertificateWork.Stop.class, () -> BoundedAffineScheduleProjection.project(request, precise(), ledger));
        assertEquals(20, ledger.used());
        assertThrows(CertificateWork.Stop.class, () -> BoundedAffineScheduleProjection.project(request, precise(),
                new CertificateWork(new IterationLimits(10000, 1, 10000), () -> false)));
        try {
            Thread.currentThread().interrupt();
            assertThrows(CancellationException.class, () -> BoundedAffineScheduleProjection.project(request, precise()));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        var underflow = new BoundedAffineScheduleProjection.Request(new double[]{0, 1},
                new double[][]{{Double.MIN_VALUE}, {Double.MIN_VALUE}}, new double[]{0, 0},
                new double[]{0}, new double[]{.5}, BoxBounds.uniform(1, -1, 1), new double[]{1});
        assertEquals(BoundedAffineProjection.Status.NUMERICAL_FAILURE,
                BoundedAffineScheduleProjection.project(underflow, precise()).status());
    }

    @Test void immutableRequestsAndOutputsDoNotExposeBackingArrays() {
        var request = request(new double[][]{{1, 0}, {1, 1}}, new double[]{1, 1}, new double[]{.1, 10});
        request.coefficients()[0][0] = 100;
        request.maximumRates()[0] = 100;
        var result = BoundedAffineScheduleProjection.project(request, precise()).schedule().orElseThrow();
        result.controls()[0][0] = 100;
        assertEquals(1, result.controls()[0][0], 1e-8);
    }

    private static BoundedAffineScheduleProjection.Request request(double[][] rows, double[] targets, double[] rates) {
        return new BoundedAffineScheduleProjection.Request(new double[]{0, 1}, rows, targets,
                new double[]{0, 0}, new double[]{1, 1}, BoxBounds.uniform(2, -5, 5), rates);
    }
    private static BoundedAffineScheduleProjection.Options precise() {
        return new BoundedAffineScheduleProjection.Options(20000, 1_000_000, 1e-12, 1e-12, 1e-12);
    }

    private record Inequalities(List<double[]> rows, List<Double> limits) {}

    /** Independent exhaustive active-set oracle, never using a production projection. */
    private static double[] enumerateOptimum(BoundedAffineScheduleProjection.Request request) {
        var inequalities = inequalities(request);
        double[] best = null;
        double bestNorm = Double.POSITIVE_INFINITY;
        // Two independent equalities leave two degrees of freedom: at most two active inequalities.
        for (int first = -1; first < inequalities.rows().size(); first++)
            for (int second = first; second < inequalities.rows().size(); second++) {
                double[] solution = solveFace(request, inequalities, first, second);
                if (solution == null || !satisfiesInequalities(solution, inequalities)) continue;
                double norm = 0;
                for (int j = 0; j < 4; j++) norm += solution[j] * solution[j];
                if (norm < bestNorm) { bestNorm = norm; best = java.util.Arrays.copyOf(solution, 4); }
            }
        return best;
    }

    private static Inequalities inequalities(BoundedAffineScheduleProjection.Request request) {
        List<double[]> rows = new ArrayList<>();
        List<Double> limits = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double[] positive = new double[4], negative = new double[4];
            positive[i] = 1; negative[i] = -1;
            rows.add(positive); limits.add(request.bounds().upper()[i % 2]);
            rows.add(negative); limits.add(-request.bounds().lower()[i % 2]);
        }
        for (int j = 0; j < 2; j++) {
            double[] positive = new double[4], negative = new double[4];
            positive[j] = -1; positive[j + 2] = 1;
            negative[j] = 1; negative[j + 2] = -1;
            rows.add(positive); limits.add(request.maximumRates()[j]);
            rows.add(negative); limits.add(request.maximumRates()[j]);
        }
        return new Inequalities(rows, limits);
    }

    private static double[] solveFace(BoundedAffineScheduleProjection.Request request,
                                      Inequalities inequalities, int first, int second) {
        int count = 2 + (first >= 0 ? 1 : 0) + (second > first ? 1 : 0);
        double[][] equations = new double[count][4];
        double[] values = new double[count];
        System.arraycopy(request.coefficients()[0], 0, equations[0], 0, 2);
        System.arraycopy(request.coefficients()[1], 0, equations[1], 2, 2);
        values[0] = request.targets()[0]; values[1] = request.targets()[1];
        int index = 2;
        if (first >= 0) { equations[index] = inequalities.rows().get(first); values[index++] = inequalities.limits().get(first); }
        if (second > first) { equations[index] = inequalities.rows().get(second); values[index] = inequalities.limits().get(second); }
        double[][] kkt = new double[4 + count][5 + count];
        for (int i = 0; i < 4; i++) kkt[i][i] = 1;
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < 4; j++) kkt[j][i + 4] = kkt[i + 4][j] = equations[i][j];
            kkt[i + 4][4 + count] = values[i];
        }
        return eliminate(kkt);
    }

    private static boolean satisfiesInequalities(double[] solution, Inequalities inequalities) {
        for (int i = 0; i < inequalities.rows().size(); i++) {
            double dot = 0;
            for (int j = 0; j < 4; j++) dot += inequalities.rows().get(i)[j] * solution[j];
            if (dot > inequalities.limits().get(i) + 1e-9) return false;
        }
        return true;
    }

    private static double[] eliminate(double[][] matrix) {
        int n = matrix.length;
        for (int column = 0; column < n; column++) {
            int pivot = column;
            for (int row = column + 1; row < n; row++) if (Math.abs(matrix[row][column]) > Math.abs(matrix[pivot][column])) pivot = row;
            if (Math.abs(matrix[pivot][column]) < 1e-12) return null;
            double[] swap = matrix[pivot]; matrix[pivot] = matrix[column]; matrix[column] = swap;
            double divisor = matrix[column][column];
            for (int j = column; j <= n; j++) matrix[column][j] /= divisor;
            for (int row = 0; row < n; row++) if (row != column) {
                double factor = matrix[row][column];
                for (int j = column; j <= n; j++) matrix[row][j] -= factor * matrix[column][j];
            }
        }
        double[] result = new double[n];
        for (int i = 0; i < n; i++) result[i] = matrix[i][n];
        return result;
    }
}
