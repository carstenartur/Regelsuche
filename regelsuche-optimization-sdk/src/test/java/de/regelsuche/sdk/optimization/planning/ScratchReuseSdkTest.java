package de.regelsuche.sdk.optimization.planning;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.planning.ScratchReuse;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.ScratchReuseSdk;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScratchReuseSdkTest {
    @Test void transportsTheVerifiedSourceAndReplaysTheCandidate() {
        var source = List.of(new ScratchReuse.Borrower(List.of(ScratchReuse.Access.write(1), ScratchReuse.Access.read(1))));
        var found = ScratchReuseSdk.search(2, source, OptimizationBudget.DEFAULT, () -> false);
        var proof = found.verified().orElseThrow();
        assertEquals(source, proof.borrowers());
        assertEquals(List.of(), proof.plan().resetCells());
        assertTrue(ScratchReuseSdk.verify(proof.plan(), source, OptimizationBudget.DEFAULT, () -> false).verified().isPresent());
        assertTrue(found.work() > 0);
        assertEquals("CANCELLED", ScratchReuseSdk.search(2, source, OptimizationBudget.DEFAULT, () -> true).reason());
    }
}
