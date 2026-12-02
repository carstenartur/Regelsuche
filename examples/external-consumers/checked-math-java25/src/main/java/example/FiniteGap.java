package example;

import static de.regelsuche.scalar.ExactRational.NEGATIVE_ONE;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static de.regelsuche.scalar.ExactRational.integer;
import static de.regelsuche.sdk.optimization.CancellationToken.NONE;

import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Problem;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Result;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGapVerifier.Verification;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.positivity.FiniteSpectralGapSdk;
import java.util.List;

/** Certifies a positive-spectrum bound for the four-cycle graph Laplacian. */
public final class FiniteGap {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 64, 20_000);

    private FiniteGap() {}

    record Outcome(Result search, Verification verification) {}

    static Outcome run() {
        var two = integer(2);
        var laplacian = List.of(List.of(two, NEGATIVE_ONE, ZERO, NEGATIVE_ONE),
            List.of(NEGATIVE_ONE, two, NEGATIVE_ONE, ZERO), List.of(ZERO, NEGATIVE_ONE, two, NEGATIVE_ONE),
            List.of(NEGATIVE_ONE, ZERO, NEGATIVE_ONE, two));
        var search = FiniteSpectralGapSdk.search(laplacian, List.of(ONE, two, integer(3)), BUDGET, NONE);
        var certificate = search.certificate().orElseThrow(() -> new IllegalStateException(search.reason()));
        var verification = FiniteSpectralGapSdk.verify(new Problem(laplacian, certificate.source().gap()),
            certificate, BUDGET, NONE);
        if (!verification.valid()) throw new IllegalStateException(verification.reason());
        return new Outcome(search, verification);
    }

    public static void main(String[] args) {
        var outcome = run();
        var verification = outcome.verification();
        System.out.printf("four-cycle Laplacian: positive eigenvalues >= %s; positive=%d, zero=%d, "
                + "candidates checked=%d; search work=%d, verification work=%d%n",
            outcome.search().certificate().orElseThrow().source().gap(), verification.positiveEigenvalues().orElseThrow(),
            verification.zeroEigenvalues().orElseThrow(), outcome.search().candidatesChecked(), outcome.search().work(),
            verification.work());
    }
}
