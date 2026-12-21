package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class CoupledSubtreeCandidatesTest {
    private static EquationCandidateContext data(ToDoubleFunction<double[]> law) {
        var random = new Random(514982);
        double[][] x = new double[128][4];
        for (var row : x) Arrays.setAll(row, j -> random.nextDouble() - .5);
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void recover(ToDoubleFunction<double[]> law) {
        var generated = new CoupledSubtreeCandidates().generate(data(law));
        var evidence = generated.evidence().orElseThrow();
        assertTrue(evidence.consumedUnits() > 0 && evidence.consumedUnits() <= evidence.assignedUnits());
        var random = new Random(439);
        var test = new double[50][4];
        for (var row : test) Arrays.setAll(row, j -> 2*random.nextDouble()-1);
        assertTrue(generated.proposals().stream().anyMatch(f -> f.portableTree().isPresent()
                && Arrays.stream(test).allMatch(r -> Math.abs(f.applyAsDouble(r)-law.applyAsDouble(r)) < 1e-8)));
    }

    @Test void sharedAxisAndUnknownWeights() {
        recover(r -> Math.tanh(.27*Math.sin(r[0]+r[1])-.46*Math.atan(r[0]+r[2])));
    }

    @Test void independentProductWithOuterLink() {
        recover(r -> Math.sin(.4*Math.cos(r[0]*r[1])*Math.exp(r[2]-r[3])));
    }

    @Test void permitsSmallWeightsAndDifferentBranchScales() {
        recover(r -> 1e-5*Math.atan(r[0]-r[1]) + .54*Math.cos(r[2]*r[3]));
    }

    @Test void skipsCollinearConstantInputs() {
        var c = new EquationCandidateContext(new double[32][3],new double[32],List.of(),EquationCandidateBudget.standard());
        assertTrue(new CoupledSubtreeCandidates().propose(c).isEmpty());
    }

    @Test void respectsCancellationAndGenerationGrant() {
        var c = data(r -> r[0]);
        var p = new CoupledSubtreeCandidates();
        var stopped = EquationSearchDeadline.unlimited();
        stopped.cancel();
        assertEquals("CANCELLED",p.generate(c,10000,stopped).evidence().orElseThrow().status());
        var result = p.generate(c,1);
        assertTrue(result.proposals().isEmpty());
        assertEquals("GENERATION_LIMIT",result.evidence().orElseThrow().status());
    }

    @Test void vetoesHiddenExponentialAndPreservesOrdinaryGrowth() {
        double[][] x = {{-670},{-290}};
        double[] y = {-6,-5};
        var a = ScientificFormula.input(0);
        var bad = a.abs().log().add(ScientificFormula.literal(1e119).multiply(a.exp()));
        assertFalse(FormulaRangeProbe.accepts(bad,x,y,n -> true));
        assertTrue(FormulaRangeProbe.accepts(a.abs().log(),x,y,n -> true));
        assertFalse(FormulaRangeProbe.accepts(a,x,y,n -> false));
        assertEquals(-290,x[1][0]);
    }

    @Test void rejectsDomainCrossingAndCanRejectLegitimateGrowth() {
        var a = ScientificFormula.input(0);
        assertFalse(FormulaRangeProbe.accepts(a.log(),new double[][]{{.01},{1}},new double[]{Math.log(.01),0},n -> true));
        assertFalse(FormulaRangeProbe.accepts(a.exp(),new double[][]{{-100},{0}},new double[]{Math.exp(-100),1},n -> true));
    }

    @Test void onlySkipExponentialsBelowUnitResolutionAcrossTheWholeFit() {
        double[][] x = {{-100,-100},{-80,-20}};
        assertTrue(FormulaRangeProbe.tinyExponential(x,0));
        assertFalse(FormulaRangeProbe.tinyExponential(x,1));
    }
}
