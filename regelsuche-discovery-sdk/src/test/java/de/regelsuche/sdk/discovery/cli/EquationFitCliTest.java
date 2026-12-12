package de.regelsuche.sdk.discovery.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import de.regelsuche.sdk.discovery.cli.EquationFitCli.Profile;
import de.regelsuche.sdk.discovery.cli.EquationFitCli.Selection;
import de.regelsuche.sdk.discovery.cli.EquationFitCli.Settings;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EquationFitCliTest {
    @Test void acceptsConfiguredCrossValidationAndCompleteCandidateExport() {
        assertDoesNotThrow(() -> Settings.parse("--selection", "cv", "--provider", "additive-knots",
                "--export-candidates", "true"));
    }

    @Test void completeCvExportRetainsReferenceWinnersAndUniqueIndexedProviderEvidence() {
        double[][] x = new double[18][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) { x[i][0] = i - 8; y[i] = 3 + 2 * x[i][0]; }
        var allowance = new EquationCandidateBudget(8, 63, 12, 12, 0, 20_000, 8, 0, 17)
                .withGenerationEvaluations(1000);
        var configuration = EquationProviderConfiguration.bidirectional().withBudget(allowance);
        for (String selection : List.of("cv", "cv_symbolic", "cv_stable", "cv_regularized")) {
            var bytes = new ByteArrayOutputStream();
            try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
                EquationFitCli.fit(Settings.parse("--selection", selection, "--provider-config", configuration.canonical(),
                        "--export-candidates", "true"), x, y, true, out);
            }
            var fields = new LinkedHashMap<String, String>();
            bytes.toString(StandardCharsets.UTF_8).lines().forEach(line -> {
                String[] pair = line.split("\t", 2);
                assertEquals(2, pair.length);
                assertEquals(null, fields.putIfAbsent(pair[0], pair[1]), "duplicate scalar wire key " + pair[0]);
            });
            int symbolic = Integer.parseInt(fields.get("POOL_SYMBOLIC_COUNT"));
            int count = Integer.parseInt(fields.get("POOL_SIZE"));
            int selected = Integer.parseInt(fields.get("POOL_SELECTED_INDEX"));
            int references = selection.equals("cv_symbolic") ? 0 : selection.equals("cv_regularized") ? 3 : 1;
            assertEquals(symbolic + references, count);
            assertEquals(fields.get("FORMULA"), fields.get("CANDIDATE_" + selected));
            assertEquals("7", fields.get("CV_SEARCHES"));
            assertEquals(configuration.canonical(), fields.get("PROVIDER_CONFIGURATION"));
            for (int i = 1; i <= 7; i++) assertEquals(configuration.canonical(), fields.get("CV_SEARCH_" + i + "_PROVIDER_CONFIGURATION"));
            for (int i = 1; i <= symbolic; i++) {
                assertEquals("symbolic", fields.get("POOL_SOURCE_" + i));
                assertEquals(Integer.toString(i), fields.get("POOL_SYMBOLIC_RANK_" + i));
            }
            if (references > 0) {
                assertEquals("linear", fields.get("CV_WINNER"));
                assertEquals("0", fields.get("RANK"));
                assertEquals("0", fields.get("CANDIDATES"));
                assertEquals(symbolic + 1, selected);
                assertEquals("linear", fields.get("POOL_SOURCE_" + selected));
                assertEquals("0", fields.get("POOL_SYMBOLIC_RANK_" + selected));
            }
        }
    }

    @Test
    void defaultsPreserveTheOriginalSearchAndEachStageAddsOneGenerator() {
        assertEquals(new Settings(Profile.JOINT, Selection.PARSIMONIOUS), Settings.parse());
        assertEquals(EquationSearchOptions.broadSearch().withJointCoordinatePairs(), Profile.JOINT.options);
        assertEquals(new Settings(Profile.INNER, Selection.BEST),
                Settings.parse("--selection", "best", "--profile", "inner"));
        var stages = Profile.values();
        for (int i = 1; i <= Profile.ROBUST.ordinal(); i++) {
            var before = stages[i - 1].options.structures();
            var after = stages[i].options.structures();
            assertTrue(after.containsAll(before));
            assertEquals(before.size() + 1, after.size());
        }
        assertEquals(Profile.JOINT.options.withRecombinedResponses().withExpandedCoordinateLaws()
                .withProjectedCoordinateLaws().withShortDecimalCoefficients().withNestedCoordinateLaws()
                .withInnerCoordinateCoefficients().withSharedSubexpressions().withRobustFitting(),
                Profile.ROBUST.options);
        assertEquals(Profile.SHARED.options.withTranslatedResponses(), Profile.TRANSLATED.options);
        assertEquals(Profile.TRANSLATED.options.withSymbolicCoefficientRecovery(), Profile.RECOVERED.options);
        assertEquals(new Settings(Profile.RECOVERED, Selection.PARSIMONIOUS),
                Settings.parse("--profile", "recovered"));
    }

    @Test
    void crossValidationReportsPooledErrorsAndKeepsTheOriginalWireFormatWithoutFlags() {
        double[][] x = new double[15][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i - 7;
            y[i] = 3 + 2 * x[i][0];
        }
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            EquationFitCli.fit(Settings.parse(), x, y, false, out);
            var original = bytes.toString(StandardCharsets.UTF_8);
            assertEquals(1L, original.lines().count());
            assertTrue(original.startsWith("FORMULA\t"));
            bytes.reset();
            EquationFitCli.fit(Settings.parse("--selection", "cv"), x, y, true, out);
        }
        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertTrue(lines.contains("CV_WINNER\tlinear"));
        assertTrue(lines.contains("CV_PREDICTIONS\t30"));
        assertTrue(lines.contains("SELECTION\tcv"));
        assertTrue(lines.contains("RANK\t0"));
        assertTrue(lines.contains("CANDIDATES\t0"));
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("CV_MSE_linear\t")));
        assertEquals(1L, lines.stream().filter(line -> line.startsWith("FORMULA\t")).count());
        assertTrue(lines.stream().noneMatch(line -> line.startsWith("CV_REJECTED\t")));
        assertEquals(Selection.CV_SYMBOLIC, Settings.parse("--selection", "cv_symbolic").selection());
    }

    @Test
    void stabilitySelectionReportsRejectedRulesEvenWhenTheListIsEmpty() {
        double[][] x = new double[15][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i - 7;
            y[i] = 3 + 2 * x[i][0];
        }
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            EquationFitCli.fit(Settings.parse("--selection", "cv_stable"), x, y, true, out);
        }
        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertTrue(lines.contains("CV_WINNER\tlinear"));
        assertTrue(lines.contains("SELECTION\tcv_stable"));
        assertTrue(lines.contains("CV_REJECTED\t"));
        assertTrue(lines.stream().noneMatch(line -> line.startsWith("CV_MODEL_")));
    }

    @Test
    void regularizedSelectionReportsEachFullRefitAlongsideStabilityAndValidation() {
        double[][] x = new double[15][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i - 7;
            x[i][1] = i % 4;
            y[i] = 3 + 2 * x[i][0] - x[i][1];
        }
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            EquationFitCli.fit(Settings.parse("--selection", "cv_regularized"), x, y, true, out);
        }
        var lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertTrue(lines.contains("SELECTION\tcv_regularized"));
        assertTrue(lines.contains("CV_PREDICTIONS\t30"));
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("CV_REJECTED\t")));
        assertEquals(3L, lines.stream().filter(line -> line.startsWith("CV_MODEL_")).count());
        for (var name : List.of("ridge", "interaction", "quadratic")) {
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("CV_MSE_" + name + "\t")));
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("CV_MODEL_" + name + "\t")
                    && line.contains("x0") && line.contains("x1")));
        }
    }

    @Test
    void rejectsAmbiguousOrUnknownParameters() {
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--profile"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--profile", "hybrid"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--selection", "oracle"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--seed", "42"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--profile", "joint", "--profile", "shared"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--export-candidates", "all"));
        assertThrows(IllegalArgumentException.class, () -> Settings.parse("--export-candidates", "false", "--export-candidates", "true"));
        for (String selection : List.of("cv", "cv_symbolic", "cv_stable", "cv_regularized")) {
            assertTrue(Settings.parse("--selection", selection, "--export-candidates", "true").exportCandidates());
            assertEquals(false, Settings.parse("--selection", selection, "--export-candidates", "false").exportCandidates());
        }
    }

    @Test
    void optionalExportContainsEveryFinalCandidateAndPreservesSelectedEquationAndDefaultOutput() {
        double[][] x = new double[16][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 4.0 - 2;
            y[i] = 3 + 2 * x[i][0];
        }
        var plain = new ByteArrayOutputStream();
        var exported = new ByteArrayOutputStream();
        var settings = Settings.parse("--export-candidates", "true");
        try (var plainOut = new PrintStream(plain, true, StandardCharsets.UTF_8);
             var exportOut = new PrintStream(exported, true, StandardCharsets.UTF_8)) {
            EquationFitCli.fit(Settings.parse(), x, y, true, plainOut);
            EquationFitCli.fit(settings, x, y, true, exportOut);
        }
        var lines = exported.toString(StandardCharsets.UTF_8).lines().toList();
        var result = RegelsucheDiscovery.discoverConfiguredEquations(x, y, settings.profile().options,
                settings.providers()).result();
        assertTrue(result.ranked().size() > 1, "control must exercise a real candidate pool");
        assertEquals(result.ranked().size(), lines.stream().filter(line -> line.startsWith("CANDIDATE_")).count());
        for (int i = 0; i < result.ranked().size(); i++) {
            assertTrue(lines.contains("CANDIDATE_" + (i + 1) + "\t" + result.ranked().get(i).model().expression()));
        }
        assertTrue(lines.contains("EXPORT_CANDIDATES\ttrue"));
        assertEquals(plain.toString(StandardCharsets.UTF_8).lines().toList(), lines.stream()
                .filter(line -> !line.startsWith("CANDIDATE_") && !line.startsWith("EXPORT_CANDIDATES\t"))
                .toList());
        int rank = result.ranked().indexOf(settings.selection().choose(result, x, y).orElseThrow()) + 1;
        assertTrue(lines.contains("RANK\t" + rank));
        assertTrue(lines.contains("FORMULA\t" + result.ranked().get(rank - 1).model().expression()));
    }

    @Test
    void strictGuardRejectsAnUnobservedNearbyPoleAndAbstainsWithoutSafeAlternatives() {
        var variable = ScientificFormula.input(0);
        var pole = candidate(ScientificFormula.literal(1).divide(variable.subtract(ScientificFormula.literal(2.25))));
        var safe = candidate(variable);
        double[][] x = {{2}, {1}, {1.5}};
        double[] y = {2, 1, 1.5};
        var ranking = new EquationSearchResult(1, 8, 2, 2, List.of(pole, safe), Optional.empty(), Optional.of(pole));
        assertEquals(pole, Selection.PARSIMONIOUS.choose(ranking, x, y).orElseThrow());
        assertEquals(safe, Selection.GUARDED.choose(ranking, x, y).orElseThrow());
        var unsafe = new EquationSearchResult(1, 8, 2, 2, List.of(pole), Optional.empty(), Optional.empty());
        assertTrue(Selection.GUARDED.choose(unsafe, x, y).isEmpty());
        assertEquals(pole, Selection.PARSIMONIOUS.choose(unsafe, x, y).orElseThrow());
        assertEquals(2, x[0][0]);
    }

    @Test
    void boundedReplaysObservedPredictionsButDoesNotClaimIntervalSafety() {
        var variable = ScientificFormula.input(0);
        var pole = candidate(ScientificFormula.literal(1).divide(variable.subtract(ScientificFormula.literal(2.01))));
        var safe = candidate(variable);
        var ranking = new EquationSearchResult(1, 8, 2, 2, List.of(pole, safe), Optional.empty(), Optional.of(pole));
        double[][] x = {{0}, {1}, {2}};
        double[] y = {0, 1, 2};
        assertEquals(safe, Selection.BOUNDED.choose(ranking, x, y).orElseThrow());
        x[2][0] = 3;
        assertEquals(pole, Selection.BOUNDED.choose(ranking, x, y).orElseThrow());
        assertEquals(safe, Selection.GUARDED.choose(ranking, x, y).orElseThrow());
    }

    private static RankedEquation candidate(ScientificFormula formula) {
        return new RankedEquation(new EquationModel("control", formula.expression(), 1, formula), 1, 1, 1);
    }
}
