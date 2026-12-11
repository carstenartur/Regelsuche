package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.DerivativeEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.LocalPolynomialDerivatives;
import de.regelsuche.math.algorithms.scientific.LogIntegralEquationCandidates;
import de.regelsuche.math.algorithms.scientific.RecursiveFormulaSearch;
import de.regelsuche.math.algorithms.scientific.ScalarIntegralSearch;
import de.regelsuche.math.algorithms.scientific.ScientificAntiderivatives;
import java.util.List;
import java.util.function.Supplier;

/** Fixed provider settings; independent labels are absent from this class. */
final class CalculusStudyArms {
    static final List<String> NAMES = List.of("baseline", "direct", "derivative_1", "derivative_2",
            "log_derivative", "integral_1", "integral_2", "weak_1", "weak_2", "log_integral");
    static final List<String> CONFIRMATION_NAMES = List.of("baseline", "existing_outer", "log_integral", "existing_plus_log");
    static final EquationCandidateBudget OUTER = new EquationCandidateBudget(128, 95, 16, 20, 16,
            2_000_000, 32, 4, 6817);
    private static final EquationCandidateBudget DIRECT = new EquationCandidateBudget(256, 95, 16, 20, 16,
            4_000_000, 32, 4, 6817);

    record Work(long evaluations, long primitiveVisits, long preprocessing, int linearSystems,
                long linearAlgebra, int unsupported, String termination, String detail) {
        static Work none() { return new Work(0, 0, 0, 0, 0, 0, "NONE", ""); }
    }
    record Arm(List<EquationCandidateProvider> providers, EquationCandidateBudget budget, Supplier<Work> work,
               EquationSearchOptions options) {
        Arm(List<EquationCandidateProvider> providers, EquationCandidateBudget budget, Supplier<Work> work) {
            this(providers, budget, work, EquationSearchOptions.standard());
        }
    }

    private CalculusStudyArms() {}

    static Arm create(String name) {
        return switch (name) {
            case "baseline" -> new Arm(List.of(), OUTER, Work::none);
            case "direct" -> new Arm(List.of(new RecursiveFormulaSearch()), DIRECT, Work::none);
            case "derivative_1" -> derivative(DerivativeEquationCandidates.Mode.FIRST);
            case "derivative_2" -> derivative(DerivativeEquationCandidates.Mode.SECOND);
            case "log_derivative" -> derivative(DerivativeEquationCandidates.Mode.LOGARITHMIC);
            case "integral_1" -> integral(ScalarIntegralSearch.Mode.DIRECT, 1);
            case "integral_2" -> integral(ScalarIntegralSearch.Mode.DIRECT, 2);
            case "weak_1" -> integral(ScalarIntegralSearch.Mode.WEAK, 1);
            case "weak_2" -> integral(ScalarIntegralSearch.Mode.WEAK, 2);
            case "log_integral" -> logarithmicIntegral();
            case "existing_outer" -> new Arm(List.of(), OUTER, Work::none, EquationSearchOptions.standard().withOuterFunctions());
            case "existing_plus_log" -> withExistingOuter(logarithmicIntegral());
            default -> throw new IllegalArgumentException("unknown study arm");
        };
    }

    private static Arm withExistingOuter(Arm arm) {
        return new Arm(arm.providers(), arm.budget(), arm.work(), EquationSearchOptions.standard().withOuterFunctions());
    }

    private static Arm derivative(DerivativeEquationCandidates.Mode mode) {
        var settings = new DerivativeEquationCandidates.Settings(mode, OUTER,
                new LocalPolynomialDerivatives.Limits(9, 4, 1024, 100_000),
                ScientificAntiderivatives.Limits.defaults(), 24);
        var provider = new DerivativeEquationCandidates(settings);
        return new Arm(List.of(provider), OUTER, () -> derivativeWork(provider));
    }

    private static Work derivativeWork(DerivativeEquationCandidates provider) {
        var d = provider.lastDiagnostics();
        var e = d.estimation();
        return new Work(d.innerEvaluations(), d.primitiveNodeVisits(),
                e.sortingComparisons() + e.responseSamples() + e.designCells(), e.localFits(), 0,
                d.unsupportedPrimitives(), d.status().toString(),
                d.toString().replaceAll("elapsedNanos=[0-9]+", "elapsedNanos=omitted"));
    }

    private static Arm integral(ScalarIntegralSearch.Mode mode, int order) {
        var limits = new ScalarIntegralSearch.Limits(512, 64, 8, 24, 21, 300_000, 20_000,
                2_000_000, 2_000_000);
        var provider = new ScalarIntegralSearch(mode, order, limits);
        return new Arm(List.of(provider), OUTER, () -> integralWork(provider));
    }

    /** Frozen all-mode implementation retained for extraction-equivalence tests. */
    static Arm logarithmicIntegralReference() {
        return integral(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 1);
    }

    private static Arm logarithmicIntegral() {
        var limits = new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 20_000,
                2_000_000, 2_000_000);
        var provider = new LogIntegralEquationCandidates(limits);
        return new Arm(List.of(provider), OUTER, () -> logarithmicIntegralWork(provider));
    }

    private static Work logarithmicIntegralWork(LogIntegralEquationCandidates provider) {
        return provider.lastResult().map(result -> {
            var d = result.diagnostics();
            // Preserve the frozen study's diagnostic column schema as well as its counters.
            var reference = new ScalarIntegralSearch.Diagnostics(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 1,
                    d.observationCount(), d.structuresAttempted(), d.primitiveCalls(), d.unsupportedPrimitives(),
                    d.domainRejections(), d.fitFailures(), d.linearSystems(), 0, d.preprocessingWork(),
                    d.primitiveNodeVisits(), d.evaluations(), d.linearAlgebraWork(),
                    ScalarIntegralSearch.Termination.valueOf(d.termination().name()));
            return new Work(d.evaluations(), d.primitiveNodeVisits(), d.preprocessingWork(),
                    d.linearSystems(), d.linearAlgebraWork(), d.unsupportedPrimitives(),
                    d.termination().toString(), reference.toString());
        }).orElseGet(Work::none);
    }

    private static Work integralWork(ScalarIntegralSearch provider) {
        return provider.lastResult().map(result -> {
            var d = result.diagnostics();
            return new Work(d.evaluations(), d.primitiveNodeVisits(), d.preprocessingWork(),
                    d.linearSystems(), d.linearAlgebraWork(), d.unsupportedPrimitives(),
                    d.termination().toString(), d.toString());
        }).orElseGet(Work::none);
    }
}
