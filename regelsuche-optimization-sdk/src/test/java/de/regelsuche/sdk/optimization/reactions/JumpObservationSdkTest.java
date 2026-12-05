package de.regelsuche.sdk.optimization.reactions;

import de.regelsuche.math.algorithms.reactions.ChemicalJumpProcess;
import de.regelsuche.math.algorithms.reactions.ChemicalJumpProcess.Reaction;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.ObservationClass;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Outcome;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Request;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JumpObservationSdkTest {
    @Test void sdkExposesGenericSourceDrivenDiscoveryAndIndependentVerification() {
        var left = new ChemicalJumpProcess(List.of("population"),
            List.of(new Reaction(Monomial.of(0), Monomial.of(1), ExactRational.integer(2))));
        var right = new ChemicalJumpProcess(List.of("population"),
            List.of(new Reaction(Monomial.of(0), Monomial.of(2), ExactRational.ONE)));
        var request = new Request(left, right, new ObservationClass(2));
        var budget = new OptimizationBudget(2_000_000, 10_000, 3, 5_000);
        var result = JumpObservationSdk.search(request, budget, CancellationToken.NONE);
        assertEquals(Outcome.SEPARATING_OBSERVABLE, result.outcome());
        var certificate = result.certificate().orElseThrow();
        assertTrue(JumpObservationSdk.verify(request, certificate, budget, CancellationToken.NONE).valid());
        var candidateStop = JumpObservationSdk.search(request,
            new OptimizationBudget(2_000_000, 10_000, 2, 5_000), CancellationToken.NONE);
        assertEquals(Outcome.INCOMPLETE, candidateStop.outcome());
        assertEquals("CANDIDATE_LIMIT", candidateStop.reason());
        assertEquals("CANCELLED", JumpObservationSdk.search(request, budget, () -> true).reason());
        assertEquals("WORK_LIMIT", JumpObservationSdk.search(request,
            new OptimizationBudget(1, 10_000, 3, 5_000), CancellationToken.NONE).reason());
        assertEquals("TERM_LIMIT", JumpObservationSdk.search(request,
            new OptimizationBudget(2_000_000, 1, 3, 5_000), CancellationToken.NONE).reason());
    }
}
