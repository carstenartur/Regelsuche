package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.RealFormulaEvaluation.Status.*;
import static de.regelsuche.math.algorithms.scientific.RealFormulaEvaluation.evaluate;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DomainSelectionTest {
    private final ScientificFormula x = ScientificFormula.input(0);

    private static double value(ScientificFormula f, double v) {
        return evaluate(f, new double[]{v}).value().orElseThrow();
    }

    @Test void preservesHolesAndRejectsUndefinedRealPowers() {
        for (var f : List.of(x.divide(x), x.log(), x.pow(literal(0)), x.pow(literal(-1)),
                literal(0).multiply(x.log()), x.log().exp().log())) {
            assertEquals(DOMAIN, evaluate(f, new double[]{-0.0}).status());
        }
        assertEquals(DOMAIN, evaluate(x.sqrt(), new double[]{-1}).status());
        assertEquals(DOMAIN, evaluate(x.pow(literal(.5)), new double[]{-1}).status());
        assertEquals(-.125, value(x.pow(literal(-3)), -2));
        assertEquals(DOMAIN, evaluate(literal(1).add(x).log(), new double[]{-1}).status());
    }

    @Test void avoidsCancellationAndOverflowWithoutClipping() {
        assertEquals(1e-20, value(x.exp().subtract(literal(1)), 1e-20));
        assertEquals(1e-20, value(x.add(literal(1)).log(), 1e-20));
        for (double v : new double[]{-1000, 1000}) {
            assertEquals(v, value(x.exp().log(), v));
            assertEquals(Math.E, value(x.exp().divide(x.subtract(literal(1)).exp()), v), 1e-15);
        }
        for (double v : new double[]{-1e200, -1e-200}) {
            assertEquals(-v, value(x.multiply(x).sqrt(), v));
        }
    }

    @Test void onlyRoundsToZeroAtTheOutput() {
        assertEquals(0, value(x.exp(), -1000));
        assertEquals(0, value(x.multiply(x), 1e-200));
        assertEquals(1e-200, value(x.multiply(x).divide(x), 1e-200), 1e-214);
        assertEquals(1e200, value(x.multiply(x).divide(x), 1e200), 1e186);
        assertEquals(0, value(x.exp().pow(literal(-1)), 1000));
        assertEquals(2, value(literal(2).add(x.exp()), -1000));
        assertEquals(Math.exp(-500), value(x.exp().sqrt(), -1000), 1e-230);
        assertEquals(RANGE, evaluate(x.exp(), new double[]{1000}).status());
        assertEquals(RANGE, evaluate(x.multiply(x), new double[]{1e200}).status());
        assertEquals(RANGE, evaluate(x.exp(), new double[]{-1e7}).status());
        assertEquals(DOMAIN, evaluate(x.multiply(x).divide(x), new double[]{0}).status());
    }

    @Test void rejectsOpaqueTreesAndInvalidInputs() {
        assertEquals(UNSUPPORTED, evaluate(x.withDirectEvaluator(row -> 5, 1), new double[]{1}).status());
        assertThrows(IllegalArgumentException.class, () -> evaluate(x, new double[]{Double.NaN}));
        assertThrows(IllegalArgumentException.class, () -> evaluate(x, new double[0]));
    }

    private DomainSelection choose(double loss, int limit, boolean match) {
        double[][] data = {{0},{1},{2},{3},{4},{5}};
        double[] y = {2,2,2,2,2,2};
        if (match) for (int i=0; i<y.length; i++) y[i] = Math.sqrt(i);
        var a = new EquationModel("a","sqrt(x0)",2,x.sqrt());
        var b = new EquationModel("b","2",1,literal(2));
        return DomainSelection.choose(new IntervalSelection(a,0,0), List.of(
                new RankedEquation(a,.1,.1,.1), new RankedEquation(b,loss,loss,loss)), data,y,limit);
    }

    @Test void respectsDeclaredSupportAndDoesNotCertifyUnresolvedBoxes() {
        var a = new EquationModel("a","sqrt(x0)",2,x.sqrt());
        var b = new EquationModel("b","2",1,literal(2));
        var result = DomainSelection.choose(new IntervalSelection(a,0,0),
                List.of(new RankedEquation(a,.1,.1,.1), new RankedEquation(b,.1,.1,.1)),
                new double[][]{{0},{1},{2},{3},{4},{5}}, new double[]{2,2,2,2,2,2},
                1000, row -> row[0]>=0);
        assertSame(a,result.selected());
        assertEquals(DomainSelection.Warning.NONE,result.warning());
        assertFalse(FormulaDomain.finiteOn(x.divide(x),new double[]{-1},new double[]{1}));
        assertTrue(FormulaDomain.finiteOn(x.sqrt(),new double[]{0},new double[]{5}));
    }

    @Test void usesOnlyComparableAlternatives() {
        var result = choose(.1,1000,false);
        assertEquals(DomainSelection.Warning.NONFINITE, result.warning());
        assertEquals("b",result.selected().family());
        assertEquals("a",choose(.2,1000,false).selected().family());
        assertTrue(result.checks() <= 1000);
    }

    @Test void protectsTrainingMatchesAndRespectsLimits() {
        var exact = choose(.1,1000,true);
        assertSame(exact.original(),exact.selected());
        assertEquals(DomainSelection.Warning.TRAINING_MATCH,exact.warning());
        for (int limit : new int[]{0,5,6,10,70}) {
            var result = choose(.1,limit,false);
            assertSame(result.original(),result.selected());
            assertTrue(result.checks() <= limit);
        }
    }
}
