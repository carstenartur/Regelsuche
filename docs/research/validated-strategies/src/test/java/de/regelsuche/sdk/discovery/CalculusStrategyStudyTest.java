package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.util.Locale;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Frozen protocol; assertions enforce accounting, never a hoped-for numerical improvement. */
@EnabledIfSystemProperty(named = "calculus.study", matches = "true")
class CalculusStrategyStudyTest {
    private record Scores(double interior, double exterior, int finitePredictions) {
        double worst() { return Math.max(interior, exterior); }
        static Scores missing() { return new Scores(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 0); }
    }

    @Test void compareFrozenOriginalGraphPanel() {
        boolean confirmation = "confirmation".equals(System.getProperty("calculus.panel", "first"));
        warmUp(confirmation);
        System.out.println("CALCULUS_STUDY\tfamily\tseed\tnoise\tarm\tselected_family\tinterior_nmse\texterior_nmse"
                + "\toracle_interior_nmse\toracle_exterior_nmse\tfinite_predictions\tparsimonious_worst_nmse"
                + "\trelative_worst_nmse\textrapolation_worst_nmse\tcandidates\trefits\touter_evaluations"
                + "\tinner_evaluations\tprimitive_visits\tpreprocessing_work\tlinear_systems\tlinear_algebra_work"
                + "\tunsupported_primitives\tnew_validated\tinner_termination\touter_termination\tmilliseconds"
                + "\texpression\tinner_diagnostics");
        if (confirmation) {
            confirmExistingComparison();
            return;
        }
        int caseIndex = 0;
        for (int family = 0; family < CalculusStudyData.FAMILIES.length; family++) {
            for (int seed : CalculusStudyData.SEEDS) {
                double[] noises = family == 10 ? new double[] {0} : new double[] {0, .02};
                for (double noise : noises) compare(family, seed, noise, caseIndex++);
            }
        }
    }

    private static void warmUp(boolean confirmation) {
        var data = confirmation ? CalculusConfirmationData.observations(6, 1999, 0)
                : CalculusStudyData.observations(8, 1777, 0);
        for (String name : confirmation ? CalculusStudyArms.CONFIRMATION_NAMES : CalculusStudyArms.NAMES) {
            var arm = CalculusStudyArms.create(name);
            RegelsucheDiscovery.discoverEquationsWithOptions(data.x(), data.y(), arm.options(),
                    arm.providers(), arm.budget());
        }
    }

    private static void confirmExistingComparison() {
        int caseIndex = 0;
        for (int family = 0; family < CalculusConfirmationData.FAMILIES.length; family++) {
            for (int seed : CalculusConfirmationData.SEEDS) {
                double[] noises = family == 7 ? new double[] {0} : new double[] {0, .02};
                for (double noise : noises) compare(CalculusConfirmationData.FAMILIES[family], seed, noise, caseIndex++,
                        CalculusStudyArms.CONFIRMATION_NAMES, CalculusConfirmationData.observations(family, seed, noise),
                        CalculusConfirmationData.external(family, seed, false), CalculusConfirmationData.external(family, seed, true));
            }
        }
    }

    private static void compare(int family, int seed, double noise, int caseIndex) {
        var observations = CalculusStudyData.observations(family, seed, noise);
        var interior = CalculusStudyData.external(family, seed, false);
        var exterior = CalculusStudyData.external(family, seed, true);
        compare(CalculusStudyData.FAMILIES[family], seed, noise, caseIndex, CalculusStudyArms.NAMES, observations, interior, exterior);
    }

    private static void compare(String family, int seed, double noise, int caseIndex, List<String> names,
            CalculusStudyData.Data observations, CalculusStudyData.Data interior, CalculusStudyData.Data exterior) {
        for (int position = 0; position < names.size(); position++) {
            String name = names.get((position + caseIndex) % names.size());
            var arm = CalculusStudyArms.create(name);
            long start = System.nanoTime();
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(observations.x(), observations.y(),
                    arm.options(), arm.providers(), arm.budget());
            double milliseconds = (System.nanoTime() - start) / 1e6;
            report(family, seed, noise, name, arm, result, interior, exterior, milliseconds);
        }
    }

    private static void report(String family, int seed, double noise, String name, CalculusStudyArms.Arm arm,
            EquationSearchResult result, CalculusStudyData.Data interior, CalculusStudyData.Data exterior,
            double milliseconds) {
        var stages = result.diagnostics().stages().stream().filter(stage ->
                stage.generator().startsWith("provider_") || stage.generator().equals("recursive_formula")).toList();
        long candidates = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
        long refits = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
        long evaluations = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
        var work = arm.work().get();
        assertTrue(candidates <= arm.budget().maxCandidates());
        assertTrue(evaluations <= arm.budget().maxEvaluations());
        assertTrue(work.evaluations() <= 2_000_000);
        assertTrue(evaluations + work.evaluations() <= 4_000_000);
        var selected = scores(result.best(), interior, exterior);
        var oracle = oracle(result, interior, exterior);
        long validated = result.ranked().stream().filter(row -> row.model().family().startsWith("provider_")
                || row.model().family().equals("recursive_formula")).count();
        System.out.printf(Locale.ROOT, "CALCULUS_STUDY\t%s\t%d\t%.3f\t%s\t%s\t%.12g\t%.12g\t%.12g\t%.12g\t%d"
                + "\t%.12g\t%.12g\t%.12g\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%.3f\t%s\t%s%n",
                family, seed, noise, name,
                result.best().map(row -> row.model().family()).orElse("none"), selected.interior(), selected.exterior(),
                oracle.interior(), oracle.exterior(), selected.finitePredictions(),
                scores(result.parsimonious().or(result::best), interior, exterior).worst(),
                scores(result.relativeErrorSelection().or(result::best), interior, exterior).worst(),
                scores(result.extrapolationPrediction().or(result::best), interior, exterior).worst(),
                candidates, refits, evaluations, work.evaluations(), work.primitiveVisits(), work.preprocessing(),
                work.linearSystems(), work.linearAlgebra(), work.unsupported(), validated, work.termination(),
                result.diagnostics().termination(), milliseconds,
                result.best().map(row -> row.model().expression()).orElse("none"), work.detail());
    }

    private static Scores scores(Optional<RankedEquation> candidate, CalculusStudyData.Data interior,
            CalculusStudyData.Data exterior) {
        return candidate.map(row -> scores(row.model(), interior, exterior)).orElseGet(Scores::missing);
    }

    private static Scores scores(EquationModel model, CalculusStudyData.Data interior, CalculusStudyData.Data exterior) {
        var i = CalculusStudyData.score(model, interior);
        var e = CalculusStudyData.score(model, exterior);
        return new Scores(i.nmse(), e.nmse(), i.finitePredictions() + e.finitePredictions());
    }

    private static Scores oracle(EquationSearchResult result, CalculusStudyData.Data interior, CalculusStudyData.Data exterior) {
        Scores best = Scores.missing();
        for (var candidate : result.ranked()) {
            var current = scores(candidate.model(), interior, exterior);
            if (current.worst() < best.worst()) best = current;
        }
        return best;
    }
}
