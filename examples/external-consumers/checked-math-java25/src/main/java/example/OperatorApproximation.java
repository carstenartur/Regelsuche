package example;

import de.regelsuche.math.algorithms.approximation.PolynomialApproximationSearch;
import de.regelsuche.math.algorithms.approximation.RationalHornerPlan;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.approximation.PolynomialApproximationSdk;
import java.util.ArrayList;
import java.util.List;

/** Compares certified rational Horner plans with their original polynomial on three contracts. */
public final class OperatorApproximation {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(30_000_000, 200_000, 100, 30_000);

    private OperatorApproximation() {}
    record Outcome(String name, PolynomialApproximationSearch.Result search, long checkingWork,
                   RationalHornerPlan.Application application, RationalHornerPlan.Application directApplication) {}

    static List<Outcome> run() {
        var results = new ArrayList<Outcome>();
        var matrix = List.of(List.of(q(2), q(7)), List.of(q(0), q(2)));
        var fixed = new PolynomialApproximationSearch.Problem(PolynomialApproximationSearch.MatrixBox.fixed(matrix), poly(0, 0, 0, 1), q(0));
        results.add(run("fixed nonnormal matrix", fixed,
            new PolynomialApproximationSearch.SearchSpace(1, List.of(q(-16), q(0), q(12)), false, false, 0), matrix));
        var box = new PolynomialApproximationSearch.MatrixBox(List.of(
            List.of(interval(-1, 1, 10), interval(0, 1, 10)), List.of(interval(0, 0, 1), interval(-1, 1, 10))));
        var member = List.of(List.of(q(1).divide(q(10)), q(1).divide(q(10))), List.of(q(0), q(-1).divide(q(10))));
        var space = new PolynomialApproximationSearch.SearchSpace(1, List.of(q(0), q(1)), true, true, 4);
        results.add(run("entry box, error <= 1", new PolynomialApproximationSearch.Problem(box, poly(1, 1, 1), q(1)), space, member));
        results.add(run("entry box, exact control", new PolynomialApproximationSearch.Problem(box, poly(1, 1, 1), q(0)), space, member));
        return List.copyOf(results);
    }

    private static Outcome run(String name, PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.SearchSpace space, List<List<ExactRational>> member) {
        var search = PolynomialApproximationSdk.search(source, space, BUDGET, CancellationToken.NONE);
        var certificate = search.certificate().orElseThrow(() -> new IllegalStateException(search.reason()));
        var preparation = PolynomialApproximationSdk.prepare(source, certificate, BUDGET, CancellationToken.NONE);
        var plan = preparation.plan().orElseThrow(() -> new IllegalStateException(preparation.reason()));
        var directCertificate = new PolynomialApproximationSearch.Certificate(source, source.reference(),
            new PolynomialApproximationSearch.EqualPolynomial(), search.directCost());
        var direct = PolynomialApproximationSdk.prepare(source, directCertificate, BUDGET, CancellationToken.NONE).plan().orElseThrow();
        var vector = List.of(q(3), q(-2));
        return new Outcome(name, search, preparation.work(),
            PolynomialApproximationSdk.apply(plan, member, vector, BUDGET, CancellationToken.NONE),
            PolynomialApproximationSdk.apply(direct, member, vector, BUDGET, CancellationToken.NONE));
    }

    public static void main(String[] args) {
        for (var outcome : run()) {
            var result = outcome.search();
            System.out.printf("%s: p=%s candidates=%d searchWork=%d checkWork=%d directCost=%s selectedCost=%s "
                    + "applicationWork=%d directApplicationWork=%d output=%s originalOutput=%s%n", outcome.name(),
                result.certificate().orElseThrow().candidate().coefficients(), result.candidatesChecked(), result.work(),
                outcome.checkingWork(), result.directCost(), result.certificate().orElseThrow().cost(), outcome.application().work(),
                outcome.directApplication().work(), outcome.application().value().orElseThrow(), outcome.directApplication().value().orElseThrow());
        }
    }

    private static ExactRational q(long value) { return ExactRational.integer(value); }
    private static PolynomialApproximationSearch.Polynomial poly(long... coefficients) {
        return new PolynomialApproximationSearch.Polynomial(java.util.Arrays.stream(coefficients).mapToObj(ExactRational::integer).toList());
    }
    private static PolynomialApproximationSearch.Interval interval(long lower, long upper, long denominator) {
        return new PolynomialApproximationSearch.Interval(q(lower).divide(q(denominator)), q(upper).divide(q(denominator)));
    }
}
