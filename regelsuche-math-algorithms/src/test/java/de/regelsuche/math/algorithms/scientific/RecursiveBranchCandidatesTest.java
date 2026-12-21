package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RecursiveBranchCandidatesTest {
    private static double law(double[] r, int depth) {
        if (depth==3) {
            double u = Math.sin(.78*r[0]+r[1]*r[2]);
            double v = Math.atan(.88*r[3]-r[2]*r[2]);
            double w = Math.cos(u*r[0]);
            return .9*u-.92*v+.74*w+.12*Math.tanh(w*r[2]);
        }
        double a = Math.sin(.63*r[0]+r[1]*r[2]);
        double b = Math.atan(.65*r[3]-r[2]*r[2]);
        double value = .5*a-.72*b;
        if (depth>=1) value += .48*Math.cos(a*r[0]);
        if (depth>=2) value += .19*Math.cos(b*r[0]);
        return value;
    }

    private static EquationCandidateContext data(int depth) {
        var random = new Random(73125);
        var x = new double[144][4];
        for (var row : x) Arrays.setAll(row, j -> 1.5*random.nextDouble()-.75);
        var y = Arrays.stream(x).mapToDouble(r -> law(r,depth)).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void extrapolates(int family) {
        int depth = Math.min(2,family);
        var c = data(family);
        var generation = new RecursiveBranchCandidates(depth).generate(c);
        var evidence = generation.evidence().orElseThrow();
        assertTrue(evidence.consumedUnits()>0 && evidence.consumedUnits()<=evidence.assignedUnits());
        var test = new double[64][4];
        var random = new Random(257);
        for (var row : test) Arrays.setAll(row, j -> 2*random.nextDouble()-1);
        assertTrue(generation.proposals().stream().anyMatch(f -> f.portableTree().isPresent()
                && Arrays.stream(test).allMatch(r -> Math.abs(f.applyAsDouble(r)-law(r,family))<1e-7)));
        if (depth>0) assertTrue(new RecursiveBranchCandidates(depth-1).propose(c).isEmpty());
    }

    @Test void jointlyFitsUnknownInnerAndOuterCoefficients() { extrapolates(0); }
    @Test void addsAChildOfTheFirstBlock() { extrapolates(1); }
    @Test void addsTwoDependentBranches() { extrapolates(2); }

    @Test void addsAChildOfAChild() { extrapolates(3); }

    @Test void respectsCancellationAndGenerationLimit() {
        var c = data(1);
        var p = new RecursiveBranchCandidates();
        var stopped = EquationSearchDeadline.unlimited();
        stopped.cancel();
        assertEquals("CANCELLED",p.generate(c,10000,stopped).evidence().orElseThrow().status());
        var result = p.generate(c,1);
        assertTrue(result.proposals().isEmpty());
        assertEquals("GENERATION_LIMIT",result.evidence().orElseThrow().status());
    }

    @Test void rejectsUnsupportedDepthAndSkipsDegenerateSamples() {
        assertThrows(IllegalArgumentException.class, () -> new RecursiveBranchCandidates(-1));
        assertThrows(IllegalArgumentException.class, () -> new RecursiveBranchCandidates(4));
        var c = new EquationCandidateContext(new double[32][2],new double[32],List.of(),EquationCandidateBudget.standard());
        assertTrue(new RecursiveBranchCandidates().propose(c).isEmpty());
        assertFalse(new RecursiveBranchCandidates().generate(c).evidence().isEmpty());
    }
}
