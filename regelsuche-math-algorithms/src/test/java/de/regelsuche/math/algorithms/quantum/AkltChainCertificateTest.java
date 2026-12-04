package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AkltChainCertificateTest {
    @Test void noncommutingSpinOneProjectorHasAnExactUniformBound() {
        // Cartesian spin-one basis: the spin-two projector is (I+swap)/2 - |Omega><Omega|/3.
        var h = new ArrayList<List<ExactRational>>();
        for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) {
            var row = new ArrayList<ExactRational>();
            for (int c = 0; c < 3; c++) for (int d = 0; d < 3; d++) {
                var entry = ZERO;
                if (a == c && b == d) entry = entry.add(parse("1/2"));
                if (a == d && b == c) entry = entry.add(parse("1/2"));
                if (a == b && c == d) entry = entry.subtract(parse("1/3"));
                row.add(entry);
            }
            h.add(row);
        }
        var source = new LocalProjectorChains.Source(3,h,ONE,ONE);
        var limits = new IterationLimits(500_000_000,1_000_000,60_000);
        var result = LocalProjectorChains.search(source,List.of(3,4),List.of(parse("2/5")),10,limits,() -> false);
        assertTrue(result.certificate().isPresent(), result.reason());
        var gap = result.certificate().orElseThrow();
        assertEquals(4,gap.clusterSites());
        assertEquals(parse("1/10"),gap.uniformGap());
        assertEquals(7,gap.minimumLength());
        assertTrue(LocalProjectorChainVerifier.verify(source,gap,limits,() -> false).valid());
        // Real left-multiplication matrices of the quaternion units give an exact bond-four MPS.
        var x = matrix(new int[]{0,-1,0,0},new int[]{1,0,0,0},new int[]{0,0,0,-1},new int[]{0,0,1,0});
        var y = matrix(new int[]{0,0,-1,0},new int[]{0,0,0,1},new int[]{1,0,0,0},new int[]{0,-1,0,0});
        var z = matrix(new int[]{0,0,0,-1},new int[]{0,0,-1,0},new int[]{0,1,0,0},new int[]{1,0,0,0});
        var problem = new MatrixProductStates.Problem(source,gap,new MatrixProductStates.State(List.of(x,y,z)),20);
        var state = MatrixProductStates.analyze(problem,limits,() -> false);
        assertTrue(state.certificate().isPresent(),state.reason());
        var evidence = state.certificate().orElseThrow();
        assertEquals(integer(4).multiply(integer(3).pow(20)).add(integer(12)),evidence.normSquared());
        assertEquals(ZERO,evidence.unweightedEnergy());
        assertEquals(ONE,evidence.groundWeightLower());
    }
    private static List<List<ExactRational>> matrix(int[]... rows) {
        var result = new ArrayList<List<ExactRational>>();
        for (var row : rows) { var values = new ArrayList<ExactRational>(); for (int x : row) values.add(integer(x)); result.add(values); }
        return result;
    }
}
