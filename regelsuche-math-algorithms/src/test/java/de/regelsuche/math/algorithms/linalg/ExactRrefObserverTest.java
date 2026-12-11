package de.regelsuche.math.algorithms.linalg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.representation.RepresentationBridge.Budget;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ExactRrefObserverTest {
    @Test
    void nestedExactSolverPostsItsWorkWithoutChangingTheSolutionOrLedger() {
        var matrix = new ExactMatrix(List.of(List.of(Rational.ONE, Rational.of(2))));
        var variables = List.of("x", "y");
        var origins = List.of(new RowOrigin(0, "x + 2y = 0"));
        var observed = new AtomicInteger();
        var expected = new ExactRrefSolver().solveHomogeneous(matrix, variables, origins, new Budget(10_000));
        var actual = new ExactRrefSolver().solveHomogeneous(matrix, variables, origins, new Budget(10_000),
            observed::addAndGet);
        assertEquals(expected, actual);
        assertEquals(actual.work().consumedWorkUnits(), observed.get());
    }

    @Test
    void enclosingBudgetCanStopDuringEliminationAndRetainsConsumedWork() {
        var matrix = new ExactMatrix(List.of(List.of(Rational.of(2), Rational.of(3), Rational.of(5)),
            List.of(Rational.of(7), Rational.of(11), Rational.of(13))));
        var work = new CertificateWork(new IterationLimits(12, 100, 30_000), () -> false);
        assertThrows(CertificateWork.Stop.class, () -> new ExactRrefSolver().solveHomogeneous(matrix,
            List.of("x", "y", "z"), List.of(new RowOrigin(0, "a"), new RowOrigin(1, "b")),
            new Budget(10_000), work::charge));
        assertTrue(work.used() > 0);
        assertTrue(work.used() <= 12);
    }
}
