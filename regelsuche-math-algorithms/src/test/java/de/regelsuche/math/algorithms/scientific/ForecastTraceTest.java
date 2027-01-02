package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class ForecastTraceTest {
    @Test void splitBoundaryAndTemporarySlots() {
        var f = FormulaWitness.compile("""
                let a : Real := split(x0,2,0,1)
                let b : Real := exp(a)
                offer b + a
                """,1);
        assertEquals(1,f.evaluate(new double[]{2}));
        assertEquals(Math.exp(1)+1,f.evaluate(new double[]{Math.nextUp(2.0)}));
        assertTrue(f.operations()>2);
        assertThrows(IllegalArgumentException.class, () -> f.evaluate(new double[0]));
        assertThrows(ArithmeticException.class, () -> FormulaWitness.compile("offer exp(x0)",1)
                .evaluate(new double[]{1000}));
    }

    @Test void diagnosticsCannotAccessHiddenInputsOrStartSearch() {
        for (String code : new String[]{"let a : Real := 3\noffer x1","offer x1","offer unknown",
                "offer 0\noffer 1","run transfer 1","let a : Real := 2","let a : Real := a\noffer a"})
            assertThrows(IllegalArgumentException.class, () -> FormulaWitness.compile(code,1),code);
    }

    @Test void groupsRemainIntactAndScoresReconcile() {
        double[][] x = {{0},{-0.0},{1},{2},{2},{3},{4},{5}};
        double[] y = {0,0,1,4,4,9,16,25};
        var lib = TransferLibrary.empty();
        var report = lib.explainPrediction(x,y);
        assertEquals(lib.predictModel(x,y).expression(),report.model().expression());
        assertEquals(ForecastTrace.Decision.SELECTED,report.candidates().get(report.selected()).decision());
        for (var c : report.candidates()) {
            var seen = new HashSet<Integer>();
            for (var fold : c.folds()) {
                var ids = fold.validationRows();
                assertEquals(ids.contains(0),ids.contains(1));
                assertEquals(ids.contains(3),ids.contains(4));
                for (int id : ids) assertTrue(seen.add(id));
            }
            assertEquals(y.length,seen.size());
            assertEquals(c.squaredError(),c.folds().stream().mapToDouble(ForecastTrace.Fold::squaredError).sum(),1e-10);
        }
    }

    @Test void tiesAndInsufficientGroupsAreDistinct() {
        var lib = TransferLibrary.empty();
        var a = lib.explainPrediction(new double[][]{{1},{1}},new double[]{1,3});
        var b = lib.explainPrediction(new double[][]{{1},{2},{3}},new double[]{1,1,1});
        assertEquals(ForecastTrace.Decision.NO_VALIDATION_GROUPS,a.candidates().get(1).decision());
        assertEquals(ForecastTrace.Decision.TIE_ORDER,b.candidates().get(1).decision());
        assertEquals(0,b.selected());
    }
}
