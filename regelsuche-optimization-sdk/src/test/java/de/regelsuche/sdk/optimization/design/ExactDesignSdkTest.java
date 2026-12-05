package de.regelsuche.sdk.optimization.design;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static de.regelsuche.sdk.optimization.CancellationToken.NONE;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.design.MeasurementDesign;
import de.regelsuche.math.algorithms.design.OpticalMaskDesign;
import de.regelsuche.math.algorithms.design.ResistorDiagnosisDesign;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExactDesignSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(10_000_000, 20_000, 1024, 20_000);
    private static final OptimizationBudget SINGLE = new OptimizationBudget(10_000_000, 20_000, 1, 20_000);
    private static final ExactRational HALF = ExactRational.parse("1/2");

    @Test void constructsAndDecodesBalancedPairPlansViaSdk() {
        var star = ExactDesignSdk.balancedPairPlan(4, BUDGET, NONE).value().orElseThrow();
        assertEquals(2, star.probes().size());
        assertTrue(ExactDesignSdk.classifyPairPlan(star, BUDGET, NONE).value().orElseThrow().universal());
        var reading = ExactDesignSdk.decodePairPlan(star, List.of(16, 0), BUDGET, NONE);
        assertEquals(List.of(1, 1, -1, -1), reading.value().orElseThrow().word().orElseThrow());
        assertEquals("CANCELLED", ExactDesignSdk.balancedPairPlan(4, BUDGET, () -> true).reason());
    }

    @Test void usesOneMeasurementInterfaceForOpticsAndCircuits() {
        var optic = OpticalMaskDesign.allWords(3, OpticalMaskDesign.singleFlips(3));
        var request = new MeasurementDesign.Request(MeasurementDesign.Goal.CHEAPEST_ROBUST, 1, ZERO);
        var opticalPlan = ExactDesignSdk.measurements(optic, request, BUDGET, NONE);
        assertEquals(0, opticalPlan.plan().orElseThrow().cost());
        assertTrue(ExactDesignSdk.verifyMeasurements(optic, request, opticalPlan, BUDGET, NONE).valid());
        var network = new ResistorDiagnosisDesign.Network(2,
            List.of(new ResistorDiagnosisDesign.Resistor("r", 0, 1, ONE)));
        var fault = ResistorDiagnosisDesign.singleFaults(network, ExactRational.integer(2),
            List.of(new ResistorDiagnosisDesign.Terminals(0, 1, 1)));
        var probes = ExactDesignSdk.measurements(fault, request, BUDGET, NONE);
        assertEquals(probes.plan().orElseThrow().cost(), ExactDesignSdk.greedyMeasurements(fault, 1, ZERO,
            BUDGET, NONE).choice().orElseThrow().plan().cost());
        assertEquals(ONE, probes.plan().orElseThrow().gap().orElseThrow());
        assertTrue(ExactDesignSdk.verifyMeasurements(fault, request, probes, BUDGET, NONE).valid());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.measurements(fault, request, SINGLE, NONE).reason());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.verifyMeasurements(fault, request, probes, SINGLE, NONE).reason());
        assertEquals("CANCELLED", ExactDesignSdk.measurements(optic, request, BUDGET, () -> true).reason());
    }

    @Test void decodesCodewordsAndReplaysDeletionScoresThroughTheSameBudgetContract() {
        var words = List.of("00", "01", "10");
        var found = ExactDesignSdk.codebooks(words, 2, HALF, BUDGET, NONE).optimum().orElseThrow();
        assertEquals(3, found.codebooksChecked());
        var scores = ExactDesignSdk.replay(found.best().words(), HALF, BUDGET, NONE).optimum().orElseThrow();
        assertEquals(found.best().success(), scores.mapSuccess());
        var marker = ExactDesignSdk.marker(words, '#', HALF, BUDGET, NONE).optimum().orElseThrow();
        assertEquals(3, marker.byPosition().size());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.codebooks(words, 2, HALF, SINGLE, NONE).reason());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.marker(words, '#', HALF, SINGLE, NONE).reason());
        assertTrue(ExactDesignSdk.replay(words, HALF, BUDGET, () -> true).optimum().isEmpty());
    }

    @Test void returnsOnlyVerifiedIndexesAndSupportsExternalQueries() {
        var words = List.of("a", "ab", "b");
        var certificate = ExactDesignSdk.embedding(words, BUDGET, NONE).certificate().orElseThrow();
        var minimal = ExactDesignSdk.smallestObstruction(words, ONE, BUDGET, NONE);
        assertTrue(minimal.evidence().orElseThrow().obstruction().isEmpty());
        assertEquals("VERIFIED", ExactDesignSdk.verifyObstruction(words, ONE, minimal.evidence().orElseThrow(),
            BUDGET, NONE).status().name());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.smallestObstruction(words, ONE, SINGLE, NONE).reason());
        var index = ExactDesignSdk.verifyEmbedding(words, certificate, BUDGET, NONE).index().orElseThrow();
        var result = ExactDesignSdk.within(index, "abc", 1, BUDGET, NONE).matches().orElseThrow();
        assertEquals(List.of("ab"), result.words());
        assertEquals(words.size(), result.exactComparisons());
        assertTrue(ExactDesignSdk.within(index, "a", 1, BUDGET, () -> true).matches().isEmpty());
        assertTrue(ExactDesignSdk.verifyEmbedding(List.of("a", "x", "b"), certificate, BUDGET, NONE).index().isEmpty());
    }

    @Test void replaysSensorOptimalityAndHonorsCandidateAndStorageLimits() {
        var p = new SensorCheckDesign.Problem(4, List.of(
            new SensorCheckDesign.Edge(0, 1), new SensorCheckDesign.Edge(1, 2), new SensorCheckDesign.Edge(0, 2),
            new SensorCheckDesign.Edge(0, 3), new SensorCheckDesign.Edge(1, 3)),
            List.of(new SensorCheckDesign.Triangle(0, 1, 2), new SensorCheckDesign.Triangle(0, 1, 3)),
            1, List.of(1, 1, 1, 1));
        var cert = ExactDesignSdk.sensorChecks(p, BUDGET, NONE).certificate().orElseThrow();
        assertEquals(ZERO, cert.optimum().soundness());
        assertTrue(ExactDesignSdk.verifySensorChecks(p, cert, BUDGET, NONE).valid());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.sensorChecks(p, SINGLE, NONE).reason());
        assertEquals("CANDIDATE_LIMIT", ExactDesignSdk.verifySensorChecks(p, cert, SINGLE, NONE).reason());
        var tiny = new OptimizationBudget(1_000_000, 1, 32, 10_000);
        assertEquals("TERM_LIMIT", ExactDesignSdk.sensorChecks(p, tiny, NONE).reason());
    }
}
