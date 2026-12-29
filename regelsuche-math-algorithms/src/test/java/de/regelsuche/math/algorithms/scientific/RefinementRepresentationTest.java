package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.List;
import org.junit.jupiter.api.Test;

class RefinementRepresentationTest {
    @Test void integerSamplesEmitTheGeneralSolversCanonicalTree() {
        var folds = new int[][] {{0,1,2,3,5,6,7,8,10,11,12,13,15,16,17,18}, {4,14}, {9,19}};
        var x = new double[20][2];
        var y = new double[x.length];
        for (int degree = 1; degree <= 6; degree++) {
            for (int i = 0; i < x.length; i++) {
                double v = x[i][1] = (i - 10) * 3;
                y[i] = Math.pow(v, degree) / 3 - 2 * v + 3;
            }
            var expected = ExactObservedPolynomial.fit(x, y, folds).getFirst().archiveFormula().orElseThrow();
            var recovered = IntegralInterpolation.fit(x, y, 1, degree, EquationSearchDeadline.unlimited()).orElseThrow();
            assertEquals(expected.tree(), recovered.tree());
            y[19]++;
            assertTrue(IntegralInterpolation.fit(x, y, 1, degree, EquationSearchDeadline.unlimited()).isEmpty());
        }
    }

    @Test void sparseMonicLeadingTermAndUnrepresentableCoefficient() {
        var x = new double[20][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double v = x[i][0] = i - 10;
            y[i] = v * v * v;
        }
        var result = IntegralInterpolation.fit(x, y, 0, 3, EquationSearchDeadline.unlimited()).orElseThrow();
        assertEquals(input(0).pow(literal(3)).tree(), result.tree());
        // This line passes the integral observation filter but its intercept needs 54 bits.
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i;
            y[i] = 0x1.0p53 - i;
        }
        assertTrue(IntegralInterpolation.fit(x, y, 0, 1, EquationSearchDeadline.unlimited()).isEmpty());
    }

    @Test void sparsePortableInputsAndLiteralBitsSurviveRestoration() {
        var f = input(15).multiply(input(15)).subtract(input(2)).add(literal(-0.0));
        var rebuilt = fromPortableTree(f.tree(), 16);
        assertEquals(f.tree(), rebuilt.tree());
        var row = new double[16];
        row[15] = 4;
        row[2] = 1;
        assertEquals(15.0, rebuilt.applyAsDouble(row));
        assertThrows(IllegalArgumentException.class, () -> fromPortableTree(f.tree(), 15));
        for (long bits : new long[]{0L, Long.MIN_VALUE, -1L, 0x7ff8_0000_0000_1234L, 1L}) {
            var value = literal(Double.longBitsToDouble(bits));
            var copy = fromPortableTree(value.tree(), 1);
            assertEquals(bits, Double.doubleToRawLongBits(copy.applyAsDouble(new double[1])));
        }
    }

    @Test void portableTreeKeepsBoundsAndRejectsMalformedLiterals() {
        for (var bad : List.of(new FunctionExpr("binary64_00", List.of()),
                new FunctionExpr("binary64_0", new VariableExpr("x0")), new VariableExpr("x01"),
                new FunctionExpr("add", new VariableExpr("x0")))) {
            assertThrows(IllegalArgumentException.class, () -> fromPortableTree(bad, 1));
        }
        var deep = input(0);
        for (int i = 0; i < 64; i++) deep = deep.sin();
        assertEquals(deep.tree(), fromPortableTree(deep.tree(), 1).tree());
        var excessiveDepth = deep.sin();
        assertThrows(IllegalArgumentException.class, () -> fromPortableTree(excessiveDepth.tree(), 1));
        var wide = input(0);
        for (int i = 0; i < 9; i++) wide = wide.add(wide);
        assertEquals(wide.tree(), fromPortableTree(wide.tree(), 1).tree());
        var excessiveSize = wide.add(input(0));
        assertThrows(IllegalArgumentException.class, () -> fromPortableTree(excessiveSize.tree(), 1));
    }

    @Test void binary64ReaderPreservesUnsignedBitsAndRejectsOverflow() {
        for (String digits : List.of("0", "8000000000000000", "ffffffffffffffff",
                "7FF8000000000001", "+fF", "000000000000000000002")) {
            var node = new FunctionExpr("binary64_" + digits, List.of());
            assertEquals(Long.parseUnsignedLong(digits, 16), Double.doubleToRawLongBits(literalValue(node)));
        }
        for (String digits : List.of("", "+", "-1", " 3", "0x1", "g", "10000000000000000",
                "80000000000000001", "ffffffffffffffff0")) {
            var node = new FunctionExpr("binary64_" + digits, List.of());
            assertThrows(NumberFormatException.class, () -> literalValue(node));
        }
    }
}
