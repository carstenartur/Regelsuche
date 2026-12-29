package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FormulaRefinementTest {
    private final double[][] rows = IntStream.rangeClosed(2, 21).mapToObj(i -> new double[]{i}).toArray(double[][]::new);
    private final ScientificFormula x = input(0);
    private final ScientificFormula log = literal(1).divide(x).log();
    private final ScientificFormula density = literal(1 / Math.PI)
            .multiply(literal(1).divide(literal(1).add(x.multiply(x))));

    private double[] labels(ScientificFormula f) {
        return Arrays.stream(rows).mapToDouble(f).toArray();
    }

    private FormulaRefinement.Result apply(ScientificFormula f, boolean domain, SearchCapability... stages) {
        return FormulaRefinement.apply(f, rows, labels(f), Set.of(stages), domain, List.of(),
                EquationSearchDeadline.unlimited());
    }

    @Test void gatesPreventGenerationAndUnsafeReciprocalIntroduction() {
        assertTrue(apply(log, true).archive().isEmpty());
        assertTrue(apply(log, false, RECIPROCAL_LOGS).archive().isEmpty());
        assertTrue(apply(x.log(), true, RECIPROCAL_LOGS).archive().isEmpty());
        assertTrue(apply(log.add(x.log()), true, RECIPROCAL_LOGS).archive().isEmpty());
        var outer = literal(1).divide(x.log()).log();
        var result = apply(outer, true, RECIPROCAL_LOGS);
        assertEquals(RECIPROCAL_LOGS, result.selection().orElseThrow().reason());
        assertEquals(literal(-1).multiply(x.log().log()).tree(), result.selected().tree());
        assertEquals(1, result.archive().size());
    }

    @Test void rejectObservedDomainViolationMaskedByExp() {
        var f = literal(-1).multiply(log).exp();
        assertNotSame(f, apply(f, true, RECIPROCAL_LOGS).selected());
        rows[4][0] = 0;
        assertEquals(0.0, f.applyAsDouble(rows[4]));
        assertTrue(apply(f, true, RECIPROCAL_LOGS).archive().isEmpty());
    }

    @Test void dictionaryAndScaleShareOneImmutableArchive() {
        var result = apply(density, false, SYMBOLIC_CONSTANTS, JOINT_SCALE);
        assertSame(density, result.original());
        assertEquals(JOINT_SCALE, result.selection().orElseThrow().reason());
        assertEquals(2, result.archive().size());
        assertEquals(2, result.alternatives().stream().map(ScientificFormula::tree).distinct().count());
        assertTrue(result.alternatives().contains(result.selected()));
        assertEquals(List.of("joint-scale"), result.reasons());
        for (var c : result.archive()) {
            assertTrue(c.fit() <= 1 && c.check() <= 1);
            assertThrows(UnsupportedOperationException.class, () -> c.details().clear());
        }
        assertThrows(UnsupportedOperationException.class, () -> result.archive().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.alternatives().clear());
        var dict = apply(density, false, SYMBOLIC_CONSTANTS);
        assertEquals(SYMBOLIC_CONSTANTS, dict.selection().orElseThrow().reason());
        var legacy = SymbolicRefinement.propose(density, rows, labels(density), () -> 0L, 10);
        assertEquals(legacy.selected().tree(), dict.selected().tree());
        assertEquals(legacy.reasons(), dict.reasons());
    }

    @Test void everyFifthRowCanVetoAllReplacements() {
        var y = labels(density);
        y[4] += .1;
        var result = FormulaRefinement.apply(density, rows, y, Set.of(SYMBOLIC_CONSTANTS, JOINT_SCALE),
                false, List.of(), EquationSearchDeadline.unlimited());
        assertSame(density, result.selected());
        assertTrue(result.archive().isEmpty());
    }

    @Test void diagnosticsAreIndependentAndDoNotSelect() {
        var square = x.multiply(x);
        var c = literal(4);
        var radical = c.multiply(square).add(c.multiply(square.multiply(literal(3))));
        var root = literal(2).multiply(literal(1).divide(radical.sqrt()));
        var factored = apply(root, false, COMMON_FACTORS);
        assertSame(root, factored.selected());
        assertEquals(COMMON_FACTORS, factored.archive().getFirst().reason());
        var f = literal(1 + Math.sqrt(2)).multiply(x);
        var relation = apply(f, false, INTEGER_RELATIONS);
        assertSame(f, relation.selected());
        assertEquals(INTEGER_RELATIONS, relation.archive().getFirst().reason());
        var data = new double[20][2];
        var y = new double[20];
        for (int i = 0; i < y.length; i++) {
            data[i] = new double[]{i + 1, 3 + i % 3};
            y[i] = data[i][0] + 2 * data[i][1];
        }
        var residual = FormulaRefinement.apply(x, data, y, Set.of(MISSING_VARIABLES),
                false, List.of(), EquationSearchDeadline.unlimited());
        assertEquals(MISSING_VARIABLES, residual.archive().getFirst().reason());
        assertSame(x, residual.selected());
        assertTrue(residual.reasons().isEmpty());
    }

    @Test void inputTermsOnlyRunWhenExplicitlyEnabled() {
        var bad = new RecoveryAlternatives.TinyTerm(1, BigDecimal.ONE, BigDecimal.valueOf(-20000));
        var skipped = FormulaRefinement.apply(x, rows, labels(x), Set.of(COMMON_FACTORS),
                false, List.of(bad), EquationSearchDeadline.unlimited());
        assertTrue(skipped.diagnostics().isEmpty());
        var tiny = new RecoveryAlternatives.TinyTerm(1, BigDecimal.ONE, BigDecimal.valueOf(-1000));
        var report = FormulaRefinement.apply(x, rows, labels(x), Set.of(HIGH_PRECISION),
                false, List.of(tiny), EquationSearchDeadline.unlimited());
        assertTrue(report.diagnostics().getFirst().lostOnAddition());
        assertSame(x, report.selected());
    }

    @Test void stopSignalIsSharedAcrossStages() {
        var counter = new AtomicLong();
        var deadline = new EquationSearchDeadline(1, () -> counter.addAndGet(100_000));
        var result = FormulaRefinement.apply(density, rows, labels(density), EnumSet.allOf(SearchCapability.class),
                true, List.of(), deadline);
        assertTrue(result.expired());
        assertTrue(deadline.stopRequested());
        // The scale decision completed before a later optional stage expired.
        assertEquals(JOINT_SCALE, result.selection().orElseThrow().reason());
        assertSame(result.archive().getFirst().formula(), result.selected());
        var early = new EquationSearchDeadline(0, () -> 1);
        assertSame(density, FormulaRefinement.apply(density, rows, labels(density), Set.of(JOINT_SCALE),
                true, List.of(), early).selected());
        var cancelled = EquationSearchDeadline.unlimited();
        cancelled.cancel();
        var stopped = FormulaRefinement.apply(log, rows, labels(log), Set.of(RECIPROCAL_LOGS),
                true, List.of(), cancelled);
        assertTrue(stopped.expired());
        assertSame(log, stopped.selected());
        assertTrue(stopped.archive().isEmpty());
    }
}
