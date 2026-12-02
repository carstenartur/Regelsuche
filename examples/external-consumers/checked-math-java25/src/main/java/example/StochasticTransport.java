package example;

import static de.regelsuche.scalar.ExactRational.fromCanonicalText;
import static de.regelsuche.scalar.ExactRational.integer;
import static de.regelsuche.sdk.optimization.CancellationToken.NONE;

import de.regelsuche.math.algorithms.transport.FiniteTransport.Certificate;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Problem;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Tuple;
import de.regelsuche.math.algorithms.transport.FiniteTransportVerifier.DeterministicComparison;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.transport.FiniteTransportSdk;
import java.util.List;
import java.util.stream.IntStream;

/** Compares stochastic and deterministic couplings on three fair binary marginals. */
public final class StochasticTransport {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 64, 20_000);

    private StochasticTransport() {}

    record Outcome(Certificate certificate, DeterministicComparison deterministic,
                   long searchWork, long verificationWork) {}

    static Outcome run() {
        var half = fromCanonicalText("1/2");
        var marginal = List.of(half, half);
        var tuples = IntStream.range(0, 8).mapToObj(index -> {
            var atoms = List.of(index >> 2, (index >> 1) & 1, index & 1);
            return new Tuple(atoms, integer(Integer.bitCount(index) % 2));
        }).toList();
        var problem = new Problem(List.of(marginal, marginal, marginal), tuples);

        var result = FiniteTransportSdk.search(problem, BUDGET, NONE);
        var certificate = result.certificate().orElseThrow(() -> new IllegalStateException(result.reason()));
        var verification = FiniteTransportSdk.verify(problem, certificate, BUDGET, NONE);
        if (!verification.valid()) throw new IllegalStateException(verification.reason());
        var deterministic = FiniteTransportSdk.compareDeterministic(problem, certificate, BUDGET, NONE);
        if (!deterministic.valid()) throw new IllegalStateException(deterministic.reason());
        return new Outcome(certificate, deterministic, result.work(), verification.work());
    }

    public static void main(String[] args) {
        var outcome = run();
        var certificate = outcome.certificate();
        var deterministic = outcome.deterministic();
        System.out.printf("parity transport: optimal cost=%s, masses for 000 through 111=%s%n",
            certificate.cost(), certificate.plan());
        System.out.printf("deterministic minimum=%s after %d assignments; search work=%d, verification work=%d, "
                + "deterministic comparison work=%d%n", deterministic.minimumCost().orElseThrow(),
            deterministic.assignmentsChecked(), outcome.searchWork(), outcome.verificationWork(), deterministic.work());
    }
}
