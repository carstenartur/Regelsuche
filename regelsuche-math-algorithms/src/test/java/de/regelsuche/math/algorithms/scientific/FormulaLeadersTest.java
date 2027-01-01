package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class FormulaLeadersTest {
    private final double[][] x = new double[120][1];
    private final double[] y = new double[x.length];
    private final long[] groups = new long[x.length];
    private final GroupedFormulaSearch.Domain domain =
            new GroupedFormulaSearch.Domain(new double[]{-5}, new double[]{5});

    FormulaLeadersTest() {
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 60.0 - 1;
            y[i] = Math.sin(x[i][0]);
            groups[i] = i / 4;
        }
    }

    @Test void laterLossCannotDisplaceEarlierWinner() {
        var book = new FormulaLeaders.Book(x, y, domain, v -> v);
        var input = ScientificFormula.input(0);
        book.offer("early", input.sin(), 1);
        var first = book.snapshot();
        book.offer("later", input, 0.99);
        book.offer("last", ScientificFormula.literal(0), 1.01);
        book.offer("invalid", input.log(), 0);
        var result = book.snapshot();
        assertEquals(1, first.entries().size());
        assertEquals(3, result.entries().size());
        assertEquals("early", result.bestKnown().orElseThrow().stage());
        assertEquals("later", result.bestValidation().orElseThrow().stage());
        assertEquals("last", result.robust().orElseThrow().stage());
        assertEquals("early", result.simplestWithin(100).orElseThrow().stage());
        assertThrows(IllegalArgumentException.class, () -> result.simplestWithin(Double.NaN));
        assertThrows(UnsupportedOperationException.class, result.entries()::clear);
        assertTrue(result.entries().stream().allMatch(e -> e.runningMinimum() == 0));
    }

    @Test void relativeToleranceIsAppliedAfterFindingMinimum() {
        var book = new FormulaLeaders.Book(x, new double[x.length], domain, v -> v);
        var one = ScientificFormula.literal(1);
        book.offer("complex", one.add(ScientificFormula.literal(0)), 1);
        book.offer("simple", ScientificFormula.literal(1.04), 1);
        assertEquals("simple", book.snapshot().simplest().orElseThrow().stage());
        assertEquals("complex", book.snapshot().simplestWithin(0.03).orElseThrow().stage());
    }

    @Test void standardDiscoveryUsesEvenRowsOutsideSample() {
        double[][] rows = new double[1100][1];
        for (int i = 0; i < rows.length; i++) rows[i][0] = i / 1100.0;
        var targets = Arrays.stream(rows).mapToDouble(r -> 2 * r[0] + 1 + 0.01 * Math.sin(500*r[0])).toArray();
        var result = ScientificEquationSearch.discover(rows, targets).leaders();
        assertFalse(result.entries().isEmpty());
        double min = Double.POSITIVE_INFINITY;
        for (var entry : result.entries()) {
            double sum = 0;
            for (int i = 0; i < rows.length; i++) {
                double d = entry.formula().applyAsDouble(rows[i]) - targets[i];
                sum += d*d;
            }
            min = Math.min(min, Math.sqrt(sum / rows.length));
            assertEquals(min, entry.runningMinimum());
        }
        assertEquals(min, result.bestKnown().orElseThrow().knownRmse());
    }

    @Test void everyCertifiedNodeSurvivesParentPruning() {
        var report = LearnedStructureSearch.discover(x, y, groups, domain, 42,
                LearnedStructureSearch.Routing.VALIDATED, EquationSearchDeadline.unlimited());
        assertTrue(report.certified() > 0);
        assertEquals(report.certified(), report.leaders().entries().size());
        assertEquals(report.best().orElseThrow().internalRmse(),
                report.leaders().bestValidation().orElseThrow().validationRmse());
    }

    @Test void portfolioUsesDeploymentUnitsAndHoldsTheBestAcrossLayers() {
        var selection = PredictivePortfolio.fit(x,y,groups,domain,42,
                new double[][]{{1.1},{1.2}},new double[]{10,11},v -> 10*v,
                EquationSearchDeadline.unlimited(), true);
        var leaders = selection.leaders();
        assertEquals(selection.selected().scores().size(), leaders.entries().size());
        assertTrue(leaders.entries().stream().anyMatch(e -> e.stage().startsWith("layer/")));
        assertSame(selection.selected().formula(), leaders.bestValidation().orElseThrow().formula());
        for (var entry : leaders.entries()) {
            double sum = 2 * entry.validationRmse() * entry.validationRmse();
            for (int i = 0; i < x.length; i++) {
                double delta = 10 * entry.formula().applyAsDouble(x[i]) - 10 * y[i];
                sum += delta * delta;
            }
            assertEquals(Math.sqrt(sum / (x.length + 2)), entry.knownRmse(), 1e-12);
        }
    }

    @Test void providerPopulationLimitDoesNotTrimHistory() {
        var provider = new EquationCandidateProvider() {
            @Override public String id() { return "tiny"; }
            @Override public java.util.List<ScientificFormula> propose(EquationCandidateContext context) {
                var t = ScientificFormula.input(0);
                return java.util.stream.IntStream.rangeClosed(2, 10)
                        .mapToObj(k -> t.multiply(ScientificFormula.literal(k)).sin()).toList();
            }
        };
        var budget = new EquationCandidateBudget(12, 63, 12, 12, 0, 200000, 1, 0, 31);
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(),
                java.util.List.of(provider), budget);
        assertEquals(9, result.leaders().entries().stream().filter(e -> e.stage().equals("provider/tiny")).count());
        assertTrue(result.ranked().stream().filter(r -> r.model().family().equals("provider_tiny")).count() <= 1);
    }
}
