package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RefinementPolicyTest {
    private final double[][] x = IntStream.rangeClosed(2, 41)
            .mapToObj(i -> new double[]{i, 1 + (i * 13) % 17}).toArray(double[][]::new);
    private final ScientificFormula z = input(0);

    private double[] labels(ScientificFormula f) {
        return Arrays.stream(x).mapToDouble(f).toArray();
    }

    @Test void timeEstimatesUseRemainingAllowanceAndExplicitRequestsAreIndependent() {
        var clock = new java.util.concurrent.atomic.AtomicLong();
        var deadline = new EquationSearchDeadline(400000, clock::get, null);
        var stages = Set.of(COMPOSITE_CONSTANTS, INVERSE_RESIDUALS);
        assertNull(RefinementPolicy.skip(INVERSE_RESIDUALS, stages, deadline));
        clock.set(140000);
        assertNotNull(RefinementPolicy.skip(INVERSE_RESIDUALS, stages, deadline));
        assertNull(RefinementPolicy.skip(COMPOSITE_CONSTANTS, stages, deadline));
        clock.set(300000);
        var modes = SearchProfile.SYMBOLIC_REGRESSION.modes();
        var f = z.multiply(literal(Math.PI));
        assertTrue(RefinementPlan.create(f, x, labels(f), stages, modes, deadline).enabled().isEmpty());
        var forced = ScientificSearch.builder().enable(COMPOSITE_CONSTANTS, INVERSE_RESIDUALS).build();
        assertEquals(stages, RefinementPlan.create(f, x, labels(f), stages, forced.modes(), deadline).enabled());
        assertFalse(deadline.stopRequested());
    }

    @Test void identitiesShareARepresentativeButFittedConstantsRemainHypotheses() {
        var log = literal(1).divide(z).log();
        var engine = ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION)
                .positiveRealReciprocals(true).build();
        var result = engine.refine(log,x,labels(log));
        assertEquals(1, result.families().size());
        var family = result.families().getFirst();
        assertEquals(List.of(log, result.selected()), family.forms());
        assertSame(result.selected(), family.representative());
        assertThrows(UnsupportedOperationException.class, () -> family.forms().clear());
        var target = z.multiply(literal(1).divide(literal(7)));
        var decimal = z.multiply(literal((1 + 1e-12) / 7));
        var revised = engine.refine(decimal,x,labels(target));
        assertEquals(2, revised.families().size());
        assertSame(decimal, revised.families().getFirst().representative());
        assertSame(revised.selected(), revised.families().getLast().representative());
    }

    @Test void indexOnlyChangesTheCandidatesAfterIndependentConfirmation() {
        var engine = ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION).build();
        var f = z.log();
        var y = labels(f.subtract(literal(1).divide(input(1).pow(literal(2)).multiply(f))));
        var recovered = engine.refine(f, x, y);
        assertEquals(INVERSE_RESIDUALS, recovered.selection().orElseThrow().reason());
        assertEquals(2, recovered.families().size());
        assertFalse(recovered.costs().stream().anyMatch(c -> c.procedure().equals("MISSING_VARIABLES")));
        y[4] += .001;
        assertSame(f, engine.refine(f, x, y).selected());
    }

    @Test void specializedReplayMatchesTheGeneralEligibilityRules() {
        for (var profile : SearchProfile.values()) {
            var engine = ScientificSearch.builder().profile(profile).build();
            assertEquals(engine.plan(x,labels(z),false,false,true).enabled(),
                    SearchRegistry.refinements(engine.modes(),x.length,2,false,false));
        }
    }

    @Test void integerFastPathChecksShuffledInputsAndEveryHoldout() {
        double[][] rows = IntStream.range(0,40).mapToObj(i -> new double[]{(i*7)%41+19}).toArray(double[][]::new);
        for (int degree=1;degree<=6;degree++) {
            var f = z.pow(literal(degree)).add(z.multiply(literal(5))).subtract(literal(7));
            var y = Arrays.stream(rows).mapToDouble(f).toArray();
            var value = IntegralInterpolation.fit(rows,y,0,degree,EquationSearchDeadline.unlimited()).orElseThrow();
            for (double[] r : rows) assertEquals(f.applyAsDouble(r),value.applyAsDouble(r));
            y[39] += 1;
            assertTrue(IntegralInterpolation.fit(rows,y,0,degree,EquationSearchDeadline.unlimited()).isEmpty());
        }
    }

    @Test void exactFastPathDeclinesUnrepresentableIntermediateValues() {
        var huge = IntStream.range(0,40).mapToObj(i -> new double[]{i*10000001.}).toArray(double[][]::new);
        var y = IntStream.range(0,40).asDoubleStream().map(i -> i%3).toArray();
        assertTrue(IntegralInterpolation.fit(huge,y,0,6,EquationSearchDeadline.unlimited()).isEmpty());
        assertTrue(IntegralInterpolation.fit(x,labels(z),0,1,EquationSearchDeadline.afterMillis(0)).isEmpty());
    }
}
