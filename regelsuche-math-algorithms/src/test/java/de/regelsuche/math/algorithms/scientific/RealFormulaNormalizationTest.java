package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RealFormulaNormalizationTest {
    private final ScientificFormula x = input(0);
    private final ScientificFormula y = input(1);
    private final ScientificFormula one = literal(1);
    private final double[][] rows = samples(193);

    private static double[][] samples(long seed) {
        var random = new Random(seed);
        double[][] points = new double[64][2];
        for (var point : points) {
            point[0] = 2 + 5 * random.nextDouble();
            point[1] = 1 + 3 * random.nextDouble();
        }
        return points;
    }

    private double[] labels(ScientificFormula f) {
        return Arrays.stream(rows).mapToDouble(f).toArray();
    }

    private Optional<ScientificFormula> proposal(ScientificFormula original) {
        return RealFormulaNormalization.propose(original, rows, labels(original), EquationSearchDeadline.unlimited());
    }

    private void verify(ScientificFormula original, ScientificFormula expected) {
        var before = original.expression();
        var result = proposal(original).orElseThrow();
        assertEquals(expected.tree(), result.tree());
        assertEquals(before, original.expression());
        for (var point : samples(301)) {
            double value = original.applyAsDouble(point);
            assertEquals(value, result.applyAsDouble(point), 128 * Math.ulp(value));
        }
    }

    @Test void inverseRootWithIndependentArguments() {
        var z = x.add(y.multiply(y));
        verify(one.divide(z).sqrt().add(y), one.divide(z.sqrt()).add(y));
        assertTrue(proposal(one.divide(z.sqrt())).isEmpty());
    }

    @Test void preserveSharedDivisionAndExistingStructures() {
        var t = one.divide(y);
        assertTrue(proposal(t.multiply(x).add(t.sqrt())).isEmpty());
        assertTrue(proposal(t.sqrt().add(t.sqrt())).isEmpty());
        assertTrue(proposal(x.divide(y).sqrt()).isEmpty());
        assertTrue(proposal(one.divide(y).log()).isEmpty());
    }

    @Test void isolatePositiveExponentialScale() {
        var f = x.add(y);
        var g = y.subtract(x);
        verify(f.divide(g.exp()).sqrt(), f.sqrt().multiply(g.divide(literal(-2)).exp()));
        verify(one.divide(f.exp()).sqrt(), f.divide(literal(-2)).exp());
    }

    @Test void oddRepeatedFactorsOnly() {
        var z = x.add(y);
        var square = z.multiply(z);
        verify(square.multiply(z.multiply(square)).log(), literal(5).multiply(z.log()));
        assertTrue(proposal(square.log()).isEmpty());
        assertTrue(proposal(square.multiply(y).log()).isEmpty());
    }

    @Test void maskedDomainErrorsAreRejected() {
        var reciprocal = one.divide(x).sqrt();
        rows[0][0] = Double.MIN_VALUE;
        var masked = one.divide(reciprocal);
        assertEquals(0.0, masked.applyAsDouble(rows[0]));
        assertTrue(proposal(masked).isEmpty());
        rows[0][0] = 800;
        var underflow = y.divide(x.exp()).sqrt();
        assertEquals(0.0, underflow.applyAsDouble(rows[0]));
        assertTrue(proposal(underflow).isEmpty());
        rows[0][0] = -1;
        assertTrue(proposal(x.multiply(x).multiply(x).log()).isEmpty());
    }

    @Test void validationCancellationAndOpaquePredictors() {
        var f = one.divide(x).sqrt();
        var targets = labels(f);
        targets[4] += .2;
        assertTrue(RealFormulaNormalization.propose(f, rows, targets, EquationSearchDeadline.unlimited()).isEmpty());
        var deadline = EquationSearchDeadline.unlimited();
        deadline.cancel();
        assertTrue(RealFormulaNormalization.propose(f, rows, labels(f), deadline).isEmpty());
        assertTrue(proposal(f.withDirectEvaluator(f, 2)).isEmpty());
    }
}
