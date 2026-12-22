package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.VariableExpr;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WideFormulaTest {
    @Test void boundaryAndCanonicalNames() {
        var row = new double[16];
        row[15] = 77;
        assertEquals(77, ScientificFormula.fromPortableTree(new VariableExpr("x15"), 16).applyAsDouble(row));
        for (String name : new String[]{"x16", "x01", "x:", "x-1", "x00", "x99"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> ScientificFormula.fromPortableTree(new VariableExpr(name), 16));
        }
        assertThrows(IllegalArgumentException.class,
                () -> ScientificFormula.fromPortableTree(new VariableExpr("x0"), 17));
    }

    @Test void fitsTwoDigitColumnWithoutAliasingColumnOne() {
        var x = new double[96][11];
        var y = new double[x.length];
        var random = new Random(733);
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < x[i].length; j++) x[i][j] = random.nextDouble();
            y[i] = 5 + 2 * x[i][10];
        }
        var result = ScientificFormulaFit.fit(ScientificFormula.input(10), x, y, EquationCandidateBudget.standard());
        assertTrue(result.fittingNmse() < 1e-18, result.toString());
    }
}
