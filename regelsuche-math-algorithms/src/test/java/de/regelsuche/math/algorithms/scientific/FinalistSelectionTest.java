package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class FinalistSelectionTest {
    private final Domain box = new Domain(new double[] {-5}, new double[] {5});
    private final ScientificFormula zero = ScientificFormula.literal(0);
    private final ScientificFormula x = ScientificFormula.input(0);

    @Test void weightsRowsInsteadOfAveragingFoldMeansAndUsesDeploymentUnits() {
        var result = FinalistSelection.choose(zero, x, box, new double[][] {{1},{2},{3}},
                new double[] {10,20,30}, new double[][] {{3}}, new double[] {0},
                z -> z * 10, EquationSearchDeadline.unlimited());
        assertSame(x, result.selected());
        assertTrue(result.changedFromValidation());
        assertEquals(15, result.challenger().pooledRmse());
        assertEquals(0, result.incumbent().validationRmse());
    }

    @Test void exactTiesRetainTheValidationChoice() {
        assertTrue(FinalistSelection.preferSecond(0, 1, 1, 0));
        assertFalse(FinalistSelection.preferSecond(1, 1, 1, 1));
    }

    @Test void rejectsInvalidObservationsAndIncompleteScores() {
        assertThrows(ArithmeticException.class, () ->
                FinalistSelection.preferSecond(1, Double.NaN, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> FinalistSelection.choose(zero,x,box,
                new double[][] {{2}},new double[] {Double.NaN},new double[][] {{1}},new double[] {1},
                z -> z, EquationSearchDeadline.unlimited()));
        assertThrows(CancellationException.class, () -> FinalistSelection.choose(zero,x,box,
                new double[][] {{2}},new double[] {2},new double[][] {{1}},new double[] {1},
                z -> z, EquationSearchDeadline.afterMillis(0)));
    }

    @Test void anUnscalableAxisCannotRemoveAValidAlternative() {
        double[][] rows = new double[30][2];
        double[] y = new double[30];
        long[] groups = new long[30];
        for (int i=0; i<30; i++) {
            rows[i] = new double[] {i%2 == 0 ? 1e160 : -1e160, i};
            groups[i] = i;
            y[i] = 2 * i;
        }
        var result = GroupedFormulaSearch.fit(rows,y,groups,
                new Domain(new double[] {-1e160,0},new double[] {1e160,30}),55);
        assertEquals("single",result.selected().family());
        assertEquals(24,result.predict(0,12),1e-8);
    }

    @Test void triesAnotherStructureWhenScalingInvalidatesTheBestTerm() {
        var domain = new Domain(new double[] {-1e307}, new double[] {1e307});
        var sample = new GroupedFormulaSearch.Sample(new double[][] {{-2},{-1},{1},{2}},
                new double[] {-200,-100,100,200},domain);
        var fit = ApproximateStructure.fit(sample, EquationSearchDeadline.unlimited());
        assertNotNull(fit);
        assertTrue(domain.accepts(fit.formula()));
        assertTrue(fit.formula().applyAsDouble(new double[]{1}) > 0);
    }

    @Test void comparesWithAProposedFormulaUsingTheIncumbentBox() {
        var score = new GroupedFormulaSearch.Score("old",0);
        var old = new GroupedFormulaSearch.Result(zero, box, score, java.util.List.of(score), 3);
        var result = new PredictivePortfolio.Selection(old,old,false);
        var proposal = new LearnedStructureSearch.Proposal(x, "line", 1, 0);
        var decision = result.compareWith(proposal, new double[][] {{1},{2},{3}}, new double[] {1,2,3},
                new double[][] {{1}}, new double[] {0}, z -> z, EquationSearchDeadline.unlimited());
        assertSame(x,decision.selected());
    }
}
