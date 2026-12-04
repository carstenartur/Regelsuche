package example;

import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.networks.RegularGraphSdk;
import de.regelsuche.sdk.optimization.sampling.ConditionalCountSdk;
import de.regelsuche.sdk.optimization.sampling.SelectionAwareNullSdk;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Runnable source-driven examples; model work is reported separately from cardinalities and mathematical probabilities. */
public final class ConstrainedSamplingAndNetworks {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(100_000_000, 500_000, 128, 30_000);

    private ConstrainedSamplingAndNetworks() {}

    public static void main(String[] args) {
        run().forEach(System.out::println);
    }

    public static List<String> run() {
        var lines = new ArrayList<String>();
        lines.addAll(table());
        lines.addAll(selection());
        lines.addAll(topology());
        return List.copyOf(lines);
    }

    private static List<String> table() {
        var bound = new ConstraintAdapters.CellBounds(0, 2);
        var source = new ConstraintAdapters.TableSource(List.of(2, 2), List.of(2, 2),
            List.of(List.of(bound, bound), List.of(bound, bound)));
        var lowering = ConditionalCountSdk.fixedMargins(source, BUDGET, CancellationToken.NONE);
        var encoding = lowering.encoding().orElseThrow();
        var random = new Random(131);
        var result = ConditionalCountSdk.sample(encoding.law(), random::nextBoolean, BUDGET, CancellationToken.NONE);
        var sample = result.certificate().orElseThrow();
        var decoded = ConditionalCountSdk.decodeTable(encoding, sample, BUDGET, CancellationToken.NONE);
        return List.of("Table law: " + sample.total().total() + " bounded integer tables; drawn rank=" + sample.rank()
            + "; table=" + decoded.encoding().orElseThrow() + "; random bits=" + result.randomBits(),
            "Table model work: encoding=" + lowering.work() + ", sampling and internal checks=" + result.work()
            + ", separate decoding and checks=" + decoded.work(),
            "A verified trace proves feasibility; fair-bit, uncensored completion is required for the target-law sampling theorem.");
    }

    private static List<String> selection() {
        var law = new ConditionalCountSampler.Law(new FiniteConstraintCounter.Problem(4, List.of(), Map.of()),
            ConditionalCountSampler.Weighting.UNIFORM_FEASIBLE);
        var left = new SelectionAwareNullTest.Rule(List.of(new SelectionAwareNullTest.Monomial(BigInteger.ONE, List.of(0, 1))));
        var right = new SelectionAwareNullTest.Rule(List.of(new SelectionAwareNullTest.Monomial(BigInteger.ONE, List.of(2, 3))));
        var source = new SelectionAwareNullTest.Problem(law, List.of(true, true, false, false), List.of(left, right));
        var selected = SelectionAwareNullSdk.compare(source, BUDGET, CancellationToken.NONE);
        var fixed = SelectionAwareNullSdk.compare(new SelectionAwareNullTest.Problem(law, source.observation(), List.of(left)), BUDGET, CancellationToken.NONE);
        return List.of("Exact null tail: selected maximum=" + selected.certificate().orElseThrow().tailProbability()
            + "; fixed-rule control=" + fixed.certificate().orElseThrow().tailProbability()
            + "; complete configurations=" + selected.configurationsVisited(),
            "Null model work including independent checks: selected=" + selected.work() + ", fixed=" + fixed.work());
    }

    private static List<String> topology() {
        var edges = new ArrayList<RegularGraphSearch.Edge>();
        for (int u = 0; u < 6; u++) for (int v = u + 1; v < 6; v++) {
            var cost = ExactRational.integer(((u + 2) * (v + 3)) % 7 - 2).divide(ExactRational.integer(3));
            edges.add(new RegularGraphSearch.Edge(u, v, cost));
        }
        var source = RegularGraphSearch.Problem.strictRamanujan(6, 3, edges);
        var result = RegularGraphSdk.search(source, BUDGET, CancellationToken.NONE);
        var proof = result.enumeration().orElseThrow();
        var independent = RegularGraphSdk.verifyOptimality(source, proof, BUDGET, CancellationToken.NONE);
        if (!independent.valid()) throw new IllegalStateException(independent.reason());
        return List.of("Topology: " + result.status() + "; regular candidates=" + proof.regularCandidates()
            + "; spectral candidates=" + proof.admissibleCandidates() + "; rational minimum=" + result.graph().orElseThrow().cost(),
            "Topology model work: search and internal checks=" + result.work() + ", separate optimality check=" + independent.work());
    }
}
