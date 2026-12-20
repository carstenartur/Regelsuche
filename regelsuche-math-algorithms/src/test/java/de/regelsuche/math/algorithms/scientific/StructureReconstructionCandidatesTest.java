package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StructureReconstructionCandidatesTest {
    private static double[] axis() {
        return IntStream.rangeClosed(-50, 50).mapToDouble(i -> i / 50.0).toArray();
    }

    private static EquationCandidateContext context(DoubleUnaryOperator target) {
        double[] x = axis();
        return new EquationCandidateContext(Arrays.stream(x).mapToObj(v -> new double[]{v}).toArray(double[][]::new),
                Arrays.stream(x).map(target).toArray(), List.of(), EquationCandidateBudget.standard());
    }

    @Test void seriesUsesNormalizedCoordinatesAndCopiesInputs() {
        double[] x = Arrays.stream(axis()).map(t -> 3 + 2 * t).toArray();
        var result = LocalPowerSeries.fit(x, Arrays.stream(x).map(t -> t * t).toArray(), 6).orElseThrow();
        assertEquals(3, result.center());
        assertEquals(2, result.radius());
        assertEquals(9, result.coefficients()[0], 1e-10);
        assertEquals(12, result.coefficients()[1], 1e-10);
        result.coefficients()[2] = 0;
        assertEquals(4, result.coefficients()[2], 1e-10);
        assertTrue(LocalPowerSeries.fit(new double[9], new double[9], 4).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> result.pade(6, 1));
    }

    @Test void padeDetectsLinearQuadraticAndRepeatedPoles() {
        var series = new LocalPowerSeries(0, 1, new double[]{1, 0, 4, 0});
        var p = series.pade(0, 2).orElseThrow();
        assertEquals(-4, p.denominator()[2], 1e-12);
        assertTrue(p.denominatorZeroInUnitInterval());
        assertTrue(new LocalPowerSeries.Pade(new double[]{1}, new double[]{1, -4, 4}).denominatorZeroInUnitInterval());
        assertTrue(new LocalPowerSeries.Pade(new double[]{1}, new double[]{1, 1}).denominatorZeroInUnitInterval());
        assertFalse(new LocalPowerSeries.Pade(new double[]{1}, new double[]{1, 0, 1}).denominatorZeroInUnitInterval());
        assertTrue(new LocalPowerSeries(0, 1, new double[]{0, 0, 0}).pade(0, 1).isEmpty());
    }

    @Test void recurrenceReconstructsTheDampedOscillator() {
        double[] x = axis();
        var law = LocalPowerSeries.fit(x, Arrays.stream(x).map(t -> Math.exp(t) * Math.sin(t)).toArray(), 18)
                .orElseThrow().derivativeLaw().orElseThrow();
        assertEquals(2, law.a(), 1e-6);
        assertEquals(-2, law.b(), 1e-6);
    }

    @Test void hessianIncludesScalingAndMixedPartial() {
        var random = new Random(311);
        double[][] x = new double[96][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double a = x[i][0] = random.nextDouble();
            double b = x[i][1] = random.nextDouble();
            y[i] = 5 * a * a + a * b - 3 * b;
        }
        var q = LocalQuadratic.fit(x, y, new double[]{.5, .25}, new double[]{.4, .9}, 0).orElseThrow();
        assertEquals(.625, q.value(), 1e-10);
        assertEquals(5.25, q.gradient(0), 1e-10);
        assertEquals(-2.5, q.gradient(1), 1e-10);
        assertEquals(10, q.hessian(0, 0), 1e-10);
        assertEquals(1, q.hessian(0, 1), 1e-10);
        assertEquals(q.hessian(0, 1), q.hessian(1, 0));
        assertThrows(IllegalArgumentException.class, () ->
                LocalQuadratic.fit(x, y, new double[2], new double[2], 1));
        assertTrue(LocalQuadratic.fit(new double[8][2], new double[8], new double[2], new double[]{1, 1}, 0).isEmpty());
    }

    @Test void returnsPortableExtrapolatingCandidates() {
        var provider = new StructureReconstructionCandidates();
        for (DoubleUnaryOperator target : List.<DoubleUnaryOperator>of(
                t -> Math.exp(t) * Math.sin(t), t -> Math.log(2 + t), t -> Math.sqrt(3 - t),
                t -> Math.exp(2 * t) + Math.exp(-t), t -> 1 / (2 + t))) {
            var c = context(target);
            assertTrue(provider.propose(c).stream()
                    .filter(f -> f.portableTree().isPresent())
                    .map(f -> ScientificFormulaFit.fit(f, c.measurements(), c.targets(), c.budget()))
                    .flatMap(result -> result.model().stream())
                    .anyMatch(m -> Math.abs(m.predict(new double[]{1.6}) - target.applyAsDouble(1.6)) < 1e-7));
        }
    }

    @Test void generationStopsWithoutResettingTheDeadlineOrExceedingBudget() {
        var provider = new StructureReconstructionCandidates();
        var c = context(Math::sin);
        var deadline = EquationSearchDeadline.unlimited();
        deadline.cancel();
        var cancelled = provider.generate(c, 12345, deadline);
        assertTrue(cancelled.proposals().isEmpty());
        assertEquals("CANCELLED", cancelled.evidence().orElseThrow().status());
        var limited = provider.generate(c, 50);
        assertTrue(limited.proposals().isEmpty());
        assertTrue(limited.evidence().orElseThrow().consumedUnits() <= 50);
        assertEquals("GENERATION_LIMIT", limited.evidence().orElseThrow().status());
    }

    @Test void integerAndCubicProposalsExtendBeyondTheFitInterval() {
        var provider = new StructureReconstructionCandidates();
        double[][] x = new double[64][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i;
            y[i] = 2 + i + (3 - i) * Math.pow(-1, i);
        }
        var lattice = new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
        assertTrue(provider.propose(lattice).stream().anyMatch(f ->
                Math.abs(f.applyAsDouble(new double[]{71}) - 141) < 1e-8
                && Math.abs(f.applyAsDouble(new double[]{72}) - 5) < 1e-8));

        var random = new Random(211);
        x = new double[64][2];
        for (int i = 0; i < x.length; i++) {
            double u = x[i][0] = random.nextDouble();
            double v = x[i][1] = random.nextDouble();
            y[i] = 2 + u + u * v * v;
        }
        var cubic = new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
        assertTrue(provider.propose(cubic).stream().anyMatch(f ->
                Math.abs(f.applyAsDouble(new double[]{2, 3}) - 22) < 1e-8));
    }
}
