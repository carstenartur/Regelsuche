package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.EnumSet;
import java.util.Optional;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificFactoredResponseTest {
    @Test
    void recoversChangingAmplitudeWithUnknownRateFrequencyAndPhase() {
        var random = new SplittableRandom(82041L);
        double[][] x = new double[480][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i % 16 == 0 ? 0 : random.nextDouble(-3, 3);
            x[i][1] = random.nextDouble(-2, 5);
            y[i] = law(x[i]);
        }
        var options = EquationSearchOptions.standard().withFactoredResponses();
        var selected = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options)
                .relativeErrorSelection().orElseThrow().model();
        for (int i = 0; i < 200; i++) {
            double[] point = {random.nextDouble(-5, 5), random.nextDouble(5, 9)};
            assertEquals(law(point), selected.predict(point), 1e-6, selected::expression);
        }
    }

    private static double law(double[] x) {
        return x[0] * (3.2 - 0.7 * Math.exp(-0.33 * x[1]) + 1.4 * Math.sin(4.2 * x[1] - 0.45));
    }

    @Test
    void addedStructuresAreImmutableAndCompositionPreservesOptions() {
        var structures = EnumSet.of(EquationSearchOptions.Structure.COUPLED_TERMS);
        var initial = new EquationSearchOptions(false, false, Optional.empty(), Optional.empty(),
                false, false, false, structures);
        var options = initial.withSimpleExponentHypotheses().withFactoredResponses().withOutputPowers().withImplicitPowerRelations()
                .withOuterFunctions().withForwardSearch().withSeparableConstraints().withDynamicSignalDiagnostics()
                .withJointFrequencies().withConditionFrequencyLaws().withSimpleConstants().withNestedArguments().withResidualRefinement();
        structures.clear();
        assertEquals(1, initial.structures().size());
        assertEquals(EnumSet.allOf(EquationSearchOptions.Structure.class), options.structures());
        assertTrue(options.signalDiagnostics() && options.dynamicSignalDiagnostics() && options.outputPowers());
        assertTrue(EquationSearchOptions.standard().structures().isEmpty());
    }
}
