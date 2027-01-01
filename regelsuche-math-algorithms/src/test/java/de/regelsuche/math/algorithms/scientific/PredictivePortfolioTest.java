package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PredictivePortfolioTest {
    private final Domain domain = new Domain(new double[] {-2}, new double[] {2});
    private final double[][] x = new double[60][1];
    private final double[] y = new double[60];
    private final long[] groups = new long[60];
    private final double[][] validation = {{-1.6}, {0.4}, {1.8}};
    private final double[] targets = new double[3];

    PredictivePortfolioTest() {
        var rng = new Random(12);
        for (int i = 0; i < y.length; i++) {
            double t = i / 16.0 - 1.9;
            x[i][0] = t;
            y[i] = Math.sin(t) + 0.001 * rng.nextGaussian();
            groups[i] = i / 3;
        }
        for (int i = 0; i < targets.length; i++) targets[i] = 100 * Math.sin(validation[i][0]);
    }

    private PredictivePortfolio.Selection run(EquationSearchDeadline deadline) {
        return PredictivePortfolio.fit(x, y, groups, domain, 42, validation, targets, z -> 100 * z,
                deadline, true);
    }

    @Test void refitsNoisyStructureAndScoresInDeploymentUnits() {
        var result = run(EquationSearchDeadline.unlimited());
        var model = result.selected();
        assertFalse(result.stopped());
        assertEquals("structure", model.selected().family());
        assertTrue(model.selected().validationRmse() < 0.1);
        assertEquals(Math.sin(1.23), model.predict(1.23), 0.001);
        assertThrows(IllegalArgumentException.class, () -> model.predict(3));
        var old = AdaptiveFormulaSearch.fit(x, y, groups, domain, 42, 3);
        assertEquals(old.predict(-0.2), result.baseline().predict(-0.2));
    }

    @Test void checksTheEntireBox() {
        var t = ScientificFormula.input(0);
        assertFalse(domain.accepts(t.pow(ScientificFormula.literal(-0.5))));
        assertFalse(domain.accepts(t.log()));
        assertTrue(domain.accepts(t.sin()));
    }

    @Test void stopsWithFiniteFallback() {
        var result = run(EquationSearchDeadline.afterMillis(0));
        assertTrue(result.stopped());
        assertEquals("fallback", result.selected().selected().family());
        assertTrue(Double.isFinite(result.selected().predict(-1)));
        assertSame(result.baseline(), result.selected());
    }

    @Test void invalidValidationCannotBeSilentlyDropped() {
        targets[0] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> run(EquationSearchDeadline.unlimited()));
    }

    @Test void parentCancellationReachesProfile() {
        var deadline = EquationSearchDeadline.unlimited();
        var profile = ScientificSearch.builder().build();
        var child = profile.budget().start(deadline);
        deadline.cancel();
        assertTrue(child.stopRequested());
        assertEquals(deadline.termination(), child.termination());
    }

    @Test void generationCutoffLeavesTimeForACompletedRefit() {
        var ticks = new java.util.concurrent.atomic.AtomicInteger();
        var deadline = new EquationSearchDeadline(1000, () ->
                ticks.incrementAndGet() < 140 ? 0L : 800_000_000L);
        var result = run(deadline);
        assertTrue(result.stopped());
        assertFalse(deadline.stopRequested());
        assertNotEquals("fallback", result.baseline().selected().family());
        assertTrue(Double.isFinite(result.selected().selected().validationRmse()));
    }

    @Test void admitsCertifiedProfileResultsOnlyUnderTheSharedDeadline() {
        var profile = ScientificSearch.builder().capabilities(java.util.Set.of()).build();
        var selection = PredictivePortfolio.fit(x, y, groups, domain, 42, validation, targets, z -> 100 * z,
                EquationSearchDeadline.unlimited(), false, java.util.List.of(profile));
        assertTrue(selection.selected().scores().stream().anyMatch(s -> s.family().startsWith("profile/")));
        assertFalse(selection.selected().scores().stream().anyMatch(s -> s.family().equals("structure")));
    }
}
