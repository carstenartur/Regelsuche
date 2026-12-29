package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CompositeConstantsTest {
    private final ScientificFormula x = input(0);
    private final ScientificFormula z = input(1);
    private final double[][] rows = IntStream.rangeClosed(1, 45)
            .mapToObj(i -> new double[]{0.5 + i / 13.0, 1 + (i * 17 % 31) / 47.0}).toArray(double[][]::new);

    private double[] labels(ScientificFormula f) {
        return Arrays.stream(rows).mapToDouble(f).toArray();
    }

    private Optional<ScientificFormula> propose(ScientificFormula f, double[] targets) {
        return CompositeConstants.propose(f, rows, targets, EquationSearchDeadline.unlimited());
    }

    @Test void signedRationalScalesAndOffsets() {
        CompositeConstants.warmUp();
        var pi = literal(4).multiply(literal(1).atan());
        for (var base : new ScientificFormula[]{pi, literal(1).exp(), literal(3).sqrt(), literal(5).log(),
                literal(1).divide(literal(10).log()), pi.multiply(literal(2).sqrt())}) {
            var c = literal(3).multiply(base).add(literal(-2)).divide(literal(7));
            var original = x.multiply(literal(-c.applyAsDouble(rows[0]) * (1 + 1e-12))).subtract(z);
            var expected = x.multiply(literal(-1).multiply(c)).subtract(z);
            var rewrite = propose(original, labels(expected)).orElseThrow();
            for (int i = 1; i < 50; i++) {
                double[] fresh = {-i / 9.0, -i / 15.0};
                double target = expected.applyAsDouble(fresh);
                assertEquals(target, rewrite.applyAsDouble(fresh), Math.ulp(target) * 16);
            }
            assertTrue(propose(original, labels(original)).isEmpty());
        }
    }

    @Test void compactExponentialOnlyForTerminatingBase() {
        for (double base : new double[]{0.375, 0.6, 2.0 / 3}) {
            var original = x.multiply(literal(Math.log(base) * (1 + 1e-13))).exp();
            var expected = literal(base).pow(x);
            var rewrite = propose(original, labels(expected)).orElseThrow();
            if (base == 2.0 / 3) assertTrue(rewrite.expression().contains("log("));
            else assertEquals(expected.tree(), rewrite.tree());
            assertTrue(propose(original, labels(original)).isEmpty());
        }
    }

    @Test void everyReplacementNeedsIndependentSupport() {
        var c = literal(3).multiply(literal(2).sqrt()).add(literal(1)).divide(literal(7));
        var d = literal(1).divide(literal(3).log());
        var nearC = literal(c.applyAsDouble(rows[0]) * (1 + 1e-12));
        var nearD = literal(d.applyAsDouble(rows[0]) * (1 + 1e-15));
        var f = x.multiply(nearC).add(z.multiply(nearD));
        assertTrue(propose(f, labels(x.multiply(c).add(z.multiply(nearD)))).isEmpty());
        assertTrue(propose(f, labels(x.multiply(c).add(z.multiply(d)))).isPresent());
    }

    @Test void neitherPartitionMayMaskTheOther() {
        var expected = x.multiply(literal(5).sqrt().divide(literal(7)));
        var f = x.multiply(literal(Math.sqrt(5) / 7 * (1 + 2e-13)));
        var genuine = labels(expected);
        var decimal = labels(f);
        for (int i = 4; i < rows.length; i += 5) {
            double temp = genuine[i];
            genuine[i] = decimal[i];
            decimal[i] = temp;
        }
        assertTrue(propose(f, genuine).isEmpty());
        assertTrue(propose(f, decimal).isEmpty());
        var corrupted = labels(expected);
        corrupted[corrupted.length - 1] = Double.NaN;
        assertTrue(propose(f, corrupted).isEmpty());
    }

    @Test void respectDeadlinesAndOpaqueEvaluators() {
        var model = literal(Math.sqrt(2) * (1 + 1e-12)).add(x);
        var y = labels(literal(2).sqrt().add(x));
        assertTrue(propose(model, y).isPresent());
        assertTrue(propose(model.withDirectEvaluator(model, 1), y).isEmpty());
        assertTrue(CompositeConstants.propose(model, rows, y, EquationSearchDeadline.afterMillis(0)).isEmpty());
        assertTrue(CompositeConstants.propose(model, rows, new double[0], EquationSearchDeadline.unlimited()).isEmpty());
    }
}
