package example;

import de.regelsuche.math.algorithms.signals.BinarySignalSearch;
import de.regelsuche.math.algorithms.signals.BinarySignalVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.signals.BinarySignalSdk;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/** Two source-driven finite designs, each with a certified spectral bound on the entire circle. */
public final class SignalDesign {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(30_000_000, 200_000, 1024, 30_000);

    private SignalDesign() {}
    record Outcome(BinarySignalSearch.Result search, BinarySignalVerifier.Verification verification) {}

    static List<Outcome> run() {
        var requests = List.of(new BinarySignalSearch.Request(7, OptionalInt.empty(), 0, 6, 3),
            new BinarySignalSearch.Request(6, OptionalInt.of(0), 2, 4, 2));
        var outcomes = new ArrayList<Outcome>();
        for (var source : requests) {
            var search = BinarySignalSdk.search(source, BUDGET, CancellationToken.NONE);
            var certificate = search.certificate().orElseThrow(() -> new IllegalStateException(search.reason()));
            var checked = BinarySignalSdk.verify(source, certificate, BUDGET, CancellationToken.NONE);
            if (!checked.valid() || !checked.finiteOptimum()) throw new IllegalStateException(checked.reason());
            outcomes.add(new Outcome(search, checked));
        }
        return List.copyOf(outcomes);
    }

    public static void main(String[] args) {
        for (var outcome : run()) {
            var search = outcome.search();
            var certificate = search.certificate().orElseThrow();
            System.out.printf("N=%d signs=%s energy=%s power=[%s,%s] candidates=%d feasible=%d searchWork=%d checkWork=%d%n",
                certificate.source().length(), certificate.sequence(), certificate.energy(), certificate.lowerPower(),
                certificate.upperPower(), search.candidatesChecked(), search.feasibleCandidates(), search.work(), outcome.verification().work());
        }
    }
}
