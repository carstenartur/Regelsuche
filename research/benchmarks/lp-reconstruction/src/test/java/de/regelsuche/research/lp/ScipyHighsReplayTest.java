package de.regelsuche.research.lp;

import static de.regelsuche.sdk.optimization.CancellationToken.NONE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Infeasible;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.linalg.LinearProgramSdk;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/**
 * Replays outputs of SciPy 1.17.0 linprog (highs-ds, one thread). Python random.Random(17071)
 * generated 20 resource-allocation problems, 20 balanced 2-by-3 transport models in scaled units,
 * and 20 contradictory systems. Optimal hints use primal points and negated minimization marginals.
 * Infeasible hints minimize the sum of nonnegative multipliers with A-transpose y = 0 and b-transpose y = -1.
 * Before freezing the fixture, Python Fraction checked each witness and computed its exact objective.
 */
class ScipyHighsReplayTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(2_000_000, 50_000, 32, 5_000);
    private static final int MAX_DENOMINATOR = 4096;

    private record Sample(String id, List<List<Integer>> a, List<Integer> b, List<Integer> c,
            List<Double> primal, List<Double> dual, String expected) {
        Problem problem() {
            return new Problem(a.stream().map(ScipyHighsReplayTest::integers).toList(), integers(b), integers(c));
        }
    }

    @Test
    void reconstructsStoredNumericalWitnesses() throws IOException {
        var mapper = new ObjectMapper();
        var ids = new HashSet<String>();
        var stream = Objects.requireNonNull(getClass().getResourceAsStream("/scipy-highs-hints.jsonl"));
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                var sample = mapper.readValue(line, Sample.class);
                assertTrue(ids.add(sample.id()), sample.id());
                replay(sample);
            }
        }
        var expectedIds = new HashSet<String>();
        for (String family : List.of("production", "transport", "contradiction")) {
            for (int index = 0; index < 20; index++) expectedIds.add(family + "-" + index);
        }
        assertEquals(expectedIds, ids);
    }

    private static void replay(Sample sample) {
        var problem = sample.problem();
        boolean infeasible = sample.expected().equals("INFEASIBLE");
        var result = infeasible
            ? LinearProgramSdk.reconstructInfeasible(problem, sample.dual(), MAX_DENOMINATOR, BUDGET, NONE)
            : LinearProgramSdk.reconstructOptimal(problem, sample.primal(), sample.dual(), MAX_DENOMINATOR, BUDGET, NONE);
        assertTrue(result.certificate().isPresent(), () -> sample.id() + " " + result.reason());
        var certificate = result.certificate().orElseThrow();
        assertTrue(LinearProgramSdk.verify(problem, certificate, BUDGET, NONE).valid(), sample.id());
        if (infeasible) {
            assertInstanceOf(Infeasible.class, certificate, sample.id());
        } else {
            var optimal = assertInstanceOf(Optimal.class, certificate, sample.id());
            var objective = ExactRational.ZERO;
            for (int j = 0; j < problem.variables(); j++) {
                objective = objective.add(problem.c().get(j).multiply(optimal.x().get(j)));
            }
            assertEquals(sample.expected(), objective.canonicalText(), sample.id());
        }
    }

    private static List<ExactRational> integers(List<Integer> coefficients) {
        return coefficients.stream().map(value -> ExactRational.integer(value)).toList();
    }
}
