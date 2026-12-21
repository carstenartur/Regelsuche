package de.regelsuche.sdk.discovery.cli;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.discovery.scientific.EquationProviderPlan;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class EquationFitProviderCliTest {
    @Test void explicitlySelectsTheBidirectionalProvider() {
        assertDoesNotThrow(() -> EquationFitCli.Settings.parse("--provider", "bidirectional"));
    }

    @Test void explicitlySelectsEachBoundedCapabilityAndThePortfolio() {
        for (String provider : new String[]{"projected-response", "polynomial-modulation", "additive-knots",
                "log-integral", "knot-interactions", "dynamic-sparse", "portfolio", "projected-response,additive-knots"}) {
            assertDoesNotThrow(() -> EquationFitCli.Settings.parse("--provider", provider), provider);
        }
    }

    @Test void realBinaryCliInvokesProviderAndReportsItsCanonicalConfigurationAndSeparateWork() throws Exception {
        String report = invoke("bidirectional");
        assertTrue(report.contains("PROVIDER_CONFIGURATION\t" + EquationProviderConfiguration.bidirectional().canonical()));
        assertTrue(report.contains("PROVIDER_GENERATION\tbidirectional_equation\tbidirectional-equation/v1"));
        assertWorkAndResult(report);
    }

    @Test void realBinaryCliInvokesDynamicDictionaryThroughTheSameTypedConfiguration() throws Exception {
        String report = invoke("dynamic-sparse");
        assertTrue(report.contains("PROVIDER_CONFIGURATION\t" + EquationProviderPlan.named("dynamic-sparse").canonical()));
        assertTrue(report.contains("PROVIDER_GENERATION_1\tdynamic_sparse\tdynamic-sparse/v1"));
        assertWorkAndResult(report);
    }

    @Test void reconstructionReportsItsBoundConfigurationAndGenerationWork() throws Exception {
        String report = invoke("structure-reconstruction");
        var plan = EquationProviderPlan.named("structure-reconstruction");
        assertTrue(report.contains("PROVIDER_CONFIGURATION\t" + plan.canonical()));
        assertTrue(report.contains("PROVIDER_GENERATION_1\tstructure_reconstruction_v1\tlocal-series/v1"));
        assertWorkAndResult(report);
    }

    private static String invoke(String provider) throws Exception {
        var input = new ByteArrayOutputStream();
        try (var matrix = new DataOutputStream(input)) {
            matrix.writeInt(24); matrix.writeInt(1);
            for (int i = 0; i < 24; i++) {
                double x = .5 + i / 24.;
                matrix.writeDouble(x); matrix.writeDouble(2 + 3 * x);
            }
        }
        var bytes = new ByteArrayOutputStream();
        var previousIn = System.in;
        var previousOut = System.out;
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.toByteArray()));
            System.setOut(out);
            EquationFitCli.main(new String[]{"--provider", provider});
        } finally { System.setIn(previousIn); System.setOut(previousOut); }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static void assertWorkAndResult(String report) {
        assertTrue(report.contains("fittingNodeEvaluations="));
        assertTrue(report.contains("generationOperations="));
        assertTrue(report.contains("RANKING_VALIDATION_PREDICTIONS\t"));
        assertTrue(report.contains("FORMULA\t"));
    }

    @Test void canonicalSettingsReplayAndUnsupportedCombinationsFailExplicitly() {
        var configuration = EquationProviderConfiguration.bidirectional();
        assertEquals(configuration, EquationFitCli.Settings.parse("--provider-config", configuration.canonical()).providers());
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--provider", "hybridsr"));
        assertDoesNotThrow(() -> EquationFitCli.Settings.parse("--provider", "bidirectional", "--selection", "cv"));
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--provider", "none", "--provider", "bidirectional"));
        assertEquals(EquationProviderConfiguration.none(), EquationFitCli.Settings.parse().providers());
    }

    @Test void recursiveStructureIsExplicit() throws Exception {
        String report = invoke("recursive-structure");
        assertTrue(report.contains("PROVIDER_GENERATION_1\trecursive_structure_all_v1\tintermediate/v1"));
        assertWorkAndResult(report);
    }

    @Test void nestedDecompositionIsExplicit() throws Exception {
        String report = invoke("nested-decomposition");
        assertTrue(report.contains("PROVIDER_GENERATION_1\tnested_decomposition_v1\tnested-split/v1"));
        assertWorkAndResult(report);
    }

    @Test void guardedSubtreesReportSeparateGenerationWork() throws Exception {
        String report = invoke("guarded-decomposition,coupled-subtrees");
        assertTrue(report.contains("guarded_decomposition_v1"));
        assertTrue(report.contains("coupled_subtrees_v1"));
        assertWorkAndResult(report);
    }

    @Test void recursiveBranchesExposeGenerationEvidence() throws Exception {
        String report = invoke("recursive-branches");
        assertTrue(report.contains("recursive_branches_v1"));
        assertTrue(report.contains("recursive-branches/v1"));
        assertWorkAndResult(report);
    }

    @Test void jointBlockExposesGenerationEvidence() throws Exception {
        String report = invoke("joint-blocks");
        assertTrue(report.contains("joint_blocks_v1"));
        assertTrue(report.contains("joint-blocks/v1"));
        assertWorkAndResult(report);
    }

    @Test void adaptiveInverseExposesGenerationEvidence() throws Exception {
        String report = invoke("adaptive-inverse");
        assertTrue(report.contains("adaptive_inverse_v1"));
        assertTrue(report.contains("adaptive-inverse/v1"));
        assertWorkAndResult(report);
    }

    @Test void inverseTreeExposesGenerationEvidence() throws Exception {
        String report = invoke("inverse-tree");
        assertTrue(report.contains("inverse_tree_v1"));
        assertTrue(report.contains("inverse-tree/v1"));
        assertWorkAndResult(report);
    }

    @Test void recursiveDenominatorExposesGenerationEvidence() throws Exception {
        String report = invoke("recursive-denominator");
        assertTrue(report.contains("recursive_denominator_v1"));
        assertTrue(report.contains("recursive-denominator/v1"));
        assertWorkAndResult(report);
    }

    @Test void adaptiveBranchesExposeGenerationEvidence() throws Exception {
        String report = invoke("adaptive-branches");
        assertTrue(report.contains("adaptive_branches_v1"));
        assertTrue(report.contains("adaptive-branches/v1"));
        assertWorkAndResult(report);
    }

    @Test void shiftedFactorsExposeGenerationEvidence() throws Exception {
        String report = invoke("shifted-factors");
        assertTrue(report.contains("shifted_factors_v1"));
        assertTrue(report.contains("shifted-factors/v1"));
        assertWorkAndResult(report);
    }
}
