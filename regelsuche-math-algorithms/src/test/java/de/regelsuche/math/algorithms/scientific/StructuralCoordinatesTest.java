package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class StructuralCoordinatesTest {
    private static double[][] samples(int dimensions) {
        double[][] x = new double[80][dimensions];
        var random = new SplittableRandom(82479L);
        for (double[] row : x) {
            for (int j = 0; j < dimensions; j++) row[j] = random.nextDouble(-1, 1);
        }
        return x;
    }

    private static ScientificFormula first(double[][] x, double[] y) {
        return StructuralCoordinates.propose(x, y, FormulaLanguage.unrestricted(),
                EquationSearchDeadline.unlimited()).getFirst();
    }

    @Test void derivativeAndNeighbourPreferencesDistinguishSumAndProduct() {
        var x = samples(2);
        var additive = Arrays.stream(x).mapToDouble(r -> Math.exp(r[0] + r[1])).toArray();
        var product = Arrays.stream(x).mapToDouble(r -> Math.sin(r[0] * r[1])).toArray();
        assertEquals("(x0+x1)", first(x, additive).expression());
        assertEquals("(x0*x1)", first(x, product).expression());
    }

    @Test void recursesOnReducedAxesAndTransportsOriginalCoordinates() {
        var x = samples(3);
        var y = Arrays.stream(x).mapToDouble(r -> (r[0] + r[1]) * r[2]).toArray();
        var list = StructuralCoordinates.propose(x, y, FormulaLanguage.unrestricted(),
                EquationSearchDeadline.unlimited());
        assertEquals("(x0+x1)", list.getFirst().expression());
        assertEquals("((x0+x1)*x2)", list.get(1).expression());
        assertArrayEquals(y, Arrays.stream(x).mapToDouble(list.get(1)).toArray());
    }

    @Test void honoursLanguageAndAvoidsDivisionsByZero() {
        var x = samples(2);
        x[0][0] = 0;
        var y = Arrays.stream(x).mapToDouble(r -> r[0] / r[1]).toArray();
        var language = new FormulaLanguage(Set.of(FormulaOperator.DIVIDE), Set.of(), Set.of());
        var list = StructuralCoordinates.propose(x, y, language, EquationSearchDeadline.unlimited());
        assertEquals(1, list.size());
        assertEquals("(x0/x1)", list.getFirst().expression());
        assertTrue(list.stream().allMatch(language::allows));
    }

    @Test void boundedOnTiesConstantColumnsAndExpiredCalls() {
        var x = samples(4);
        for (int i = 0; i < x.length; i++) {
            x[i][0] = 0.1;
            x[i][1] = x[i][2];
        }
        double[] y = Arrays.stream(x).mapToDouble(r -> Math.signum(r[1])).toArray();
        var language = FormulaLanguage.unrestricted();
        var list = StructuralCoordinates.propose(x, y, language, EquationSearchDeadline.unlimited());
        assertFalse(list.isEmpty());
        assertTrue(list.size() <= 8);
        assertTrue(list.stream().noneMatch(f -> f.expression().contains("x0")));
        assertTrue(StructuralCoordinates.propose(x, y, language, EquationSearchDeadline.afterMillis(0)).isEmpty());
        assertTrue(StructuralCoordinates.propose(x, new double[y.length], language,
                EquationSearchDeadline.unlimited()).isEmpty());
    }
}
