package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AdaptiveRefinementTest {
    private static double[][] samples() {
        return IntStream.rangeClosed(1,32).mapToObj(i -> new double[]{2*i+1, i}).toArray(double[][]::new);
    }

    private static double[] labels(double[][] x, ScientificFormula f) {
        return Arrays.stream(x).mapToDouble(f).toArray();
    }

    @Test void integerSamplesRecoverAnExactPolynomialOnItsOwnAxis() {
        var x = samples();
        var y = Arrays.stream(x).mapToDouble(r -> r[1]*(r[1]+1)/2).toArray();
        var t = input(1);
        var original = literal(.5000000003).multiply(t.multiply(t)).add(t.divide(literal(2)));
        var result = ScientificSearch.builder().build().refine(original,x,y);
        assertEquals(RATIONAL_REFINEMENT, result.selection().orElseThrow().reason());
        assertEquals(55, result.selected().applyAsDouble(new double[]{-5,10}));
        assertEquals(0, result.selected().applyAsDouble(new double[]{7,0}));
        assertArrayEquals(y, labels(x, result.selected()));
        assertTrue(result.costs().stream().anyMatch(c -> c.procedure().equals("RATIONAL_REFINEMENT")
                && c.generated() == 1 && c.admitted() == 1 && c.validated() == 1 && c.winner()));
        assertThrows(UnsupportedOperationException.class, () -> result.costs().clear());
    }

    @Test void explicitModesAndLegacyOptionsPreserveTheirContract() {
        var x = samples();
        var f = literal(0.00884955752212).multiply(input(1)).multiply(input(0));
        var target = input(1).multiply(input(0)).divide(literal(113));
        var y = labels(x, target);
        var config = ScientificSearch.builder();
        assertNotSame(f, config.build().refine(f,x,y).selected());
        assertSame(f, config.disable(RATIONAL_REFINEMENT).build().refine(f,x,y).selected());
        assertSame(f, config.options(EquationSearchOptions.standard()).build().refine(f,x,y).selected());
        assertSame(f, config.enable(RATIONAL_REFINEMENT).cpuBudget(Duration.ZERO).build().refine(f,x,y).selected());
        assertTrue(config.build().refine(f,x,y).expired());
    }

    @Test void noDecimalSnappingOnContradictoryOrUncertainMeasurements() {
        var x = samples();
        var f = literal(.500000004123).multiply(input(0)).divide(input(1));
        var y = labels(x, f);
        var config = ScientificSearch.builder().build();
        assertSame(f, config.refine(f,x,y).selected());
        var exact = labels(x, literal(.5).multiply(input(0)).divide(input(1)));
        assertNotSame(f, config.refine(f,x,exact).selected());
        exact[9] += 1e-10;
        assertSame(f, config.refine(f,x,exact).selected());
        exact[9] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> config.refine(f,x,exact));
    }

    @Test void smallCoefficientAgainstLargeOffsetCannotSilentlyChangeExactObservations() {
        var x = IntStream.range(0,40).mapToObj(i -> new double[]{.33 + 1.73*i/40, i+1.}).toArray(double[][]::new);
        var offset = input(1).multiply(literal(3));
        var square = input(0).multiply(input(0));
        var exact = square.multiply(literal(-2).divide(literal(127))).add(offset);
        var decimal = square.multiply(literal((-2.0/127)*(1+1e-12))).add(offset);
        var profile = ScientificSearch.builder().build();
        assertSame(decimal, profile.refine(decimal,x,labels(x,decimal)).selected());
        assertEquals(exact.tree(), profile.refine(decimal,x,labels(x,exact)).selected().tree());
    }

    @Test void automaticRoutingExplainsSkipsWithoutDisablingManualDiagnostics() {
        var x = samples();
        var f = input(1);
        var y = labels(x,f);
        var config = ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION);
        var automatic = config.build().refine(f,x,y);
        assertTrue(automatic.skipped().keySet().containsAll(List.of(INTEGER_RELATIONS, RATIONAL_REFINEMENT, MISSING_VARIABLES)));
        assertThrows(UnsupportedOperationException.class, () -> automatic.skipped().clear());
        var manual = config.enable(INTEGER_RELATIONS).build().refine(f,x,y);
        assertFalse(manual.skipped().containsKey(INTEGER_RELATIONS));
        assertTrue(manual.costs().stream().anyMatch(c -> c.procedure().equals("INTEGER_RELATIONS") && c.calls()==1));
        y[4] = -1;
        assertEquals(automatic.skipped(), config.auto(INTEGER_RELATIONS).build().refine(f,x,y).skipped());
    }

    @Test void separateInvocationsDoNotShareCostRecords() {
        var f = input(1);
        var x = samples();
        var y = labels(x,f);
        var config = ScientificSearch.builder().capabilities(EnumSet.of(JOINT_SCALE)).build();
        for (int i=0;i<2;i++) {
            var report = config.refine(f,x,y);
            assertEquals(1, report.costs().stream().filter(c -> c.procedure().equals("JOINT_SCALE")).count());
            assertTrue(report.costs().stream().allMatch(c -> c.calls()==1));
        }
    }

    @Test void realIdentitiesAreExplicitForOrdinaryProfiles() {
        var x = samples();
        var f = literal(1).divide(input(0)).sqrt();
        var y = labels(x,f);
        for (var profile : List.of(SearchProfile.STANDARD, SearchProfile.SYMBOLIC_REGRESSION)) {
            var builder = ScientificSearch.builder().profile(profile);
            assertSame(f, builder.build().refine(f,x,y).selected());
            assertEquals(REAL_NORMALIZATION, builder.enable(REAL_NORMALIZATION)
                    .build().refine(f,x,y).selection().orElseThrow().reason());
        }
    }

    @Test void finalPartialBlockStillChecksEveryValueAndTheDeadline() {
        var f = input(1);
        var x = Arrays.copyOf(samples(), 19);
        var y = labels(x, f);
        var ticks = new java.util.concurrent.atomic.AtomicLong();
        assertTrue(RecoveryDiagnostics.validate(f, f, x, y, "same", false,
                ticks::incrementAndGet, 4).isEmpty());
        assertEquals(4, ticks.get());
        assertTrue(RecoveryDiagnostics.validate(f, f, x, y, "same", false, () -> 0L, 1).isPresent());
        y[18] += 1;
        assertTrue(RecoveryDiagnostics.validate(f, f, x, y, "same", false, () -> 0L, 1).isEmpty());
    }
}
