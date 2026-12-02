package example;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static de.regelsuche.scalar.ExactRational.integer;
import static de.regelsuche.sdk.optimization.CancellationToken.NONE;

import de.regelsuche.math.algorithms.reactions.MassActionNetwork;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.AffineRate;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Box;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Complex;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Edge;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Evidence;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Reaction;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.reactions.MassActionSdk;
import java.util.List;

/** Discovers a weakly reversible realization over a closed parameter box. */
public final class ReactionRealization {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 64, 20_000);

    private ReactionRealization() {}

    record Outcome(Evidence evidence, long searchWork, long verificationWork) {}

    static Outcome run() {
        // Complex exponents are ordered A,B. Affine rate slopes are ordered k,a,b.
        var source = new MassActionNetwork(
            List.of(new Complex(List.of(2, 0)), new Complex(List.of(1, 1)), new Complex(List.of(0, 2))),
            new Box(List.of(ONE, integer(3), ONE), List.of(integer(2), integer(4), integer(2))),
            List.of(new Reaction(new Edge(0, 1), new AffineRate(ZERO, List.of(ONE, ZERO, ZERO))),
                new Reaction(new Edge(1, 0), new AffineRate(ZERO, List.of(ZERO, ONE, ZERO))),
                new Reaction(new Edge(1, 2), new AffineRate(ZERO, List.of(ZERO, ZERO, ONE)))));
        var result = MassActionSdk.discover(source, 2, BUDGET, NONE);
        var evidence = result.evidence().orElseThrow(() -> new IllegalStateException(result.reason()));
        var verification = MassActionSdk.verify(source, evidence, BUDGET, NONE);
        if (!verification.valid()) throw new IllegalStateException(verification.reason());
        return new Outcome(evidence, result.work(), verification.work());
    }

    public static void main(String[] args) {
        var outcome = run();
        var names = List.of("2A", "A+B", "2B");
        System.out.println("reaction realization with rate coefficients in parameter order k, a, b");
        for (var reaction : outcome.evidence().realization()) {
            System.out.printf("%s -> %s: constant=%s, slopes=%s%n", names.get(reaction.edge().from()),
                names.get(reaction.edge().to()), reaction.rate().constant(), reaction.rate().slopes());
        }
        System.out.printf("equal vector field and stoichiometric span, weakly reversible, rate margin=%s; "
                + "search work=%d, verification work=%d%n", outcome.evidence().margin(),
            outcome.searchWork(), outcome.verificationWork());
    }
}
