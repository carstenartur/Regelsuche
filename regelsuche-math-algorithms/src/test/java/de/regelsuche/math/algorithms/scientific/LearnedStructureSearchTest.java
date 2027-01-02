package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.LearnedStructureSearch.Routing;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LearnedStructureSearchTest {
    private final Domain domain = new Domain(new double[] {-2}, new double[] {2});
    private final double[][] x = new double[120][1];
    private final double[] y = new double[x.length];
    private final long[] groups = new long[x.length];

    LearnedStructureSearchTest() {
        var random = new Random(223);
        for (int i = 0; i < x.length; i++) {
            double t = random.nextDouble(-1.5, 1.5);
            x[i][0] = t;
            y[i] = Math.pow(t, 4) + random.nextGaussian() * 0.001;
            groups[i] = i / 3;
        }
    }

    private LearnedStructureSearch.Report search(Routing mode, EquationSearchDeadline deadline) {
        return LearnedStructureSearch.discover(x, y, groups, domain, 42, mode, deadline);
    }

    @Test void buildsANonlinearCompositionOnNoisyRows() {
        var result = search(Routing.VALIDATED, EquationSearchDeadline.unlimited());
        var proposal = result.best().orElseThrow();
        assertTrue(proposal.depth() > 1);
        assertTrue(domain.accepts(proposal.formula()));
        for (double t : new double[] {-1.31, -0.65, 0.37, 1.13}) {
            assertEquals(Math.pow(t, 4), proposal.formula().applyAsDouble(new double[]{t}), 0.04);
        }
    }

    @Test void comparesEqualProposalCountsAndReplaysDeterministically() {
        var first = search(Routing.VALIDATED, EquationSearchDeadline.unlimited());
        var control = search(Routing.RANDOM, EquationSearchDeadline.unlimited());
        assertEquals(first.attempted(), control.attempted());
        assertTrue(first.attempted() <= 288);
        var replay = search(Routing.VALIDATED, EquationSearchDeadline.unlimited());
        assertEquals(first.best().orElseThrow().formula().expression(), replay.best().orElseThrow().formula().expression());
    }

    @Test void exhaustedBudgetGivesNoProposal() {
        var result = search(Routing.VALIDATED, EquationSearchDeadline.afterMillis(0));
        assertTrue(result.stopped());
        assertEquals(0, result.attempted());
        assertTrue(result.best().isEmpty());
    }

    @Test void requiresIndependentGroupsAndFiniteInputs() {
        assertThrows(IllegalArgumentException.class, () -> LearnedStructureSearch.discover(x, y, new long[y.length],
                domain, 42, Routing.VALIDATED, EquationSearchDeadline.unlimited()));
        x[0][0] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> search(Routing.VALIDATED, EquationSearchDeadline.unlimited()));
    }
}
