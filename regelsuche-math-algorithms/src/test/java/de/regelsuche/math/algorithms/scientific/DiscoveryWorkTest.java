package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.RECURSIVE_SEARCH;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DiscoveryWorkTest {
    private static final GraphPlan GRAPH = new GraphPlan(64, 4, GraphPrior.empty());
    private static final CompositionPlan COMPOSE = new CompositionPlan(Set.of(), CompositionPrior.empty(), 9, 4);
    private static final EquationCandidateWorkBudget WORK = EquationCandidateBudget.standard()
            .allowance(8, 10_003).withGenerationEvaluations(12_005);

    private static ScientificSearch.Builder search() {
        return ScientificSearch.builder().capabilities(Set.of()).workBudget(WORK);
    }

    private static EquationCandidateWorkBudget assigned(ScientificSearch config) {
        double[][] x = IntStream.range(0, 40).mapToObj(i -> new double[]{0.2 + i * 0.07}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(r -> Math.cos(r[0]) + r[0]).toArray();
        return config.discover(x, y).run().evidence().optionalWork().orElseThrow().assigned();
    }

    @Test void pipelineKeepsItsOwnAllocationPolicyAndSingleReservation() {
        var config = search().composition(COMPOSE).graph(GRAPH)
                .workBudget(WORK.withAllocation(EquationCandidateBudget.Allocation.INTERACTIVE)).build();
        var split = DiscoveryWork.split(config, true, 17);
        var fitting = config.budget().work().fitting();
        var pipeline = fitting.allowance(3, 3_335);
        assertEquals(pipeline.withGenerationEvaluations(4_002), split.pipeline().budget().work());
        assertEquals(pipeline, split.pipeline().options(Set.of(RECURSIVE_SEARCH)).recursiveSearch().orElseThrow());
        assertEquals(fitting.allowance(3, 3_334).withGenerationEvaluations(9 * 17),
                split.composition().budget().work());
        // GraphSearch deducts 9 * 17 from the optional pool itself.
        assertEquals(fitting.allowance(2, 3_334).withGenerationEvaluations(8_003), split.graph().budget().work());
    }

    @Test void discoverUsesOnePipelineGrantForProvidersAndRecursiveSearch() {
        var observer = new EquationCandidateProvider() {
            EquationCandidateWorkBudget grant;
            @Override public String id() { return "observer"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return List.of(); }
            @Override public Generation generate(EquationCandidateContext context, long assignedGeneration) {
                grant = context.budget().withGenerationEvaluations(assignedGeneration);
                return EquationCandidateProvider.super.generate(context, assignedGeneration);
            }
        };
        var mixed = search().provider(observer).enable(RECURSIVE_SEARCH).graph(GRAPH).composition(COMPOSE).build();
        var expected = WORK.fitting().allowance(3, 3_335).withGenerationEvaluations(4_002);
        assertEquals(expected, assigned(mixed));
        assertEquals(expected, observer.grant);
        assertEquals(WORK, mixed.budget().work());
        assertEquals(WORK, assigned(search().provider(observer).enable(RECURSIVE_SEARCH).build()));
        assertEquals(WORK, observer.grant);
    }

    @Test void recursiveSearchAloneStillReservesPipelineWork() {
        var recursive = search().enable(RECURSIVE_SEARCH).graph(GRAPH).build();
        assertEquals(WORK.fitting().allowance(4, 5_002).withGenerationEvaluations(6_003), assigned(recursive));
    }

    @Test void compositionReturnsUnusableGenerationAllowanceToPipeline() {
        var split = DiscoveryWork.split(search().composition(COMPOSE).build(), true, 17);
        assertEquals(9 * 17, split.composition().budget().work().maxGenerationEvaluations());
        assertEquals(12_005 - 9 * 17, split.pipeline().budget().work().maxGenerationEvaluations());
    }

    @Test void zeroSharesDoNotCreateAnotherCandidateOrEvaluation() {
        var tiny = WORK.fitting().allowance(1, 1).withGenerationEvaluations(1);
        var config = search().workBudget(tiny).graph(GRAPH).composition(COMPOSE).build();
        var split = DiscoveryWork.split(config, false, 17);
        assertEquals(tiny, split.composition().budget().work());
        assertEquals(WORK.fitting().allowance(0, 0), split.graph().budget().work().fitting());
        var mixed = DiscoveryWork.split(config, true, 17);
        assertEquals(tiny, mixed.pipeline().budget().work());
        for (var stage : List.of(mixed.composition(), mixed.graph())) {
            assertEquals(WORK.fitting().allowance(0, 0).withGenerationEvaluations(0), stage.budget().work());
        }
    }
}
