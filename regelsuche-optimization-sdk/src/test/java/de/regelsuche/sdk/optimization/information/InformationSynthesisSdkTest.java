package de.regelsuche.sdk.optimization.information;

import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Request;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Status;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InformationSynthesisSdkTest {
    @Test void sdkSynthesizesTruthTablesAndMapsEverySearchBudgetDimension() {
        var half = ExactRational.ONE.divide(ExactRational.integer(2));
        var source = new Source(List.of(half, half), List.of(
            List.of(ExactRational.ONE, ExactRational.ZERO), List.of(ExactRational.ZERO, ExactRational.ONE)));
        var request = new Request(source, 1, ExactRational.ZERO);
        var budget = new OptimizationBudget(2_000_000, 1000, 2, 5000);
        var result = InformationSynthesisSdk.search(request, budget, CancellationToken.NONE);
        assertEquals(Status.COMPLETE, result.status());
        var certificate = result.certificate().orElseThrow();
        assertEquals(List.of(false, true), certificate.best().observation().values());
        assertTrue(certificate.epsilonOptimal());
        assertTrue(InformationSynthesisSdk.verify(request, certificate, budget, CancellationToken.NONE).valid());
        var prefix = InformationSynthesisSdk.search(request,
            new OptimizationBudget(2_000_000, 1000, 1, 5000), CancellationToken.NONE);
        assertEquals(Status.INCOMPLETE, prefix.status());
        assertEquals("CANDIDATE_LIMIT", prefix.reason());
        assertFalse(prefix.certificate().orElseThrow().classComplete());
        assertEquals("CANCELLED", InformationSynthesisSdk.search(request, budget, () -> true).reason());
        assertEquals("WORK_LIMIT", InformationSynthesisSdk.search(request,
            new OptimizationBudget(1, 1000, 2, 5000), CancellationToken.NONE).reason());
        assertEquals("TERM_LIMIT", InformationSynthesisSdk.search(request,
            new OptimizationBudget(2_000_000, 1, 2, 5000), CancellationToken.NONE).reason());
    }
}
