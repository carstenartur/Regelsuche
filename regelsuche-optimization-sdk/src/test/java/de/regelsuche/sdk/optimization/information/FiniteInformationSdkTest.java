package de.regelsuche.sdk.optimization.information;

import de.regelsuche.math.algorithms.information.FiniteInformation.*;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FiniteInformationSdkTest {
    @Test void sdkAnalyzesComparesAndRechecksUnderTheSuppliedBudget() {
        var half = ExactRational.ONE.divide(ExactRational.integer(2));
        var source = new Source(List.of(half, half), List.of(
            List.of(ExactRational.ONE, ExactRational.ZERO), List.of(ExactRational.ZERO, ExactRational.ONE)));
        var coordinate = new Observation(List.of(false, true));
        var constant = new Observation(List.of(false, false));
        var budget = OptimizationBudget.DEFAULT;
        var token = CancellationToken.NONE;
        var result = FiniteInformationSdk.analyze(source, coordinate, 4, budget, token);
        var evidence = result.evidence().orElseThrow();
        assertTrue(FiniteInformationSdk.verify(source, coordinate, evidence, budget, token).valid());
        assertEquals(Order.LEFT_GREATER,
            FiniteInformationSdk.compare(source, coordinate, constant, 4, budget, token).order());
        assertEquals("CANCELLED", FiniteInformationSdk.analyze(source, coordinate, 4, budget, () -> true).reason());
    }
}
