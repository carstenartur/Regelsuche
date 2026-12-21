package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class ShiftedFactorCandidatesTest {
    private static double product(double[] x) {
        return .8*Math.sin(.63*x[0]+x[1]*x[1])*Math.atan(.65*x[2]-x[2]*x[3]);
    }

    private static EquationCandidateContext data(ToDoubleFunction<double[]> f,double noise) {
        var random = new Random(41231);
        var x = new double[144][4];
        for (var row : x) Arrays.setAll(row,j -> 1.5*random.nextDouble()-.75);
        var y = Arrays.stream(x).mapToDouble(v -> f.applyAsDouble(v)+noise*random.nextGaussian()).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void extrapolate(ToDoubleFunction<double[]> f,double sigma,double tolerance) {
        var c = data(f,sigma);
        var g = new ShiftedFactorCandidates().generate(c);
        var e = g.evidence().orElseThrow();
        assertTrue(e.consumedUnits()>0 && e.consumedUnits()<=e.assignedUnits());
        var test = new double[60][4];
        var random = new Random(62511);
        for (var row : test) Arrays.setAll(row,j -> random.nextDouble()*2-1);
        assertTrue(g.proposals().stream().anyMatch(p -> p.portableTree().isPresent()
                && Arrays.stream(test).allMatch(r -> Math.abs(f.applyAsDouble(r)-p.applyAsDouble(r))<tolerance)));
        if (sigma>0) {
            assertTrue(new ShiftedFactorCandidates(false).propose(c).isEmpty());
            assertTrue(e.counters().get("weighted")>0);
        }
    }

    @Test void learnsBothUnknownFactors() {
        extrapolate(ShiftedFactorCandidatesTest::product,0,1e-7);
    }

    @Test void estimatesArgumentAndOutputOriginsTogether() {
        extrapolate(r -> .8*Math.sin(.63*r[0]+r[1]*r[1]+.2)+.55*Math.atan(.65*r[2]-r[2]*r[3]-.1)+.27,0,1e-7);
    }

    @Test void proposalsSurviveMeasurementNoise() {
        extrapolate(ShiftedFactorCandidatesTest::product,.001,.04);
    }

    @Test void rejectsConstantResponseAndShortSamples() {
        var x = new double[44][2];
        var y = new double[44];
        Arrays.fill(y,1);
        var p = new ShiftedFactorCandidates();
        assertTrue(p.propose(new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard())).isEmpty());
        assertTrue(p.propose(new EquationCandidateContext(new double[8][1],new double[8],List.of(),
                EquationCandidateBudget.standard())).isEmpty());
    }

    @Test void enforcesDeadlinesAndHonoursSmallGrants() {
        var c = data(ShiftedFactorCandidatesTest::product,0);
        var p = new ShiftedFactorCandidates();
        var stopped = EquationSearchDeadline.unlimited();
        stopped.cancel();
        assertEquals("CANCELLED",p.generate(c,10000,stopped).evidence().orElseThrow().status());
        var g = p.generate(c,1);
        assertEquals("GENERATION_LIMIT",g.evidence().orElseThrow().status());
        assertFalse(g.evidence().orElseThrow().consumedUnits()>1);
        assertTrue(g.proposals().isEmpty());
    }
}
