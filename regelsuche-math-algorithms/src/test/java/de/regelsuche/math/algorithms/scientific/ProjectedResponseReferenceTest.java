package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Additional stronger-reference check after the initial confirmation, without retuning. */
@EnabledIfSystemProperty(named = "projection.references", matches = "true")
class ProjectedResponseReferenceTest {
    @Test void compareCurrentRecursiveAndSharedPortfolios() {
        var budget = EquationCandidateBudget.standard();
        var shared = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws().withShortDecimalCoefficients()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients().withSharedSubexpressions().withSearchDiagnostics();
        for (int family = 10; family <= 13; family++) for (int seed : new int[]{19001, 19009}) for (int noise = 0; noise < 2; noise++) {
            compareCase(family, seed, noise, budget, shared);
        }
    }

    private static void compareCase(int family, int seed, int noise,
                                    EquationCandidateBudget budget, EquationSearchOptions shared) {
        var observation = ProjectedResponseStudyTest.data(family, seed, 144, 1, noise == 1);
        var interpolation = ProjectedResponseStudyTest.data(family, seed ^ 0x71a4d39L, 256, 1, false);
        var extrapolation = ProjectedResponseStudyTest.data(family, seed ^ 0x72a4d39L, 256, 1.4, false);
        for (int turn = 0; turn < 3; turn++) {
            int arm = (turn + (seed == 19001 ? 0 : 1)) % 3;
            var provider = new ProjectedResponseCandidates();
            var options = arm == 0 ? EquationSearchOptions.standard().withRecursiveFormulaSearch(budget) : shared;
            long started = System.nanoTime();
            var result = ScientificEquationSearch.discoverWithOptions(observation.x(), observation.y(), options,
                    arm == 2 ? List.of(provider) : List.of(), budget);
            double milliseconds = (System.nanoTime() - started) / 1e6;
            var selected = result.best().map(RankedEquation::model);
            double inside = selected.map(model -> ProjectedResponseStudyTest.nmse(model, interpolation)).orElse(Double.POSITIVE_INFINITY);
            double outside = selected.map(model -> ProjectedResponseStudyTest.nmse(model, extrapolation)).orElse(Double.POSITIVE_INFINITY);
            double oracle = result.ranked().stream().map(RankedEquation::model).mapToDouble(model -> Math.max(
                    ProjectedResponseStudyTest.nmse(model, interpolation), ProjectedResponseStudyTest.nmse(model, extrapolation)))
                    .min().orElse(Double.POSITIVE_INFINITY);
            long proposed = result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
            long refits = result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
            long evaluations = result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
            System.out.printf(Locale.ROOT, "PROJECTION_REFERENCE\t%d\t%d\t%d\t%s\t%.12g\t%.12g\t%.12g\t%d\t%d\t%d\t%d\t%s\t%.3f\t%s%n",
                    family, seed, noise, arm == 0 ? "recursive" : arm == 1 ? "shared" : "shared_projection", inside, outside, oracle,
                    proposed, refits, evaluations, provider.diagnostics().nodeEvaluations(), result.diagnostics().termination(),
                    milliseconds, selected.map(EquationModel::expression).orElse("none"));
            System.out.printf(Locale.ROOT, "PROJECTION_REFERENCE_METRICS\t%d\t%d\t%d\t%s\t%d\t%d\t%s%n",
                    family, seed, noise, arm == 0 ? "recursive" : arm == 1 ? "shared" : "shared_projection",
                    selected.map(EquationModel::complexity).orElse(0), selected.map(EquationModel::fittedParameterCount).orElse(-1),
                    selected.map(EquationModel::expression).orElse("none"));
        }
    }
}
