package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaValidation.Status.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FormulaValidationTest {
    private static final ScientificFormula X = input(0);
    private static final EquationSearchDeadline LIMIT = EquationSearchDeadline.unlimited();
    private static final double[][] ROWS = {{0}, {1}};
    private static final double[][] PROBES = {{-1}, {2}, {3}};
    private static final double[] EXACT = new double[3];

    @Test void perObservationBoundsRejectEvenOneViolationAndPruneInsideAProduct() {
        var model = X.add(X.multiply(literal(0.125))).subtract(literal(0)).multiply(literal(2));
        var report = FormulaValidation.check(List.of(X, model), ROWS, new double[]{0, 2.25},
                new double[]{0, 0.25}, PROBES, new double[]{0.2, 0.3, 0.4}, LIMIT);
        assertEquals(ACCEPTED, report.status());
        assertEquals(1, report.audit().getFirst().firstViolation());
        assertEquals(1, report.formula().orElseThrow().directOperationCount());
        assertEquals(-1, report.nextProbe());
    }

    @Test void admissibleReductionsNeverHideAnAmbiguousOriginal() {
        var overfit = X.add(X.multiply(X.subtract(literal(1))));
        var report = FormulaValidation.check(List.of(overfit), ROWS, new double[]{0, 1},
                new double[2], PROBES, new double[]{0, 1, 2.75}, LIMIT);
        assertEquals(1, report.audit().getFirst().deletions());
        assertEquals(AMBIGUOUS, report.status());
        assertEquals(0, report.nextProbe());
        assertTrue(report.formula().isEmpty());
        assertSame(report, report.confirm(ROWS, new double[]{1, 2}, new double[2], LIMIT));
    }

    @Test void closedIntervalsAndTinyButRealDisagreement() {
        var models = List.of(X.multiply(X), X);
        var report = FormulaValidation.check(models, ROWS, new double[]{0, 1}, new double[2], PROBES,
                new double[]{1, 1, 3}, LIMIT);
        assertSame(X, report.formula().orElseThrow());
        var small = FormulaValidation.check(List.of(literal(1), literal(Math.nextUp(1.0))), ROWS,
                new double[]{1, 1}, new double[]{1, 1}, PROBES, EXACT, LIMIT);
        assertEquals(AMBIGUOUS, small.status());
        assertEquals(-1, small.nextProbe());
    }

    @Test void deferredDecisionsSurviveOverflowAndCancellation() {
        var huge = X.multiply(literal(Double.MAX_VALUE));
        var opposite = X.multiply(literal(-Double.MAX_VALUE));
        var bounds = new double[]{0, Double.MAX_VALUE};
        var report = FormulaValidation.check(List.of(huge, opposite), ROWS, new double[2], bounds,
                new double[][]{{-1}}, new double[]{0.75 * Double.MAX_VALUE}, LIMIT);
        assertEquals(AMBIGUOUS, report.status());
        assertEquals(0, report.nextProbe());

        var stop = EquationSearchDeadline.unlimited();
        var trigger = X.withDirectEvaluator(row -> {
            if (row[0] == -1) stop.cancel();
            return row[0];
        }, 1);
        assertEquals(STOPPED, FormulaValidation.check(List.of(trigger, X), ROWS, new double[]{0, 1},
                new double[2], PROBES, EXACT, stop).status());
    }

    @Test void nonfinitePredictionsAndUnfinishedChecksFailClosed() {
        var root = X.sqrt();
        assertEquals(DOMAIN, FormulaValidation.check(List.of(X, root), ROWS,
                new double[]{0, 1}, new double[2], PROBES, EXACT, LIMIT).status());
        var fail = FormulaValidation.check(List.of(X.log()), ROWS,
                new double[]{0, 1}, new double[2], PROBES, EXACT, LIMIT);
        assertEquals(NO_FIT, fail.status());
        assertEquals(0, fail.audit().getFirst().firstViolation());
        assertEquals(STOPPED, FormulaValidation.check(List.of(X), ROWS, new double[]{0, 1}, new double[2],
                PROBES, EXACT, EquationSearchDeadline.afterMillis(0)).status());
    }

    @Test void oneLockedChoiceCannotBeSwappedAfterOpeningHoldout() {
        var choice = FormulaValidation.check(List.of(X, X.multiply(X)), ROWS, new double[]{0, 1},
                new double[2], PROBES, new double[]{1, 1, 3}, LIMIT);
        var hidden = new double[][]{{4}};
        assertSame(choice, choice.confirm(hidden, new double[]{4}, new double[1], LIMIT));
        var rejected = choice.confirm(hidden, new double[]{16}, new double[1], LIMIT);
        assertEquals(HOLDOUT_FAILED, rejected.status());
        assertTrue(rejected.formula().isEmpty());
        assertEquals(STOPPED, choice.confirm(hidden, new double[]{4}, new double[1],
                EquationSearchDeadline.afterMillis(0)).status());
    }

    @Test void dlmf129CorrectedSolutionsProvidePositiveAndNegativeControls() {
        // https://dlmf.nist.gov/errata/ 4.7.13 with f=1, initial condition w(0)=2
        var additive = X.exp().add(literal(1));
        var factor = literal(2).multiply(X.exp());
        var result = FormulaValidation.check(List.of(additive, factor), ROWS,
                new double[]{2, 2 * Math.exp(1)}, new double[2], PROBES, EXACT, LIMIT);
        assertSame(factor, result.formula().orElseThrow());
        assertEquals(1, result.audit().getFirst().firstViolation());

        // 4.20.13 with a=2, positive constant branch vs oscillating solution through the same point.
        var constant = literal(0.5);
        var wave = X.multiply(literal(2)).add(literal(Math.PI / 2)).sin().multiply(constant);
        var branch = FormulaValidation.check(List.of(wave, constant), ROWS,
                new double[]{0.5, 0.5}, new double[2], PROBES, EXACT, LIMIT);
        assertSame(constant, branch.formula().orElseThrow());
    }

    @Test void dlmfOrthogonalityRequiresExcludingNegativeFrequencyAsWell() {
        // DLMF 4.26.9–10 with n=1. Zero fits m=2,3,4, but the omitted case m=-1 has nonzero integral.
        var rule = FormulaValidation.check(List.of(literal(0)), new double[][]{{2}, {3}}, new double[2],
                new double[2], new double[][]{{4}}, new double[1], LIMIT);
        assertEquals(ACCEPTED, rule.status());
        for (double integral : new double[]{-Math.PI / 2, Math.PI / 2}) {
            var control = rule.confirm(new double[][]{{-1}}, new double[]{integral}, new double[1], LIMIT);
            assertEquals(HOLDOUT_FAILED, control.status());
        }
    }

    @Test void malformedBoundsAndReusedCoordinatesAreRejected() {
        var y = new double[]{0, 1};
        var a = List.of(X);
        assertThrows(IllegalArgumentException.class, () -> FormulaValidation.check(a, ROWS, y,
                new double[2], ROWS, new double[2], LIMIT));
        assertThrows(IllegalArgumentException.class, () -> FormulaValidation.check(a, ROWS, y,
                new double[]{0, -1}, PROBES, EXACT, LIMIT));
        assertThrows(IllegalArgumentException.class, () -> FormulaValidation.check(a, ROWS, y,
                new double[2], new double[0][], new double[0], LIMIT));
        assertThrows(IllegalArgumentException.class, () -> FormulaValidation.check(a, ROWS, y,
                new double[2], new double[][]{{1, 1}}, new double[1], LIMIT));
        assertThrows(IllegalArgumentException.class, () -> FormulaValidation.check(a, ROWS, EXACT,
                new double[2], PROBES, EXACT, LIMIT));
        assertThrows(IllegalArgumentException.class, () -> new FormulaValidation.Report(
                ACCEPTED, Optional.empty(), -1, List.of()));
    }
}
