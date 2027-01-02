package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StructureValidationTest {
    private static final SearchFlow PLAN = SearchFlow.parse("""
            search validation : Search := by
            budget 400
            run transfer 50
            """);

    @Test void orderedStructureIncludesColumnsAndPowers() {
        var shapes = new StructureValidation.Shapes();
        var a = input(0);
        var b = input(1);
        assertEquals(shapes.id(a.multiply(literal(3))),shapes.id(a.multiply(literal(-2))));
        assertNotEquals(shapes.id(a.add(b)),shapes.id(b.add(a)));
        assertNotEquals(shapes.id(a.add(b)),shapes.id(a.subtract(b)));
        assertNotEquals(shapes.id(a.pow(literal(2))),shapes.id(a.pow(literal(3))));
        assertNotEquals(shapes.id(a.add(b).add(a)),shapes.id(a.add(b.add(a))));
    }

    @Test void sharedSubtreesNeedNoExpansion() {
        var shapes = new StructureValidation.Shapes();
        var a = input(0);
        var b = input(0);
        for (int i = 0; i < 80; i++) {
            a = a.add(a);
            b = b.add(b);
        }
        assertEquals(shapes.id(a),shapes.id(b));
    }

    @Test void zeroAndUnitWeightsRetainTheirSlots() {
        var shapes = new StructureValidation.Shapes();
        var terms = List.of(input(0),input(1));
        var a = new SymbolicFit(terms,new double[]{0,1},2);
        var b = new SymbolicFit(terms,new double[]{2,3},4);
        assertEquals(shapes.id(a.formula(true)),shapes.id(b.formula(true)));
        assertNotEquals(shapes.id(a.formula()),shapes.id(b.formula()));
        assertEquals(9,a.formula(true).applyAsDouble(new double[]{8,7}));
    }

    @Test void repeatedInputsStayTogetherAndValidationUsesOnlyTrainingFits() {
        double[][] x = {{0},{-0.0},{1},{2},{3},{4}};
        double[] y = {0,1,1,4,9,16};
        var report = PLAN.validateStructures(x,y,TransferLibrary.empty());
        var mean = report.scores().getFirst();
        assertEquals("menu/0",mean.key().stage());
        var reference = new ArrayList<Double>();
        for (var fold : TransferFit.folds(x,y)) {
            double loss = 0;
            for (int i : fold.validation()) {
                for (double[] row : fold.x()) assertFalse(row[0] == x[i][0]);
                double diff = java.util.Arrays.stream(fold.y()).average().orElseThrow()-y[i];
                loss += diff*diff;
            }
            reference.add(loss);
        }
        assertEquals(reference,mean.errors());
        assertEquals(3,reference.size());
        assertEquals(StructureValidation.Status.ELIGIBLE,report.winner().status());
    }

    @Test void noIndependentGroupHasExplicitFallback() {
        var report = PLAN.validateStructures(new double[][]{{1},{1}},new double[]{2,4},TransferLibrary.empty());
        assertEquals(StructureValidation.Status.NO_GROUPS,report.winner().status());
        assertEquals(3,report.model().applyAsDouble(new double[]{1}));
    }

    @Test void fourIndependentArchivesAndOneCompleteWinner() {
        var x = IntStream.range(0,30).mapToObj(i -> new double[]{i}).toArray(double[][]::new);
        var y = IntStream.range(0,30).mapToDouble(i -> 2*i+1).toArray();
        var archives = new ArrayList<FormulaLeaders>();
        var report = StructureValidation.select(PLAN,x,y,TransferLibrary.empty(),archives::add);
        assertEquals(4,archives.size());
        assertEquals(3,report.winner().errors().size());
        assertTrue(report.winner().errors().stream().allMatch(v -> Double.isFinite(v)));
        assertTrue(report.scores().stream().anyMatch(s -> s.key().stage().equals("mean")
                && s.status() == StructureValidation.Status.ELIGIBLE));
        assertEquals(report.winner().total(),report.scores().stream()
                .filter(s -> s.status() == StructureValidation.Status.ELIGIBLE)
                .mapToDouble(StructureValidation.Score::total).min().orElseThrow());
    }

    @Test void subMillisecondSlicesUseOnlyTheMenu() {
        var x = IntStream.range(0,30).mapToObj(i -> new double[]{i}).toArray(double[][]::new);
        var y = IntStream.range(0,30).mapToDouble(i -> 2*i+1).toArray();
        for (int budget = 1; budget <= 3; budget++) {
            var plan = new SearchFlow(budget,PLAN.steps(),PLAN.language(),List.of(),PLAN.operationLimit());
            var result = StructureValidation.select(plan,x,y,TransferLibrary.empty(),
                    ignored -> fail("No budget for a search slice"));
            assertEquals(3,result.winner().errors().size());
            assertEquals(StructureValidation.Status.ELIGIBLE,result.winner().status());
            assertTrue(result.winner().key().stage().startsWith("menu/"));
        }
    }
}
