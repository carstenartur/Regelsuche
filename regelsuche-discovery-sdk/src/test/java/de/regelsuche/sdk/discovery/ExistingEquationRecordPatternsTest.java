package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Compile-time consumer coverage for all seven record shapes present at the integration phase base. */
class ExistingEquationRecordPatternsTest {
    @Test void existingJava25RecordPatternsAndConstructorsRemainUsable() {
        var options = new ActiveEquationExperiments.Options(EquationSearchOptions.standard(), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 4);
        var serviceOptions = new de.regelsuche.discovery.scientific.ActiveEquationExperiments.Options(
                EquationSearchOptions.standard(), .05, 8, 2,
                de.regelsuche.discovery.scientific.ActiveEquationExperiments.Policy.UNIFORM, 4);
        var result = new EquationSearchResult(1, 8, 2, 2, List.of(), Optional.empty(), Optional.empty());
        assertTrue(sdkOptions(options));
        assertTrue(sdkResult(new ActiveEquationExperiments.Result(List.of(), 0, result)));
        assertTrue(discoveryOptions(serviceOptions));
        assertTrue(discoveryResult(new de.regelsuche.discovery.scientific.ActiveEquationExperiments.Result(List.of(), 0, result)));
        assertTrue(candidateBudget(EquationCandidateBudget.standard()));
        assertTrue(diagnostics(EquationSearchDiagnostics.empty()));
        assertTrue(stage(new EquationSearchDiagnostics.Stage("legacy", 0, 0, 0, 0, Map.of(), 0, 0)));
    }

    private static boolean sdkOptions(Object value) {
        return value instanceof ActiveEquationExperiments.Options(var search, var nmse, var count, var noise, var policy, var seed)
                && count == 8 && seed == 4;
    }
    private static boolean sdkResult(Object value) {
        return value instanceof ActiveEquationExperiments.Result(var rounds, var spent, var equations) && spent == 0;
    }
    private static boolean discoveryOptions(Object value) {
        return value instanceof de.regelsuche.discovery.scientific.ActiveEquationExperiments.Options(
                var search, var nmse, var count, var noise, var policy, var seed) && count == 8 && seed == 4;
    }
    private static boolean discoveryResult(Object value) {
        return value instanceof de.regelsuche.discovery.scientific.ActiveEquationExperiments.Result(
                var rounds, var spent, var equations) && spent == 0;
    }
    private static boolean candidateBudget(Object value) {
        return value instanceof EquationCandidateBudget(var candidates, var nodes, var depth, var parameters,
                var iterations, var evaluations, var population, var generations, var seed, var allocation)
                && candidates == 768 && allocation == EquationCandidateBudget.Allocation.SEQUENTIAL;
    }
    private static boolean diagnostics(Object value) {
        return value instanceof EquationSearchDiagnostics(var stages, var termination, var elapsed) && stages.isEmpty();
    }
    private static boolean stage(Object value) {
        return value instanceof EquationSearchDiagnostics.Stage(var generator, var level, var proposed, var refits,
                var accepted, var rejections, var elapsed, var evaluations) && generator.equals("legacy");
    }
}
