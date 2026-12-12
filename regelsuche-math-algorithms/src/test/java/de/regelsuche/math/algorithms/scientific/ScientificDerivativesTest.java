package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import org.junit.jupiter.api.Test;

class ScientificDerivativesTest {
    @Test void foreignAxesAndExcessiveDepthHaveTypedPreparationStatuses() {
        var limits = new IterationLimits(20_000_000, 100000, 30000);
        assertEquals(ScientificDerivatives.Status.UNSUPPORTED,
                ScientificDerivatives.differentiate(ScientificFormula.input(1), 0, 1, limits).status());
        var deep = ScientificFormula.input(0);
        for (int i = 0; i < 65; i++) deep = deep.sin();
        assertEquals(ScientificDerivatives.Status.RESOURCE_LIMIT,
                ScientificDerivatives.differentiate(deep, 0, 1, limits).status());
    }

    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 100_000, 30_000);

    @Test void differentiatesTheSameComposedTimeFormulaTwiceAgainstIndependentAnalyticValues() {
        var t = ScientificFormula.input(0);
        var x = literal(2).add(literal(.3).multiply(t.pow(literal(3))).multiply(t.sin()));
        var result = ScientificDerivatives.differentiate(x, 0, 2, LIMITS);
        assertEquals(ScientificDerivatives.Status.SUPPORTED, result.status(), result.reason());
        var jet = result.jet().orElseThrow();
        for (int i = 0; i <= 40; i++) {
            double time = i / 20.0;
            double v = .9 * time * time * Math.sin(time) + .3 * time * time * time * Math.cos(time);
            double a = 1.8 * time * Math.sin(time) + 1.8 * time * time * Math.cos(time)
                    - .3 * time * time * time * Math.sin(time);
            assertEquals(v, jet.velocity().applyAsDouble(new double[]{time}), 1e-13);
            assertEquals(a, jet.acceleration().applyAsDouble(new double[]{time}), 1e-13);
        }
    }

    @Test void mapsNaturalLogCorrectlyAndRetainsCoreAssumptions() {
        var result = ScientificDerivatives.differentiate(ScientificFormula.input(0).log(), .5, 2, LIMITS);
        assertEquals(ScientificDerivatives.Status.SUPPORTED, result.status(), result.reason());
        var jet = result.jet().orElseThrow();
        assertEquals(.5, jet.velocity().applyAsDouble(new double[]{2}), 1e-15);
        assertEquals(-.25, jet.acceleration().applyAsDouble(new double[]{2}), 1e-15);
        assertFalse(jet.assumptions().isEmpty());
        assertEquals(ScientificDerivatives.Status.DOMAIN_UNRESOLVED,
                ScientificDerivatives.differentiate(ScientificFormula.input(0).log(), -2, -1, LIMITS).status());
    }

    @Test void avoidsInventingADerivativeAcrossAPoleOrANonsmoothBoundary() {
        var t = ScientificFormula.input(0);
        for (var source : new ScientificFormula[]{literal(1).divide(t), t.sqrt(), t.pow(literal(.5))}) {
            assertEquals(ScientificDerivatives.Status.DOMAIN_UNRESOLVED,
                    ScientificDerivatives.differentiate(source, 0, 1, LIMITS).status());
        }
        assertEquals(ScientificDerivatives.Status.UNSUPPORTED, ScientificDerivatives.differentiate(t.abs(), -1, 1, LIMITS).status());
        assertEquals(ScientificDerivatives.Status.UNSUPPORTED, ScientificDerivatives.differentiate(t.sign(), -1, 1, LIMITS).status());
        assertEquals(ScientificDerivatives.Status.SUPPORTED, ScientificDerivatives.differentiate(t.sqrt(), 1, 2, LIMITS).status());
    }

    @Test void exactRationalConstantsRemainPortableInsteadOfBeingSilentlyRounded() {
        var t = ScientificFormula.input(0);
        var result = ScientificDerivatives.differentiate(t.divide(literal(3)), 0, 1, LIMITS);
        assertEquals(ScientificDerivatives.Status.SUPPORTED, result.status(), result.reason());
        var jet = result.jet().orElseThrow();
        assertEquals(1.0 / 3, jet.velocity().applyAsDouble(new double[]{.5}));
        assertEquals(0, jet.acceleration().applyAsDouble(new double[]{.5}));
        assertTrue(jet.velocity().portableTree().isPresent());
        assertEquals(jet.velocity().expression(), ScientificFormula.fromPortableTree(jet.velocity().portableTree().orElseThrow(), 1).expression());
    }

    @Test void derivativePreparationPreservesExplicitResourceAndCancellationStatuses() {
        var t = ScientificFormula.input(0);
        assertEquals(ScientificDerivatives.Status.RESOURCE_LIMIT,
                ScientificDerivatives.differentiate(t, 0, 1, new IterationLimits(1, 100000, 10000)).status());
        assertEquals(ScientificDerivatives.Status.RESOURCE_LIMIT,
                ScientificDerivatives.differentiate(t, 0, 1, new IterationLimits(1000000, 1, 10000)).status());
        assertEquals(ScientificDerivatives.Status.CANCELLED,
                ScientificDerivatives.differentiate(t, 0, 1, LIMITS, () -> true).status());
        try {
            Thread.currentThread().interrupt();
            assertEquals(ScientificDerivatives.Status.CANCELLED, ScientificDerivatives.differentiate(t, 0, 1, LIMITS).status());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }
}
